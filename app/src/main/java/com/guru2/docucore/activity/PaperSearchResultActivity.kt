package com.guru2.docucore.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.guru2.docucore.R
import com.guru2.docucore.adapter.PaperResultAdapter
import com.guru2.docucore.databinding.ActivityPaperSearchResultBinding
import com.guru2.docucore.dto.PaperSearchResponse
import com.guru2.docucore.model.PaperResult
import com.guru2.docucore.network.RetrofitClient
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class PaperSearchResultActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaperSearchResultBinding
    private lateinit var adapter: PaperResultAdapter

    private var isMenuOpen = false
    private var menuAnimator: ValueAnimator? = null

    private val papers = mutableListOf<PaperResult>()
    private var searchCall: Call<List<PaperSearchResponse>>? = null

    private val saveCalls = mutableListOf<Call<Boolean>>()

    private var selectedSort = 0

    companion object {
        private const val TAG = "DocuCoreSearch"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityPaperSearchResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupInsets()
        setupSearchQuery()
        setupRecyclerView()
        setupSort()
        setupMenu()
        searchPapers()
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

    private fun setupSearchQuery() {
        val keyword = intent.getStringExtra("query")?.trim().orEmpty()
        val particle = if (hasBatchim(keyword)) "과" else "와"

        binding.tvSearchQuery.text =
            "${keyword}${particle} 관련된 논문 찾아줘"
    }

    private fun searchPapers() {
        val query = intent.getStringExtra("query")?.trim().orEmpty()

        if (query.isEmpty()) {
            Log.e(TAG, "검색어가 전달되지 않았습니다.")
            return
        }

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrBlank()) {
            Log.e(TAG, "로그인 토큰이 없습니다.")
            return
        }

        Log.d(TAG, "검색 시작: $query")

        searchCall?.cancel()

        searchCall = RetrofitClient.paperApi.searchPapers(
            authorization = "Bearer $token",
            query = query
        )

        searchCall?.enqueue(
            object : Callback<List<PaperSearchResponse>> {

                override fun onResponse(
                    call: Call<List<PaperSearchResponse>>,
                    response: Response<List<PaperSearchResponse>>
                ) {
                    if (isFinishing || isDestroyed) return

                    Log.d(TAG, "HTTP 응답 코드: ${response.code()}")

                    if (!response.isSuccessful) {
                        val error = response.errorBody()?.string().orEmpty()

                        Log.e(
                            TAG,
                            "검색 실패: HTTP ${response.code()}, $error"
                        )
                        return
                    }

                    val results = response.body()

                    results?.forEachIndexed { index, paper ->
                        Log.d(
                            TAG,
                            "검색 응답 [$index] " +
                                    "id=${paper.id}, " +
                                    "category=${paper.category}, " +
                                    "title=${paper.title}, " +
                                    "titleKo=${paper.titleKo}, " +
                                    "publicationDate=${paper.publicationDate}, " +
                                    "author=${paper.author}, " +
                                    "view=${paper.view}, " +
                                    "save=${paper.save}"
                        )
                    }

                    if (results == null) {
                        Log.e(TAG, "검색 응답 본문이 없습니다.")
                        return
                    }

                    Log.d(TAG, "검색 결과: ${results.size}개")


                    val newPapers = results.map { paper ->
                        PaperResult(
                            paperId = paper.id,
                            category = paper.category.orEmpty(),
                            title = paper.title.orEmpty(),
                            translatedTitle = paper.titleKo.orEmpty(),
                            updateDate = paper.publicationDate.orEmpty(),
                            author = paper.author.orEmpty()
                                .substringBefore(",")
                                .trim(),
                            views = paper.view ?: 0,
                            saves = paper.save ?: 0
                        )
                    }


                    papers.clear()
                    papers.addAll(newPapers)

                    updateSortedPapers()

                    Log.d(
                        TAG,
                        "화면에 전달한 논문: ${adapter.itemCount}개"
                    )
                }

                override fun onFailure(
                    call: Call<List<PaperSearchResponse>>,
                    t: Throwable
                ) {
                    if (call.isCanceled || isFinishing || isDestroyed) return

                    Log.e(TAG, "검색 네트워크 오류", t)
                }
            }
        )
    }

    private fun savePaper(paper: PaperResult) {
        if (paper.paperId <= 0 || paper.isSaved) return

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrBlank()) {
            Log.e(TAG, "저장 실패: 로그인 토큰 없음")
            return
        }

        val call = RetrofitClient.paperApi.savePaper(
            authorization = "Bearer $token",
            paperId = paper.paperId
        )

        saveCalls.add(call)

        call.enqueue(object : Callback<Boolean> {

            override fun onResponse(
                call: Call<Boolean>,
                response: Response<Boolean>
            ) {
                saveCalls.remove(call)

                if (isFinishing || isDestroyed) return

                if (!response.isSuccessful) {
                    Log.e(
                        TAG,
                        "논문 저장 실패: HTTP ${response.code()}"
                    )
                    return
                }

                Log.d(
                    TAG,
                    "논문 저장 응답: paperId=${paper.paperId}, result=${response.body()}"
                )

                if (response.body() == true) {
                    paper.isSaved = true
                    updateSortedPapers()

                }

            }

            override fun onFailure(
                call: Call<Boolean>,
                t: Throwable
            ) {
                saveCalls.remove(call)

                if (call.isCanceled || isFinishing || isDestroyed) return

                Log.e(TAG, "논문 저장 요청 오류", t)
            }
        })
    }

    private fun hasBatchim(text: String): Boolean {
        if (text.isEmpty()) return false

        val lastChar = text.last()

        if (lastChar !in '가'..'힣') {
            return false
        }

        return (lastChar.code - 0xAC00) % 28 != 0
    }

    private fun setupRecyclerView() {
        adapter = PaperResultAdapter(
            items = papers,

            onItemClick = { paper ->
                val intent = Intent(
                    this,
                    PaperDetailActivity::class.java
                ).apply {
                    putExtra("category", paper.category)
                    putExtra("title", paper.title)
                    putExtra("translatedTitle", paper.translatedTitle)
                    putExtra("updateDate", paper.updateDate)
                    putExtra("author", paper.author)
                    putExtra("paperId", paper.paperId)
                }

                startActivity(intent)
            },

            onSaveClick = { paper ->
                savePaper(paper)
            }
        )

        binding.rvPapers.layoutManager = LinearLayoutManager(this)
        binding.rvPapers.adapter = adapter
    }

    private fun setupSort() {
        binding.tvSortViews.setOnClickListener {
            selectedSort = 0
            selectSort(binding.tvSortViews)
            updateSortedPapers()
        }

        binding.tvSortRecent.setOnClickListener {
            selectedSort = 1
            selectSort(binding.tvSortRecent)
            updateSortedPapers()
        }

        binding.tvSortPopular.setOnClickListener {
            selectedSort = 2
            selectSort(binding.tvSortPopular)
            updateSortedPapers()
        }
    }

    private fun updateSortedPapers() {
        val sorted = when (selectedSort) {
            0 -> papers.sortedByDescending { it.views }
            1 -> papers.toList()
            2 -> papers.sortedByDescending { it.saves }
            else -> papers.toList()
        }

        adapter.updateItems(sorted)
    }

    private fun selectSort(selected: TextView) {
        val sortViews = listOf(
            binding.tvSortViews,
            binding.tvSortRecent,
            binding.tvSortPopular
        )

        sortViews.forEach {
            it.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (it == selected) {
                        R.color.primary_70
                    } else {
                        R.color.gray_50
                    }
                )
            )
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

    override fun onDestroy() {
        searchCall?.cancel()
        saveCalls.toList().forEach { it.cancel() }
        saveCalls.clear()
        menuAnimator?.cancel()
        super.onDestroy()
    }
}