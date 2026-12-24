package com.cyber004.pos.bridge

import android.app.Activity
import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import com.cyber004.pos.PosApplication
import com.cyber004.pos.ui.main.MainActivity
import com.cyber004.pos.util.BluetoothPrinterHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class AndroidPrinterBridge(private val activity: Activity) {
    private val session = PosApplication.sessionManager

    @JavascriptInterface
    fun isNativeApp(): Boolean = true

    @JavascriptInterface
    fun isPrinterConfigured(): Boolean = session.getPrinterMac().isNotEmpty()

    @JavascriptInterface
    fun getPairedPrintersJson(): String {
        val list = BluetoothPrinterHelper.getPairedPrinters()
        val arr = JSONArray()
        for (p in list) {
            val obj = JSONObject()
            obj.put("name", p.name)
            obj.put("address", p.address)
            arr.put(obj)
        }
        return arr.toString()
    }

    @JavascriptInterface
    fun printEscPosBase64(base64Data: String): Boolean {
        val mac = session.getPrinterMac()
        if (mac.isEmpty()) {
            activity.runOnUiThread {
                Toast.makeText(activity, "Printer Bluetooth belum dipilih. Atur printer di menu atas terlebih dahulu.", Toast.LENGTH_LONG).show()
            }
            return false
        }
        try {
            val rawBytes = Base64.decode(base64Data, Base64.DEFAULT)
            CoroutineScope(Dispatchers.Main).launch {
                val res = BluetoothPrinterHelper.printRawBytes(mac, rawBytes)
                if (res.isSuccess) {
                    Toast.makeText(activity, "Struk berhasil dicetak!", Toast.LENGTH_SHORT).show()
                } else {
                    val err = res.exceptionOrNull()?.message ?: "Gagal mencetak"
                    Toast.makeText(activity, "Gagal print: " + err, Toast.LENGTH_LONG).show()
                }
            }
            return true
        } catch (e: Exception) {
            activity.runOnUiThread {
                Toast.makeText(activity, "Format data cetak salah: " + e.message, Toast.LENGTH_SHORT).show()
            }
            return false
        }
    }

    @JavascriptInterface
    fun printRawBt(base64Data: String): Boolean {
        activity.runOnUiThread {
            try {
                val uri = android.net.Uri.parse("rawbt:data:base64,$base64Data")
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                }
                activity.startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(activity, "Aplikasi RawBT tidak ditemukan di HP. Silakan pasang RawBT dari Play Store.", Toast.LENGTH_LONG).show()
            }
        }
        return true
    }

    @JavascriptInterface
    fun printBarcodeLabelDirect(
        productName: String,
        priceText: String,
        barcodeValue: String,
        copies: Int
    ): Boolean {
        val mac = session.getPrinterMac()
        if (mac.isEmpty()) {
            activity.runOnUiThread {
                Toast.makeText(activity, "Printer Bluetooth belum dipilih. Klik ikon printer di bar atas untuk memilih.", Toast.LENGTH_LONG).show()
            }
            return false
        }
        val storeName = session.getStoreName()
        val is80mm = session.isPrinter80mm()

        CoroutineScope(Dispatchers.Main).launch {
            val res = BluetoothPrinterHelper.printBarcodeLabel(
                deviceAddress = mac,
                storeName = storeName,
                productName = productName,
                priceText = priceText,
                barcodeValue = barcodeValue,
                is80mm = is80mm,
                copies = copies.coerceAtLeast(1)
            )
            if (res.isSuccess) {
                Toast.makeText(activity, "Label barcode berhasil dicetak ke printer Bluetooth!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(activity, "Gagal cetak barcode: " + res.exceptionOrNull()?.message, Toast.LENGTH_LONG).show()
            }
        }
        return true
    }

    @JavascriptInterface
    fun printHtml(htmlContent: String, jobName: String) {
        activity.runOnUiThread {
            try {
                val printWebView = WebView(activity)
                printWebView.settings.javaScriptEnabled = true
                printWebView.settings.domStorageEnabled = true
                printWebView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                        val printAdapter = printWebView.createPrintDocumentAdapter(jobName)
                        printManager?.print(jobName, printAdapter, PrintAttributes.Builder().build())
                    }
                }
                printWebView.loadDataWithBaseURL("file:///android_asset/", htmlContent, "text/html", "UTF-8", null)
            } catch (e: Exception) {
                Toast.makeText(activity, "Gagal membuka print spooler: " + e.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    @JavascriptInterface
    fun printWebPage() {
        activity.runOnUiThread {
            try {
                val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (activity is MainActivity) {
                    val printAdapter = activity.createPrintAdapter("Cetak_POS")
                    printManager?.print("Cetak Dokumen POS", printAdapter, PrintAttributes.Builder().build())
                }
            } catch (e: Exception) {
                Toast.makeText(activity, "Gagal membuka print spooler: " + e.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    @JavascriptInterface
    fun openCashDrawer(): Boolean {
        val mac = session.getPrinterMac()
        if (mac.isEmpty()) {
            activity.runOnUiThread {
                Toast.makeText(activity, "Printer Bluetooth belum dipilih untuk laci kasir.", Toast.LENGTH_SHORT).show()
            }
            return false
        }
        CoroutineScope(Dispatchers.Main).launch {
            val res = BluetoothPrinterHelper.openCashDrawer(mac)
            if (res.isSuccess) {
                Toast.makeText(activity, "Sinyal buka laci kasir (RJ11) dikirim!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(activity, "Gagal buka laci: " + res.exceptionOrNull()?.message, Toast.LENGTH_SHORT).show()
            }
        }
        return true
    }

    @JavascriptInterface
    fun openBarcodeScanner() {
        if (activity is MainActivity) {
            activity.startNativeBarcodeScanner()
        }
    }

    @JavascriptInterface
    fun showToast(message: String) {
        activity.runOnUiThread {
            Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
        }
    }
}
