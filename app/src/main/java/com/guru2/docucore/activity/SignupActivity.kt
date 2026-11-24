package com.guru2.docucore.activity

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.util.Patterns
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.gson.JsonObject
import com.guru2.docucore.R
import com.guru2.docucore.applyAppGradientBackground
import com.guru2.docucore.dto.SignupRequest
import com.guru2.docucore.network.RetrofitClient
import org.json.JSONObject
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class SignupActivity : AppCompatActivity() {

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etPasswordCheck: EditText
    private lateinit var etName: EditText

    private lateinit var tvEmailError: TextView
    private lateinit var tvPasswordError: TextView
    private lateinit var tvPasswordCheckError: TextView

    private lateinit var btnSignupComplete: MaterialButton

    private var isEmailValid = false
    private var isPasswordValid = false
    private var isPasswordCheckValid = false
    private var isNameValid = false

    private var isSigningUp = false

    private val emailCheckHandler = Handler(Looper.getMainLooper())
    private var emailCheckRunnable: Runnable? = null
    private var emailCheckCall: Call<Boolean>? = null
    private var signupCall: Call<JsonObject>? = null

    private var emailCheckVersion = 0
    private var checkedEmail: String? = null
    private var isEmailCheckPending = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)

        applyAppGradientBackground()

        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        etPasswordCheck = findViewById(R.id.etPasswordCheck)
        etName = findViewById(R.id.etName)

        tvEmailError = findViewById(R.id.tvEmailError)
        tvPasswordError = findViewById(R.id.tvPasswordError)
        tvPasswordCheckError = findViewById(R.id.tvPasswordCheckError)

        btnSignupComplete = findViewById(R.id.btnSignupComplete)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        btnSignupComplete.setOnClickListener {
            if (btnSignupComplete.isEnabled && !isSigningUp) {
                signup()
            }
        }

        setupFocusListeners()
        setupTextWatchers()
        updateButtonState()
    }

    private fun setupFocusListeners() {
        etEmail.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                hideError(tvEmailError)
                setSelected(etEmail)
            } else {
                checkEmail()
            }
        }

        etPassword.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                hideError(tvPasswordError)
                setSelected(etPassword)
            } else {
                checkPassword()
            }
        }

        etPasswordCheck.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                hideError(tvPasswordCheckError)
                setSelected(etPasswordCheck)
            } else {
                checkPasswordConfirm()
            }
        }

        etName.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                setSelected(etName)
            } else {
                checkName()
            }
        }
    }

    private fun setupTextWatchers() {
        etEmail.addTextChangedListener(simpleWatcher {
            isEmailValid = false
            checkedEmail = null

            cancelEmailCheck()

            hideError(tvEmailError)
            setInputEditingState(etEmail)
            updateButtonState()

            val email = etEmail.text.toString().trim()

            if (Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                scheduleEmailCheck(email)
            }
        })

        etPassword.addTextChangedListener(simpleWatcher {
            isPasswordValid = false
            isPasswordCheckValid = false

            hideError(tvPasswordError)
            hideError(tvPasswordCheckError)

            setInputEditingState(etPassword)
            setInputEditingState(etPasswordCheck)

            updateButtonState()
        })

        etPasswordCheck.addTextChangedListener(simpleWatcher {
            isPasswordCheckValid = false
            hideError(tvPasswordCheckError)
            setInputEditingState(etPasswordCheck)
            updateButtonState()
        })

        etName.addTextChangedListener(simpleWatcher {
            isNameValid = etName.text.toString().trim().isNotEmpty()

            setInputEditingState(etName)
            updateButtonState()
        })
    }

    private fun checkEmail() {
        val email = etEmail.text.toString().trim()

        when {
            email.isEmpty() -> {
                isEmailValid = false
                setDefault(etEmail)
                hideError(tvEmailError)
            }

            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                isEmailValid = false
                setError(etEmail)
                showError(
                    tvEmailError,
                    "올바른 이메일 형식으로 입력해 주세요."
                )
            }

            checkedEmail == email && isEmailValid -> {
                setSuccess(etEmail)
                hideError(tvEmailError)
            }

            checkedEmail == email && !isEmailValid -> {
                setError(etEmail)
                showError(
                    tvEmailError,
                    "이미 가입된 이메일입니다."
                )
            }

            else -> {
                isEmailValid = false
                setDefault(etEmail)
                hideError(tvEmailError)

                if (!isEmailCheckPending) {
                    scheduleEmailCheck(email)
                }
            }
        }

        updateButtonState()
    }

    private fun scheduleEmailCheck(email: String) {
        isEmailCheckPending = true

        val version = emailCheckVersion

        val runnable = Runnable {
            emailCheckRunnable = null

            if (version == emailCheckVersion &&
                etEmail.text.toString().trim() == email
            ) {
                requestEmailCheck(email, version)
            }
        }

        emailCheckRunnable = runnable
        emailCheckHandler.postDelayed(runnable, 300L)
    }

    private fun requestEmailCheck(email: String, version: Int) {
        val call = RetrofitClient.authApi.checkEmail(email)
        emailCheckCall = call

        call.enqueue(object : Callback<Boolean> {

            override fun onResponse(
                call: Call<Boolean>,
                response: Response<Boolean>
            ) {
                if (version != emailCheckVersion ||
                    etEmail.text.toString().trim() != email ||
                    isFinishing || isDestroyed
                ) {
                    return
                }

                isEmailCheckPending = false
                emailCheckCall = null

                val available = response.body()

                if (response.isSuccessful && available != null) {
                    checkedEmail = email
                    isEmailValid = available

                    if (available) {
                        setSuccess(etEmail)
                        hideError(tvEmailError)
                    } else {
                        setError(etEmail)
                        showError(
                            tvEmailError,
                            "이미 가입된 이메일입니다."
                        )
                    }
                } else {
                    checkedEmail = null
                    isEmailValid = false

                    setInputEditingState(etEmail)
                    hideError(tvEmailError)

                    Log.w(
                        "SignupActivity",
                        "Email check failed: HTTP ${response.code()}"
                    )
                }

                updateButtonState()
            }

            override fun onFailure(call: Call<Boolean>, t: Throwable) {
                if (call.isCanceled ||
                    version != emailCheckVersion ||
                    isFinishing || isDestroyed
                ) {
                    return
                }

                isEmailCheckPending = false
                emailCheckCall = null
                checkedEmail = null
                isEmailValid = false

                setInputEditingState(etEmail)
                hideError(tvEmailError)
                updateButtonState()

                Log.e("SignupActivity", "Email check request failed", t)
            }
        })
    }

    private fun cancelEmailCheck() {
        emailCheckVersion++

        emailCheckRunnable?.let {
            emailCheckHandler.removeCallbacks(it)
        }

        emailCheckRunnable = null

        emailCheckCall?.cancel()
        emailCheckCall = null

        isEmailCheckPending = false
    }

    private fun signup() {
        val email = etEmail.text.toString().trim()

        if (!isEmailValid || checkedEmail != email) {
            return
        }

        val request = SignupRequest(
            email = email,
            password = etPassword.text.toString(),
            passwordConfirm = etPasswordCheck.text.toString(),
            name = etName.text.toString().trim()
        )

        isSigningUp = true
        updateButtonState()

        val call = RetrofitClient.authApi.signup(request)
        signupCall = call

        call.enqueue(object : Callback<JsonObject> {

            override fun onResponse(
                call: Call<JsonObject>,
                response: Response<JsonObject>
            ) {
                if (isFinishing || isDestroyed) {
                    return
                }

                signupCall = null
                isSigningUp = false

                if (response.isSuccessful) {
                    startActivity(
                        Intent(
                            this@SignupActivity,
                            SignupSuccessActivity::class.java
                        )
                    )
                    finish()
                    return
                }

                if (response.code() == 409) {
                    val errorCode = try {
                        val errorBody = response.errorBody()?.string()
                        JSONObject(errorBody ?: "{}").optString("code")
                    } catch (e: Exception) {
                        Log.e(
                            "SignupActivity",
                            "Failed to parse signup error",
                            e
                        )
                        ""
                    }

                    when (errorCode) {
                        "USER_ALREADY_EXISTS" -> {
                            if (etEmail.text.toString().trim() == email) {
                                cancelEmailCheck()
                                checkedEmail = email
                                isEmailValid = false

                                setError(etEmail)
                                showError(
                                    tvEmailError,
                                    "이미 가입된 이메일입니다."
                                )
                            }
                        }

                        "USERNAME_ALREADY_EXIST" -> {
                            Log.w(
                                "SignupActivity",
                                "Signup failed: duplicate name"
                            )
                        }

                        else -> {
                            Log.w(
                                "SignupActivity",
                                "Signup conflict: unknown error code"
                            )
                        }
                    }
                } else {
                    Log.w(
                        "SignupActivity",
                        "Signup failed: HTTP ${response.code()}"
                    )
                }

                updateButtonState()
            }

            override fun onFailure(call: Call<JsonObject>, t: Throwable) {
                if (call.isCanceled || isFinishing || isDestroyed) {
                    return
                }

                signupCall = null
                isSigningUp = false
                updateButtonState()

                Log.e("SignupActivity", "Signup request failed", t)
            }
        })
    }

    private fun checkPassword() {
        val password = etPassword.text.toString()

        val hasLetter = password.any {
            it in 'a'..'z' || it in 'A'..'Z'
        }
        val hasDigit = password.any { it.isDigit() }

        when {
            password.isEmpty() -> {
                isPasswordValid = false
                setDefault(etPassword)
                hideError(tvPasswordError)
            }

            password.length >= 8 && hasLetter && hasDigit -> {
                isPasswordValid = true
                setSuccess(etPassword)
                hideError(tvPasswordError)
            }

            else -> {
                isPasswordValid = false
                setError(etPassword)
                showError(
                    tvPasswordError,
                    "영문, 숫자 포함 8자리 이상 입력해 주세요."
                )
            }
        }

        updateButtonState()
    }

    private fun checkPasswordConfirm() {
        val password = etPassword.text.toString()
        val passwordCheck = etPasswordCheck.text.toString()

        when {
            passwordCheck.isEmpty() -> {
                isPasswordCheckValid = false
                setDefault(etPasswordCheck)
                hideError(tvPasswordCheckError)
            }

            isPasswordValid && password == passwordCheck -> {
                isPasswordCheckValid = true
                setSuccess(etPasswordCheck)
                hideError(tvPasswordCheckError)
            }

            else -> {
                isPasswordCheckValid = false
                setError(etPasswordCheck)
                showError(
                    tvPasswordCheckError,
                    "올바르지 않습니다."
                )
            }
        }

        updateButtonState()
    }

    private fun checkName() {
        isNameValid = etName.text.toString().trim().isNotEmpty()

        if (isNameValid) {
            setSuccess(etName)
        } else {
            setDefault(etName)
        }

        updateButtonState()
    }

    private fun updateButtonState() {
        val enabled =
            isEmailValid &&
                    isPasswordValid &&
                    isPasswordCheckValid &&
                    isNameValid &&
                    !isEmailCheckPending &&
                    !isSigningUp

        btnSignupComplete.isEnabled = enabled

        if (enabled) {
            btnSignupComplete.setBackgroundResource(
                R.drawable.bg_button_enabled
            )
            btnSignupComplete.setTextColor(
                ContextCompat.getColor(this, R.color.white)
            )
        } else {
            btnSignupComplete.setBackgroundResource(
                R.drawable.bg_login_disabled
            )
            btnSignupComplete.setTextColor(
                ContextCompat.getColor(this, R.color.gray_40)
            )
        }
    }

    private fun setDefault(editText: EditText) {
        editText.setBackgroundResource(R.drawable.bg_input_default)
    }

    private fun setSelected(editText: EditText) {
        editText.setBackgroundResource(R.drawable.bg_input_selected)
    }

    private fun setSuccess(editText: EditText) {
        editText.setBackgroundResource(R.drawable.bg_input_success)
    }

    private fun setError(editText: EditText) {
        editText.setBackgroundResource(R.drawable.bg_input_error)
    }

    private fun setInputEditingState(editText: EditText) {
        if (editText.hasFocus()) {
            setSelected(editText)
        } else {
            setDefault(editText)
        }
    }

    private fun showError(textView: TextView, message: String) {
        textView.text = message
        textView.visibility = View.VISIBLE
    }

    private fun hideError(textView: TextView) {
        textView.visibility = View.GONE
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        currentFocus?.let { view ->
            if (ev.action == MotionEvent.ACTION_DOWN && view is EditText) {
                val outRect = Rect()
                view.getGlobalVisibleRect(outRect)

                if (!outRect.contains(ev.rawX.toInt(), ev.rawY.toInt())) {
                    view.clearFocus()

                    val imm = getSystemService(
                        INPUT_METHOD_SERVICE
                    ) as InputMethodManager

                    imm.hideSoftInputFromWindow(view.windowToken, 0)
                }
            }
        }

        return super.dispatchTouchEvent(ev)
    }

    private fun simpleWatcher(afterChanged: () -> Unit): TextWatcher {
        return object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {}

            override fun afterTextChanged(s: Editable?) {
                afterChanged()
            }
        }
    }

    override fun onDestroy() {
        cancelEmailCheck()
        signupCall?.cancel()
        signupCall = null
        super.onDestroy()
    }
}
