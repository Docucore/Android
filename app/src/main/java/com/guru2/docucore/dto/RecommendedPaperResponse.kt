package com.guru2.docucore.dto

import com.google.gson.annotations.SerializedName

data class RecommendedPaperResponse(
    val id: Int,
    val author: String?,
    val category: String?,
    val title: String?,
    @SerializedName("title_ko")
    val titleKo: String?,
    @SerializedName("publication_date")
    val publicationDate: String?,
    val save: Int?,
    val view: Int?
)
