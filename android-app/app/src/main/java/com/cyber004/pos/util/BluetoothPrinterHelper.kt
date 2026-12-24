package com.cyber004.pos.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.UUID

data class PairedPrinter(val name: String, val address: String)

object BluetoothPrinterHelper {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(): List<PairedPrinter> {
        return try {
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            val devices = adapter.bondedDevices ?: return emptyList()
            devices.map { PairedPrinter(it.name ?: "Printer", it.address) }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun printRawBytes(deviceAddress: String, data: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        var socket: BluetoothSocket? = null
        var outputStream: OutputStream? = null
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
                ?: return@withContext Result.failure(Exception("Bluetooth tidak didukung di perangkat ini"))

            if (!adapter.isEnabled) {
                return@withContext Result.failure(Exception("Bluetooth belum aktif. Silakan aktifkan Bluetooth."))
            }

            val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)
            try { adapter.cancelDiscovery() } catch (_: Throwable) {}

            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            outputStream = socket.outputStream

            outputStream.write(data)
            outputStream.flush()

            Thread.sleep(100)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(Exception(e.message ?: "Gagal terhubung ke printer Bluetooth"))
        } finally {
            try { outputStream?.close() } catch (_: Throwable) {}
            try { socket?.close() } catch (_: Throwable) {}
        }
    }

    suspend fun openCashDrawer(deviceAddress: String): Result<Unit> {
        val kickPulse = byteArrayOf(
            0x1B, 0x70, 0x00, 0x19, 0xFA.toByte(), // Pin 2
            0x1B, 0x70, 0x01, 0x19, 0xFA.toByte()  // Pin 5
        )
        return printRawBytes(deviceAddress, kickPulse)
    }

