package com.guru2.docucore.network

import com.google.gson.JsonArray
import com.guru2.docucore.dto.HighlightRequest
import com.guru2.docucore.dto.HighlightResponse
import com.guru2.docucore.dto.PaperSearchResponse
import com.guru2.docucore.dto.PaperSectionResponse
import com.guru2.docucore.dto.PaperSummaryResponse
import com.guru2.docucore.dto.RecommendedPaperResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface PaperApi {

    @GET("papers/search")
    fun searchPapers(
        @Header("Authorization") authorization: String,
        @Query("query") query: String
    ): Call<List<PaperSearchResponse>>

    @GET("papers/{paperId}/sections")
    fun getPaperSections(
        @Header("Authorization") authorization: String,
        @Path("paperId") paperId: Int
    ): Call<List<PaperSectionResponse>>

    @GET("papers/{paperId}/summary")
    fun getPaperSummary(
        @Header("Authorization") authorization: String,
        @Path("paperId") paperId: Int
    ): Call<PaperSummaryResponse>

    @GET("papers/{paperId}/recommend")
    fun getRecommendedPapers(
        @Header("Authorization") authorization: String,
        @Path("paperId") paperId: Int
    ): Call<List<RecommendedPaperResponse>>

    @PATCH("papers/{paperId}/save")
    fun savePaper(
        @Header("Authorization") authorization: String,
        @Path("paperId") paperId: Int
    ): Call<Boolean>

    @GET("mypage/read")
    fun getReadPapers(
        @Header("Authorization") authorization: String
    ): Call<JsonArray>

    @GET("mypage/save")
    fun getSavedPapers(
        @Header("Authorization") authorization: String
    ): Call<JsonArray>

    @POST("papers/{paperId}/sections/{sectionId}/highlights")
    fun createHighlight(
        @Header("Authorization") authorization: String,
        @Path("paperId") paperId: Int,
        @Path("sectionId") sectionId: Int,
        @Body request: HighlightRequest
    ): Call<HighlightResponse>

    @GET("papers/{paperId}/sections/{sectionId}/highlights")
    fun getHighlights(
        @Header("Authorization") authorization: String,
        @Path("paperId") paperId: Int,
        @Path("sectionId") sectionId: Int
    ): Call<List<HighlightResponse>>

    @DELETE("papers/{paperId}/sections/{sectionId}/highlights/{highlightId}")
    fun deleteHighlight(
        @Header("Authorization") authorization: String,
        @Path("paperId") paperId: Int,
        @Path("sectionId") sectionId: Int,
        @Path("highlightId") highlightId: Int
    ): Call<Void>
}