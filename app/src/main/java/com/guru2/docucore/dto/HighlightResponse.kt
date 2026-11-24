package com.guru2.docucore.dto

data class HighlightResponse(
    val end: Int,
    val highlightId: Int,
    val paperId: Int,
    val sectionId: Int,
    val start: Int,
    val userId: Int
)