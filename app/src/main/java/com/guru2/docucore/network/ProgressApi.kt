package com.guru2.docucore.network

import retrofit2.Call
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface ProgressApi {

    @POST("progress/exit")
    fun saveProgress(
        @Header("Authorization") authorization: String,
        @Query("paperId") paperId: Int,
        @Query("sectionNumber") sectionNumber: Int
    ): Call<Void>
}