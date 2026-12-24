package com.cyber004.pos.ui.splash

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.cyber004.pos.PosApplication
import com.cyber004.pos.databinding.ActivitySplashBinding
import com.cyber004.pos.ui.main.MainActivity
import com.cyber004.pos.ui.server.ServerConfigActivity

@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            binding = ActivitySplashBinding.inflate(layoutInflater)
            setContentView(binding.root)
        } catch (_: Throwable) {}

        Handler(Looper.getMainLooper()).postDelayed({
            try {
                val session = PosApplication.sessionManager
                if (!session.isServerConfigured()) {
                    val intent = Intent(this, ServerConfigActivity::class.java).apply {
                        putExtra("is_first_time", true)
                    }
                    startActivity(intent)
                } else {
                    startActivity(Intent(this, MainActivity::class.java))
                }
            } catch (_: Throwable) {
                val intent = Intent(this, ServerConfigActivity::class.java).apply {
                    putExtra("is_first_time", true)
                }
                startActivity(intent)
            }
            finish()
        }, 1000)
    }
}
