package com.cyber004.pos.ui.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.cyber004.pos.databinding.ActivityBarcodeScannerBinding
import com.google.zxing.BarcodeFormat
import com.google.zxing.ResultPoint
import com.google.zxing.client.android.BeepManager
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DefaultDecoderFactory

class BarcodeScannerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityBarcodeScannerBinding
    private lateinit var beepManager: BeepManager
    private var isTorchOn = false
    private var isScanned = false

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            initScanner()
        } else {
            Toast.makeText(this, "Izin kamera diperlukan untuk memindai barcode", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBarcodeScannerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        beepManager = BeepManager(this)

        binding.btnScannerClose.setOnClickListener { finish() }
        binding.btnToggleTorch.setOnClickListener { toggleTorch() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            initScanner()
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun initScanner() {
        val formats = listOf(
            BarcodeFormat.EAN_13,
            BarcodeFormat.EAN_8,
            BarcodeFormat.UPC_A,
            BarcodeFormat.UPC_E,
            BarcodeFormat.CODE_128,
            BarcodeFormat.CODE_39,
            BarcodeFormat.ITF,
            BarcodeFormat.QR_CODE
        )
        binding.barcodeScannerView.decoderFactory = DefaultDecoderFactory(formats)
        binding.barcodeScannerView.setStatusText("Arahkan barcode ke garis tengah kotak bidik")
        binding.barcodeScannerView.decodeContinuous(object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult?) {
                if (result != null && !result.text.isNullOrEmpty() && !isScanned) {
                    isScanned = true
                    beepManager.playBeepSoundAndVibrate()
                    binding.barcodeScannerView.pause()

                    val data = Intent().apply { putExtra("barcode", result.text) }
                    setResult(RESULT_OK, data)
                    finish()
                }
            }

            override fun possibleResultPoints(resultPoints: MutableList<ResultPoint>?) {}
        })

        binding.barcodeScannerView.resume()
    }

    private fun toggleTorch() {
        isTorchOn = !isTorchOn
        if (isTorchOn) {
            binding.barcodeScannerView.setTorchOn()
            binding.btnToggleTorch.alpha = 1.0f
        } else {
            binding.barcodeScannerView.setTorchOff()
            binding.btnToggleTorch.alpha = 0.6f
        }
    }

    override fun onResume() {
        super.onResume()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            binding.barcodeScannerView.resume()
        }
    }

    override fun onPause() {
        super.onPause()
        binding.barcodeScannerView.pause()
    }
}
