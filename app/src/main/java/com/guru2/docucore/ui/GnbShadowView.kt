package com.guru2.docucore.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.guru2.docucore.R

class GnbShadowView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.white)

        val black = ContextCompat.getColor(context, R.color.black)
        val shadowColor = (black and 0x00FFFFFF) or (51 shl 24)

        setShadowLayer(
            28f * density,
            0f,
            0f,
            shadowColor
        )
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val padding = 28f * density

        if (width <= padding * 2 || height <= padding * 2) return

        val rect = RectF(
            padding,
            padding,
            width - padding,
            height - padding
        )

        canvas.drawRoundRect(
            rect,
            34f * density,
            34f * density,
            paint
        )
    }
}