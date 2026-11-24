package com.guru2.docucore.model

data class LibraryPaper(
    val id: String,
    val category: String,
    val title: String,
    val translatedTitle: String,
    val date: String,
    val author: String,
    val viewCount: Int,
    val saveCount: Int,
    val progress: Int,
    val isReading: Boolean,
    var isSaved: Boolean
)