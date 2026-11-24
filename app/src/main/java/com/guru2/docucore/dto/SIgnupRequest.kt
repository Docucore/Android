package com.guru2.docucore.dto

data class SignupRequest(
    val email: String,
    val password: String,
    val passwordConfirm: String,
    val name: String
)