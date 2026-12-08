package com.browser.trow.extensions

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipInputStream

class ExtensionImporter {
    companion object {
        private const val MAX_ARCHIVE_BYTES = 8 * 1024 * 1024
        private const val MAX_TOTAL_UNPACKED = 5 * 1024 * 1024
        private const val MAX_ENTRY_BYTES = 1024 * 1024
        private const val MAX_ENTRIES = 128
    }

    fun parse(fileName: String, bytes: ByteArray): ExtensionPackage {
        require(bytes.isNotEmpty() && bytes.size <= MAX_ARCHIVE_BYTES) {
            "File kosong atau lebih besar dari 8 MB."
        }
        return if (fileName.lowercase().endsWith(".user.js")) {
            parseUserScript(bytes.toString(Charsets.UTF_8))
        } else {
            parseArchive(fileName, bytes)
        }
    }

    private fun parseUserScript(source: String): ExtensionPackage {
        val header = Regex("//\\s*==UserScript==([\\s\\S]*?)//\\s*==/UserScript==")
            .find(source)?.groupValues?.get(1)
            ?: throw IllegalArgumentException("Metadata UserScript tidak ditemukan.")

        fun values(key: String): List<String> =
            Regex("(?m)^\\s*//\\s*@$key\\s+(.+?)\\s*$", RegexOption.IGNORE_CASE)
                .findAll(header).map { it.groupValues[1].trim() }.toList()

        val name = values("name").firstOrNull() ?: "Imported userscript"
        val matches = values("match")
        require(matches.isNotEmpty()) { "Userscript harus memiliki setidaknya satu @match. @include belum didukung." }
        val excludes = values("exclude")
        val runAt = values("run-at").firstOrNull()?.lowercase()?.let(::normaliseRunAt) ?: "document_idle"

        return ExtensionPackage(
            id = "",
            name = name.take(80),
            version = values("version").firstOrNull() ?: "1.0",
            format = "userscript",
            scripts = listOf(InjectedScript(source, matches, excludes, runAt)),
            limitations = listOf(
                "API GM_* dan @require/@resource belum tersedia.",
                "Script berjalan di konteks halaman, bukan isolated world."
            )
        )
    }

    private fun parseArchive(fileName: String, bytes: ByteArray): ExtensionPackage {
        val offset = crxPayloadOffset(bytes)
        val files = readZip(bytes, offset)
        val manifestBytes = files["manifest.json"]
            ?: throw IllegalArgumentException("Paket tidak memiliki manifest.json.")
        val manifest = JSONObject(manifestBytes.toString(Charsets.UTF_8))
        val manifestVersion = manifest.optInt("manifest_version", 0)
        require(manifestVersion == 2 || manifestVersion == 3) {
            "Hanya Manifest V2/V3 yang dapat dibaca."
        }

        val contentScripts = manifest.optJSONArray("content_scripts") ?: JSONArray()
        val scripts = mutableListOf<InjectedScript>()
        for (i in 0 until contentScripts.length()) {
            val item = contentScripts.optJSONObject(i) ?: continue
            val matches = item.optJSONArray("matches").strings()
            val excludes = item.optJSONArray("exclude_matches").strings()
            require(matches.isNotEmpty()) { "Setiap content_scripts harus memiliki matches." }
            val jsFiles = item.optJSONArray("js") ?: JSONArray()
            val runAt = normaliseRunAt(item.optString("run_at", "document_idle"))
            for (j in 0 until jsFiles.length()) {
                val path = jsFiles.optString(j)
                require(isSafeRelativePath(path)) { "Path script tidak aman." }
                val data = files[path] ?: throw IllegalArgumentException("File script tidak ditemukan: $path")
                scripts += InjectedScript(data.toString(Charsets.UTF_8), matches, excludes, runAt)
                require(scripts.size <= 32) { "Paket memiliki terlalu banyak content script." }
            }
        }
        require(scripts.isNotEmpty()) { "Paket tidak memiliki content_scripts JavaScript yang didukung." }

        val limitations = mutableListOf(
            "Hanya JavaScript content_scripts dijalankan. Background/service worker, popup, options, storage API, tabs API, dan permission ekstensi Chrome tidak dijalankan.",
            "CRX diperlakukan sebagai kontainer ZIP; tanda tangan penerbit tidak diverifikasi secara kriptografis.",
            "all_frames tidak didukung; skrip hanya dijalankan pada frame utama.",
            "Script berjalan di konteks halaman, bukan isolated world."
        )
        if (manifest.has("background")) limitations += "Background script/service worker diabaikan."
        if (manifest.has("permissions") || manifest.has("host_permissions")) {
            limitations += "Permissions/host_permissions dicatat tetapi tidak diberikan ke skrip."
        }
        val hasCss = (0 until contentScripts.length()).any {
            contentScripts.optJSONObject(it)?.optJSONArray("css")?.length()?.let { count -> count > 0 } == true
        }
        if (hasCss) limitations += "Content CSS belum didukung pada build awal."

        return ExtensionPackage(
            id = "",
            name = manifest.optString("name", fileName.substringBeforeLast('.')).take(80),
            version = manifest.optString("version", "0"),
            format = if (offset > 0) "crx" else "zip",
            scripts = scripts,
            limitations = limitations
        )
    }

