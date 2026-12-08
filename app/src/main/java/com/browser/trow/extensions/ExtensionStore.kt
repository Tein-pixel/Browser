package com.browser.trow.extensions

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ExtensionStore(context: Context) {
    private val root = File(context.filesDir, "extensions").apply { mkdirs() }

    @Synchronized
    fun all(): List<ExtensionPackage> = root.listFiles()
        ?.filter { it.isDirectory }
        ?.mapNotNull { directory -> read(directory) }
        ?.sortedBy { it.name.lowercase() }
        ?: emptyList()

    @Synchronized
    fun install(packageData: ExtensionPackage): ExtensionPackage {
        val id = UUID.randomUUID().toString()
        val directory = File(root, id)
        check(directory.mkdirs()) { "Tidak dapat membuat direktori ekstensi." }

        return try {
            val scriptsJson = JSONArray()
            packageData.scripts.forEachIndexed { index, script ->
                val scriptFile = File(directory, "script-$index.js")
                scriptFile.writeText(script.source, Charsets.UTF_8)
                scriptsJson.put(JSONObject().apply {
                    put("file", scriptFile.name)
                    put("matches", JSONArray(script.matches))
                    put("excludes", JSONArray(script.excludes))
                    put("runAt", script.runAt)
                })
            }

            val metadata = JSONObject().apply {
                put("id", id)
                put("name", packageData.name)
                put("version", packageData.version)
                put("format", packageData.format)
                put("enabled", true)
                put("limitations", JSONArray(packageData.limitations))
                put("scripts", scriptsJson)
            }
            val temp = File(directory, "meta.tmp")
            temp.writeText(metadata.toString(), Charsets.UTF_8)
            check(temp.renameTo(File(directory, "meta.json"))) { "Gagal menyimpan metadata ekstensi." }
            packageData.copy(id = id, enabled = true)
        } catch (error: Exception) {
            directory.deleteRecursively()
            throw error
        }
    }

    @Synchronized
    fun setEnabled(id: String, enabled: Boolean) {
        val directory = safeDirectory(id) ?: return
        val metadataFile = File(directory, "meta.json")
        if (!metadataFile.isFile) return
        val metadata = JSONObject(metadataFile.readText(Charsets.UTF_8))
        metadata.put("enabled", enabled)
        metadataFile.writeText(metadata.toString(), Charsets.UTF_8)
    }

    @Synchronized
    fun remove(id: String) {
        safeDirectory(id)?.deleteRecursively()
    }

    private fun read(directory: File): ExtensionPackage? = try {
        val metadata = JSONObject(File(directory, "meta.json").readText(Charsets.UTF_8))
        val scriptsJson = metadata.optJSONArray("scripts") ?: JSONArray()
        val scripts = (0 until scriptsJson.length()).mapNotNull { index ->
            val item = scriptsJson.optJSONObject(index) ?: return@mapNotNull null
            val scriptFile = File(directory, item.optString("file"))
            if (!scriptFile.isFile || !scriptFile.canonicalPath.startsWith(directory.canonicalPath + File.separator)) {
                return@mapNotNull null
            }
            InjectedScript(
                source = scriptFile.readText(Charsets.UTF_8),
                matches = item.optJSONArray("matches").toStringList(),
                excludes = item.optJSONArray("excludes").toStringList(),
                runAt = item.optString("runAt", "document_idle")
            )
        }
        ExtensionPackage(
            id = metadata.getString("id"),
            name = metadata.optString("name", "Extension"),
            version = metadata.optString("version", "0"),
            format = metadata.optString("format", "unknown"),
            enabled = metadata.optBoolean("enabled", true),
            scripts = scripts,
            limitations = metadata.optJSONArray("limitations").toStringList()
        )
    } catch (_: Exception) {
        null
    }

    private fun safeDirectory(id: String): File? {
        if (!id.matches(Regex("[A-Za-z0-9-]{1,64}"))) return null
        val directory = File(root, id)
        return if (directory.canonicalFile.parentFile == root.canonicalFile) directory else null
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { index -> optString(index).takeIf { it.isNotBlank() } }
    }
}
