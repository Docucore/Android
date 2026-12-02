package com.guru2.docucore.activity

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.guru2.docucore.activity.LibraryActivity
import com.guru2.docucore.activity.PaperSearchResultActivity
import com.guru2.docucore.activity.ProfileActivity
import com.guru2.docucore.R
import com.guru2.docucore.applyAppGradientBackground
import java.time.Duration

class PaperSearchActivity : AppCompatActivity() {

    private val keywords = listOf(
        "천체물리학",
        "일반상대성이론 및 양자우주론",
        "양자물리학",
        "메조/나노 물리학",
        "재료과학",
        "통계역학",
        "강상관 전자계",
        "계산기하학",
        "고에너지 물리 실험",
        "격자 고에너지 물리",
        "고에너지 물리 현상론",
        "고에너지 물리 이론",
        "대수기하학",
        "대수위상수학",
        "고전해석학",
        "조합론",
        "함수해석학",
        "수치해석",
        "정수론",
        "연산자 대수",
        "확률론",
        "환과 대수",
        "패턴 형성 및 솔리톤",
        "핵물리 이론",
        "화학 물리",
        "계산 물리",
        "일반 물리",
        "광학",
        "세포 행동",
        "분자 네트워크",
        "개체군 및 진화",
        "정량적 방법론"
    )

    private val handler = Handler(Looper.getMainLooper())

    private lateinit var layoutTabMenu: View
    private lateinit var gnbShadow: View

    private var loadingAnimator: ObjectAnimator? = null

    private var isTabMenuHidden = false

    private var shouldAutoReturn = false

    private val hideTabMenuRunnable = Runnable {
        shouldAutoReturn = false
        hideTabMenu(autoReturn = false)
    }

