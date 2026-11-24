package com.guru2.docucore

import android.app.Activity
import android.view.ViewGroup
import com.guru2.docucore.ui.AppGradientDrawable

fun Activity.applyAppGradientBackground() {
    val content = findViewById<ViewGroup>(android.R.id.content)

    if (content.childCount > 0) {
        content.getChildAt(0).background = AppGradientDrawable()
    }
}