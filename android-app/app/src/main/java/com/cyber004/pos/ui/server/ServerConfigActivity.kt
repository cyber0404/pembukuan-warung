package com.cyber004.pos.ui.server

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.cyber004.pos.PosApplication
import com.cyber004.pos.R
import com.cyber004.pos.databinding.ActivityServerConfigBinding
import com.cyber004.pos.ui.main.MainActivity
import com.cyber004.pos.util.BluetoothPrinterHelper
import com.cyber004.pos.util.PairedPrinter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class ServerConfigActivity : AppCompatActivity() {
    private lateinit var binding: ActivityServerConfigBinding
    private val session = PosApplication.sessionManager
    private var pairedPrinters: List<PairedPrinter> = emptyList()
    private var isFirstTime: Boolean = false

    private val requestBluetoothPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        loadPairedPrinters()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            binding = ActivityServerConfigBinding.inflate(layoutInflater)
            setContentView(binding.root)

            isFirstTime = intent.getBooleanExtra("is_first_time", false) || !session.isServerConfigured()

            setupToolbar()
            loadCurrentConfig()
            setupListeners()
            checkBluetoothPermission()
        } catch (e: Throwable) {
            Toast.makeText(this, "Inisialisasi: " + e.message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needConnect = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            val needScan = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
            if (needConnect || needScan) {
                requestBluetoothPermission.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                    )
                )
            }
        }
    }

    private fun setupToolbar() {
        if (isFirstTime) {
            binding.tvToolbarTitle.text = "Konfigurasi Server Kasir"
            binding.tvToolbarSubtitle.text = "Langkah awal sebelum login kasir"
            binding.layoutWelcomeBanner.visibility = View.VISIBLE
            binding.btnSaveConfig.text = "SIMPAN & BUKA KASIR (LOGIN)"
        } else {
            binding.tvToolbarTitle.text = "Pengaturan Server & Printer"
            binding.tvToolbarSubtitle.text = "Ubah IP server kasir atau printer thermal"
            binding.layoutWelcomeBanner.visibility = View.GONE
            binding.btnSaveConfig.text = "SIMPAN & TERAPKAN"
        }

        binding.btnBack.setOnClickListener {
            if (isFirstTime && !session.isServerConfigured()) {
                finishAffinity()
            } else {
                finish()
            }
        }
    }

    private fun loadCurrentConfig() {
        try {
            val savedUrl = session.getServerBaseUrl()
            if (savedUrl.isNotEmpty()) {
                binding.etServerUrl.setText(savedUrl)
            }

            if (session.isPrinter80mm()) {
                binding.rbPaper80.isChecked = true
            } else {
                binding.rbPaper58.isChecked = true
            }

            loadPairedPrinters()
        } catch (_: Throwable) {}
    }

    private fun loadPairedPrinters() {
        try {
            pairedPrinters = BluetoothPrinterHelper.getPairedPrinters()
            val items = mutableListOf<String>()
            items.add("-- Tidak Ada / Pilih Nanti --")

            var selectedIdx = 0
            val savedMac = session.getPrinterMac()

            pairedPrinters.forEachIndexed { idx, p ->
                items.add(p.name + " (" + p.address + ")")
                if (p.address.equals(savedMac, ignoreCase = true)) {
                    selectedIdx = idx + 1
                }
            }

            val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
            binding.spPrinterDevice.adapter = adapter
            if (selectedIdx < items.size) {
                binding.spPrinterDevice.setSelection(selectedIdx)
            }
        } catch (_: Throwable) {}
    }

    private fun setupListeners() {
        binding.btnTestServer.setOnClickListener { testServerConnection() }

        binding.btnTestPrint.setOnClickListener {
            val selected = getSelectedPrinter()
            if (selected == null) {
                Toast.makeText(this, "Pilih printer Bluetooth terlebih dahulu!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val is80mm = binding.rbPaper80.isChecked
            lifecycleScope.launch {
                binding.btnTestPrint.isEnabled = false
                val res = BluetoothPrinterHelper.printTestReceipt(selected.address, is80mm)
                binding.btnTestPrint.isEnabled = true
                if (res.isSuccess) {
                    Toast.makeText(this@ServerConfigActivity, "Struk tes berhasil dicetak!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@ServerConfigActivity, "Gagal mencetak: " + res.exceptionOrNull()?.message, Toast.LENGTH_LONG).show()
                }
            }
        }

        binding.btnTestDrawer.setOnClickListener {
            val selected = getSelectedPrinter()
            if (selected == null) {
                Toast.makeText(this, "Pilih printer Bluetooth terlebih dahulu!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            lifecycleScope.launch {
                binding.btnTestDrawer.isEnabled = false
                val res = BluetoothPrinterHelper.openCashDrawer(selected.address)
                binding.btnTestDrawer.isEnabled = true
                if (res.isSuccess) {
                    Toast.makeText(this@ServerConfigActivity, "Sinyal buka laci dikirim!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@ServerConfigActivity, "Gagal buka laci: " + res.exceptionOrNull()?.message, Toast.LENGTH_LONG).show()
                }
            }
        }

        binding.btnSaveConfig.setOnClickListener {
            val rawUrl = binding.etServerUrl.text.toString().trim()
            if (rawUrl.isEmpty()) {
                Toast.makeText(this, "Silakan masukkan alamat IP / URL server kasir!", Toast.LENGTH_SHORT).show()
                binding.etServerUrl.requestFocus()
                return@setOnClickListener
            }

            var cleanUrl = rawUrl
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                cleanUrl = "http://$cleanUrl"
            }
            cleanUrl = cleanUrl.trimEnd('/')

            session.saveServerBaseUrl(cleanUrl)

            val selected = getSelectedPrinter()
            val is80mm = binding.rbPaper80.isChecked
            if (selected != null) {
                session.savePrinterConfig(selected.address, selected.name, is80mm)
            } else {
                session.savePrinterConfig("", "", is80mm)
            }

            Toast.makeText(this, "Pengaturan server berhasil disimpan!", Toast.LENGTH_SHORT).show()

            if (isFirstTime) {
                val intent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            } else {
                setResult(RESULT_OK)
                finish()
            }
        }
    }

    private fun getSelectedPrinter(): PairedPrinter? {
        val pos = binding.spPrinterDevice.selectedItemPosition
        return if (pos > 0 && pos - 1 < pairedPrinters.size) {
            pairedPrinters[pos - 1]
        } else {
            null
        }
    }

    @SuppressLint("SetTextI18n")
    private fun testServerConnection() {
        val raw = binding.etServerUrl.text.toString().trim()
        if (raw.isEmpty()) {
            Toast.makeText(this, "Masukkan URL/IP server terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }

        var base = raw
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            base = "http://$base"
        }
        val pingUrl = base.trimEnd('/') + "/api/settings"

        binding.btnTestServer.isEnabled = false
        binding.tvServerTestResult.text = "Menguji sambungan..."
        binding.tvServerTestResult.setTextColor(ContextCompat.getColor(this, R.color.warning))

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(5, TimeUnit.SECONDS)
                    .build()
                val req = Request.Builder().url(pingUrl).build()
                val resp = client.newCall(req).execute()
                withContext(Dispatchers.Main) {
                    binding.btnTestServer.isEnabled = true
                    if (resp.isSuccessful) {
                        binding.tvServerTestResult.text = "🟢 Server Terhubung (HTTP " + resp.code + ")"
                        binding.tvServerTestResult.setTextColor(ContextCompat.getColor(this@ServerConfigActivity, R.color.accent))
                    } else {
                        binding.tvServerTestResult.text = "🟡 Respons: HTTP " + resp.code
                        binding.tvServerTestResult.setTextColor(ContextCompat.getColor(this@ServerConfigActivity, R.color.warning))
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.btnTestServer.isEnabled = true
                    binding.tvServerTestResult.text = "🔴 Gagal: " + (e.message ?: "Timeout")
                    binding.tvServerTestResult.setTextColor(ContextCompat.getColor(this@ServerConfigActivity, R.color.danger))
                }
            }
        }
    }
}
