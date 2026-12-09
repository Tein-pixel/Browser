package com.browser.trow;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class ExtensionStore {
    private static final int MAX_PACKAGE_BYTES = 32 * 1024 * 1024;
    private static final int MAX_UNPACKED_BYTES = 48 * 1024 * 1024;
    private static final int MAX_ENTRIES = 512;
    private final Context context;
    private final File root;

    public ExtensionStore(Context context) {
        this.context = context.getApplicationContext();
        this.root = new File(this.context.getFilesDir(), "trow_extensions");
        if (!root.exists()) root.mkdirs();
    }

    public static final class ImportResult {
        public final String name;
        public final String message;
        ImportResult(String name, String message) {
            this.name = name;
            this.message = message;
        }
    }

    public static final class InstalledItem {
        public final String id;
        public final String name;
        public final boolean enabled;
        public final boolean userscript;
        InstalledItem(String id, String name, boolean enabled, boolean userscript) {
            this.id = id;
            this.name = name;
            this.enabled = enabled;
            this.userscript = userscript;
        }
    }

    public static final class ScriptEntry {
        public final String id;
        public final String name;
        public final String source;
        public final String styles;
        public final List<String> matches;
        public final List<String> excludes;
        public final String runAt;
        public final boolean allFrames;

        ScriptEntry(String id, String name, String source, String styles,
                    List<String> matches, List<String> excludes, String runAt, boolean allFrames) {
            this.id = id;
            this.name = name;
            this.source = source;
            this.styles = styles;
            this.matches = matches;
            this.excludes = excludes;
            this.runAt = runAt == null ? "document_end" : runAt;
            this.allFrames = allFrames;
        }

        public Set<String> getAllowedOriginRules() {
            Set<String> origins = new HashSet<>();
            for (String match : matches) {
                if (match == null) continue;
                String value = match.trim();
                if ("<all_urls>".equals(value) || "*://*/*".equals(value)) {
                    origins.add("http://*");
                    origins.add("https://*");
                    continue;
                }
                int marker = value.indexOf("://");
                if (marker < 0) continue;
                String scheme = value.substring(0, marker);
                String tail = value.substring(marker + 3);
                int slash = tail.indexOf('/');
                String host = slash < 0 ? tail : tail.substring(0, slash);
                if (host.isEmpty() || "file".equals(scheme)) continue;
                if ("*".equals(scheme) || "http".equals(scheme)) origins.add("http://" + host);
                if ("*".equals(scheme) || "https".equals(scheme)) origins.add("https://" + host);
            }
            if (origins.isEmpty()) {
                origins.add("http://*");
                origins.add("https://*");
            }
            return origins;
        }

        public String toJavaScript() {
            JSONArray include = new JSONArray();
            for (String value : matches) include.put(value);
            JSONArray exclude = new JSONArray();
            for (String value : excludes) exclude.put(value);
            String safeId = JSONObject.quote(id);
            String safeSource = source == null ? "" : source;
            String safeStyles = JSONObject.quote(styles == null ? "" : styles);
            String timing = JSONObject.quote(runAt);
            return "(function(){try{"
                    + "var u=location.href;"
                    + "var inc=" + include.toString() + ",exc=" + exclude.toString() + ";"
                    + "if(!" + (allFrames ? "true" : "false") + "&&window!==window.top)return;"
                    + "function glob(p,t){var a=p.split('*'),i=0,pos=0;for(;i<a.length;i++){if(!a[i])continue;var n=t.indexOf(a[i],pos);if(n<0||(i===0&&p.charAt(0)!=='*'&&n!==0))return false;pos=n+a[i].length;}return p.charAt(p.length-1)==='*'||pos===t.length;}"
                    + "function match(p){if(p==='<all_urls>')return u.indexOf('https://')===0||u.indexOf('http://')===0;"
                    + "var m=/^(\\\\*|https?):\\\\/\\\\/([^/]+)(\\\\/.*)$/.exec(p);if(!m)return false;"
                    + "var scheme=location.protocol.slice(0,-1);if(m[1]!=='*'&&m[1]!==scheme)return false;"
                    + "return glob(m[2],location.hostname)&&glob(m[3],location.pathname);}"
                    + "if(!inc.some(match)||exc.some(match))return;"
                    + "var key='trow.gm.'+" + safeId + "+'.';"
                    + "window.GM_addStyle=function(css){var s=document.createElement('style');s.textContent=String(css);(document.head||document.documentElement).appendChild(s);return s;};"
                    + "window.GM_getValue=function(k,d){try{var v=localStorage.getItem(key+k);return v===null?d:JSON.parse(v);}catch(e){return d;}};"
                    + "window.GM_setValue=function(k,v){try{localStorage.setItem(key+k,JSON.stringify(v));}catch(e){}};"
                    + "window.GM_deleteValue=function(k){try{localStorage.removeItem(key+k);}catch(e){}};"
                    + "var run=function(){try{var css=" + safeStyles + ";if(css)window.GM_addStyle(css);"
                    + "(function(){\\n" + safeSource + "\\n}).call(window);"
                    + "}catch(e){console.error('[Trow script]',e);}};"
                    + "if(" + timing + "==='document_start'){run();}"
                    + "else if(" + timing + "==='document_idle'){if(document.readyState==='complete')setTimeout(run,0);else window.addEventListener('load',run,{once:true});}"
                    + "else if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',run,{once:true});else run();"
                    + "}catch(e){console.error('[Trow injector]',e);}})();";
        }
    }

    public ImportResult importFile(Uri uri) throws Exception {
        String displayName = displayName(uri);
        String lower = displayName.toLowerCase(Locale.ROOT);
        byte[] bytes;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) throw new Exception("Could not open the selected file.");
            bytes = readBounded(input, MAX_PACKAGE_BYTES);
        }
        if (bytes.length == 0) throw new Exception("The selected file is empty.");

        if (lower.endsWith(".js") || lower.endsWith(".user.js")) {
            return installUserScript(displayName, new String(bytes, StandardCharsets.UTF_8));
        }
        if (lower.endsWith(".zip") || lower.endsWith(".crx") || startsWithCrx(bytes)) {
            return installArchive(displayName, bytes);
        }
        throw new Exception("Use a .user.js, .zip, or .crx file.");
    }

    public List<InstalledItem> getInstalledItems() {
        List<InstalledItem> items = new ArrayList<>();
        File[] dirs = root.listFiles();
        if (dirs == null) return items;
        Arrays.sort(dirs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File dir : dirs) {
            if (!dir.isDirectory() || dir.getName().startsWith(".")) continue;
            boolean enabled = !new File(dir, "disabled").exists();
            File scriptFile = new File(dir, "script.json");
            if (scriptFile.isFile()) {
                try {
                    JSONObject data = readJson(scriptFile);
                    items.add(new InstalledItem(dir.getName(), data.optString("name", "User script"), enabled, true));
                } catch (Exception ignored) { }
                continue;
            }
            File manifestFile = new File(dir, "manifest.json");
            if (manifestFile.isFile()) {
                try {
                    JSONObject manifest = readJson(manifestFile);
                    items.add(new InstalledItem(dir.getName(), resolveName(manifest), enabled, false));
                } catch (Exception ignored) { }
            }
        }
        return items;
    }

    public List<ScriptEntry> getEnabledScripts() {
        List<ScriptEntry> scripts = new ArrayList<>();
        File[] dirs = root.listFiles();
        if (dirs == null) return scripts;
        for (File dir : dirs) {
            if (!dir.isDirectory() || dir.getName().startsWith(".")
                    || new File(dir, "disabled").exists()) continue;
            File scriptFile = new File(dir, "script.json");
            if (scriptFile.isFile()) {
                try {
                    JSONObject data = readJson(scriptFile);
                    scripts.add(new ScriptEntry(dir.getName(), data.optString("name", "User script"),
                            data.optString("source", ""), "", toList(data.optJSONArray("matches")),
                            toList(data.optJSONArray("excludes")), data.optString("run_at", "document_end"), false));
                } catch (Exception ignored) { }
                continue;
            }
            File manifestFile = new File(dir, "manifest.json");
            if (!manifestFile.isFile()) continue;
            try {
                JSONObject manifest = readJson(manifestFile);
                JSONArray contentScripts = manifest.optJSONArray("content_scripts");
                if (contentScripts == null) continue;
                for (int i = 0; i < contentScripts.length(); i++) {
                    JSONObject content = contentScripts.optJSONObject(i);
                    if (content == null) continue;
                    List<String> matches = toList(content.optJSONArray("matches"));
                    if (matches.isEmpty()) continue;
                    List<String> excludes = toList(content.optJSONArray("exclude_matches"));
                    StringBuilder source = new StringBuilder();
                    JSONArray jsFiles = content.optJSONArray("js");
                    if (jsFiles != null) {
                        for (int j = 0; j < jsFiles.length(); j++) {
                            String path = jsFiles.optString(j, "");
                            File file = safeChild(dir, path);
                            if (!file.isFile() || file.length() > 5 * 1024 * 1024) continue;
                            source.append(readText(file)).append('\n');
                        }
                    }
                    if (source.length() == 0) continue;
                    StringBuilder styles = new StringBuilder();
                    JSONArray cssFiles = content.optJSONArray("css");
                    if (cssFiles != null) {
                        for (int j = 0; j < cssFiles.length(); j++) {
                            String path = cssFiles.optString(j, "");
                            File file = safeChild(dir, path);
                            if (!file.isFile() || file.length() > 2 * 1024 * 1024) continue;
                            styles.append(readText(file)).append('\n');
                        }
                    }
                    scripts.add(new ScriptEntry(dir.getName() + "_" + i, resolveName(manifest),
                            source.toString(), styles.toString(), matches, excludes,
                            content.optString("run_at", "document_idle"), content.optBoolean("all_frames", false)));
                }
            } catch (Exception ignored) { }
        }
        return scripts;
    }

    public void setEnabled(String id, boolean enabled) {
        File dir = safeDirectory(id);
        if (dir == null) return;
        File marker = new File(dir, "disabled");
        if (enabled) marker.delete();
        else {
            try (FileOutputStream out = new FileOutputStream(marker)) {
                out.write("disabled".getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) { }
        }
    }

    public void remove(String id) {
        File dir = safeDirectory(id);
        if (dir != null) deleteRecursively(dir);
    }

    private ImportResult installUserScript(String displayName, String source) throws Exception {
        if (source.length() > 2 * 1024 * 1024) throw new Exception("Userscript is larger than 2 MB.");
        List<String> matches = new ArrayList<>();
        List<String> excludes = new ArrayList<>();
        String name = "User script";
        String[] lines = source.split("\\n");
        boolean inMetadata = false;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.contains("==UserScript==")) { inMetadata = true; continue; }
            if (trimmed.contains("==/UserScript==")) { inMetadata = false; continue; }
            if (!inMetadata || !trimmed.startsWith("//")) continue;
            String metadata = trimmed.substring(2).trim();
            if (metadata.startsWith("@name ")) name = metadata.substring(6).trim();
            else if (metadata.startsWith("@match ")) matches.add(metadata.substring(7).trim());
            else if (metadata.startsWith("@exclude ")) excludes.add(metadata.substring(9).trim());
            else if (metadata.startsWith("@include ")) matches.add(metadata.substring(9).trim());
        }
        if (matches.isEmpty()) matches.add("*://*/*");
        String id = "script_" + UUID.randomUUID().toString().replace("-", "");
        File dir = new File(root, id);
        if (!dir.mkdirs()) throw new Exception("Could not create userscript storage.");
        JSONObject data = new JSONObject();
        data.put("name", name.isEmpty() ? displayName : name);
        data.put("source", source);
        data.put("matches", new JSONArray(matches));
        data.put("excludes", new JSONArray(excludes));
        data.put("run_at", "document_end");
        writeJson(new File(dir, "script.json"), data);
        return new ImportResult(name, "Installed userscript: " + name);
    }

    private ImportResult installArchive(String displayName, byte[] original) throws Exception {
        byte[] zipBytes = startsWithCrx(original) ? extractCrxPayload(original) : original;
        String id = "ext_" + UUID.randomUUID().toString().replace("-", "");
        File temp = new File(root, ".tmp_" + id);
        if (!temp.mkdirs()) throw new Exception("Could not create extension storage.");
        boolean installed = false;
        try {
            extractZip(zipBytes, temp);
            File manifestFile = new File(temp, "manifest.json");
            if (!manifestFile.isFile()) throw new Exception("The archive has no root manifest.json.");
            JSONObject manifest = readJson(manifestFile);
            int version = manifest.optInt("manifest_version", 0);
            if (version < 2 || version > 3) throw new Exception("Only Manifest V2/V3 packages are accepted.");
            JSONArray scripts = manifest.optJSONArray("content_scripts");
            if (scripts == null || scripts.length() == 0) {
                throw new Exception("This package has no content_scripts. Background workers, popups, and browser-only extensions are not supported.");
            }
            boolean usable = false;
            for (int i = 0; i < scripts.length(); i++) {
                JSONObject item = scripts.optJSONObject(i);
                if (item == null || item.optJSONArray("matches") == null) continue;
                JSONArray js = item.optJSONArray("js");
                if (js == null || js.length() == 0) continue;
                for (int j = 0; j < js.length(); j++) {
                    String path = js.optString(j, "");
                    File script = safeChild(temp, path);
                    if (script.isFile() && script.length() <= 5 * 1024 * 1024) usable = true;
                }
            }
            if (!usable) throw new Exception("No readable content script was found.");
            File target = new File(root, id);
            if (!temp.renameTo(target)) throw new Exception("Could not finalize extension files.");
            installed = true;
            String name = resolveName(manifest);
            String sourceType = startsWithCrx(original) ? "CRX" : "ZIP";
            return new ImportResult(name, "Imported " + sourceType + " content scripts: " + name
                    + ". Chrome background, popup, and extension APIs are not available.");
        } finally {
            if (!installed) deleteRecursively(temp);
        }
    }

    private void extractZip(byte[] zipBytes, File destination) throws Exception {
        long total = 0;
        int count = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            String rootPath = destination.getCanonicalPath() + File.separator;
            while ((entry = zip.getNextEntry()) != null) {
                if (++count > MAX_ENTRIES) throw new Exception("Archive contains too many files.");
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("/") || name.matches("^[A-Za-z]:.*")) {
                    throw new Exception("Unsafe archive path.");
                }
                for (String part : name.split("/")) {
                    if ("..".equals(part)) throw new Exception("Unsafe archive path.");
                }
                File output = new File(destination, name);
                String canonical = output.getCanonicalPath();
                if (!canonical.startsWith(rootPath) && !canonical.equals(destination.getCanonicalPath())) {
                    throw new Exception("Archive path escapes its storage folder.");
                }
                if (entry.isDirectory()) {
                    output.mkdirs();
                } else {
                    File parent = output.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) {
                        throw new Exception("Could not create archive folder.");
                    }
                    try (FileOutputStream out = new FileOutputStream(output)) {
                        int read;
                        while ((read = zip.read(buffer)) != -1) {
                            total += read;
                            if (total > MAX_UNPACKED_BYTES) throw new Exception("Unpacked archive exceeds 48 MB.");
                            out.write(buffer, 0, read);
                        }
                    }
                }
                zip.closeEntry();
            }
        }
    }

    private byte[] extractCrxPayload(byte[] bytes) throws Exception {
        if (bytes.length < 16 || !startsWithCrx(bytes)) throw new Exception("Invalid CRX header.");
        int version = littleInt(bytes, 4);
        int offset;
        if (version == 2) {
            int publicKeyLength = littleInt(bytes, 8);
            int signatureLength = littleInt(bytes, 12);
            long calculated = 16L + publicKeyLength + signatureLength;
            if (publicKeyLength <= 0 || signatureLength <= 0 || calculated >= bytes.length) {
                throw new Exception("Invalid CRX2 header.");
            }
            offset = (int) calculated;
        } else if (version == 3) {
            int headerLength = littleInt(bytes, 8);
            long calculated = 12L + headerLength;
            if (headerLength <= 0 || calculated >= bytes.length) throw new Exception("Invalid CRX3 header.");
            offset = (int) calculated;
        } else {
            throw new Exception("Unsupported CRX container version.");
        }
        return Arrays.copyOfRange(bytes, offset, bytes.length);
    }

    private int littleInt(byte[] data, int offset) {
        return (data[offset] & 0xff)
                | ((data[offset + 1] & 0xff) << 8)
                | ((data[offset + 2] & 0xff) << 16)
                | ((data[offset + 3] & 0xff) << 24);
    }

    private boolean startsWithCrx(byte[] bytes) {
        return bytes.length >= 4 && bytes[0] == 'C' && bytes[1] == 'r'
                && bytes[2] == '2' && bytes[3] == '4';
    }

    private List<String> toList(JSONArray array) {
        if (array == null) return Collections.emptyList();
        List<String> values = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            String value = array.optString(i, "");
            if (!value.isEmpty()) values.add(value);
        }
        return values;
    }

    private String resolveName(JSONObject manifest) {
        String name = manifest.optString("name", "Extension");
        if (name.startsWith("__MSG_")) return "Imported extension";
        return name;
    }

    private File safeChild(File parent, String relative) throws Exception {
        if (relative == null || relative.trim().isEmpty()) throw new Exception("Empty file path.");
        String cleaned = relative.replace('\\', '/');
        if (cleaned.startsWith("/") || cleaned.matches("^[A-Za-z]:.*")) throw new Exception("Unsafe file path.");
        for (String part : cleaned.split("/")) if ("..".equals(part)) throw new Exception("Unsafe file path.");
        File child = new File(parent, cleaned);
        String base = parent.getCanonicalPath() + File.separator;
        if (!child.getCanonicalPath().startsWith(base)) throw new Exception("Unsafe file path.");
        return child;
    }

    private File safeDirectory(String id) {
        if (id == null || !id.matches("(script|ext)_[A-Za-z0-9]+")) return null;
        try {
            File dir = new File(root, id);
            if (!dir.getCanonicalPath().startsWith(root.getCanonicalPath() + File.separator)) return null;
            return dir;
        } catch (Exception error) {
            return null;
        }
    }

    private String displayName(Uri uri) {
        String result = "imported-file";
        ContentResolver resolver = context.getContentResolver();
        try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) result = cursor.getString(index);
            }
        } catch (Exception ignored) { }
        return result == null ? "imported-file" : result;
    }

    private byte[] readBounded(InputStream input, int maxBytes) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        int total = 0;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) throw new Exception("Selected file exceeds 32 MB.");
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private JSONObject readJson(File file) throws Exception {
        return new JSONObject(readText(file));
    }

    private String readText(File file) throws Exception {
        try (FileInputStream input = new FileInputStream(file)) {
            return new String(readBounded(input, 8 * 1024 * 1024), StandardCharsets.UTF_8);
        }
    }

    private void writeJson(File file, JSONObject object) throws Exception {
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(object.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    private void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteRecursively(child);
        file.delete();
    }
}