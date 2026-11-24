package com.guru2.docucore.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.guru2.docucore.R

class GnbLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.white)
    }

    init {
        setWillNotDraw(false)
        clipChildren = false
        clipToPadding = false
    }

    override fun onDraw(canvas: Canvas) {
        val rect = RectF(
            0f,
            0f,
            width.toFloat(),
            height.toFloat()
        )

        canvas.drawRoundRect(
            rect,
            34f * density,
            34f * density,
            backgroundPaint
        )

        super.onDraw(canvas)
    }
}