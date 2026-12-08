package com.browser.trow

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader
import com.browser.trow.extensions.ExtensionImporter
import com.browser.trow.extensions.ExtensionPackage
import com.browser.trow.extensions.ExtensionRuntime
import com.browser.trow.extensions.ExtensionStore
import java.io.ByteArrayOutputStream

class MainActivity : AppCompatActivity() {
    companion object {
        private const val HOME_URL = "https://appassets.androidplatform.net/assets/home.html"
        private const val MAX_IMPORT_BYTES = 8 * 1024 * 1024
        private const val MAX_TABS = 12
    }

    private lateinit var container: FrameLayout
    private lateinit var addressBar: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var store: ExtensionStore
    private lateinit var extensionRuntime: ExtensionRuntime
    private lateinit var assetLoader: WebViewAssetLoader
    private var webView: WebView? = null
    private val tabs = mutableListOf(HOME_URL)
    private var activeTab = 0

    private val importPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importExtension(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        setContentView(R.layout.activity_main)
        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, bars.top, view.paddingRight, bars.bottom)
            insets
        }

        container = findViewById(R.id.web_container)
        addressBar = findViewById(R.id.address_bar)
        progressBar = findViewById(R.id.page_progress)
        store = ExtensionStore(this)
        extensionRuntime = ExtensionRuntime(store)
        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        val restoredTabs = savedInstanceState?.getStringArrayList("trow_tabs")
        if (!restoredTabs.isNullOrEmpty()) {
            tabs.clear()
            tabs.addAll(restoredTabs.take(MAX_TABS))
            activeTab = savedInstanceState.getInt("trow_active_tab", 0).coerceIn(tabs.indices)
        }

        setupControls()
        createWebView()
        val initialUrl = tabs.getOrNull(activeTab) ?: HOME_URL
        if (initialUrl == HOME_URL) showHome() else loadAddress(initialUrl)
        updateTabsButton()
    }

    private fun setupControls() {
        findViewById<View>(R.id.go_button).setOnClickListener {
            if (addressBar.hasFocus()) navigateFromAddressBar() else webView?.reload()
        }
        findViewById<View>(R.id.back_button).setOnClickListener {
            webView?.let { if (it.canGoBack()) it.goBack() }
        }
        findViewById<View>(R.id.forward_button).setOnClickListener {
            webView?.let { if (it.canGoForward()) it.goForward() }
        }
        findViewById<View>(R.id.home_button).setOnClickListener { showHome() }
        findViewById<View>(R.id.extensions_button).setOnClickListener { showExtensions() }
        findViewById<View>(R.id.tabs_button).setOnClickListener { showTabs() }

        addressBar.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER
            if (actionId == EditorInfo.IME_ACTION_GO || enter) {
                navigateFromAddressBar()
                true
            } else {
                false
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() {
        val view = WebView(this)
        view.setBackgroundColor(Color.rgb(8, 13, 20))
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            builtInZoomControls = true
            displayZoomControls = false
            loadsImagesAutomatically = true
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
            if (android.os.Build.VERSION.SDK_INT >= 26) safeBrowsingEnabled = true
        }

        view.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
                    ?: super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val target = request.url
                return when (target.scheme?.lowercase()) {
                    "http", "https" -> {
                        if (target.toString() != HOME_URL) {
                            extensionRuntime.prepareForNavigation(view, target.toString())
                        }
                        false
                    }
                    else -> {
                        openExternal(target)
                        true
                    }
                }
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (url == HOME_URL) {
                    addressBar.setText("")
                    tabs[activeTab] = HOME_URL
                } else if (url.startsWith("http://") || url.startsWith("https://")) {
                    addressBar.setText(url)
                    tabs[activeTab] = url
                }
                updateNavigationButtons()
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                extensionRuntime.onPageFinished(view, url)
                if (url == HOME_URL) addressBar.setText("")
                else if (url.startsWith("http://") || url.startsWith("https://")) addressBar.setText(url)
                updateNavigationButtons()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                super.onReceivedError(view, request, error)
                if (request.isForMainFrame) {
                    Toast.makeText(this@MainActivity, "Halaman gagal dimuat: ${error.description}", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: android.webkit.RenderProcessGoneDetail
            ): Boolean {
                val lastUrl = view.url ?: HOME_URL
                container.removeView(view)
                extensionRuntime.dispose()
                view.destroy()
                webView = null
                createWebView()
                if (lastUrl == HOME_URL) showHome() else loadAddress(lastUrl)
                Toast.makeText(this@MainActivity, "Mesin halaman dipulihkan.", Toast.LENGTH_SHORT).show()
                return true
            }
        }

        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message
            ): Boolean = false
        }

        view.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            downloadFile(url, userAgent, contentDisposition, mimeType)
        })

        webView = view
        container.removeAllViews()
        container.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun navigateFromAddressBar() {
        val input = addressBar.text.toString().trim()
        if (input.isBlank()) return
        val target = when {
            input.startsWith("https://", true) || input.startsWith("http://", true) -> input
            !input.contains(' ') && input.contains('.') -> "https://$input"
            else -> "https://www.google.com/search?q=${Uri.encode(input)}"
        }
        addressBar.clearFocus()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(addressBar.windowToken, 0)
        loadAddress(target)
    }

    private fun loadAddress(url: String) {
        val view = webView ?: return
        extensionRuntime.prepareForNavigation(view, url)
        view.loadUrl(url)
    }

    private fun showHome() {
        extensionRuntime.dispose()
        addressBar.setText("")
        webView?.loadUrl(HOME_URL)
    }

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            Toast.makeText(this, "Tidak ada aplikasi yang dapat membuka tautan ini.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun downloadFile(url: String, userAgent: String, disposition: String, mimeType: String) {
        try {
            val fileName = URLUtil.guessFileName(url, disposition, mimeType)
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(fileName)
                .setDescription("Mengunduh melalui Trow")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            if (userAgent.isNotBlank()) request.addRequestHeader("User-Agent", userAgent)
            (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            Toast.makeText(this, "Unduhan dimulai.", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Unduhan gagal dimulai.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showExtensions() {
        val extensions = store.all()
        val lines = if (extensions.isEmpty()) {
            arrayOf("Belum ada ekstensi terpasang")
        } else {
            extensions.map { "${if (it.enabled) "●" else "○"}  ${it.name}  ·  ${it.format}" }.toTypedArray()
        }

        AlertDialog.Builder(this)
            .setTitle("Ekstensi · ${extensions.size}")
            .setItems(lines) { _, index ->
                if (extensions.isNotEmpty()) showExtensionDetails(extensions[index])
            }
            .setPositiveButton("Tambah ekstensi") { _, _ -> showImportChoices() }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showExtensionDetails(extension: ExtensionPackage) {
        val message = buildString {
            append("Versi: ").append(extension.version)
            append("\nFormat: ").append(extension.format)
            append("\nContent scripts: ").append(extension.scripts.size)
            extension.limitations.forEach { append("\n\n• ").append(it) }
        }
        AlertDialog.Builder(this)
            .setTitle(extension.name)
            .setMessage(message)
            .setPositiveButton(if (extension.enabled) "Nonaktifkan" else "Aktifkan") { _, _ ->
                store.setEnabled(extension.id, !extension.enabled)
                val currentUrl = webView?.url
                if (!currentUrl.isNullOrBlank() && currentUrl.startsWith("http") && currentUrl != HOME_URL) {
                    loadAddress(currentUrl)
                }
                showExtensions()
            }
            .setNeutralButton("Hapus") { _, _ ->
                AlertDialog.Builder(this)
                    .setMessage("Hapus ${extension.name}?")
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Hapus") { _, _ ->
                        store.remove(extension.id)
                        val activeUrl = webView?.url
                        if (!activeUrl.isNullOrBlank() && activeUrl.startsWith("http") && activeUrl != HOME_URL) {
                            loadAddress(activeUrl)
                        }
                        Toast.makeText(this, "Ekstensi dihapus.", Toast.LENGTH_SHORT).show()
                    }
                    .show()
            }
            .setNegativeButton("Kembali", null)
            .show()
    }

    private fun showImportChoices() {
        AlertDialog.Builder(this)
            .setTitle("Impor ekstensi")
            .setMessage("Pilih file lokal .user.js, .zip, atau .crx. Trow hanya menjalankan content script yang kompatibel.")
            .setPositiveButton("Pilih file") { _, _ -> importPicker.launch(arrayOf("*/*")) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun importExtension(uri: Uri) {
        try {
            val name = queryDisplayName(uri)
            val bytes = contentResolver.openInputStream(uri)?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= MAX_IMPORT_BYTES) { "File melebihi batas 8 MB." }
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            } ?: throw IllegalArgumentException("File tidak dapat dibaca.")

            confirmInstall(ExtensionImporter().parse(name, bytes))
        } catch (error: Exception) {
            AlertDialog.Builder(this)
                .setTitle("Impor gagal")
                .setMessage(error.message ?: "Format file tidak dapat dibaca.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun queryDisplayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0) return cursor.getString(column) ?: "extension.zip"
            }
        }
        return uri.lastPathSegment ?: "extension.zip"
    }

    private fun confirmInstall(extension: ExtensionPackage) {
        val warning = buildString {
            append("Trow hanya menjalankan content script pada situs yang cocok. Kode ekstensi dapat membaca dan mengubah isi halaman tersebut.")
            extension.limitations.forEach { append("\n\n• ").append(it) }
            append("\n\nPasang hanya file dari sumber yang kamu percaya.")
        }
        AlertDialog.Builder(this)
            .setTitle("Tinjau ${extension.name}")
            .setMessage(warning)
            .setPositiveButton("Pasang") { _, _ ->
                try {
                    store.install(extension)
                    Toast.makeText(this, "${extension.name} berhasil dipasang.", Toast.LENGTH_LONG).show()
                    val current = webView?.url
                    if (!current.isNullOrBlank() && current.startsWith("http") && current != HOME_URL) loadAddress(current)
                } catch (error: Exception) {
                    Toast.makeText(this, error.message ?: "Gagal memasang ekstensi.", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showTabs() {
        val items = tabs.mapIndexed { index, url ->
            val label = if (url == HOME_URL) "Tab baru" else url
            "${if (index == activeTab) "● " else ""}${label.take(52)}"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tab · ${tabs.size}")
            .setItems(items) { _, index ->
                activeTab = index
                val url = tabs[index]
                if (url == HOME_URL) showHome() else loadAddress(url)
                updateTabsButton()
            }
            .setPositiveButton("Tab baru") { _, _ ->
                if (tabs.size >= MAX_TABS) {
                    Toast.makeText(this, "Maksimal $MAX_TABS tab.", Toast.LENGTH_SHORT).show()
                } else {
                    tabs.add(HOME_URL)
                    activeTab = tabs.lastIndex
                    showHome()
                    updateTabsButton()
                }
            }
            .setNeutralButton("Tutup tab aktif") { _, _ ->
                if (tabs.size > 1) {
                    tabs.removeAt(activeTab)
                    activeTab = activeTab.coerceAtMost(tabs.lastIndex)
                } else {
                    tabs[0] = HOME_URL
                }
                val next = tabs[activeTab]
                if (next == HOME_URL) showHome() else loadAddress(next)
                updateTabsButton()
            }
            .setNegativeButton("Selesai", null)
            .show()
    }

    private fun updateTabsButton() {
        findViewById<TextView>(R.id.tabs_button).text = tabs.size.toString()
    }

    private fun updateNavigationButtons() {
        val view = webView ?: return
        findViewById<View>(R.id.back_button).alpha = if (view.canGoBack()) 1f else 0.42f
        findViewById<View>(R.id.forward_button).alpha = if (view.canGoForward()) 1f else 0.42f
        updateTabsButton()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("trow_tabs", ArrayList(tabs))
        outState.putInt("trow_active_tab", activeTab)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android API; retained for Android 10 compatibility.")
    override fun onBackPressed() {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        extensionRuntime.dispose()
        webView?.apply {
            stopLoading()
            clearHistory()
            removeAllViews()
            destroy()
        }
        webView = null
        super.onDestroy()
    }
}
