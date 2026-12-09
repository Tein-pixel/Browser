# Trow architecture

## Runtime

Trow is a native Android shell around the Android System WebView installed on the device. The app does not embed or compile Chromium source.

```text
Trow Android app
  ├─ Omnibox with persistent search-provider selector
  ├─ Rounded translucent navigation dock and browser menu
  ├─ WebView browser surface
  ├─ ExtensionStore
  │    ├─ .user.js parser
  │    ├─ ZIP / CRX archive importer
  │    └─ Manifest V2/V3 content_scripts reader
  └─ Script injection
       ├─ AndroidX WebKit document-start API (when supported)
       └─ onPageFinished fallback
              |
              v
       Android System WebView provider
```

The System WebView provider is updated independently of Trow. Site rendering, engine security fixes, codec support, and some modern Web APIs depend on the provider version available on the device. Trow does not bundle a separate Chromium engine: this keeps the APK and native shell smaller, but engine behavior is tied to the device's WebView provider.

## Browser shell and search

The start page is intentionally blank; search and URL entry happen only in the top address field. The search-provider selector is stored in app preferences and supports Google, Microsoft Bing, Naver, DuckDuckGo, Brave Search, and Ecosia. Website downloads are delegated to Android DownloadManager and written to the public Downloads folder. HTML file inputs are handled by the Android document picker.

The native shell uses translucent solid-color fills and rounded clipping. It does not use continuous blur or animated background effects. One active WebView is kept alive; a multi-WebView tab implementation is deferred because it would increase renderer memory use.

## Desktop mode and session persistence

Desktop Site is a per-host preference stored in app SharedPreferences. For enabled hosts, Trow changes the WebView User-Agent to a desktop Linux/Chrome-style profile using the Chrome major/full version exposed by the installed WebView provider. The preference is applied before address-bar navigation and when link navigation is intercepted; it is restored after renderer recreation. Desktop mode changes the website's requested layout only; it does not turn WebView into desktop Chromium or provide extension APIs.

Cookie acceptance is explicitly enabled, DOM Storage stays enabled, and cache mode remains LOAD_DEFAULT. The CI workflow caches the generated Android debug keystore so consecutive CI builds from the same branch retain a consistent debug signing identity. This cache-backed key is for development builds only, not production distribution. CookieManager.flush() is called when the Activity pauses and before it is destroyed so WebView cookie changes are written to persistent storage. Trow does not clear cookies, DOM Storage, or cache during startup. Authentication can still expire when a website expires its own session cookie or requires re-authentication; this behavior cannot be overridden safely by the browser.

## Extension compatibility boundary

Android WebView is a renderer, not a Chrome extension host. Trow implements a deliberately limited compatibility layer:

| Feature | Status |
|---|---|
| .user.js import | Supported |
| Basic userscript metadata: @name, @match, @exclude | Supported |
| GM_addStyle, GM_getValue, GM_setValue, GM_deleteValue | Basic compatibility |
| ZIP/CRX container parsing | Supported with validation limits |
| Manifest V2/V3 content_scripts | Supported subset |
| CSS listed by content scripts | Inlined before script execution |
| Document-start injection | Conditional on WebView provider feature |
| Late injection fallback | Available at page-finished, not equivalent to document-start |
| Background pages / service workers | Not supported |
| Toolbar popup/action | Not supported |
| Most chrome.* extension APIs | Not supported |
| Chrome Web Store installation | Not supported |
| Signature verification for CRX | Not implemented |

Only HTTP and HTTPS page origins are eligible. Match patterns are used to build allowed-origin rules and are checked again by the injected script. Content scripts are executed in the page's JavaScript context; this is less isolated than a full browser extension execution world. The basic GM_* value helpers currently use page-origin localStorage and are not a secure secret store; the website can inspect that storage.

The importer accepts a ZIP or CRX only when a root manifest.json contains a readable content_scripts entry. It rejects unsafe archive paths, caps the compressed input at 32 MB, caps extracted content at 48 MB, and limits an archive to 512 entries. These are defensive limits, not a guarantee that an imported script is safe.

CRX2/CRX3 headers are parsed to find the ZIP payload. The importer does not validate the CRX publisher signature or package identity. A user confirmation is required before extraction and installation. Treat CRX files as untrusted code unless you have independently verified their source.

## Security defaults

- No JavaScript-to-native bridge is exposed to websites or content scripts.
- Local file access and content-URI access are disabled in WebView.
- Mixed content is blocked.
- Non-HTTP(S) navigation is blocked by the in-app WebView.
- TLS certificate errors are cancelled; the app does not offer a bypass.
- WebView permission requests are denied by default.
- Website cookies are accepted and flushed on Activity pause/destroy; DOM Storage and default disk cache are retained.
- JavaScript is enabled for normal browsing; therefore the app relies on WebView's origin model and does not enable file URL access.
- Imported scripts can read and modify page content on matching origins; users must only import scripts they trust.

## Performance strategy

Keep the native shell lightweight: no background service, no telemetry, no auto-sync, no continuous animation, and no full-screen blur. Avoid keeping extra WebViews alive. Prefer short transitions and translucent solid-color surfaces over expensive blur effects. Benchmark on the target Android 10 device before claiming RAM, battery, or scrolling improvements.

## Deferred work

Multi-tab management, bookmarks/history UI, download management, per-site script permissions, extension update flows, and a dedicated release signing key are not part of the initial foundation. They must be added and tested without weakening the security defaults above.
