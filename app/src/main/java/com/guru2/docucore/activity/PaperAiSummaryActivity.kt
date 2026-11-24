package com.guru2.docucore.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.guru2.docucore.adapter.PaperResultAdapter
import com.guru2.docucore.dto.RecommendedPaperResponse
import com.guru2.docucore.model.PaperResult
import com.guru2.docucore.network.RetrofitClient
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.guru2.docucore.BuildConfig
import com.guru2.docucore.R
import com.guru2.docucore.databinding.ActivityPaperAiSummaryBinding
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import java.text.BreakIterator
import java.util.Locale

class PaperAiSummaryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaperAiSummaryBinding

    private var isMenuOpen = false
    private var menuAnimator: ValueAnimator? = null

    private var sectionsCall: Call<JsonArray>? = null
    private var recommendedCall: Call<List<RecommendedPaperResponse>>? = null
    private val saveCalls = mutableListOf<Call<Boolean>>()
    private val recommendedPapers = mutableListOf<PaperResult>()
    private var recommendedAdapter: PaperResultAdapter? = null

    private val mathViews = mutableListOf<WebView>()

    private val paperId: Int by lazy {
        intent.getIntExtra("paperId", 0)
    }

    private interface SectionsApi {

        @GET("papers/{paperId}/sections")
        fun getSections(
            @Header("Authorization") authorization: String,
            @Path("paperId") paperId: Int
        ): Call<JsonArray>
    }

    private val sectionsApi: SectionsApi by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SectionsApi::class.java)
    }

    data class SummarySection(
        val title: String,
        val sentences: List<String>
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityPaperAiSummaryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupInsets()
        setupBackButton()
        setupSummary()
        setupRelatedPapers()
        setupMenu()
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

    private fun setupBackButton() {
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun setupSummary() {
        clearSummaryViews()

        if (paperId <= 0) {
            showSummaryMessage("논문 정보를 확인할 수 없습니다.")
            return
        }

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrBlank()) {
            showSummaryMessage("로그인 정보가 없습니다.")
            return
        }

        sectionsCall = sectionsApi.getSections(
            authorization = "Bearer $token",
            paperId = paperId
        )

        sectionsCall?.enqueue(object : Callback<JsonArray> {

            override fun onResponse(
                call: Call<JsonArray>,
                response: Response<JsonArray>
            ) {
                if (isFinishing || isDestroyed) return

                if (!response.isSuccessful) {
                    Log.e(
                        "DocuCoreSummary",
                        "섹션 조회 실패: ${response.code()}"
                    )

                    showSummaryMessage(
                        "AI 요약을 불러오지 못했습니다."
                    )
                    return
                }

                val result = response.body()

                if (result == null) {
                    showSummaryMessage(
                        "표시할 AI 요약이 없습니다."
                    )
                    return
                }

                val sections = parseSummarySections(result)

                displaySummarySections(sections)
            }

            override fun onFailure(
                call: Call<JsonArray>,
                t: Throwable
            ) {
                if (
                    call.isCanceled ||
                    isFinishing ||
                    isDestroyed
                ) return

                Log.e(
                    "DocuCoreSummary",
                    "AI 요약 조회 오류",
                    t
                )

                showSummaryMessage(
                    "AI 요약을 불러오지 못했습니다."
                )
            }
        })
    }

    private fun parseSummarySections(
        response: JsonArray
    ): List<SummarySection> {

        val sections = mutableListOf<Pair<Int, SummarySection>>()

        response.forEach { element ->

            if (!element.isJsonObject) {
                return@forEach
            }

            val item = element.asJsonObject

            val sectionType =
                item.stringValue("sectionType")

            val sectionTitle =
                item.stringValue("sectionTitle")

            if (
                sectionType.equals("ABSTRACT", true) ||
                sectionTitle.equals("Abstract", true) ||
                sectionTitle.equals("초록", true)
            ) {
                return@forEach
            }

            val summaryObject = item.get("summary")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject

            if (summaryObject == null) {
                return@forEach
            }

            val summaryContent =
                summaryObject.stringValue("content").trim()

            if (summaryContent.isBlank()) {
                return@forEach
            }

            val sectionOrder = runCatching {
                item.get("sectionOrder")?.asInt
            }.getOrNull() ?: Int.MAX_VALUE

            val sentences = splitSummarySentences(
                summaryContent
            )

            if (sentences.isEmpty()) {
                return@forEach
            }

            sections.add(
                sectionOrder to SummarySection(
                    title = sectionTitle.ifBlank {
                        "제목 없음"
                    },
                    sentences = sentences
                )
            )
        }

        return sections
            .sortedBy { it.first }
            .map { it.second }
    }

    private fun JsonObject.stringValue(
        key: String
    ): String {
        val value = get(key) ?: return ""

        if (value.isJsonNull) return ""

        return runCatching {
            value.asString
        }.getOrDefault("")
    }

    private fun splitSummarySentences(
        content: String
    ): List<String> {

        val cleaned = content.trim()

        if (cleaned.isBlank()) {
            return emptyList()
        }

        val lines = cleaned.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val bulletLines = lines.filter {
            it.startsWith("•") ||
                    it.startsWith("- ") ||
                    it.startsWith("* ")
        }

        if (bulletLines.isNotEmpty()) {
            return bulletLines
                .map {
                    it.replace(
                        Regex("^[•*\\-]\\s*"),
                        ""
                    ).trim()
                }
                .filter { it.isNotBlank() }
                .take(5)
        }

        val iterator = BreakIterator.getSentenceInstance(
            Locale.ENGLISH
        )

        iterator.setText(cleaned)

        val sentences = mutableListOf<String>()

        var start = iterator.first()
        var end = iterator.next()

        while (end != BreakIterator.DONE) {

            val sentence = cleaned
                .substring(start, end)
                .trim()

            if (sentence.isNotBlank()) {
                sentences.add(sentence)
            }

            start = end
            end = iterator.next()
        }

        if (sentences.isEmpty()) {
            return listOf(cleaned)
        }

        return sentences.take(5)
    }

    private fun displaySummarySections(
        sections: List<SummarySection>
    ) {
        clearSummaryViews()

        if (sections.isEmpty()) {
            showSummaryMessage(
                "표시할 AI 요약이 없습니다."
            )
            return
        }

        sections.forEachIndexed { index, section ->

            addSummarySection(
                number = index + 1,
                section = section
            )

            if (index != sections.lastIndex) {
                addSectionDivider()
            }
        }
    }

    private fun clearSummaryViews() {
        mathViews.forEach { webView ->
            webView.stopLoading()
            webView.removeJavascriptInterface(
                "AndroidHeight"
            )
            webView.destroy()
        }

        mathViews.clear()

        binding.layoutSummarySections.removeAllViews()
    }

    private fun showSummaryMessage(
        message: String
    ) {
        clearSummaryViews()

        val messageView = TextView(this).apply {

            text = message

            setTextColor(
                ContextCompat.getColor(
                    context,
                    R.color.gray_90
                )
            )

            textSize = 14f

            typeface = ResourcesCompat.getFont(
                context,
                R.font.pretendard_regular
            )

            includeFontPadding = false
        }

        binding.layoutSummarySections.addView(
            messageView
        )
    }

    private fun addSummarySection(
        number: Int,
        section: SummarySection
    ) {

        val sectionLayout = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val titleRow = LinearLayout(this).apply {

            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val numberText = TextView(this).apply {

            text = "$number."

            setTextColor(
                ContextCompat.getColor(
                    context,
                    R.color.gray_95
                )
            )

            textSize = 18f

            typeface = ResourcesCompat.getFont(
                context,
                R.font.pretendard_bold
            )

            includeFontPadding = false
        }

        val titleText = TextView(this).apply {

            text = section.title

            setTextColor(
                ContextCompat.getColor(
                    context,
                    R.color.gray_95
                )
            )

            textSize = 18f

            typeface = ResourcesCompat.getFont(
                context,
                R.font.pretendard_bold
            )

            includeFontPadding = false

            letterSpacing = -0.055f

            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginStart = dpToPx(8)
            }
        }

        titleRow.addView(numberText)
        titleRow.addView(titleText)

        sectionLayout.addView(titleRow)

        section.sentences.take(5).forEach { sentence ->

            val bulletRow = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dpToPx(12)
                }
            }

            val bullet = View(this).apply {

                setBackgroundResource(
                    R.drawable.bg_summary_bullet
                )

                layoutParams = LinearLayout.LayoutParams(
                    dpToPx(4),
                    dpToPx(4)
                ).apply {
                    topMargin = dpToPx(8)
                }
            }

            val sentenceView: View =
                if (containsMath(sentence)) {
                    createMathView(sentence)
                } else {
                    createSentenceTextView(sentence)
                }

            sentenceView.layoutParams =
                LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                ).apply {
                    marginStart = dpToPx(6)
                }

            bulletRow.addView(bullet)
            bulletRow.addView(sentenceView)

            sectionLayout.addView(bulletRow)
        }

        binding.layoutSummarySections.addView(
            sectionLayout
        )
    }

    private fun createSentenceTextView(
        sentence: String
    ): TextView {

        return TextView(this).apply {

            text = sentence

            setTextColor(
                ContextCompat.getColor(
                    context,
                    R.color.gray_90
                )
            )

            textSize = 14f

            typeface = ResourcesCompat.getFont(
                context,
                R.font.pretendard_regular
            )

            includeFontPadding = false

            setLineSpacing(0f, 1.5f)
        }
    }

    private fun containsMath(
        text: String
    ): Boolean {

        return text.contains('$') ||
                text.contains("\\(") ||
                text.contains("\\[")
    }

    private fun createMathView(
        content: String
    ): WebView {

        val escapedContent = content
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("\n", "<br>")

        val html = """
            <!DOCTYPE html>
            <html lang="ko">
            <head>
                <meta charset="UTF-8">

                <meta
                    name="viewport"
                    content="width=device-width, initial-scale=1.0"
                >

                <script>
                    window.MathJax = {
                        tex: {
                            inlineMath: [
                                ['${'$'}', '${'$'}'],
                                ['\\(', '\\)']
                            ],
                            displayMath: [
                                ['${'$'}${'$'}', '${'$'}${'$'}'],
                                ['\\[', '\\]']
                            ]
                        },
                        startup: {
                            typeset: true
                        }
                    };
                </script>

                <script
                    async
                    src="https://cdn.jsdelivr.net/npm/mathjax@3/es5/tex-mml-chtml.js">
                </script>

                <style>
                    html, body {
                        margin: 0;
                        padding: 0;
                        height: auto;
                        min-height: 0;
                    }

                    body {
                        color: #333333;
                        font-size: 14px;
                        line-height: 1.5;
                        overflow-wrap: anywhere;
                    }

                    mjx-container {
                        max-width: 100%;
                        overflow-x: auto;
                        overflow-y: hidden;
                    }
                </style>

                <script>
                    function updateHeight() {
                        var content = document.getElementById('math-content');
                        if (content && window.AndroidHeight) {
                            var height = Math.ceil(
                                content.getBoundingClientRect().height
                            ) + 2;
                            AndroidHeight.setHeight(height);
                        }
                    }

                    window.addEventListener(
                        'load',
                        function() {
                            updateHeight();

                            var count = 0;

                            var timer = setInterval(
                                function() {
                                    count++;

                                    if (
                                        window.MathJax &&
                                        MathJax.typesetPromise
                                    ) {
                                        clearInterval(timer);

                                        MathJax.typesetPromise()
                                            .then(updateHeight)
                                            .catch(updateHeight);
                                    } else if (count >= 40) {
                                        clearInterval(timer);
                                        updateHeight();
                                    }
                                },
                                250
                            );
                        }
                    );
                </script>
            </head>

            <body>
                <div id="math-content">$escapedContent</div>
            </body>
            </html>
        """.trimIndent()

        val webView = WebView(this).apply {

            setBackgroundColor(Color.TRANSPARENT)

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true

            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false

            minimumHeight = 0

            addJavascriptInterface(
                object {

                    @JavascriptInterface
                    fun setHeight(height: Float) {

                        post {
                            val heightPx = (
                                    height *
                                            resources.displayMetrics.density
                                    ).toInt()

                            val params = layoutParams

                            if (
                                params != null &&
                                heightPx > 0 &&
                                params.height != heightPx
                            ) {
                                params.height = heightPx
                                layoutParams = params
                            }
                        }
                    }
                },
                "AndroidHeight"
            )

            loadDataWithBaseURL(
                "https://cdn.jsdelivr.net/",
                html,
                "text/html",
                "UTF-8",
                null
            )
        }

        mathViews.add(webView)

        return webView
    }

    private fun addSectionDivider() {

        val divider = View(this).apply {

            setBackgroundColor(
                ContextCompat.getColor(
                    context,
                    R.color.gray_10
                )
            )

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(1)
            ).apply {
                topMargin = dpToPx(40)
                bottomMargin = dpToPx(40)
            }
        }

        binding.layoutSummarySections.addView(
            divider
        )
    }

    private fun setupRelatedPapers() {
        binding.layoutRelatedPapers.removeAllViews()
        binding.tvRelatedTitle.visibility = View.GONE

        if (paperId <= 0) return

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)
        if (token.isNullOrBlank()) return

        val adapter = PaperResultAdapter(
            items = recommendedPapers,
            onItemClick = { paper ->
                startActivity(Intent(this, PaperDetailActivity::class.java).apply {
                    putExtra("category", paper.category)
                    putExtra("title", paper.title)
                    putExtra("translatedTitle", paper.translatedTitle)
                    putExtra("updateDate", paper.updateDate)
                    putExtra("author", paper.author)
                    putExtra("paperId", paper.paperId)
                })
            },
            onSaveClick = { paper -> saveRecommendedPaper(paper) }
        )
        recommendedAdapter = adapter

        val recyclerView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@PaperAiSummaryActivity)
            this.adapter = adapter
            isNestedScrollingEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        binding.layoutRelatedPapers.addView(recyclerView)

        recommendedCall?.cancel()
        recommendedCall = RetrofitClient.paperApi.getRecommendedPapers(
            authorization = "Bearer $token",
            paperId = paperId
        )
        recommendedCall?.enqueue(object : Callback<List<RecommendedPaperResponse>> {
            override fun onResponse(
                call: Call<List<RecommendedPaperResponse>>,
                response: Response<List<RecommendedPaperResponse>>
            ) {
                if (isFinishing || isDestroyed) return
                if (!response.isSuccessful) {
                    Log.e("DocuCoreSummary", "추천 논문 조회 실패: ${response.code()}")
                    return
                }

                val papers = response.body().orEmpty().map { item ->
                    PaperResult(
                        paperId = item.id,
                        category = item.category.orEmpty(),
                        title = item.title.orEmpty(),
                        translatedTitle = item.titleKo.orEmpty(),
                        updateDate = item.publicationDate.orEmpty(),
                        author = item.author.orEmpty()
                            .split(Regex("""\s*(?:,|;|\band\b|&)\s*""", RegexOption.IGNORE_CASE))
                            .firstOrNull()
                            .orEmpty()
                            .trim(),
                        views = item.view ?: 0,
                        saves = item.save ?: 0
                    )
                }
                recommendedPapers.clear()
                recommendedPapers.addAll(papers)
                adapter.updateItems(recommendedPapers.toList())
                binding.tvRelatedTitle.visibility =
                    if (papers.isEmpty()) View.GONE else View.VISIBLE
            }

            override fun onFailure(
                call: Call<List<RecommendedPaperResponse>>,
                t: Throwable
            ) {
                if (call.isCanceled || isFinishing || isDestroyed) return
                Log.e("DocuCoreSummary", "추천 논문 네트워크 오류", t)
            }
        })
    }

    private fun saveRecommendedPaper(paper: PaperResult) {
        if (paper.paperId <= 0 || paper.isSaved) return

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)
        if (token.isNullOrBlank()) return

        val call = RetrofitClient.paperApi.savePaper(
            authorization = "Bearer $token",
            paperId = paper.paperId
        )
        saveCalls.add(call)
        call.enqueue(object : Callback<Boolean> {
            override fun onResponse(call: Call<Boolean>, response: Response<Boolean>) {
                saveCalls.remove(call)
                if (isFinishing || isDestroyed) return
                if (!response.isSuccessful) {
                    Log.e("DocuCoreSummary", "추천 논문 저장 실패: ${response.code()}")
                    return
                }
                if (response.body() == true) {
                    paper.isSaved = true
                    recommendedAdapter?.updateItems(recommendedPapers.toList())
                }
            }

            override fun onFailure(call: Call<Boolean>, t: Throwable) {
                saveCalls.remove(call)
                if (call.isCanceled || isFinishing || isDestroyed) return
                Log.e("DocuCoreSummary", "추천 논문 저장 오류", t)
            }
        })
    }

    private fun setupMenu() {

        isMenuOpen = false

        binding.layoutMenuClosed.visibility = View.VISIBLE
        binding.layoutMenuOpen.visibility = View.GONE

        binding.layoutTabMenu.setCardBackgroundColor(
            ContextCompat.getColor(
                this,
                R.color.primary_50
            )
        )

        updateMenuWidth(dpToPx(68))

        binding.layoutMenuClosed.setOnClickListener {
            openMenu()
        }

        binding.navSearch.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    PaperSearchActivity::class.java
                )
            )
        }

        binding.navLibrary.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    LibraryActivity::class.java
                )
            )
        }

        binding.navProfile.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    ProfileActivity::class.java
                )
            )
        }
    }

    private fun openMenu() {

        if (
            isMenuOpen ||
            menuAnimator?.isRunning == true
        ) return

        val expandedWidth =
            binding.layoutBottomArea.width

        if (expandedWidth <= 0) return

        isMenuOpen = true

        binding.layoutMenuClosed.visibility = View.GONE
        binding.layoutMenuOpen.visibility = View.VISIBLE

        binding.layoutTabMenu.setCardBackgroundColor(
            ContextCompat.getColor(
                this,
                R.color.white
            )
        )

        animateMenuWidth(
            fromPx = binding.layoutTabMenu.width,
            toPx = expandedWidth
        )
    }

    private fun closeMenu() {

        if (
            !isMenuOpen ||
            menuAnimator?.isRunning == true
        ) return

        isMenuOpen = false

        animateMenuWidth(
            fromPx = binding.layoutTabMenu.width,
            toPx = dpToPx(68)
        ) {
            if (!isMenuOpen) {

                binding.layoutMenuOpen.visibility = View.GONE
                binding.layoutMenuClosed.visibility = View.VISIBLE

                binding.layoutTabMenu.setCardBackgroundColor(
                    ContextCompat.getColor(
                        this,
                        R.color.primary_50
                    )
                )
            }
        }
    }

    private fun updateMenuWidth(
        width: Int
    ) {

        val menuParams =
            binding.layoutTabMenu.layoutParams

        menuParams.width = width

        binding.layoutTabMenu.layoutParams = menuParams

        val shadowParams =
            binding.gnbShadow.layoutParams

        shadowParams.width =
            width + dpToPx(56)

        binding.gnbShadow.layoutParams =
            shadowParams
    }

    private fun animateMenuWidth(
        fromPx: Int,
        toPx: Int,
        onEnd: (() -> Unit)? = null
    ) {

        menuAnimator?.cancel()

        menuAnimator = ValueAnimator.ofInt(
            fromPx,
            toPx
        ).apply {

            duration = 300L

            addUpdateListener { animator ->
                updateMenuWidth(
                    animator.animatedValue as Int
                )
            }

            addListener(
                object : AnimatorListenerAdapter() {

                    private var cancelled = false

                    override fun onAnimationCancel(
                        animation: Animator
                    ) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(
                        animation: Animator
                    ) {
                        if (!cancelled) {
                            onEnd?.invoke()
                        }

                        if (menuAnimator === animation) {
                            menuAnimator = null
                        }
                    }
                }
            )

            start()
        }
    }

    private fun dpToPx(
        dp: Int
    ): Int {

        return (
                dp * resources.displayMetrics.density
                ).toInt()
    }

    override fun onDestroy() {

        sectionsCall?.cancel()
        recommendedCall?.cancel()
        saveCalls.toList().forEach { it.cancel() }
        saveCalls.clear()
        menuAnimator?.cancel()

        mathViews.forEach { webView ->
            webView.stopLoading()
            webView.removeJavascriptInterface(
                "AndroidHeight"
            )
            webView.destroy()
        }

        mathViews.clear()

        super.onDestroy()
    }
}
