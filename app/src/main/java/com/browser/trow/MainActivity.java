package com.browser.trow;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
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
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.webkit.ScriptHandler;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MainActivity extends Activity {
    private static final int PICK_EXTENSION = 4107;
    private static final int COLOR_BG = Color.rgb(10, 15, 22);
    private static final int COLOR_SURFACE = Color.rgb(25, 34, 45);
    private static final int COLOR_TEXT = Color.rgb(239, 244, 250);
    private static final int COLOR_MUTED = Color.rgb(156, 171, 188);

    private ExtensionStore extensionStore;
    private LinearLayout root;
    private EditText addressBar;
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
        root.setPadding(dp(12), dp(7), dp(12), dp(7));
        setContentView(root);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(dp(2), dp(2), dp(2), dp(8));
        root.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(brandRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(34)));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.trow_logo);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        brandRow.addView(logo, new LinearLayout.LayoutParams(dp(27), dp(27)));

        TextView brand = new TextView(this);
        brand.setText("Trow");
        brand.setTextColor(COLOR_TEXT);
        brand.setTextSize(18);
        brand.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        brandParams.leftMargin = dp(8);
        brandRow.addView(brand, brandParams);

        View spacer = new View(this);
        brandRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView extensionButton = smallAction("EXT", "Manage extensions", this::showExtensionManager);
        brandRow.addView(extensionButton, new LinearLayout.LayoutParams(dp(52), dp(30)));

        FrameLayout addressShell = new FrameLayout(this);
        addressShell.setBackground(rounded(COLOR_SURFACE, 22, 0x557A91A8, 1));
        LinearLayout.LayoutParams addressParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(45));
        addressParams.topMargin = dp(7);
        top.addView(addressShell, addressParams);

        addressBar = new EditText(this);
        addressBar.setSingleLine(true);
        addressBar.setTextSize(14);
        addressBar.setTextColor(COLOR_TEXT);
        addressBar.setHintTextColor(COLOR_MUTED);
        addressBar.setHint("Search or enter address");
        addressBar.setPadding(dp(15), 0, dp(15), 0);
        addressBar.setBackgroundColor(Color.TRANSPARENT);
        addressBar.setSelectAllOnFocus(true);
        addressBar.setImeOptions(EditorInfo.IME_ACTION_GO);
        addressShell.addView(addressBar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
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
        webHost.setBackgroundColor(Color.rgb(15, 20, 27));
        root.addView(webHost, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        progressTrack = new View(this);
        progressTrack.setBackgroundColor(0xFF6CCBFF);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(0, dp(2), Gravity.TOP);
        webHost.addView(progressTrack, progressParams);
        progressTrack.bringToFront();

        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setPadding(dp(7), dp(5), dp(7), dp(5));
        dock.setBackground(rounded(0xE91A2430, 25, 0x557E91A5, 1));
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54));
        dockParams.topMargin = dp(8);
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
        dock.addView(navAction("＋", "Extensions", this::showExtensionManager), weightParams());
    }

    private LinearLayout.LayoutParams weightParams() {
        return new LinearLayout.LayoutParams(0, dp(42), 1f);
    }

    private TextView smallAction(String label, String description, Runnable action) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextColor(COLOR_TEXT);
        button.setTextSize(11);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        button.setContentDescription(description);
        button.setBackground(rounded(0xFF29394A, 16, 0x667DA1BB, 1));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private TextView navAction(String label, String description, Runnable action) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextColor(COLOR_TEXT);
        button.setTextSize(24);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(description);
        button.setBackground(rounded(0x332E4052, 18, 0x00445566, 0));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void createWebView() {
        webView = new WebView(this);
        webView.setBackgroundColor(Color.WHITE);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings settings = webView.getSettings();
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
        webView.setWebViewClient(new BrowserClient());
        webView.setWebChromeClient(new BrowserChromeClient());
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
        String lower = input.toLowerCase();
        String destination;
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            destination = input;
        } else if (!input.contains(" ") && input.contains(".")
                && !lower.startsWith("javascript:") && !lower.startsWith("file:")) {
            destination = "https://" + input;
        } else {
            destination = "https://www.google.com/search?q=" + Uri.encode(input);
        }
        hideKeyboard();
        webView.loadUrl(destination);
    }

    private void showHome() {
        if (webView == null) return;
        addressBar.setText("");
        lastRequestedUrl = "";
        String html = "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<meta name='color-scheme' content='dark'><style>"
                + "*{box-sizing:border-box}body{margin:0;min-height:100vh;background:radial-gradient(circle at 50% 0,#213345,#0b1119 55%);color:#eef5fc;font-family:Arial,sans-serif;display:flex;align-items:center;justify-content:center;padding:28px}"
                + "main{width:min(520px,100%);text-align:center}.mark{font-size:38px;font-weight:700;letter-spacing:2px}.sub{color:#9eafc1;margin:10px 0 28px;font-size:14px}"
                + ".hint{padding:16px 18px;border:1px solid #405469;border-radius:22px;background:#263442aa;color:#b7c6d5;font-size:14px}"
                + ".foot{margin-top:22px;color:#8092a6;font-size:12px}</style></head><body><main>"
                + "<div class='mark'>TROW</div><div class='sub'>A lighter way to browse.</div>"
                + "<div class='hint'>Search or enter an address in the bar above.</div>"
                + "<div class='foot'>WebView engine · Userscripts · Local extensions</div></main></body></html>";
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
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        for (ScriptHandler handler : scriptHandlers) {
            try { handler.remove(); } catch (RuntimeException ignored) { }
        }
        scriptHandlers.clear();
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
            if (url != null && !url.startsWith("https://trow.local/")) addressBar.setText(url);
            injectFallbackForPage(view);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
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
            return !("http".equals(scheme) || "https".equals(scheme));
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
            if (restore != null && restore.startsWith("http") && !restore.startsWith("https://trow.local/")) webView.loadUrl(restore);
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
    }
}