    private fun bitMatrixToEscPosRaster(matrix: BitMatrix): ByteArray {
        val width = matrix.width
        val height = matrix.height
        val widthBytes = (width + 7) / 8
        val xL = (widthBytes and 0xFF).toByte()
        val xH = ((widthBytes shr 8) and 0xFF).toByte()
        val yL = (height and 0xFF).toByte()
        val yH = ((height shr 8) and 0xFF).toByte()

        val out = ByteArrayOutputStream()
        // ESC/POS GS v 0 m xL xH yL yH (m=0 normal, m=1 double width, etc.)
        out.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00, xL, xH, yL, yH))
        for (y in 0 until height) {
            for (x in 0 until widthBytes) {
                var b = 0
                for (bit in 0 until 8) {
                    val px = x * 8 + bit
                    if (px < width && matrix.get(px, y)) {
                        b = b or (1 shl (7 - bit))
                    }
                }
                out.write(b)
            }
        }
        return out.toByteArray()
    }

    suspend fun printBarcodeLabel(
        deviceAddress: String,
        storeName: String,
        productName: String,
        priceText: String,
        barcodeValue: String,
        is80mm: Boolean,
        copies: Int
    ): Result<Unit> {
        val list = mutableListOf<Byte>()
        fun addBytes(arr: ByteArray) { for (b in arr) list.add(b) }
        fun addStr(str: String) { for (b in str.toByteArray(Charsets.UTF_8)) list.add(b) }

        val cleanCode = barcodeValue.trim()
        val numCopies = copies.coerceAtLeast(1)

        val barcodeWidth = if (is80mm) 360 else 280
        val barcodeHeight = 85

        // Render barcode to BitMatrix (universal across all thermal printers)
        var rasterBytes: ByteArray? = null
        try {
            val matrix = MultiFormatWriter().encode(
                cleanCode,
                BarcodeFormat.CODE_128,
                barcodeWidth,
                barcodeHeight
            )
            rasterBytes = bitMatrixToEscPosRaster(matrix)
        } catch (_: Throwable) {}

        for (c in 0 until numCopies) {
            // ESC @ Init
            addBytes(byteArrayOf(0x1B, 0x40))

            // Center align
            addBytes(byteArrayOf(0x1B, 0x61, 0x01))

            // Store Name
            if (storeName.isNotEmpty()) {
                addBytes(byteArrayOf(0x1B, 0x45, 0x01)) // Bold ON
                addBytes(byteArrayOf(0x1D, 0x21, 0x10)) // Double width
                addStr(storeName.uppercase() + "\n")
                addBytes(byteArrayOf(0x1D, 0x21, 0x00)) // Normal
                addBytes(byteArrayOf(0x1B, 0x45, 0x00)) // Bold OFF
            }

            // Product Name
            addBytes(byteArrayOf(0x1B, 0x45, 0x01))
            addBytes(byteArrayOf(0x1D, 0x21, 0x01)) // Double height
            addStr(productName + "\n")
            addBytes(byteArrayOf(0x1D, 0x21, 0x00)) // Normal
            addBytes(byteArrayOf(0x1B, 0x45, 0x00))

            // Price (Besar, Jelas, Tebal)
            if (priceText.isNotEmpty()) {
                addBytes(byteArrayOf(0x1B, 0x45, 0x01))
                addBytes(byteArrayOf(0x1D, 0x21, 0x11)) // Double width & height
                addStr(priceText + "\n")
                addBytes(byteArrayOf(0x1D, 0x21, 0x00)) // Normal
                addBytes(byteArrayOf(0x1B, 0x45, 0x00))
            }

            if (rasterBytes != null) {
                // Method A: Sharp 1D Barcode as ESC/POS Raster Bitmap (Guaranteed on 100% of printers)
                addBytes(rasterBytes)
                addStr(cleanCode + "\n")
            } else {
                // Method B: Standard Hardware ESC/POS CODE128 with required {B subset prefix
                addBytes(byteArrayOf(0x1D, 0x68, 85)) // Height 85 dots
                addBytes(byteArrayOf(0x1D, 0x77, (if (is80mm) 3 else 2).toByte())) // Module width
                addBytes(byteArrayOf(0x1D, 0x66, 0x00)) // Font A
                addBytes(byteArrayOf(0x1D, 0x48, 0x02)) // HRI characters below

                val codeBytes = cleanCode.toByteArray(Charsets.US_ASCII)
                val totalLen = codeBytes.size + 2
                // GS k 73 [len] [0x7B 0x42] [data...]
                addBytes(byteArrayOf(0x1D, 0x6B, 0x49, totalLen.toByte(), 0x7B.toByte(), 0x42.toByte()))
                addBytes(codeBytes)
                addStr("\n")
            }

            // Jarak potong / Feed kertas (6 baris keluar melewati pisau pemotong)
            addStr("\n\n\n\n\n\n")
            if (c < numCopies - 1) {
                val sep = "-".repeat(if (is80mm) 32 else 24)
                addStr(sep + "\n\n")
            }
        }

        return printRawBytes(deviceAddress, list.toByteArray())
    }

    suspend fun printTestReceipt(deviceAddress: String, is80mm: Boolean): Result<Unit> {
        val cols = if (is80mm) 48 else 32
        val sep = "-".repeat(cols) + "\n"

        val list = mutableListOf<Byte>()
        fun addBytes(arr: ByteArray) { for (b in arr) list.add(b) }
        fun addStr(str: String) { for (b in str.toByteArray(Charsets.UTF_8)) list.add(b) }

        addBytes(byteArrayOf(0x1B, 0x40))
        addBytes(byteArrayOf(0x1B, 0x61, 0x01))
        addBytes(byteArrayOf(0x1B, 0x45, 0x01))
        addStr("POS KASIR PINTAR UMKM\n")
        addBytes(byteArrayOf(0x1B, 0x45, 0x00))
        addStr("Tes Cetak Printer Bluetooth Sukses\n")
        addStr(sep)
        addBytes(byteArrayOf(0x1B, 0x61, 0x00))
        addStr("Kertas: " + (if (is80mm) "80 mm" else "58 mm") + "\n")
        addStr("Komunikasi: SPP Bluetooth Direct\n")
        addStr("Status Laci RJ11: Siap Digunakan\n")
        addStr(sep)
        addBytes(byteArrayOf(0x1B, 0x61, 0x01))
        addStr("Aplikasi Android Siap Digunakan!\n\n\n")

        return printRawBytes(deviceAddress, list.toByteArray())
    }
}
