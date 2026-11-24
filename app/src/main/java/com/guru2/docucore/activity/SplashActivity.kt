package com.guru2.docucore.activity

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.guru2.docucore.activity.LoginMainActivity
import com.guru2.docucore.R
import com.guru2.docucore.applyAppGradientBackground

class SplashActivity : AppCompatActivity() {

    private val splashDelay: Long = 3000

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        applyAppGradientBackground()

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, LoginMainActivity::class.java))
            finish()
        }, splashDelay)
    }
}