package com.guru2.docucore.dto

data class PaperSectionResponse(
    val sectionId: Int,
    val sectionOrder: Int,
    val sectionTitle: String?,
    val sectionType: String?,
    val content: String?,
    val contentKo: String?
)