package com.guru2.docucore.network

import com.guru2.docucore.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val authApi: AuthApi =
        retrofit.create(AuthApi::class.java)

    val paperApi: PaperApi =
        retrofit.create(PaperApi::class.java)

    val progressApi: ProgressApi =
        retrofit.create(ProgressApi::class.java)
}