    private fun crxPayloadOffset(bytes: ByteArray): Int {
        if (bytes.size < 4 || bytes[0] != 'C'.code.toByte() ||
            bytes[1] != 'r'.code.toByte() || bytes[2] != '2'.code.toByte() ||
            bytes[3] != '4'.code.toByte()
        ) return 0

        require(bytes.size >= 12) { "Header CRX tidak lengkap." }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val version = buffer.getInt(4)
        val offset = when (version) {
            2 -> {
                require(bytes.size >= 16) { "Header CRX2 tidak lengkap." }
                val publicKeyLength = buffer.getInt(8).toLong() and 0xffffffffL
                val signatureLength = buffer.getInt(12).toLong() and 0xffffffffL
                (16L + publicKeyLength + signatureLength).also {
                    require(it <= bytes.size && it <= Int.MAX_VALUE) { "Header CRX2 tidak valid." }
                }.toInt()
            }
            3 -> {
                val headerLength = buffer.getInt(8).toLong() and 0xffffffffL
                (12L + headerLength).also {
                    require(it <= bytes.size && it <= Int.MAX_VALUE) { "Header CRX3 tidak valid." }
                }.toInt()
            }
            else -> throw IllegalArgumentException("Versi CRX tidak didukung.")
        }
        require(offset + 4 <= bytes.size && bytes[offset] == 'P'.code.toByte() &&
            bytes[offset + 1] == 'K'.code.toByte()
        ) { "Data ZIP di dalam CRX tidak valid." }
        return offset
    }

    private fun readZip(bytes: ByteArray, offset: Int): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        var total = 0
        var count = 0
        ZipInputStream(ByteArrayInputStream(bytes, offset, bytes.size - offset)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                count++
                require(count <= MAX_ENTRIES) { "Paket memiliki terlalu banyak file." }
                if (entry.isDirectory) continue
                val path = entry.name
                require(isSafeRelativePath(path)) { "Paket berisi path file yang tidak aman." }

                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var entrySize = 0
                while (true) {
                    val read = zip.read(buffer)
                    if (read < 0) break
                    entrySize += read
                    total += read
                    require(entrySize <= MAX_ENTRY_BYTES && total <= MAX_TOTAL_UNPACKED) {
                        "Ukuran hasil ekstraksi paket melewati batas aman."
                    }
                    output.write(buffer, 0, read)
                }
                result[path] = output.toByteArray()
                zip.closeEntry()
            }
        }
        return result
    }

    private fun isSafeRelativePath(path: String): Boolean {
        if (path.isBlank() || path.startsWith("/") || path.startsWith("\\")) return false
        val segments = path.replace('\\', '/').split('/')
        return segments.none { it == ".." || it.isBlank() } && !path.contains(':')
    }

    private fun JSONArray?.strings(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).map { optString(it) }.filter { it.isNotBlank() }
    }

    private fun normaliseRunAt(value: String): String = when (value.lowercase()) {
        "document_start", "document-start", "start" -> "document_start"
        "document_end", "document-end", "end" -> "document_end"
        else -> "document_idle"
    }
}
