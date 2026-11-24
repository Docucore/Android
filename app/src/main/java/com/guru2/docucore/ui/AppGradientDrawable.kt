package com.guru2.docucore.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable

class AppGradientDrawable : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val width = bounds.width().toFloat()
        val height = bounds.height().toFloat()

        // Figma 기본 배경 #FFFFFF
        canvas.drawColor(Color.WHITE)

        // Figma:
        // transparent white 18.75%
        // #81B1FF 50% 82.21%
        paint.shader = LinearGradient(
            0f,
            0f,
            0f,
            height,
            intArrayOf(
                Color.TRANSPARENT,
                Color.TRANSPARENT,
                Color.argb(128, 129, 177, 255),
                Color.argb(128, 129, 177, 255)
            ),
            floatArrayOf(
                0f,
                0.1875f,
                0.8221f,
                1f
            ),
            Shader.TileMode.CLAMP
        )

        canvas.drawRect(
            0f,
            0f,
            width,
            height,
            paint
        )
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int {
        return PixelFormat.TRANSLUCENT
    }
}