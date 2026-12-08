# Trow architecture

## Runtime

Trow is a native Android application using the system-provided Android WebView. The app does not bundle Chromium binaries, V8, a renderer process, or a second browser engine. WebView provider updates are delivered by the Android system/WebView provider rather than by rebuilding Trow.

```text
Android app (com.browser.trow)
  ├─ MainActivity
  │   ├─ address/search bar
  │   ├─ navigation controls and URL-based tab list
  │   ├─ WebView container
  │   └─ download handling
  ├─ Android System WebView
  │   └─ rendering, JavaScript, networking, cookies and storage
  └─ Extension subsystem
      ├─ ExtensionImporter       .user.js / ZIP / CRX parser
      ├─ ExtensionStore          private app storage
      └─ ExtensionRuntime        match rules and script injection
```

## Extension pipeline

1. The user selects a local file through Android's document picker.
2. The importer reads a size-limited file, parses its userscript metadata or archive manifest, and rejects unsafe archive paths and oversized entries.
3. The user sees the package name, format, limitations, and an explicit installation warning.
4. Script files and metadata are stored under the app's private files directory.
5. Before an HTTP/HTTPS navigation, the runtime checks enabled scripts against `matches` and `exclude_matches`.
6. When supported by the installed WebView provider, document-start scripts are registered with AndroidX WebKit using the exact destination origin. Other run-at modes use a page-finished fallback.

The importer treats CRX as a container format only. It extracts the ZIP payload but does not verify CRX publisher signatures. It does not grant extension permissions or execute extension background contexts.

## Security boundaries

- No `addJavascriptInterface` bridge is exposed to arbitrary web pages.
- Imported JavaScript runs with page access and can read or modify the matched page. Installation is user-confirmed.
- The runtime registers only the current destination origin, not a global wildcard origin.
- Local file access and content access from web pages are disabled.
- Mixed content is blocked; Safe Browsing is enabled where the platform exposes it.
- JavaScript is enabled because this is a general-purpose browser. It is not a hardened kiosk or a sandbox for untrusted extension code.
- ZIP extraction is in-memory and constrained by archive size, entry count, per-entry size, and total uncompressed size. No archive path is written to disk.

## Known limitations

Android WebView does not implement the Chrome extension host. The current subsystem only runs supported content scripts. It cannot host Chrome Web Store extensions or emulate service workers, extension pages, browser action popups, arbitrary `chrome.*` APIs, permission grants, native messaging, or declarative network request rules.

A URL-based tab list deliberately reuses one WebView instance to keep RAM use low. Switching tabs reloads the saved URL and does not preserve each tab's in-memory form state or JavaScript session. A future multi-WebView implementation must be measured against memory use on low-RAM Android devices before adoption.
