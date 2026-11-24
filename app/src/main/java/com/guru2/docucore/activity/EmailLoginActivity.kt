package com.guru2.docucore.activity

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.guru2.docucore.R
import com.guru2.docucore.applyAppGradientBackground
import com.guru2.docucore.dto.LoginRequest
import com.guru2.docucore.network.RetrofitClient
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import okhttp3.ResponseBody


class EmailLoginActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageView
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var tvLoginError: TextView
    private lateinit var btnLogin: MaterialButton
    private lateinit var rootLayout: View

    private var isLoggingIn = false
    private var loginCall: Call<ResponseBody>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_email_login)

        applyAppGradientBackground()

        initViews()
        setupListeners()
        updateLoginButtonState()
    }

    private fun initViews() {
        btnBack = findViewById(R.id.btnBack)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        tvLoginError = findViewById(R.id.tvLoginError)
        btnLogin = findViewById(R.id.btnLogin)
        rootLayout = findViewById(R.id.rootLayout)
    }

    private fun setupListeners() {
        btnBack.setOnClickListener {
            finish()
        }

        etEmail.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                clearErrorState()
                etEmail.setBackgroundResource(R.drawable.bg_input_focused)
            } else {
                etEmail.setBackgroundResource(R.drawable.bg_input_default)
            }
        }

        etPassword.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                clearErrorState()
                etPassword.setBackgroundResource(R.drawable.bg_input_focused)
            } else {
                etPassword.setBackgroundResource(R.drawable.bg_input_default)
            }
        }

        etEmail.doAfterTextChanged {
            clearErrorState()
            updateLoginButtonState()
        }

        etPassword.doAfterTextChanged {
            clearErrorState()
            updateLoginButtonState()
        }

        btnLogin.setOnClickListener {
            if (!btnLogin.isEnabled || isLoggingIn) return@setOnClickListener

            hideKeyboard()

            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()

            login(email, password)
        }

        rootLayout.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                currentFocus?.clearFocus()
                hideKeyboard()
            }
            false
        }
    }

    private fun login(email: String, password: String) {
        isLoggingIn = true
        updateLoginButtonState()

        val request = LoginRequest(
            email = email,
            password = password
        )

        loginCall = RetrofitClient.authApi.login(request)

        loginCall?.enqueue(object : Callback<ResponseBody> {

            override fun onResponse(
                call: Call<ResponseBody>,
                response: Response<ResponseBody>
            ) {
                if (isFinishing || isDestroyed) return

                isLoggingIn = false

                if (response.isSuccessful) {
                    val token = response.body()?.string()?.trim()?.removeSurrounding("\"")

                    if (!token.isNullOrEmpty()) {
                        saveToken(token)

                        startActivity(
                            Intent(this@EmailLoginActivity, PaperSearchActivity::class.java)
                        )
                        finish()
                        return
                    }
                }
                if (response.code() == 400 || response.code() == 401 ||
                    response.code() == 403 || response.code() == 404) {
                    showLoginError()
                }

                updateLoginButtonState()
            }

            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                if (call.isCanceled || isFinishing || isDestroyed) return

                isLoggingIn = false
                updateLoginButtonState()

            }
        })
    }

    private fun saveToken(token: String) {
        getSharedPreferences("auth", MODE_PRIVATE)
            .edit()
            .putString("access_token", token)
            .apply()
    }

    private fun updateLoginButtonState() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        val isEnabled = email.isNotEmpty() &&
                password.isNotEmpty() &&
                !isLoggingIn

        btnLogin.isEnabled = isEnabled

        if (isEnabled) {
            btnLogin.setBackgroundResource(R.drawable.bg_button_enabled)
            btnLogin.setTextColor(getColor(R.color.white))
        } else {
            btnLogin.setBackgroundResource(R.drawable.bg_login_disabled)
            btnLogin.setTextColor(getColor(R.color.gray_40))
        }
    }

    private fun showLoginError() {
        etEmail.setText("")
        etPassword.setText("")

        etEmail.clearFocus()
        etPassword.clearFocus()

        updateLoginButtonState()

        etEmail.setBackgroundResource(R.drawable.bg_input_error)
        etPassword.setBackgroundResource(R.drawable.bg_input_error)

        tvLoginError.visibility = View.VISIBLE
    }

    private fun clearErrorState() {
        if (tvLoginError.visibility == View.VISIBLE) {
            tvLoginError.visibility = View.GONE

            etEmail.setBackgroundResource(
                if (etEmail.hasFocus()) R.drawable.bg_input_focused
                else R.drawable.bg_input_default
            )

            etPassword.setBackgroundResource(
                if (etPassword.hasFocus()) R.drawable.bg_input_focused
                else R.drawable.bg_input_default
            )
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val view = currentFocus ?: View(this)
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    override fun onDestroy() {
        loginCall?.cancel()
        super.onDestroy()
    }
}