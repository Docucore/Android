package com.guru2.docucore.activity

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.guru2.docucore.R
import com.guru2.docucore.databinding.ActivityProfileBinding
import com.guru2.docucore.dto.ProfileResponse
import com.guru2.docucore.network.RetrofitClient
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding

    private var isEditingName = false
    private var savedName = ""
    private var profileCall: Call<ProfileResponse>? = null

    private var isRenaming = false
    private var renameCall: Call<ResponseBody>? = null

    private var deleteAccountCall: Call<ResponseBody>? = null
    private var isDeletingAccount = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupSystemBars()
        setupProfile()
        loadProfile()
        setupActions()
        setupNavigation()
    }

    private fun loadProfile() {
        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrEmpty()) return

        profileCall = RetrofitClient.authApi.getProfile("Bearer $token")

        profileCall?.enqueue(object : Callback<ProfileResponse> {

            override fun onResponse(
                call: Call<ProfileResponse>,
                response: Response<ProfileResponse>
            ) {
                if (isFinishing || isDestroyed) return

                if (response.isSuccessful) {
                    val profile = response.body() ?: return

                    savedName = profile.name

                    if (!isEditingName) {
                        binding.etProfileName.setText(savedName)
                    }

                    binding.tvProfileEmail.text = profile.email
                }
            }

            override fun onFailure(
                call: Call<ProfileResponse>,
                t: Throwable
            ) {
                if (call.isCanceled || isFinishing || isDestroyed) return
            }
        })
    }

    private fun setupSystemBars() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun setupProfile() {
        binding.etProfileName.setText(savedName)
        binding.etProfileName.isFocusable = false
        binding.etProfileName.isFocusableInTouchMode = false
        binding.etProfileName.isCursorVisible = false

        binding.etProfileName.addTextChangedListener(
            object : TextWatcher {

                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {
                }

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {
                    if (isEditingName) {
                        updateEditButtonState()
                    }
                }

                override fun afterTextChanged(s: Editable?) {
                }
            }
        )

        binding.btnEditName.setOnClickListener {
            if (isRenaming) return@setOnClickListener

            if (!isEditingName) {
                startNameEditing()
            } else if (hasNameChanged()) {
                renameProfile()
            }
        }
    }

    private fun startNameEditing() {
        isEditingName = true

        binding.etProfileName.isFocusable = true
        binding.etProfileName.isFocusableInTouchMode = true
        binding.etProfileName.isCursorVisible = true

        binding.etProfileName.setTextColor(
            ContextCompat.getColor(this, R.color.gray_30)
        )

        binding.etProfileName.requestFocus()
        binding.etProfileName.setSelection(
            binding.etProfileName.text.length
        )

        binding.btnEditName.text = "수정 완료"

        updateEditButtonState()

        val inputMethodManager =
            getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager

        inputMethodManager.showSoftInput(
            binding.etProfileName,
            InputMethodManager.SHOW_IMPLICIT
        )
    }

    private fun updateEditButtonState() {
        val changed = hasNameChanged()

        binding.btnEditName.isEnabled = changed && !isRenaming

        if (changed && !isRenaming) {
            binding.btnEditName.setBackgroundResource(
                R.drawable.bg_profile_edit_enabled
            )

            binding.btnEditName.setTextColor(
                ContextCompat.getColor(this, R.color.white)
            )
        } else {
            binding.btnEditName.setBackgroundResource(
                R.drawable.bg_profile_edit_disabled
            )

            binding.btnEditName.setTextColor(
                ContextCompat.getColor(this, R.color.gray_30)
            )
        }
    }

    private fun hasNameChanged(): Boolean {
        val currentName =
            binding.etProfileName.text.toString().trim()

        return currentName.isNotEmpty() &&
                currentName != savedName
    }

    private fun renameProfile() {
        val newName =
            binding.etProfileName.text.toString().trim()

        if (newName.isEmpty() || newName == savedName || isRenaming) {
            return
        }

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrEmpty()) {
            return
        }

        isRenaming = true
        updateEditButtonState()

        renameCall = RetrofitClient.authApi.rename(
            authorization = "Bearer $token",
            newName = newName
        )

        renameCall?.enqueue(object : Callback<ResponseBody> {

            override fun onResponse(
                call: Call<ResponseBody>,
                response: Response<ResponseBody>
            ) {
                if (isFinishing || isDestroyed) return

                isRenaming = false

                if (response.isSuccessful) {
                    completeNameEditing(newName)
                } else {
                    updateEditButtonState()
                }

                response.body()?.close()
                response.errorBody()?.close()
            }

            override fun onFailure(
                call: Call<ResponseBody>,
                t: Throwable
            ) {
                if (call.isCanceled || isFinishing || isDestroyed) return

                isRenaming = false
                updateEditButtonState()
            }
        })
    }

    private fun completeNameEditing(newName: String) {
        savedName = newName
        isEditingName = false

        binding.etProfileName.setText(savedName)

        binding.etProfileName.isFocusable = false
        binding.etProfileName.isFocusableInTouchMode = false
        binding.etProfileName.isCursorVisible = false

        binding.etProfileName.setTextColor(
            ContextCompat.getColor(this, R.color.primary_50)
        )

        binding.btnEditName.isEnabled = true
        binding.btnEditName.text = "이름 수정"

        binding.btnEditName.setBackgroundResource(
            R.drawable.bg_profile_edit_default
        )

        binding.btnEditName.setTextColor(
            ContextCompat.getColor(this, R.color.gray_95)
        )

        binding.etProfileName.clearFocus()

        val inputMethodManager =
            getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager

        inputMethodManager.hideSoftInputFromWindow(
            binding.etProfileName.windowToken,
            0
        )
    }

    private fun setupActions() {
        binding.btnLogout.setOnClickListener {
            showActionDialog(ActionType.LOGOUT)
        }

        binding.btnDeleteAccount.setOnClickListener {
            showActionDialog(ActionType.DELETE_ACCOUNT)
        }
    }

    private fun showActionDialog(type: ActionType) {
        val dialog = Dialog(this)

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_profile)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        val tvGuide =
            dialog.findViewById<TextView>(R.id.tvDialogGuide)

        val tvTitle =
            dialog.findViewById<TextView>(R.id.tvDialogTitle)

        val btnClose =
            dialog.findViewById<ImageView>(R.id.btnDialogClose)

        val btnCancel =
            dialog.findViewById<TextView>(R.id.btnDialogCancel)

        val btnConfirm =
            dialog.findViewById<TextView>(R.id.btnDialogConfirm)

        when (type) {
            ActionType.LOGOUT -> {
                tvGuide.text = "로그아웃 안내"
                tvTitle.text = "로그아웃 할까요?"
                btnConfirm.text = "로그아웃"
            }

            ActionType.DELETE_ACCOUNT -> {
                tvGuide.text = "회원탈퇴 안내"
                tvTitle.text = "회원탈퇴 할까요?"
                btnConfirm.text = "회원탈퇴"
            }
        }

        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnConfirm.setOnClickListener {
            dialog.dismiss()

            when (type) {
                ActionType.LOGOUT -> logout()
                ActionType.DELETE_ACCOUNT -> deleteAccount()
            }
        }

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.4f)
            setGravity(Gravity.CENTER)
        }

        dialog.show()
    }

    private fun logout() {
        getSharedPreferences("auth", MODE_PRIVATE)
            .edit()
            .remove("access_token")
            .apply()

        moveToLogin()
    }

    private fun deleteAccount() {
        if (isDeletingAccount) return

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrEmpty()) return

        isDeletingAccount = true

        deleteAccountCall = RetrofitClient.authApi.deleteAccount(
            authorization = "Bearer $token"
        )

        deleteAccountCall?.enqueue(object : Callback<ResponseBody> {

            override fun onResponse(
                call: Call<ResponseBody>,
                response: Response<ResponseBody>
            ) {
                response.body()?.close()
                response.errorBody()?.close()

                if (isFinishing || isDestroyed) return

                isDeletingAccount = false

                if (response.isSuccessful) {
                    getSharedPreferences("auth", MODE_PRIVATE)
                        .edit()
                        .remove("access_token")
                        .apply()

                    moveToLogin()
                }
            }

            override fun onFailure(
                call: Call<ResponseBody>,
                t: Throwable
            ) {
                if (call.isCanceled || isFinishing || isDestroyed) return

                isDeletingAccount = false
            }
        })
    }

    private fun moveToLogin() {
        val intent =
            Intent(this, LoginMainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
            }

        startActivity(intent)
        finish()
    }

    private fun setupNavigation() {
        binding.navLibrary.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    LibraryActivity::class.java
                )
            )
        }

        binding.navSearch.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    PaperSearchActivity::class.java
                )
            )
        }

        binding.navProfile.setOnClickListener {
        }
    }

    override fun onDestroy() {
        profileCall?.cancel()
        renameCall?.cancel()
        deleteAccountCall?.cancel()
        super.onDestroy()
    }

    private enum class ActionType {
        LOGOUT,
        DELETE_ACCOUNT
    }
}