package com.cyber004.pos.ui.main

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.webkit.*
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.cyber004.pos.PosApplication
import com.cyber004.pos.bridge.AndroidPrinterBridge
import com.cyber004.pos.databinding.ActivityMainBinding
import com.cyber004.pos.ui.scanner.BarcodeScannerActivity
import com.cyber004.pos.ui.server.ServerConfigActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val session = PosApplication.sessionManager
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var currentUrl: String = ""

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            val results: Array<Uri>? = when {
                data?.data != null -> arrayOf(data.data!!)
                data?.clipData != null -> {
                    val clip = data.clipData!!
                    Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
                }
                else -> null
            }
            fileChooserCallback?.onReceiveValue(results)
        } else {
            fileChooserCallback?.onReceiveValue(null)
        }
        fileChooserCallback = null
    }

    private val barcodeScannerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val barcode = result.data?.getStringExtra("barcode") ?: ""
            if (barcode.isNotEmpty()) {
                injectBarcodeToWeb(barcode)
            }
        }
    }

    private val serverConfigLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        reloadServerUrl()
        updatePrinterIconState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!session.isServerConfigured()) {
            val intent = Intent(this, ServerConfigActivity::class.java).apply {
                putExtra("is_first_time", true)
            }
            startActivity(intent)
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupTopBar()
        setupWebView()
        setupSwipeRefresh()
        setupErrorView()

        loadServerUrl()
    }

    private fun setupTopBar() {
        binding.tvStoreTitle.text = session.getStoreName()
        updatePrinterIconState()

        binding.btnQuickScanBarcode.setOnClickListener {
            startNativeBarcodeScanner()
        }

        binding.btnPrinterStatus.setOnClickListener {
            serverConfigLauncher.launch(Intent(this, ServerConfigActivity::class.java))
        }

        binding.btnReload.setOnClickListener {
            binding.webView.clearCache(true)
            binding.webView.reload()
        }

        binding.btnServerConfig.setOnClickListener {
            serverConfigLauncher.launch(Intent(this, ServerConfigActivity::class.java))
        }

        checkServerHealth()
    }

    private fun updatePrinterIconState() {
        if (session.getPrinterMac().isNotEmpty()) {
            binding.btnPrinterStatus.setColorFilter(Color.parseColor("#10B981"))
            binding.btnPrinterStatus.contentDescription = "Printer: " + session.getPrinterName()
        } else {
            binding.btnPrinterStatus.setColorFilter(Color.parseColor("#94A3B8"))
            binding.btnPrinterStatus.contentDescription = "Atur Printer"
        }
    }

    private fun checkServerHealth() {
        val base = session.getServerBaseUrl().trimEnd('/')
        if (base.isEmpty()) return

        val pingUrl = base + "/api/settings"

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(4, TimeUnit.SECONDS)
                    .readTimeout(4, TimeUnit.SECONDS)
                    .build()
                val req = Request.Builder().url(pingUrl).build()
                val resp = client.newCall(req).execute()
                withContext(Dispatchers.Main) {
                    if (resp.isSuccessful) {
                        binding.viewServerStatusDot.setBackgroundColor(Color.parseColor("#10B981"))
                        binding.tvServerStatus.text = "Online (" + base.substringAfter("://") + ")"
                    } else {
                        binding.viewServerStatusDot.setBackgroundColor(Color.parseColor("#F59E0B"))
                        binding.tvServerStatus.text = "HTTP " + resp.code
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    binding.viewServerStatusDot.setBackgroundColor(Color.parseColor("#EF4444"))
                    binding.tvServerStatus.text = "Terputus"
                }
            }
        }
    }

    fun createPrintAdapter(jobName: String): android.print.PrintDocumentAdapter {
        return binding.webView.createPrintDocumentAdapter(jobName)
    }

    fun startNativeBarcodeScanner() {
        barcodeScannerLauncher.launch(Intent(this, BarcodeScannerActivity::class.java))
    }

    private fun injectBarcodeToWeb(barcode: String) {
        val jsonBarcode = com.google.gson.Gson().toJson(barcode)
        val js = """
            (function() {
                var code = $jsonBarcode;
                if (typeof window.handleNativeBarcodeScanned === 'function') {
                    window.handleNativeBarcodeScanned(code);
                } else if (typeof onBarcodeDetected === 'function') {
                    onBarcodeDetected(code);
                } else {
                    var el = document.getElementById('barcode-input') || document.getElementById('search-product-input');
                    if (el) {
                        el.value = code;
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                        el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                    }
                }
            })();
        """.trimIndent()
        binding.webView.evaluateJavascript(js, null)
        Toast.makeText(this, "Barcode: " + barcode, Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val web = binding.webView
        val s = web.settings

        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.allowFileAccess = true
        s.allowContentAccess = true
        s.setSupportZoom(false)
        s.builtInZoomControls = false
        s.displayZoomControls = false
        s.useWideViewPort = true
        s.loadWithOverviewMode = false
        s.textZoom = 100
        s.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        s.cacheMode = WebSettings.LOAD_NO_CACHE
        s.userAgentString = s.userAgentString + " Cyber004POS/1.0 (Android Native App)"

        web.addJavascriptInterface(AndroidPrinterBridge(this), "AndroidPrinter")

        val cookie = CookieManager.getInstance()
        cookie.setAcceptCookie(true)
        cookie.setAcceptThirdPartyCookies(web, true)

        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                binding.progressBar.visibility = View.VISIBLE
                binding.layoutError.visibility = View.GONE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                binding.progressBar.visibility = View.GONE
                binding.swipeRefresh.isRefreshing = false
                checkServerHealth()
            }

            @SuppressLint("WebViewClientOnReceivedSslError")
            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.proceed()
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefresh.isRefreshing = false
                    val desc = error?.description?.toString() ?: "Gagal terhubung ke server"
                    showErrorView("Tidak dapat menjangkau server kasir:\n" + currentUrl + "\n\nKendala: " + desc + "\n\nPastikan komputer server kasir aktif dan HP terhubung ke jaringan WiFi yang sama.")
                }
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                return handleCustomScheme(url)
            }

            @Suppress("DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                val u = url ?: return false
                return handleCustomScheme(u)
            }

            private fun handleCustomScheme(url: String): Boolean {
                if (url.startsWith("rawbt:") || url.startsWith("intent:") ||
                    url.startsWith("whatsapp:") || url.startsWith("tel:") ||
                    url.startsWith("mailto:") || url.contains("wa.me")) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        return true
                    } catch (_: Exception) {
                        val appName = if (url.startsWith("rawbt:")) "RawBT" else "pendukung"
                        Toast.makeText(this@MainActivity, "Aplikasi $appName tidak ditemukan", Toast.LENGTH_SHORT).show()
                        return true
                    }
                }
                return false
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress < 100) {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.progressBar.progress = newProgress
                } else {
                    binding.progressBar.visibility = View.GONE
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileChooserCallback?.onReceiveValue(null)
                fileChooserCallback = filePathCallback
                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                }
                try {
                    filePickerLauncher.launch(intent)
                } catch (_: Exception) {
                    fileChooserCallback = null
                    return false
                }
                return true
            }
        }
    }

    private fun loadServerUrl() {
        val base = session.getServerBaseUrl().trimEnd('/')
        if (base.isNotEmpty()) {
            currentUrl = base
            binding.webView.loadUrl(currentUrl)
        } else {
            val intent = Intent(this, ServerConfigActivity::class.java).apply {
                putExtra("is_first_time", true)
            }
            startActivity(intent)
            finish()
        }
    }

    private fun reloadServerUrl() {
        val base = session.getServerBaseUrl().trimEnd('/')
        if (base.isNotEmpty()) {
            if (base != currentUrl) {
                currentUrl = base
                binding.webView.loadUrl(currentUrl)
            } else {
                binding.webView.reload()
            }
        }
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setOnRefreshListener {
            binding.webView.clearCache(false)
            binding.webView.reload()
        }
    }

    private fun setupErrorView() {
        binding.btnRetry.setOnClickListener {
            binding.layoutError.visibility = View.GONE
            binding.webView.reload()
        }
        binding.btnErrorConfig.setOnClickListener {
            serverConfigLauncher.launch(Intent(this, ServerConfigActivity::class.java))
        }
    }

    private fun showErrorView(msg: String) {
        binding.layoutError.visibility = View.VISIBLE
        binding.tvErrorMessage.text = msg
    }

    override fun onResume() {
        super.onResume()
        updatePrinterIconState()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && binding.webView.canGoBack()) {
            binding.webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
