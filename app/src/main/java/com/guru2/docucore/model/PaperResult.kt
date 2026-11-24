package com.guru2.docucore.model

data class PaperResult(
    val category: String,
    val title: String,
    val translatedTitle: String,
    val updateDate: String,
    val author: String,
    val views: Int,
    val saves: Int,
    var isSaved: Boolean = false,
    val paperId: Int = 0
)