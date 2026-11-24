package com.guru2.docucore.activity

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.guru2.docucore.R
import com.guru2.docucore.adapter.LibraryPaperAdapter
import com.guru2.docucore.databinding.ActivityLibraryBinding
import com.guru2.docucore.model.LibraryPaper
import com.guru2.docucore.network.RetrofitClient
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LibraryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLibraryBinding
    private lateinit var adapter: LibraryPaperAdapter

    private enum class LibraryTab {
        READING,
        SAVED
    }

    private var selectedTab = LibraryTab.READING

    private val readingPapers = mutableListOf<LibraryPaper>()
    private val savedPapers = mutableListOf<LibraryPaper>()

    private var readingCall: Call<JsonArray>? = null
    private var savedCall: Call<JsonArray>? = null

    private var savedPapersLoaded = false

    companion object {
        private const val TAG = "DocuCoreLibrary"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityLibraryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupSystemBars()
        setupRecyclerView()
        setupTabs()
        setupNavigation()

        selectReadingTab()
    }

    override fun onResume() {
        super.onResume()
        loadLibraryPapers()
    }

    private fun setupSystemBars() {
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

    private fun setupRecyclerView() {
        adapter = LibraryPaperAdapter(
            onPaperClick = { paper ->
                openPaper(paper)
            },
            onSaveClick = { paper ->
                savePaper(paper)
            }
        )

        binding.recyclerLibrary.layoutManager =
            LinearLayoutManager(this)

        binding.recyclerLibrary.adapter = adapter
    }

    private fun setupTabs() {
        binding.tabReading.setOnClickListener {
            selectReadingTab()
        }

        binding.tabSaved.setOnClickListener {
            selectSavedTab()
        }
    }

    private fun selectReadingTab() {
        selectedTab = LibraryTab.READING

        binding.tabReading.setBackgroundResource(
            R.drawable.bg_library_tab_selected
        )

        binding.tabReading.setTextColor(
            getColor(R.color.primary_50)
        )

        binding.tabReading.typeface =
            resources.getFont(R.font.pretendard_bold)

        binding.tabSaved.setBackgroundColor(
            Color.TRANSPARENT
        )

        binding.tabSaved.setTextColor(
            getColor(R.color.gray_30)
        )

        binding.tabSaved.typeface =
            resources.getFont(R.font.pretendard_medium)

        showReadingPapers()
    }

    private fun selectSavedTab() {
        selectedTab = LibraryTab.SAVED

        binding.tabSaved.setBackgroundResource(
            R.drawable.bg_library_tab_selected
        )

        binding.tabSaved.setTextColor(
            getColor(R.color.primary_50)
        )

        binding.tabSaved.typeface =
            resources.getFont(R.font.pretendard_bold)

        binding.tabReading.setBackgroundColor(
            Color.TRANSPARENT
        )

        binding.tabReading.setTextColor(
            getColor(R.color.gray_30)
        )

        binding.tabReading.typeface =
            resources.getFont(R.font.pretendard_medium)

        showSavedPapers()
    }

    private fun showReadingPapers() {
        adapter.submitList(
            readingPapers.toList(),
            isSavedTab = false
        )
    }

    private fun showSavedPapers() {
        adapter.submitList(
            savedPapers.toList(),
            isSavedTab = true
        )
    }

    private fun loadLibraryPapers() {
        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrBlank()) {
            Log.e(TAG, "로그인 토큰이 없습니다.")
            return
        }

        val authorization = "Bearer $token"

        savedPapersLoaded = false

        loadReadingPapers(authorization)
        loadSavedPapers(authorization)
    }

    private fun loadReadingPapers(authorization: String) {
        readingCall?.cancel()

        readingCall = RetrofitClient.paperApi.getReadPapers(
            authorization
        )

        readingCall?.enqueue(object : Callback<JsonArray> {

            override fun onResponse(
                call: Call<JsonArray>,
                response: Response<JsonArray>
            ) {
                if (isFinishing || isDestroyed) return

                if (!response.isSuccessful) {
                    Log.e(
                        TAG,
                        "읽은 논문 조회 실패: HTTP ${response.code()}"
                    )
                    return
                }

                val body = response.body() ?: return
                Log.d("DocuCoreLibrary", "GET /mypage/read 실제 응답: $body")

                val papers = parsePapers(
                    body,
                    isReading = true
                )

                readingPapers.clear()
                readingPapers.addAll(papers)

                if (savedPapersLoaded) {
                    updateReadingSavedStates()
                }

                if (selectedTab == LibraryTab.READING) {
                    showReadingPapers()
                }

                Log.d(
                    TAG,
                    "읽은 논문 조회 성공: ${papers.size}개"
                )

                papers.forEach {
                    Log.d(
                        TAG,
                        "논문 ID=${it.id}, 조회수=${it.viewCount}, 저장수=${it.saveCount}, 진행률=${it.progress}%"
                    )
                }
            }

            override fun onFailure(
                call: Call<JsonArray>,
                t: Throwable
            ) {
                if (call.isCanceled || isFinishing || isDestroyed) return

                Log.e(TAG, "읽은 논문 조회 오류", t)
            }
        })
    }

    private fun loadSavedPapers(authorization: String) {
        savedCall?.cancel()

        savedCall = RetrofitClient.paperApi.getSavedPapers(
            authorization
        )

        savedCall?.enqueue(object : Callback<JsonArray> {

            override fun onResponse(
                call: Call<JsonArray>,
                response: Response<JsonArray>
            ) {
                if (isFinishing || isDestroyed) return

                if (!response.isSuccessful) {
                    Log.e(
                        TAG,
                        "저장한 논문 조회 실패: HTTP ${response.code()}"
                    )
                    return
                }

                val body = response.body() ?: return
                Log.d("DocuCoreLibrary", "GET /mypage/saved 실제 응답: $body")

                val papers = parsePapers(
                    body,
                    isReading = false
                )

                savedPapers.clear()
                savedPapers.addAll(papers)

                savedPapersLoaded = true

                updateReadingSavedStates()

                when (selectedTab) {
                    LibraryTab.READING -> showReadingPapers()
                    LibraryTab.SAVED -> showSavedPapers()
                }

                Log.d(
                    TAG,
                    "저장한 논문 조회 성공: ${papers.size}개"
                )
            }

            override fun onFailure(
                call: Call<JsonArray>,
                t: Throwable
            ) {
                if (call.isCanceled || isFinishing || isDestroyed) return

                Log.e(TAG, "저장한 논문 조회 오류", t)
            }
        })
    }

    private fun updateReadingSavedStates() {
        val savedIds = savedPapers.map { it.id }.toSet()

        readingPapers.forEach { paper ->
            paper.isSaved = paper.id in savedIds
        }
    }

    private fun parsePapers(
        response: JsonArray,
        isReading: Boolean
    ): List<LibraryPaper> {

        val result = mutableListOf<LibraryPaper>()

        response.forEach { element ->
            if (!element.isJsonObject) {
                return@forEach
            }

            val item = element.asJsonObject

            val id = item.stringValue(
                "paperId",
                "id"
            )

            if (id.toIntOrNull() == null) {
                Log.w(TAG, "유효하지 않은 논문 ID: $id")
                return@forEach
            }

            val title = item.stringValue("title")

            val translatedTitle = item.stringValue(
                "title_ko",
                "titleKo"
            )

            val author = item.stringValue("author")
                .substringBefore(",")
                .trim()

            val date = item.stringValue(
                "publication_date",
                "publicationDate"
            )

            val progress = item.intValue(
                "running_rate",
                "runningRate",
                defaultValue = 0
            ).coerceIn(0, 100)

            val viewCount = item.intValue(
                "view",
                defaultValue = -1
            )

            val saveCount = item.intValue(
                "save",
                defaultValue = -1
            )

            result.add(
                LibraryPaper(
                    id = id,
                    category = item.stringValue("category"),
                    title = title,
                    translatedTitle = translatedTitle,
                    date = date,
                    author = author,
                    viewCount = viewCount,
                    saveCount = saveCount,
                    progress = progress,
                    isReading = isReading,
                    isSaved = !isReading
                )
            )
        }

        return result
    }

    private fun JsonObject.stringValue(
        vararg keys: String
    ): String {
        for (key in keys) {
            val value = get(key) ?: continue

            if (value.isJsonNull) continue

            val text = runCatching {
                value.asString
            }.getOrNull()

            if (!text.isNullOrBlank()) {
                return text
            }
        }

        return ""
    }

    private fun JsonObject.intValue(
        vararg keys: String,
        defaultValue: Int
    ): Int {
        for (key in keys) {
            val value = get(key) ?: continue

            if (value.isJsonNull) continue

            val number = runCatching {
                value.asInt
            }.getOrNull()

            if (number != null) {
                return number
            }

            val text = runCatching {
                value.asString
            }.getOrNull()

            val parsed = text?.toDoubleOrNull()?.toInt()

            if (parsed != null) {
                return parsed
            }
        }

        return defaultValue
    }

    private fun savePaper(paper: LibraryPaper) {
        if (paper.isSaved) return

        val paperId = paper.id.toIntOrNull() ?: return

        val token = getSharedPreferences("auth", MODE_PRIVATE)
            .getString("access_token", null)

        if (token.isNullOrBlank()) {
            Log.e(TAG, "논문 저장 실패: 로그인 토큰 없음")
            return
        }

        RetrofitClient.paperApi.savePaper(
            authorization = "Bearer $token",
            paperId = paperId
        ).enqueue(object : Callback<Boolean> {

            override fun onResponse(
                call: Call<Boolean>,
                response: Response<Boolean>
            ) {
                if (isFinishing || isDestroyed) return

                if (!response.isSuccessful) {
                    Log.e(
                        TAG,
                        "논문 저장 실패: HTTP ${response.code()}"
                    )
                    return
                }

                val saved = response.body()

                if (saved == true) {
                    paper.isSaved = true

                    if (selectedTab == LibraryTab.READING) {
                        showReadingPapers()
                    } else {
                        showSavedPapers()
                    }

                    val currentToken = getSharedPreferences(
                        "auth",
                        MODE_PRIVATE
                    ).getString("access_token", null)

                    if (!currentToken.isNullOrBlank()) {
                        loadSavedPapers("Bearer $currentToken")
                    }

                    Log.d(
                        TAG,
                        "논문 저장 성공: paperId=$paperId"
                    )
                } else {
                    Log.d(
                        TAG,
                        "논문 저장 응답: paperId=$paperId, saved=$saved"
                    )
                }
            }

            override fun onFailure(
                call: Call<Boolean>,
                t: Throwable
            ) {
                if (call.isCanceled || isFinishing || isDestroyed) return

                Log.e(TAG, "논문 저장 요청 오류", t)
            }
        })
    }

    private fun openPaper(paper: LibraryPaper) {
        val paperId = paper.id.toIntOrNull()

        if (paperId == null) {
            Log.e(TAG, "논문 ID 변환 실패: ${paper.id}")
            return
        }

        val intent = Intent(
            this,
            PaperDetailActivity::class.java
        ).apply {
            putExtra("paperId", paperId)
            putExtra("title", paper.title)
            putExtra(
                "translatedTitle",
                paper.translatedTitle
            )
            putExtra("author", paper.author)
            putExtra("category", paper.category)
            putExtra("updateDate", paper.date)
        }

        startActivity(intent)
    }

    private fun setupNavigation() {
        binding.navLibrary.setOnClickListener {
            binding.recyclerLibrary.smoothScrollToPosition(0)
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
            startActivity(
                Intent(
                    this,
                    ProfileActivity::class.java
                )
            )
        }
    }

    override fun onDestroy() {
        readingCall?.cancel()
        savedCall?.cancel()

        super.onDestroy()
    }
}