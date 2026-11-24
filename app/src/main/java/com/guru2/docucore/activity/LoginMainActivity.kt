package com.guru2.docucore.activity

import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.guru2.docucore.R
import com.guru2.docucore.activity.SignupActivity
import com.guru2.docucore.applyAppGradientBackground

class LoginMainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login_main)

        applyAppGradientBackground()

        val btnKakaoLogin = findViewById<FrameLayout>(R.id.btnKakaoLogin)
        val btnEmailLogin = findViewById<FrameLayout>(R.id.btnEmailLogin)
        val tvEmailSignup = findViewById<TextView>(R.id.tvEmailSignup)

        tvEmailSignup.paintFlags =
            tvEmailSignup.paintFlags or Paint.UNDERLINE_TEXT_FLAG

        btnKakaoLogin.setOnClickListener {
            // 카카오 로그인 연결
        }

        btnEmailLogin.setOnClickListener {
            startActivity(Intent(this, EmailLoginActivity::class.java))
        }

        tvEmailSignup.setOnClickListener {
            startActivity(Intent(this, SignupActivity::class.java))
        }
    }
}