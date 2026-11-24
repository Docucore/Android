package com.guru2.docucore.network

import com.google.gson.JsonObject
import com.guru2.docucore.dto.LoginRequest
import com.guru2.docucore.dto.ProfileResponse
import com.guru2.docucore.dto.SignupRequest
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

interface AuthApi {

    @POST("auth/signup")
    fun signup(
        @Body request: SignupRequest
    ): Call<JsonObject>

    @GET("auth/checkemail")
    fun checkEmail(
        @Query("email") email: String
    ): Call<Boolean>

    @POST("auth/login")
    fun login(
        @Body request: LoginRequest
    ): Call<ResponseBody>

    @GET("mypage")
    fun getProfile(
        @Header("Authorization") authorization: String
    ): Call<ProfileResponse>

    @PUT("mypage/rename")
    fun rename(
        @Header("Authorization") authorization: String,
        @Query("newName") newName: String
    ): Call<ResponseBody>

    @DELETE("mypage")
    fun deleteAccount(
        @Header("Authorization") authorization: String
    ): Call<ResponseBody>
}