    private val showTabMenuRunnable = Runnable {
        if (isTabMenuHidden && shouldAutoReturn) {
            showTabMenu()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_paper_search)

        applyAppGradientBackground()

        val rootLayout = findViewById<View>(R.id.rootLayout)

        layoutTabMenu = findViewById(R.id.layoutTabMenu)
        gnbShadow = findViewById(R.id.gnbShadow)

        val navLibrary = findViewById<View>(R.id.navLibrary)
        val navSearch = findViewById<View>(R.id.navSearch)
        val navProfile = findViewById<View>(R.id.navProfile)

        val etSearch = findViewById<EditText>(R.id.etSearch)
        val btnSearch = findViewById<ImageButton>(R.id.btnSearch)

        val layoutLoading = findViewById<View>(R.id.layoutLoading)
        val imgLoading = findViewById<ImageView>(R.id.imgLoading)

        val chipKeyword1 = findViewById<TextView>(R.id.chipKeyword1)
        val chipKeyword2 = findViewById<TextView>(R.id.chipKeyword2)
        val chipKeyword3 = findViewById<TextView>(R.id.chipKeyword3)

        rootLayout.requestFocus()
        etSearch.clearFocus()

        val randomKeywords = keywords.shuffled().take(3)

        chipKeyword1.text = randomKeywords[0]
        chipKeyword2.text = randomKeywords[1]
        chipKeyword3.text = randomKeywords[2]

        layoutTabMenu.translationY = 0f
        layoutTabMenu.alpha = 1f
        layoutTabMenu.visibility = View.VISIBLE

        gnbShadow.translationY = 0f
        gnbShadow.alpha = 1f
        gnbShadow.visibility = View.VISIBLE

        isTabMenuHidden = false


        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { view, insets ->

            val systemBars =
                insets.getInsets(WindowInsetsCompat.Type.systemBars())

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            view.requestLayout()

            insets
        }

        ViewCompat.requestApplyInsets(rootLayout)


        rootLayout.post {
            layoutTabMenu.translationY = 0f
            layoutTabMenu.visibility = View.VISIBLE
            layoutTabMenu.alpha = 1f

            gnbShadow.translationY = 0f
            gnbShadow.visibility = View.VISIBLE
            gnbShadow.alpha = 1f

            isTabMenuHidden = false
            shouldAutoReturn = false

            startHideTimer()
        }

        chipKeyword1.setOnClickListener {
            setKeyword(
                etSearch,
                chipKeyword1.text.toString()
            )
        }

        chipKeyword2.setOnClickListener {
            setKeyword(
                etSearch,
                chipKeyword2.text.toString()
            )
        }

        chipKeyword3.setOnClickListener {
            setKeyword(
                etSearch,
                chipKeyword3.text.toString()
            )
        }

        etSearch.setOnTouchListener { view, event ->

            when (event.action) {

                MotionEvent.ACTION_DOWN -> {

                    handler.removeCallbacks(showTabMenuRunnable)

                    shouldAutoReturn = true

                    if (!isTabMenuHidden) {
                        hideTabMenu(autoReturn = true)
                    } else {
                        startShowTimer()
                    }

                    if (
                        view.canScrollVertically(1) ||
                        view.canScrollVertically(-1)
                    ) {
                        view.parent.requestDisallowInterceptTouchEvent(true)
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    if (
                        view.canScrollVertically(1) ||
                        view.canScrollVertically(-1)
                    ) {
                        view.parent.requestDisallowInterceptTouchEvent(true)
                    }
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    view.parent.requestDisallowInterceptTouchEvent(false)
                }
            }

            false
        }

        btnSearch.setOnClickListener {

            val keyword = etSearch.text.toString().trim()

            if (keyword.isEmpty()) {
                return@setOnClickListener
            }

            layoutLoading.visibility = View.VISIBLE
            startLoadingAnimation(imgLoading)

            handler.postDelayed({

                stopLoadingAnimation()
                layoutLoading.visibility = View.GONE

                val intent = Intent(
                    this,
                    PaperSearchResultActivity::class.java
                )

                intent.putExtra(
                    "query",
                    keyword
                )

                startActivity(intent)

            }, 1500)
        }

        navLibrary.setOnTouchListener { _, event ->

            if (event.action == MotionEvent.ACTION_DOWN) {
                resetHideTimer()
            }

            false
        }

        navSearch.setOnTouchListener { _, event ->

            if (event.action == MotionEvent.ACTION_DOWN) {
                resetHideTimer()
            }

            false
        }

        navProfile.setOnTouchListener { _, event ->

            if (event.action == MotionEvent.ACTION_DOWN) {
                resetHideTimer()
            }

            false
        }

        navLibrary.setOnClickListener {
            resetHideTimer()

            startActivity(
                Intent(
                    this,
                    LibraryActivity::class.java
                )
            )
        }

        navSearch.setOnClickListener {
            resetHideTimer()
        }

        navProfile.setOnClickListener {
            resetHideTimer()

            startActivity(
                Intent(
                    this,
                    ProfileActivity::class.java
                )
            )
        }
    }

    private fun setKeyword(
        editText: EditText,
        keyword: String
    ) {
        editText.setText(keyword)
        editText.setSelection(keyword.length)
    }

    private fun startHideTimer() {
        handler.removeCallbacks(hideTabMenuRunnable)

        if (!isTabMenuHidden) {
            handler.postDelayed(
                hideTabMenuRunnable,
                5000
            )
        }
    }

    private fun resetHideTimer() {

        if (!isTabMenuHidden) {

            shouldAutoReturn = false

            handler.removeCallbacks(showTabMenuRunnable)

            startHideTimer()
        }
    }

    private fun startShowTimer() {

        handler.removeCallbacks(showTabMenuRunnable)

        if (
            isTabMenuHidden &&
            shouldAutoReturn
        ) {
            handler.postDelayed(
                showTabMenuRunnable,
                3000
            )
        }
    }

    private fun hideTabMenu(
        autoReturn: Boolean
    ) {
        handler.removeCallbacks(hideTabMenuRunnable)
        handler.removeCallbacks(showTabMenuRunnable)

        shouldAutoReturn = autoReturn

        if (isTabMenuHidden) {

            if (shouldAutoReturn) {
                startShowTimer()
            }

            return
        }

        isTabMenuHidden = true

        layoutTabMenu.animate().cancel()
        gnbShadow.animate().cancel()

        val translation =
            maxOf(
                layoutTabMenu.height,
                gnbShadow.height
            ).toFloat() + dpToPx(30)

        layoutTabMenu.animate()
            .translationY(translation)
            .setDuration(300)
            .withEndAction {

                if (shouldAutoReturn) {
                    startShowTimer()
                }
            }
            .start()

        gnbShadow.animate()
            .translationY(translation)
            .setDuration(300)
            .start()
    }

    private fun showTabMenu() {

        if (!isTabMenuHidden) {
            return
        }

        handler.removeCallbacks(showTabMenuRunnable)

        layoutTabMenu.animate().cancel()
        gnbShadow.animate().cancel()

        layoutTabMenu.visibility = View.VISIBLE
        gnbShadow.visibility = View.VISIBLE

        layoutTabMenu.animate()
            .translationY(0f)
            .setDuration(300)
            .withEndAction {

                isTabMenuHidden = false
                shouldAutoReturn = false

                startHideTimer()
            }
            .start()

        gnbShadow.animate()
            .translationY(0f)
            .setDuration(300)
            .start()
    }

    private fun dpToPx(dp: Int): Float {
        return dp * resources.displayMetrics.density
    }

    private fun startLoadingAnimation(
        imageView: ImageView
    ) {

        loadingAnimator?.cancel()

        loadingAnimator = ObjectAnimator.ofFloat(
            imageView,
            View.ROTATION,
            0f,
            360f
        ).apply {

            duration = 1000
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun stopLoadingAnimation() {
        loadingAnimator?.cancel()
        loadingAnimator = null
    }

    override fun onDestroy() {

        handler.removeCallbacks(
            hideTabMenuRunnable
        )

        handler.removeCallbacks(
            showTabMenuRunnable
        )

        stopLoadingAnimation()

        super.onDestroy()
    }
}