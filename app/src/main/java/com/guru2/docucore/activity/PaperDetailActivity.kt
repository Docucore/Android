package com.guru2.docucore.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.guru2.docucore.R
import com.guru2.docucore.databinding.ActivityPaperDetailBinding
import com.guru2.docucore.dto.PaperSectionResponse
import com.guru2.docucore.network.RetrofitClient
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class PaperDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaperDetailBinding

    private var isEnglishAbstractOpen = false
    private var isMenuOpen = false
    private var menuAnimator: ValueAnimator? = null

    private var sectionsCall: Call<List<PaperSectionResponse>>? = null

    private val paperId: Int by lazy {
        intent.getIntExtra("paperId", 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityPaperDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupInsets()
        setupPaperData()
        setupBackButton()
        setupEnglishAbstractToggle()
        setupAiSummaryButton()
        setupViewPaperButton()
        setupMenu()
        loadAbstract()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (
            event.action == MotionEvent.ACTION_DOWN &&
            isMenuOpen &&
            menuAnimator?.isRunning != true &&
            !isTouchInsideMenu(event)
        ) {
            closeMenu()
        }

        return super.dispatchTouchEvent(event)
    }

    private fun isTouchInsideMenu(event: MotionEvent): Boolean {
        val location = IntArray(2)
        binding.layoutTabMenu.getLocationOnScreen(location)

        val left = location[0].toFloat()
        val top = location[1].toFloat()
        val right = left + binding.layoutTabMenu.width
        val bottom = top + binding.layoutTabMenu.height

        return event.rawX >= left &&
                event.rawX <= right &&
                event.rawY >= top &&
                event.rawY <= bottom
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars =
                insets.getInsets(WindowInsetsCompat.Type.systemBars())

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

    private fun setupPaperData() {
        binding.tvCategory.text =
            intent.getStringExtra("category").orEmpty()

        binding.tvTitle.text =
            intent.getStringExtra("title").orEmpty()

        binding.tvTranslatedTitle.text =
            intent.getStringExtra("translatedTitle").orEmpty()

        binding.tvPublishDate.text =
            intent.getStringExtra("updateDate").orEmpty()

        binding.tvAuthor.text =
            intent.getStringExtra("author").orEmpty()

        binding.tvAbstractKo.text = ""
        binding.tvAbstractEn.text = ""
    }

    private fun loadAbstract() {
        if (paperId <= 0) {
            Log.e("DocuCoreDetail", "paperId가 없습니다.")
            showAbstractUnavailable()
            return
        }

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrBlank()) {
            Log.e("DocuCoreDetail", "로그인 토큰이 없습니다.")
            showAbstractUnavailable()
            return
        }

        sectionsCall = RetrofitClient.paperApi.getPaperSections(
            authorization = "Bearer $token",
            paperId = paperId
        )

        sectionsCall?.enqueue(
            object : Callback<List<PaperSectionResponse>> {

                override fun onResponse(
                    call: Call<List<PaperSectionResponse>>,
                    response: Response<List<PaperSectionResponse>>
                ) {
                    if (isFinishing || isDestroyed) return

                    if (!response.isSuccessful) {
                        Log.e(
                            "DocuCoreDetail",
                            "섹션 조회 실패: HTTP ${response.code()}"
                        )
                        showAbstractUnavailable()
                        return
                    }

                    val sections = response.body().orEmpty()

                    sections.forEach { section ->
                        Log.d(
                            "DocuCoreDetail",
                            "sectionType=${section.sectionType}, " +
                                    "sectionTitle=${section.sectionTitle}, " +
                                    "sectionOrder=${section.sectionOrder}"
                        )
                    }

                    val abstractSection = sections.firstOrNull { section ->
                        val type = section.sectionType.orEmpty()
                        val title = section.sectionTitle.orEmpty()

                        type.equals("ABSTRACT", ignoreCase = true) ||
                                title.equals("Abstract", ignoreCase = true) ||
                                title.equals("초록", ignoreCase = true)
                    }

                    if (abstractSection == null) {
                        Log.d(
                            "DocuCoreDetail",
                            "초록에 해당하는 섹션을 찾지 못했습니다."
                        )
                        showAbstractUnavailable()
                        return
                    }

                    val englishAbstract =
                        abstractSection.content.orEmpty().trim()

                    val koreanAbstract =
                        abstractSection.contentKo.orEmpty().trim()

                    binding.tvAbstractEn.text =
                        englishAbstract.ifEmpty {
                            "영어 초록이 제공되지 않았습니다."
                        }.let(::normalizeAbstractText)

                    binding.tvAbstractKo.text =
                        koreanAbstract.ifEmpty {
                            "한글 초록이 제공되지 않았습니다."
                        }

                    Log.d(
                        "DocuCoreDetail",
                        "초록 조회 완료: paperId=$paperId"
                    )
                }

                override fun onFailure(
                    call: Call<List<PaperSectionResponse>>,
                    t: Throwable
                ) {
                    if (call.isCanceled || isFinishing || isDestroyed) return

                    Log.e(
                        "DocuCoreDetail",
                        "초록 조회 오류",
                        t
                    )

                    showAbstractUnavailable()
                }
            }
        )
    }

    private fun normalizeAbstractText(value: String): String {
        val source = value.replace("\r\n", "\n").replace('\r', '\n')
        val mathPattern = Regex("""(?s)(\$\$.*?\$\$|\\\[.*?\\\]|\\\(.*?\\\))""")
        val result = StringBuilder()
        var cursor = 0

        fun appendProse(text: String) {
            val normalized = text
                .replace(Regex("""[ \t]*\n[ \t]*\n+[ \t]*"""), "\n\n")
                .replace(Regex("""(?<!\n)\n(?!\n)"""), " ")
                .replace(Regex("""[ \t]{2,}"""), " ")
            result.append(normalized)
        }

        mathPattern.findAll(source).forEach { match ->
            appendProse(source.substring(cursor, match.range.first))
            result.append(match.value)
            cursor = match.range.last + 1
        }
        appendProse(source.substring(cursor))
        return result.toString().trim()
    }

    private fun showAbstractUnavailable() {
        binding.tvAbstractKo.text =
            "초록을 불러오지 못했습니다."

        binding.tvAbstractEn.text =
            "영어 초록을 불러오지 못했습니다."
    }

    private fun setupBackButton() {
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun setupEnglishAbstractToggle() {
        isEnglishAbstractOpen = false

        binding.tvAbstractEn.visibility = View.GONE

        binding.ivEnglishChevron.setImageResource(
            R.drawable.chevron_down
        )

        binding.ivEnglishChevron.contentDescription =
            "영어 초록 열기"

        binding.layoutEnglishToggle.setOnClickListener {
            isEnglishAbstractOpen = !isEnglishAbstractOpen

            if (isEnglishAbstractOpen) {
                binding.tvAbstractEn.visibility = View.VISIBLE

                binding.ivEnglishChevron.setImageResource(
                    R.drawable.chevron_up
                )

                binding.ivEnglishChevron.contentDescription =
                    "영어 초록 닫기"
            } else {
                binding.tvAbstractEn.visibility = View.GONE

                binding.ivEnglishChevron.setImageResource(
                    R.drawable.chevron_down
                )

                binding.ivEnglishChevron.contentDescription =
                    "영어 초록 열기"
            }
        }
    }

    private fun setupAiSummaryButton() {
        binding.btnAiSummary.setOnClickListener {
            val next = Intent(
                this,
                PaperAiSummaryActivity::class.java
            ).apply {
                putExtra("paperId", paperId)

                putExtra(
                    "category",
                    binding.tvCategory.text.toString()
                )

                putExtra(
                    "title",
                    binding.tvTitle.text.toString()
                )

                putExtra(
                    "translatedTitle",
                    binding.tvTranslatedTitle.text.toString()
                )

                putExtra(
                    "updateDate",
                    binding.tvPublishDate.text.toString()
                )

                putExtra(
                    "author",
                    binding.tvAuthor.text.toString()
                )
            }

            startActivity(next)
        }
    }

    private fun setupViewPaperButton() {
        binding.btnViewPaper.setOnClickListener {
            val next = Intent(
                this,
                PaperViewerActivity::class.java
            ).apply {
                putExtra("paperId", paperId)

                putExtra(
                    "title",
                    binding.tvTitle.text.toString()
                )

                putExtra(
                    "translatedTitle",
                    binding.tvTranslatedTitle.text.toString()
                )

                putExtra(
                    "author",
                    binding.tvAuthor.text.toString()
                )

            }

            startActivity(next)
        }
    }

    private fun setupMenu() {
        isMenuOpen = false

        binding.layoutMenuClosed.visibility = View.VISIBLE
        binding.layoutMenuOpen.visibility = View.GONE

        binding.layoutTabMenu.setCardBackgroundColor(
            ContextCompat.getColor(this, R.color.primary_50)
        )

        updateMenuWidth(dpToPx(68))

        binding.layoutMenuClosed.setOnClickListener {
            openMenu()
        }

        binding.navSearch.setOnClickListener {
            startActivity(
                Intent(this, PaperSearchActivity::class.java)
            )
        }

        binding.navLibrary.setOnClickListener {
            startActivity(
                Intent(this, LibraryActivity::class.java)
            )
        }

        binding.navProfile.setOnClickListener {
            startActivity(
                Intent(this, ProfileActivity::class.java)
            )
        }
    }

    private fun openMenu() {
        if (isMenuOpen || menuAnimator?.isRunning == true) return

        val openWidth = binding.layoutBottomArea.width

        if (openWidth <= 0) return

        isMenuOpen = true

        binding.layoutMenuClosed.visibility = View.GONE
        binding.layoutMenuOpen.visibility = View.VISIBLE

        binding.layoutTabMenu.setCardBackgroundColor(
            ContextCompat.getColor(this, R.color.white)
        )

        animateMenuWidth(
            fromPx = binding.layoutTabMenu.width,
            toPx = openWidth
        )
    }

    private fun closeMenu() {
        if (!isMenuOpen || menuAnimator?.isRunning == true) return

        isMenuOpen = false

        animateMenuWidth(
            fromPx = binding.layoutTabMenu.width,
            toPx = dpToPx(68)
        ) {
            if (!isMenuOpen) {
                binding.layoutMenuOpen.visibility = View.GONE
                binding.layoutMenuClosed.visibility = View.VISIBLE

                binding.layoutTabMenu.setCardBackgroundColor(
                    ContextCompat.getColor(this, R.color.primary_50)
                )
            }
        }
    }

    private fun updateMenuWidth(width: Int) {
        val menuParams = binding.layoutTabMenu.layoutParams

        menuParams.width = width

        binding.layoutTabMenu.layoutParams = menuParams

        val shadowParams = binding.gnbShadow.layoutParams

        shadowParams.width = width + dpToPx(56)

        binding.gnbShadow.layoutParams = shadowParams
    }

    private fun animateMenuWidth(
        fromPx: Int,
        toPx: Int,
        onEnd: (() -> Unit)? = null
    ) {
        menuAnimator?.cancel()

        menuAnimator = ValueAnimator.ofInt(fromPx, toPx).apply {
            duration = 300L

            addUpdateListener { animator ->
                updateMenuWidth(
                    animator.animatedValue as Int
                )
            }

            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        onEnd?.invoke()
                    }

                    if (menuAnimator === animation) {
                        menuAnimator = null
                    }
                }
            })

            start()
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        sectionsCall?.cancel()
        menuAnimator?.cancel()

        super.onDestroy()
    }
}