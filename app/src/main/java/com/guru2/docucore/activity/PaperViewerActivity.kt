package com.guru2.docucore.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.guru2.docucore.R
import com.guru2.docucore.databinding.ActivityPaperViewerBinding
import com.guru2.docucore.dto.PaperSectionResponse
import com.guru2.docucore.dto.HighlightRequest
import com.guru2.docucore.dto.HighlightResponse
import com.guru2.docucore.network.RetrofitClient
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class PaperViewerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaperViewerBinding

    private var isEnglishMode = false
    private var isMenuOpen = false
    private var menuAnimator: ValueAnimator? = null

    private var sectionsCall: Call<List<PaperSectionResponse>>? = null
    private val highlightCalls = mutableListOf<Call<*>>()
    private val serverHighlights = mutableListOf<HighlightResponse>()
    private var webViewReady = false
    private var loadedSections: List<PaperSectionResponse>? = null

    private var sectionOrders: Map<String, Int> = emptyMap()
    private var lastOpenedSectionOrder: Int? = null

    private val prefs by lazy {
        getSharedPreferences("paper_viewer", MODE_PRIVATE)
    }

    private val paperId: Int by lazy {
        intent.getIntExtra("paperId", 0)
    }

    companion object {
        private const val TAG = "DocuCoreViewer"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityPaperViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupInsets()
        setupBackButton()
        setupWebView()
        setupLanguageButton()
        setupMenu()
        loadPaperSections()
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

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        binding.webViewer.apply {
            setBackgroundColor(Color.WHITE)

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = false
            settings.useWideViewPort = false
            settings.textZoom = 100

            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = WebView.OVER_SCROLL_NEVER

            addJavascriptInterface(
                ViewerBridge(),
                "Android"
            )

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(
                    view: WebView?,
                    url: String?
                ) {
                    super.onPageFinished(view, url)

                    webViewReady = true

                    sendPaperData()
                    restoreViewerState()
                    installContentHeightObserver()
                    renderServerSections()
                }
            }

            loadUrl("file:///android_asset/paper_viewer.html")
        }
    }

    private fun loadPaperSections() {
        if (paperId <= 0) {
            Log.e(TAG, "유효하지 않은 paperId: $paperId")
            return
        }

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrBlank()) {
            Log.e(TAG, "로그인 토큰이 없습니다.")
            return
        }

        sectionsCall?.cancel()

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
                            TAG,
                            "전문 조회 실패: HTTP ${response.code()}"
                        )
                        return
                    }

                    val sections = response.body()

                    if (sections == null) {
                        Log.e(TAG, "전문 응답 본문이 없습니다.")
                        return
                    }

                    loadedSections = sections

                    sectionOrders = sections.associate {
                        "section_${it.sectionId}" to it.sectionOrder
                    }

                    val savedSectionId = prefs.getString(
                        "${paperId}_last_section",
                        null
                    )

                    lastOpenedSectionOrder =
                        savedSectionId?.let { sectionOrders[it] }

                    Log.d(
                        TAG,
                        "전문 조회 성공: ${sections.size}개 섹션"
                    )

                    renderServerSections()
                    loadHighlights(sections)
                }

                override fun onFailure(
                    call: Call<List<PaperSectionResponse>>,
                    t: Throwable
                ) {
                    if (call.isCanceled || isFinishing || isDestroyed) return

                    Log.e(TAG, "전문 요청 오류", t)
                }
            }
        )
    }

    private fun renderServerSections() {
        if (!webViewReady) return

        val sections = loadedSections ?: return
        val data = JSONArray()

        sections.sortedBy { it.sectionOrder }.forEach { section ->
            val item = JSONObject().apply {
                put("id", "section_${section.sectionId}")
                put("sectionOrder", section.sectionOrder)
                put("title", section.sectionTitle.orEmpty())
                put("sectionType", section.sectionType.orEmpty())
                put("contentEn", section.content.orEmpty())

                put(
                    "contentKo",
                    section.contentKo
                        ?.takeIf { it.isNotBlank() }
                        ?: section.content.orEmpty()
                )
            }

            data.put(item)
        }

        binding.webViewer.evaluateJavascript(
            "setSections($data);"
        ) {
            restoreViewerState()
        }
    }

    private fun installContentHeightObserver() {
        val script = """
            (function() {
                function sendHeight() {
                    var body = document.body;
                    var html = document.documentElement;

                    var height = Math.max(
                        body ? body.scrollHeight : 0,
                        body ? body.offsetHeight : 0,
                        html ? html.clientHeight : 0,
                        html ? html.scrollHeight : 0,
                        html ? html.offsetHeight : 0
                    );

                    if (window.Android) {
                        Android.onContentHeightChanged(height);
                    }
                }

                sendHeight();

                setTimeout(sendHeight, 100);
                setTimeout(sendHeight, 300);
                setTimeout(sendHeight, 700);

                if (window.ResizeObserver) {
                    var resizeObserver = new ResizeObserver(function() {
                        sendHeight();
                    });

                    resizeObserver.observe(document.documentElement);

                    if (document.body) {
                        resizeObserver.observe(document.body);
                    }
                }

                var mutationObserver = new MutationObserver(function() {
                    sendHeight();
                });

                mutationObserver.observe(
                    document.documentElement,
                    {
                        childList: true,
                        subtree: true,
                        attributes: true,
                        characterData: true
                    }
                );
            })();
        """.trimIndent()

        binding.webViewer.evaluateJavascript(
            script,
            null
        )
    }

    private fun updateWebViewHeight(contentHeightCssPx: Int) {
        if (contentHeightCssPx <= 0) return

        binding.webViewer.post {
            val density = resources.displayMetrics.density
            val heightPx = (contentHeightCssPx * density).toInt()

            val params = binding.webViewer.layoutParams

            if (params.height != heightPx) {
                params.height = heightPx
                binding.webViewer.layoutParams = params
            }
        }
    }

    private fun sendPaperData() {
        val title = intent.getStringExtra("title").orEmpty()

        val translatedTitle =
            intent.getStringExtra("translatedTitle").orEmpty()

        val author = intent.getStringExtra("author").orEmpty()

        val data = JSONObject().apply {
            put("paperId", paperId)
            put("title", title)
            put("translatedTitle", translatedTitle)
            put("author", author)
        }

        binding.webViewer.evaluateJavascript(
            "setPaperData($data);",
            null
        )
    }

    private fun setupLanguageButton() {
        binding.tvLanguage.text = "영어"

        binding.btnLanguage.setOnClickListener {
            isEnglishMode = !isEnglishMode

            binding.tvLanguage.text =
                if (isEnglishMode) {
                    "한글"
                } else {
                    "영어"
                }

            val language =
                if (isEnglishMode) {
                    "en"
                } else {
                    "ko"
                }

            binding.webViewer.evaluateJavascript(
                "changeLanguage('$language');",
                null
            )
        }
    }

    private fun restoreViewerState() {
        if (!webViewReady) return

        val lastOpenedSection = prefs.getString(
            "${paperId}_last_section",
            ""
        ).orEmpty()

        binding.webViewer.evaluateJavascript(
            "restoreViewerState(${JSONObject.quote(lastOpenedSection)}, []);",
            null
        )

        sendHighlightsToWebView()
    }

    private fun authHeader(): String? {
        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        return token
            ?.takeIf { it.isNotBlank() }
            ?.let { "Bearer $it" }
    }

    private fun loadHighlights(sections: List<PaperSectionResponse>) {
        val authorization = authHeader() ?: return

        serverHighlights.clear()

        sections.forEach { section ->
            val call = RetrofitClient.paperApi.getHighlights(
                authorization = authorization,
                paperId = paperId,
                sectionId = section.sectionId
            )

            highlightCalls.add(call)

            call.enqueue(object : Callback<List<HighlightResponse>> {
                override fun onResponse(
                    call: Call<List<HighlightResponse>>,
                    response: Response<List<HighlightResponse>>
                ) {
                    highlightCalls.remove(call)

                    if (isFinishing || isDestroyed) return

                    if (response.isSuccessful) {
                        serverHighlights.removeAll {
                            it.sectionId == section.sectionId
                        }

                        serverHighlights.addAll(
                            response.body().orEmpty()
                        )

                        sendHighlightsToWebView()
                    } else {
                        Log.e(
                            TAG,
                            "하이라이트 조회 실패: ${response.code()}"
                        )
                    }
                }

                override fun onFailure(
                    call: Call<List<HighlightResponse>>,
                    t: Throwable
                ) {
                    highlightCalls.remove(call)

                    if (!call.isCanceled) {
                        Log.e(TAG, "하이라이트 조회 오류", t)
                    }
                }
            })
        }
    }

    private fun sendHighlightsToWebView() {
        if (!webViewReady) return

        val data = JSONArray()

        serverHighlights.forEach { highlight ->
            data.put(
                JSONObject().apply {
                    put("id", highlight.highlightId)
                    put("sectionId", "section_${highlight.sectionId}")
                    put("start", highlight.start)
                    put("end", highlight.end)
                }
            )
        }

        binding.webViewer.evaluateJavascript(
            "setServerHighlights($data);",
            null
        )
    }

    private fun createServerHighlight(
        sectionKey: String,
        start: Int,
        end: Int
    ) {
        val sectionId = sectionKey
            .removePrefix("section_")
            .toIntOrNull() ?: return

        val authorization = authHeader() ?: return

        if (start < 0 || end <= start) return

        val call = RetrofitClient.paperApi.createHighlight(
            authorization = authorization,
            paperId = paperId,
            sectionId = sectionId,
            request = HighlightRequest(
                start = start,
                end = end
            )
        )

        highlightCalls.add(call)

        call.enqueue(object : Callback<HighlightResponse> {
            override fun onResponse(
                call: Call<HighlightResponse>,
                response: Response<HighlightResponse>
            ) {
                highlightCalls.remove(call)

                if (isFinishing || isDestroyed) return

                val created = response.body()

                if (response.isSuccessful && created != null) {
                    serverHighlights.add(created)
                    sendHighlightsToWebView()
                } else {
                    Log.e(
                        TAG,
                        "하이라이트 생성 실패: ${response.code()}"
                    )
                }
            }

            override fun onFailure(
                call: Call<HighlightResponse>,
                t: Throwable
            ) {
                highlightCalls.remove(call)

                if (!call.isCanceled) {
                    Log.e(TAG, "하이라이트 생성 오류", t)
                }
            }
        })
    }

    private fun deleteServerHighlight(
        sectionKey: String,
        highlightId: Int
    ) {
        val sectionId = sectionKey
            .removePrefix("section_")
            .toIntOrNull() ?: return

        val authorization = authHeader() ?: return

        val call = RetrofitClient.paperApi.deleteHighlight(
            authorization = authorization,
            paperId = paperId,
            sectionId = sectionId,
            highlightId = highlightId
        )

        highlightCalls.add(call)

        call.enqueue(object : Callback<Void> {
            override fun onResponse(
                call: Call<Void>,
                response: Response<Void>
            ) {
                highlightCalls.remove(call)

                if (isFinishing || isDestroyed) return

                if (response.isSuccessful) {
                    serverHighlights.removeAll {
                        it.highlightId == highlightId
                    }

                    sendHighlightsToWebView()
                } else {
                    Log.e(
                        TAG,
                        "하이라이트 삭제 실패: ${response.code()}"
                    )
                }
            }

            override fun onFailure(
                call: Call<Void>,
                t: Throwable
            ) {
                highlightCalls.remove(call)

                if (!call.isCanceled) {
                    Log.e(TAG, "하이라이트 삭제 오류", t)
                }
            }
        })
    }

    inner class ViewerBridge {

        @JavascriptInterface
        fun onSectionOpened(sectionId: String) {
            prefs.edit()
                .putString(
                    "${paperId}_last_section",
                    sectionId
                )
                .apply()

            runOnUiThread {
                lastOpenedSectionOrder = sectionOrders[sectionId]

                Log.d(
                    TAG,
                    "열어 본 섹션: $sectionId, 순서=$lastOpenedSectionOrder"
                )
            }
        }

        @JavascriptInterface
        fun createHighlight(
            sectionId: String,
            start: Int,
            end: Int
        ) {
            runOnUiThread {
                createServerHighlight(sectionId, start, end)
            }
        }

        @JavascriptInterface
        fun deleteHighlight(
            sectionId: String,
            highlightId: Int
        ) {
            runOnUiThread {
                deleteServerHighlight(sectionId, highlightId)
            }
        }

        @JavascriptInterface
        fun onContentHeightChanged(height: Int) {
            runOnUiThread {
                updateWebViewHeight(height)
            }
        }
    }

    private fun saveReadingProgress() {
        if (paperId <= 0) return

        val sectionNumber = lastOpenedSectionOrder ?: return

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrBlank()) {
            Log.e(TAG, "진행률 저장 실패: 로그인 토큰 없음")
            return
        }

        RetrofitClient.progressApi.saveProgress(
            authorization = "Bearer $token",
            paperId = paperId,
            sectionNumber = sectionNumber
        ).enqueue(object : Callback<Void> {

            override fun onResponse(
                call: Call<Void>,
                response: Response<Void>
            ) {
                if (response.isSuccessful) {
                    Log.d(
                        TAG,
                        "진행률 저장 성공: paperId=$paperId, section=$sectionNumber"
                    )
                } else {
                    Log.e(
                        TAG,
                        "진행률 저장 실패: HTTP ${response.code()}"
                    )
                }
            }

            override fun onFailure(
                call: Call<Void>,
                t: Throwable
            ) {
                if (!call.isCanceled) {
                    Log.e(TAG, "진행률 저장 요청 오류", t)
                }
            }
        })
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

        val expandedWidth =
            binding.layoutViewerBottom.width - dpToPx(40)

        if (expandedWidth <= 0) return

        isMenuOpen = true

        binding.layoutMenuClosed.visibility = View.GONE
        binding.layoutMenuOpen.visibility = View.VISIBLE

        binding.layoutTabMenu.setCardBackgroundColor(
            ContextCompat.getColor(this, R.color.white)
        )

        animateMenuWidth(
            binding.layoutTabMenu.width,
            expandedWidth
        )
    }

    private fun closeMenu() {
        if (!isMenuOpen || menuAnimator?.isRunning == true) return

        isMenuOpen = false

        animateMenuWidth(
            binding.layoutTabMenu.width,
            dpToPx(68)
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
                updateMenuWidth(animator.animatedValue as Int)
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

    override fun onStop() {
        saveReadingProgress()
        super.onStop()
    }

    override fun onDestroy() {
        sectionsCall?.cancel()
        highlightCalls.toList().forEach { it.cancel() }
        highlightCalls.clear()
        menuAnimator?.cancel()
        super.onDestroy()
    }
}