package com.browser.trow;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.app.DownloadManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.webkit.SslErrorHandler;
import android.net.http.SslError;
import android.webkit.WebChromeClient;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.webkit.ScriptHandler;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Set;

public final class MainActivity extends Activity {
    private static final int PICK_EXTENSION = 4107;
    private static final int PICK_WEB_FILE = 4108;
    private static final String PREFS_SETTINGS = "trow_settings";
    private static final String PREF_SEARCH_ENGINE = "search_engine";
    private static final String[] SEARCH_ENGINES = {
            "Google", "Microsoft Bing", "Naver", "DuckDuckGo", "Brave Search", "Ecosia"
    };
    private static final String[] SEARCH_ENGINE_LABELS = {
            "Google   ·   google.com",
            "Microsoft Bing   ·   bing.com",
            "Naver   ·   naver.com",
            "DuckDuckGo   ·   duckduckgo.com",
            "Brave Search   ·   search.brave.com",
            "Ecosia   ·   ecosia.org"
    };
    private static final int COLOR_BG = Color.rgb(10, 15, 22);
    private static final int COLOR_TEXT = Color.rgb(239, 244, 250);
    private static final int COLOR_MUTED = Color.rgb(156, 171, 188);

    private ExtensionStore extensionStore;
    private LinearLayout root;
    private EditText addressBar;
    private TextView searchEngineButton;
    private String selectedSearchEngine = "Google";
    private String mobileUserAgent;
    private ValueCallback<Uri[]> pendingFileCallback;
    private FrameLayout webHost;
    private View progressTrack;
    private WebView webView;
    private boolean startInjectionAvailable;
    private final List<ScriptHandler> scriptHandlers = new ArrayList<>();
    private String lastRequestedUrl = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        extensionStore = new ExtensionStore(this);
        loadSearchEnginePreference();
        configureWindow();
        buildBrowserShell();
        createWebView();
        refreshExtensionScripts();
        showHome();
    }

    private void configureWindow() {
        Window window = getWindow();
        window.setStatusBarColor(COLOR_BG);
        window.setNavigationBarColor(COLOR_BG);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        window.getDecorView().setSystemUiVisibility(0);
    }

    private void buildBrowserShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        root.setPadding(dp(10), dp(3), dp(10), dp(7));
        setContentView(root);

        // The address field is the only top control: no logo/title row or EXT banner.
        FrameLayout addressShell = new FrameLayout(this);
        addressShell.setBackground(rounded(0xB51C2937, 26, 0x667D98B2, 1));
        addressShell.setElevation(dp(2));
        LinearLayout.LayoutParams addressParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(49));
        addressParams.bottomMargin = dp(8);
        root.addView(addressShell, addressParams);

        addressBar = new EditText(this);
        addressBar.setSingleLine(true);
        addressBar.setTextSize(14);
        addressBar.setTextColor(COLOR_TEXT);
        addressBar.setHintTextColor(COLOR_MUTED);
        addressBar.setHint("Search or enter address");
        addressBar.setPadding(dp(61), 0, dp(13), 0);
        addressBar.setBackgroundColor(Color.TRANSPARENT);
        addressBar.setSelectAllOnFocus(true);
        addressBar.setImeOptions(EditorInfo.IME_ACTION_GO);
        addressShell.addView(addressBar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        searchEngineButton = new TextView(this);
        searchEngineButton.setTextColor(COLOR_TEXT);
        searchEngineButton.setTextSize(12);
        searchEngineButton.setTypeface(android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD);
        searchEngineButton.setGravity(Gravity.CENTER);
        searchEngineButton.setSingleLine(true);
        searchEngineButton.setBackground(rounded(0x55394E63, 18, 0x557F9DB8, 1));
        searchEngineButton.setContentDescription("Change search engine");
        FrameLayout.LayoutParams engineParams = new FrameLayout.LayoutParams(
                dp(47), dp(35), Gravity.START | Gravity.CENTER_VERTICAL);
        engineParams.leftMargin = dp(6);
        addressShell.addView(searchEngineButton, engineParams);
        updateSearchEngineButton();
        searchEngineButton.setOnClickListener(v -> showSearchEnginePicker());

        addressBar.setOnEditorActionListener((view, actionId, event) -> {
            boolean enter = actionId == EditorInfo.IME_ACTION_GO
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_UP);
            if (enter) {
                navigateFromAddressBar();
                return true;
            }
            return false;
        });

        webHost = new FrameLayout(this);
        webHost.setBackground(rounded(0xA70D1722, 20, 0x3B7892AA, 1));
        webHost.setClipToOutline(true);
        webHost.setPadding(dp(1), dp(1), dp(1), dp(1));
        webHost.setElevation(dp(1));
        root.addView(webHost, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        progressTrack = new View(this);
        progressTrack.setBackgroundColor(0xFF84D8FF);
        progressTrack.setAlpha(0.88f);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(0, dp(2), Gravity.TOP);
        webHost.addView(progressTrack, progressParams);
        progressTrack.bringToFront();

        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setPadding(dp(7), dp(5), dp(7), dp(5));
        dock.setBackground(rounded(0xB51D2A38, 28, 0x557D98B2, 1));
        dock.setElevation(dp(3));
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(53));
        dockParams.topMargin = dp(7);
        root.addView(dock, dockParams);

        dock.addView(navAction("‹", "Back", () -> {
            if (webView != null && webView.canGoBack()) webView.goBack();
        }), weightParams());
        dock.addView(navAction("›", "Forward", () -> {
            if (webView != null && webView.canGoForward()) webView.goForward();
        }), weightParams());
        dock.addView(navAction("⌂", "Home", this::showHome), weightParams());
        dock.addView(navAction("↻", "Reload", () -> {
            if (webView != null) webView.reload();
        }), weightParams());
        dock.addView(navAction("⋯", "Browser menu", this::showBrowserMenu), weightParams());
    }

    private LinearLayout.LayoutParams weightParams() {
        return new LinearLayout.LayoutParams(0, dp(42), 1f);
    }

    private void loadSearchEnginePreference() {
        SharedPreferences preferences = getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE);
        String saved = preferences.getString(PREF_SEARCH_ENGINE, "Google");
        selectedSearchEngine = isKnownSearchEngine(saved) ? saved : "Google";
    }

    private boolean isKnownSearchEngine(String name) {
        if (name == null) return false;
        for (String engine : SEARCH_ENGINES) {
            if (engine.equals(name)) return true;
        }
        return false;
    }

    private int getSelectedSearchEngineIndex() {
        for (int i = 0; i < SEARCH_ENGINES.length; i++) {
            if (SEARCH_ENGINES[i].equals(selectedSearchEngine)) return i;
        }
        return 0;
    }

    private void updateSearchEngineButton() {
        if (searchEngineButton == null) return;
        String mark;
        switch (selectedSearchEngine) {
            case "Microsoft Bing": mark = "b"; break;
            case "Naver": mark = "N"; break;
            case "DuckDuckGo": mark = "D"; break;
            case "Brave Search": mark = "Br"; break;
            case "Ecosia": mark = "E"; break;
            default: mark = "G"; break;
        }
        searchEngineButton.setText(mark + "  ▾");
        searchEngineButton.setContentDescription("Search engine: " + selectedSearchEngine
                + ". Tap to change.");
    }

    private void showSearchEnginePicker() {
        new AlertDialog.Builder(this)
                .setTitle("Search engine")
                .setSingleChoiceItems(SEARCH_ENGINE_LABELS, getSelectedSearchEngineIndex(),
                        (dialog, which) -> {
                            selectedSearchEngine = SEARCH_ENGINES[which];
                            getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE).edit()
                                    .putString(PREF_SEARCH_ENGINE, selectedSearchEngine).apply();
                            updateSearchEngineButton();
                            dialog.dismiss();
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String buildSearchUrl(String query) {
        String encoded = Uri.encode(query);
        switch (selectedSearchEngine) {
            case "Microsoft Bing":
                return "https://www.bing.com/search?q=" + encoded;
            case "Naver":
                return "https://search.naver.com/search.naver?query=" + encoded;
            case "DuckDuckGo":
                return "https://duckduckgo.com/?q=" + encoded;
            case "Brave Search":
                return "https://search.brave.com/search?q=" + encoded;
            case "Ecosia":
                return "https://www.ecosia.org/search?q=" + encoded;
            default:
                return "https://www.google.com/search?q=" + encoded;
        }
    }

    private TextView navAction(String label, String description, Runnable action) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextColor(COLOR_TEXT);
        button.setTextSize(24);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(42));
        button.setContentDescription(description);
        button.setBackground(rounded(0x332E4052, 18, 0x33566C82, 1));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private String getCurrentHttpHost() {
        String url = webView == null ? lastRequestedUrl : webView.getUrl();
        if (url == null || url.trim().isEmpty()) return null;
        try {
            Uri uri = Uri.parse(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (host == null || host.trim().isEmpty()
                    || scheme == null
                    || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                return null;
            }
            return host.toLowerCase(Locale.ROOT);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private boolean isDesktopSiteEnabled(String host) {
        if (host == null) return false;
        return getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE)
                .getBoolean("desktop_site:" + host, false);
    }

    private void setDesktopSiteEnabled(String host, boolean enabled) {
        if (host == null) return;
        getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE).edit()
                .putBoolean("desktop_site:" + host, enabled)
                .apply();
    }

    private String buildDesktopUserAgent(String originalMobileUserAgent) {
        String version = "120.0.0.0";
        if (originalMobileUserAgent != null) {
            Matcher matcher = Pattern.compile("Chrome/([0-9.]+)").matcher(originalMobileUserAgent);
            if (matcher.find()) version = matcher.group(1);
        }
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/" + version + " Safari/537.36";
    }

    private void applyUserAgentForUrl(String url) {
        if (webView == null) return;
        WebSettings settings = webView.getSettings();
        if (mobileUserAgent == null || mobileUserAgent.trim().isEmpty()) {
            mobileUserAgent = settings.getUserAgentString();
        }
        String host = null;
        try {
            Uri uri = Uri.parse(url == null ? "" : url);
            String scheme = uri.getScheme();
            if (scheme != null && ("http".equalsIgnoreCase(scheme)
                    || "https".equalsIgnoreCase(scheme))) {
                host = uri.getHost();
            }
        } catch (RuntimeException ignored) { }
        boolean desktop = host != null && isDesktopSiteEnabled(host.toLowerCase(Locale.ROOT));
        String desired = desktop ? buildDesktopUserAgent(mobileUserAgent) : mobileUserAgent;
        if (!desired.equals(settings.getUserAgentString())) {
            settings.setUserAgentString(desired);
        }
    }

    private void toggleDesktopSiteForCurrentHost() {
        String host = getCurrentHttpHost();
        if (host == null) {
            Toast.makeText(this, "Open a website before enabling Desktop site.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        boolean enabled = !isDesktopSiteEnabled(host);
        setDesktopSiteEnabled(host, enabled);
        applyUserAgentForUrl("https://" + host + "/");
        if (webView != null) webView.reload();
        Toast.makeText(this, (enabled ? "Desktop site enabled for " : "Mobile site enabled for ")
                + host, Toast.LENGTH_SHORT).show();
    }

    private void showBrowserMenu() {
        String host = getCurrentHttpHost();
        String desktopLabel;
        if (host == null) {
            desktopLabel = "Desktop site (open a website first)";
        } else {
            desktopLabel = (isDesktopSiteEnabled(host) ? "✓ " : "□ ")
                    + "Desktop site · " + host;
        }
        String[] items = {desktopLabel, "Extensions", "Search engine"};
        new AlertDialog.Builder(this)
                .setTitle("Trow menu")
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        toggleDesktopSiteForCurrentHost();
                    } else if (which == 1) {
                        showExtensionManager();
                    } else if (which == 2) {
                        showSearchEnginePicker();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void flushWebCookies() {
        try {
            CookieManager.getInstance().flush();
        } catch (RuntimeException ignored) { }
    }

    private void createWebView() {
        webView = new WebView(this);
        webView.setBackgroundColor(COLOR_BG);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        WebSettings settings = webView.getSettings();
        mobileUserAgent = settings.getUserAgentString();
        CookieManager.getInstance().setAcceptCookie(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setSafeBrowsingEnabled(true);
        webView.setWebViewClient(new BrowserClient());
        webView.setWebChromeClient(new BrowserChromeClient());
        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) ->
                enqueueDownload(url, userAgent, contentDisposition, mimeType));
        webHost.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        progressTrack.bringToFront();
        startInjectionAvailable = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
    }

    private void refreshExtensionScripts() {
        for (ScriptHandler handler : scriptHandlers) {
            try { handler.remove(); } catch (RuntimeException ignored) { }
        }
        scriptHandlers.clear();
        if (webView == null) return;

        startInjectionAvailable = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
        if (!startInjectionAvailable) return;

        List<ExtensionStore.ScriptEntry> entries = extensionStore.getEnabledScripts();
        for (ExtensionStore.ScriptEntry entry : entries) {
            try {
                Set<String> origins = entry.getAllowedOriginRules();
                if (!origins.isEmpty()) {
                    ScriptHandler handler = WebViewCompat.addDocumentStartJavaScript(
                            webView, entry.toJavaScript(), origins);
                    scriptHandlers.add(handler);
                }
            } catch (RuntimeException error) {
                startInjectionAvailable = false;
                break;
            }
        }
        if (!startInjectionAvailable) {
            for (ScriptHandler handler : scriptHandlers) {
                try { handler.remove(); } catch (RuntimeException ignored) { }
            }
            scriptHandlers.clear();
        }
    }

    private void injectFallbackForPage(WebView view) {
        if (startInjectionAvailable) return;
        for (ExtensionStore.ScriptEntry entry : extensionStore.getEnabledScripts()) {
            view.evaluateJavascript(entry.toJavaScript(), null);
        }
    }

    private void navigateFromAddressBar() {
        String input = addressBar.getText().toString().trim();
        if (input.isEmpty()) return;
        String lower = input.toLowerCase(Locale.ROOT);
        String destination;
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            destination = input;
        } else if (!input.matches("(?s).*\\s+.*") && input.contains(".")
                && !lower.startsWith("javascript:") && !lower.startsWith("file:")) {
            destination = "https://" + input;
        } else {
            destination = buildSearchUrl(input);
        }
        hideKeyboard();
        applyUserAgentForUrl(destination);
        webView.loadUrl(destination);
    }

    private void enqueueDownload(String url, String userAgent,
                                 String contentDisposition, String mimeType) {
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
            Toast.makeText(this, "Only HTTP and HTTPS downloads are supported.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("Download service unavailable.");

            String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
            if (fileName == null || fileName.trim().isEmpty()) fileName = "trow-download";
            fileName = fileName.replace("/", "_").replace("\\", "_").replace(":", "_").trim();

            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(fileName);
            request.setDescription("Downloaded by Trow");
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.allowScanningByMediaScanner();
            if (userAgent != null && !userAgent.trim().isEmpty()) {
                request.addRequestHeader("User-Agent", userAgent);
            }
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null && !cookie.isEmpty()) request.addRequestHeader("Cookie", cookie);
            if (mimeType != null && !mimeType.trim().isEmpty()) request.setMimeType(mimeType);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
            manager.enqueue(request);
            Toast.makeText(this, "Download started: " + fileName, Toast.LENGTH_SHORT).show();
        } catch (Exception error) {
            Toast.makeText(this, "Could not start download: " + safeMessage(error),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showHome() {
        if (webView == null) return;
        addressBar.setText("");
        addressBar.clearFocus();
        lastRequestedUrl = "";
        String html = "<!doctype html><html><head>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<meta name='color-scheme' content='dark'><style>"
                + "html,body{width:100%;height:100%;margin:0;background:#0A0F16;}"
                + "body{background:radial-gradient(ellipse at 48% 7%,rgba(65,92,119,.20),transparent 54%),"
                + "linear-gradient(145deg,#111B27 0%,#0B121B 58%,#080D13 100%);}"
                + "</style></head><body></body></html>";
        webView.loadDataWithBaseURL("https://trow.local/", html, "text/html", "UTF-8", null);
    }

    private void showExtensionManager() {
        List<ExtensionStore.InstalledItem> installed = extensionStore.getInstalledItems();
        List<String> labels = new ArrayList<>();
        for (ExtensionStore.InstalledItem item : installed) {
            labels.add((item.enabled ? "● " : "○ ") + item.name
                    + "  ·  " + (item.userscript ? "Userscript" : "Content script"));
        }
        String[] choices = labels.toArray(new String[0]);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Extensions")
                .setItems(choices, (d, which) -> showExtensionActions(installed.get(which)))
                .setPositiveButton("Import", (d, which) -> openExtensionPicker())
                .setNegativeButton("Close", null)
                .setMessage(installed.isEmpty()
                        ? "No scripts installed yet. Import a .user.js, .zip, or .crx file."
                        : "Tap an item to enable, disable, or remove it.")
                .create();
        dialog.show();
    }

    private void showExtensionActions(ExtensionStore.InstalledItem item) {
        String toggle = item.enabled ? "Disable" : "Enable";
        new AlertDialog.Builder(this)
                .setTitle(item.name)
                .setItems(new String[]{toggle, "Remove"}, (dialog, which) -> {
                    if (which == 0) {
                        extensionStore.setEnabled(item.id, !item.enabled);
                        refreshExtensionScripts();
                        if (webView != null) webView.reload();
                        showExtensionManager();
                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle("Remove " + item.name + "?")
                                .setMessage("This removes the extension files stored by Trow.")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Remove", (confirm, selected) -> {
                                    extensionStore.remove(item.id);
                                    refreshExtensionScripts();
                                    if (webView != null) webView.reload();
                                    showExtensionManager();
                                }).show();
                    }
                })
                .setNegativeButton("Back", (dialog, which) -> showExtensionManager())
                .show();
    }

    private void openExtensionPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/zip", "application/x-zip-compressed",
                "application/x-chrome-extension", "text/javascript", "application/javascript",
                "application/octet-stream"
        });
        startActivityForResult(intent, PICK_EXTENSION);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_WEB_FILE) {
            if (pendingFileCallback != null) {
                Uri[] results = resultCode == RESULT_OK && data != null
                        ? WebChromeClient.FileChooserParams.parseResult(resultCode, data) : null;
                pendingFileCallback.onReceiveValue(results);
                pendingFileCallback = null;
            }
            return;
        }
        if (requestCode != PICK_EXTENSION || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        new AlertDialog.Builder(this)
                .setTitle("Review extension")
                .setMessage("Imported scripts can read and change page content on the websites listed in their match rules. Userscripts without @match run on all HTTP/HTTPS websites. Trow only supports userscripts and extension content scripts. Background workers, popups, and most chrome.* APIs are not supported. CRX signatures are not verified by this compatibility importer. Only install files you trust.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Review & install", (dialog, which) -> {
                    try {
                        ExtensionStore.ImportResult result = extensionStore.importFile(uri);
                        refreshExtensionScripts();
                        Toast.makeText(this, result.message, Toast.LENGTH_LONG).show();
                        if (webView != null) webView.reload();
                    } catch (Exception error) {
                        Toast.makeText(this, "Import failed: " + safeMessage(error), Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }

    private String safeMessage(Exception error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty() ? "unsupported or invalid package" : message;
    }

    private void hideKeyboard() {
        try {
            InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (manager != null) manager.hideSoftInputFromWindow(addressBar.getWindowToken(), 0);
            addressBar.clearFocus();
        } catch (RuntimeException ignored) { }
    }

    private GradientDrawable rounded(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) drawable.setStroke(dp(strokeDp), strokeColor);
        return drawable;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        flushWebCookies();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        flushWebCookies();
        for (ScriptHandler handler : scriptHandlers) {
            try { handler.remove(); } catch (RuntimeException ignored) { }
        }
        scriptHandlers.clear();
        if (pendingFileCallback != null) {
            pendingFileCallback.onReceiveValue(null);
            pendingFileCallback = null;
        }
        if (webView != null) {
            webHost.removeView(webView);
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private final class BrowserClient extends WebViewClient {
        @Override
        public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            super.onPageStarted(view, url, favicon);
            lastRequestedUrl = url == null ? "" : url;
            if (url != null && !url.startsWith("https://trow.local/")) {
                addressBar.setText(url);
                applyUserAgentForUrl(url);
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            // Late injection is deliberately a fallback only when document-start is unavailable.
            injectFallbackForPage(view);
            if (url != null && !url.startsWith("https://trow.local/")) addressBar.setText(url);
            progressTrack.setVisibility(View.GONE);
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) progressTrack.getLayoutParams();
            params.width = 0;
            progressTrack.setLayoutParams(params);
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
            if ("http".equals(scheme) || "https".equals(scheme)) {
                applyUserAgentForUrl(uri.toString());
                return false;
            }
            return true;
        }

        @Override
        public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
            handler.cancel();
        }

        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            Toast.makeText(MainActivity.this, "The page process stopped. Reloading browser view.", Toast.LENGTH_SHORT).show();
            String restore = lastRequestedUrl;
            webHost.removeView(view);
            view.destroy();
            webView = null;
            createWebView();
            refreshExtensionScripts();
            if (restore != null && restore.startsWith("http") && !restore.startsWith("https://trow.local/")) {
                applyUserAgentForUrl(restore);
                webView.loadUrl(restore);
            }
            else showHome();
            return true;
        }
    }

    private final class BrowserChromeClient extends WebChromeClient {
        @Override
        public void onProgressChanged(WebView view, int newProgress) {
            super.onProgressChanged(view, newProgress);
            progressTrack.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) progressTrack.getLayoutParams();
            params.width = (int) (webHost.getWidth() * (newProgress / 100f));
            progressTrack.setLayoutParams(params);
        }

        @Override
        public void onPermissionRequest(PermissionRequest request) {
            request.deny();
        }

        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> filePathCallback,
                                         FileChooserParams fileChooserParams) {
            if (pendingFileCallback != null) pendingFileCallback.onReceiveValue(null);
            pendingFileCallback = filePathCallback;
            try {
                startActivityForResult(fileChooserParams.createIntent(), PICK_WEB_FILE);
                return true;
            } catch (Exception error) {
                pendingFileCallback.onReceiveValue(null);
                pendingFileCallback = null;
                Toast.makeText(MainActivity.this, "Could not open file picker.",
                        Toast.LENGTH_SHORT).show();
                return false;
            }
        }
    }
}