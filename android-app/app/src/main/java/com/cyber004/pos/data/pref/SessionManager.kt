package com.cyber004.pos.data.pref

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {
    private val pref: SharedPreferences = context.getSharedPreferences("pos_cashier_pref", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SERVER_URL = "server_base_url"
        private const val KEY_IS_CONFIGURED = "is_server_configured"
        private const val KEY_PRINTER_MAC = "printer_mac_address"
        private const val KEY_PRINTER_NAME = "printer_device_name"
        private const val KEY_PRINTER_80MM = "printer_is_80mm"
        private const val KEY_STORE_NAME = "store_display_name"
    }

    fun isServerConfigured(): Boolean {
        val configured = pref.getBoolean(KEY_IS_CONFIGURED, false)
        val url = pref.getString(KEY_SERVER_URL, "") ?: ""
        return configured && url.isNotBlank()
    }

    fun getServerBaseUrl(): String {
        return pref.getString(KEY_SERVER_URL, "") ?: ""
    }

    fun saveServerBaseUrl(url: String) {
        var clean = url.trim()
        if (clean.isNotEmpty()) {
            if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
                clean = "http://$clean"
            }
            clean = clean.trimEnd('/')
            pref.edit()
                .putString(KEY_SERVER_URL, clean)
                .putBoolean(KEY_IS_CONFIGURED, true)
                .apply()
        }
    }

    fun resetServerConfig() {
        pref.edit()
            .remove(KEY_SERVER_URL)
            .putBoolean(KEY_IS_CONFIGURED, false)
            .apply()
    }

    fun getPrinterMac(): String = pref.getString(KEY_PRINTER_MAC, "") ?: ""
    fun getPrinterName(): String = pref.getString(KEY_PRINTER_NAME, "") ?: ""
    fun isPrinter80mm(): Boolean = pref.getBoolean(KEY_PRINTER_80MM, false)

    fun savePrinterConfig(mac: String, name: String, is80mm: Boolean) {
        pref.edit()
            .putString(KEY_PRINTER_MAC, mac)
            .putString(KEY_PRINTER_NAME, name)
            .putBoolean(KEY_PRINTER_80MM, is80mm)
            .apply()
    }

    fun getStoreName(): String = pref.getString(KEY_STORE_NAME, "POS Kasir Pintar") ?: "POS Kasir Pintar"
    fun saveStoreName(name: String) {
        pref.edit().putString(KEY_STORE_NAME, name).apply()
    }
}
