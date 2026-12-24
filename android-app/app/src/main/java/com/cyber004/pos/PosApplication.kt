package com.cyber004.pos

import android.app.Application
import android.content.Context
import com.cyber004.pos.data.pref.SessionManager

class PosApplication : Application() {
    companion object {
        private var _instance: PosApplication? = null
        private var _sessionManager: SessionManager? = null

        val sessionManager: SessionManager
            get() {
                if (_sessionManager == null) {
                    val ctx = _instance?.applicationContext
                    if (ctx != null) {
                        _sessionManager = SessionManager(ctx)
                    }
                }
                return _sessionManager ?: throw IllegalStateException("SessionManager not initialized")
            }

        fun getSession(context: Context): SessionManager {
            if (_sessionManager == null) {
                _sessionManager = SessionManager(context.applicationContext)
            }
            return _sessionManager!!
        }
    }

    override fun onCreate() {
        super.onCreate()
        _instance = this
        _sessionManager = SessionManager(this)
    }
}
