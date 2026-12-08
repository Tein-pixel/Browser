# Trow user experience

The first release keeps the core path simple: enter a URL or search term, browse, download, and manage local content-script extensions.

The extension manager must show package format, match sites, and known unsupported capabilities before installation. Users must explicitly approve imported code. Unsupported Chrome extension features must never be represented as working controls.

Tab switching stores URLs and reloads the active URL in one WebView to reduce memory pressure. It does not preserve each tab's form input or JavaScript session yet.
