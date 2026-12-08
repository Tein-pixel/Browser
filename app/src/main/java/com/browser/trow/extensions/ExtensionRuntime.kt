package com.browser.trow.extensions

import android.net.Uri
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject

class ExtensionRuntime(private val store: ExtensionStore) {
    private val handlers = mutableListOf<ScriptHandler>()
    private var pageEndScripts: List<Pair<InjectedScript, String>> = emptyList()

    fun prepareForNavigation(webView: WebView, url: String) {
        clearHandlers()
        pageEndScripts = emptyList()
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase() ?: return
        if (scheme != "http" && scheme != "https") return

        val host = uri.host ?: return
        val origin = buildString {
            append(scheme).append("://").append(host)
            if (uri.port != -1) append(':').append(uri.port)
        }

        val supportedAtStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        val deferred = mutableListOf<Pair<InjectedScript, String>>()
        store.all().filter { it.enabled }.forEach { extension ->
            extension.scripts.forEach scriptLoop@{ script ->
                if (!matchesUrl(script.matches, script.excludes, url)) return@scriptLoop
                val wrapped = wrapForPage(script)
                if (script.runAt == "document_start" && supportedAtStart) {
                    try {
                        handlers += WebViewCompat.addDocumentStartJavaScript(webView, wrapped, setOf(origin))
                    } catch (_: UnsupportedOperationException) {
                        deferred += script to wrapped
                    } catch (_: IllegalArgumentException) {
                        deferred += script to wrapped
                    }
                } else {
                    deferred += script to wrapped
                }
            }
        }
        pageEndScripts = deferred
    }

    fun onPageFinished(webView: WebView, url: String) {
        pageEndScripts.forEach { (script, wrapped) ->
            if (matchesUrl(script.matches, script.excludes, url)) webView.evaluateJavascript(wrapped, null)
        }
        pageEndScripts = emptyList()
    }

    fun dispose() {
        clearHandlers()
        pageEndScripts = emptyList()
    }

    private fun clearHandlers() {
        handlers.forEach { handler -> runCatching { handler.remove() } }
        handlers.clear()
    }

    private fun wrapForPage(script: InjectedScript): String {
        val matches = JSONArray().apply {
            script.matches.forEach { pattern ->
                runCatching { matchPatternRegex(pattern) }.getOrNull()?.let { put(it) }
            }
        }
        val excludes = JSONArray().apply {
            script.excludes.forEach { pattern ->
                runCatching { matchPatternRegex(pattern) }.getOrNull()?.let { put(it) }
            }
        }
        val matchJson = JSONObject.quote(matches.toString())
        val excludeJson = JSONObject.quote(excludes.toString())
        return """
            (function() {
              try {
                if (window !== window.top) return;
                var u = window.location.href;
                var matches = JSON.parse($matchJson);
                var excludes = JSON.parse($excludeJson);
                var test = function(list) {
                  return list.some(function(pattern) {
                    try { return new RegExp(pattern).test(u); } catch (_) { return false; }
                  });
                };
                if (!test(matches) || test(excludes)) return;
                ${script.source}
              } catch (e) {
                console.warn("Trow extension script error", e);
              }
            })();
        """.trimIndent()
    }

    private fun matchesUrl(matches: List<String>, excludes: List<String>, url: String): Boolean {
        return matches.any {
            runCatching { Regex(matchPatternRegex(it)).containsMatchIn(url) }.getOrDefault(false)
        } && excludes.none {
            runCatching { Regex(matchPatternRegex(it)).containsMatchIn(url) }.getOrDefault(false)
        }
    }

    private fun matchPatternRegex(pattern: String): String {
        if (pattern == "<all_urls>") return "^https?://[^/]+"
        val parsed = Regex("^(\\*|https?|http)://([^/]+)(/.*)$").matchEntire(pattern)
            ?: throw IllegalArgumentException("Match pattern tidak didukung: $pattern")
        val scheme = if (parsed.groupValues[1] == "*") "https?" else parsed.groupValues[1]
        val host = parsed.groupValues[2]
        val validHost = host == "*" ||
            (host.startsWith("*.") && host.drop(2).matches(Regex("(?i)[a-z0-9.-]+"))) ||
            (!host.contains("*") && host.matches(Regex("(?i)[a-z0-9.-]+")))
        require(validHost) { "Host match pattern tidak valid: $host" }
        val hostRegex = when {
            host == "*" -> "[^/:]+(?::\\d+)?"
            host.startsWith("*.") -> "(?:[^/:]+\\.)?${escapeRegex(host.substring(2))}(?::\\d+)?"
            else -> "${escapeRegex(host)}(?::\\d+)?"
        }
        val pathRegex = buildString {
            parsed.groupValues[3].forEach { ch ->
                when (ch) {
                    '*' -> append(".*")
                    '.', '?', '+', '(', ')', '[', ']', '{', '}', '^', '$', '|', '\\' -> append('\\').append(ch)
                    else -> append(ch)
                }
            }
        }
        return "^$scheme://$hostRegex$pathRegex"
    }

    private fun escapeRegex(value: String): String = buildString {
        value.forEach { ch ->
            if (ch == '.' || ch == '\\' || ch == '-' || ch == '+' || ch == '?' ||
                ch == '^' || ch == '$' || ch == '{' || ch == '}' || ch == '(' ||
                ch == ')' || ch == '|' || ch == '[' || ch == ']'
            ) append('\\')
            append(ch)
        }
    }
}
