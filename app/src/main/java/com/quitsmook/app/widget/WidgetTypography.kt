package com.quitsmook.app.widget

import android.content.res.Resources
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.Layout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import android.widget.RemoteViews
import kotlin.math.min
import kotlin.math.roundToInt

/** Dimensions are in dp until the last step. Honor font scaling up to the available
 * line and height budget. Measure with the same typeface as the launcher view. */
internal class WidgetTypography(private val resources: Resources, width: Int, height: Int) {
    private val density = resources.displayMetrics.density
    private val edge = min(width, height)
    private val scale = (edge / 156f).coerceIn(.7f, 1.28f)
    val compact = edge < 132
    val inset = (edge * .092f).roundToInt().coerceIn(9, 22)
    val available = width - 2 * inset
    val label = scaled(13f, 11.5f, 16f)
    val caption = scaled(13f, 11f, 16f)
    val number = scaled(36f, 25f, 46f)
    val headline = scaled(19f, 14f, 24f)
    val timer = scaled(17f, 14f, 21f)
    private val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG)

    private fun scaled(sp: Float, low: Float, high: Float): Float {
        val base = (sp * scale).coerceIn(low, high)
        val requested = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, base, resources.displayMetrics) / density
        return requested.coerceIn(base * .95f, base * 1.2f)
    }

    fun px(dp: Int) = (dp * density).roundToInt()
    fun RemoteViews.size(id: Int, dp: Float) = setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_PX, dp * density)

    fun fit(text: CharSequence, preferred: Float, width: Int = available, bold: Boolean = false,
            lines: Int = 1, minSize: Float = 11f): Float {
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        val limit = px(width) - 2
        var size = preferred
        while (size > minSize) {
            paint.textSize = density * size
            val fits = if (lines == 1) Layout.getDesiredWidth(text, paint) <= limit
                else StaticLayout.Builder.obtain(text, 0, text.length, paint, limit.coerceAtLeast(1))
                    .setIncludePad(false).build().lineCount <= lines
            if (fits) break
            size -= .5f
        }
        return size.coerceAtLeast(minSize)
    }

    fun healthTitle(text: String): String {
        if (fit(text, headline, bold = true) >= headline * .98f) return text
        // Preserve complete phrases when a timeline title spans two lines.
        val breakAt = when (text) {
            "血液携氧状况开始改善" -> 6
            "血中尼古丁逐渐减少" -> 5
            "味觉和嗅觉可能变敏锐" -> 5
            "咳嗽和气短可能逐渐减少" -> 5
            "冠心病额外风险下降" -> 5
            "口腔、咽和喉癌风险降低" -> 7
            "肺癌额外风险下降" -> 4
            "冠心病风险进一步靠近不吸烟者" -> 8
            "多种癌症风险继续下降" -> 6
            "宫颈癌额外风险下降" -> 5
            else -> text.length / 2
        }
        return text.take(breakAt) + "\n" + text.drop(breakAt)
    }

    fun metric(value: String, suffix: String, color: Int, ratio: Float = .5f): CharSequence {
        if (suffix.isEmpty()) return value
        return SpannableString(value + suffix).apply {
            setSpan(RelativeSizeSpan(ratio), value.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(color), value.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
