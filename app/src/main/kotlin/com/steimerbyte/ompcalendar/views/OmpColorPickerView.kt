package com.steimerbyte.ompcalendar.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.ompweb.OmpColors
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperTextColor

class OmpColorPickerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {
    companion object {
        private const val HUE_TOUCH_HEIGHT_DP = 48f
        private const val HUE_BAR_HEIGHT_DP = 32f
        private const val GAP_DP = 8f
        private const val DEFAULT_HEIGHT_DP = 240f
        private const val AREA_RADIUS_DP = 12f
        private const val MARKER_RADIUS_DP = 8f
        private const val THUMB_RADIUS_DP = 13f
        private const val MAX_HUE = 359.999f
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val BLACK = 0xFF000000.toInt()
        private const val TRANSPARENT = 0x00000000
        private const val MARKER_SHADOW = 0x99000000.toInt()
        private const val BORDER_ALPHA = 0x66000000
    }

    var onColorChanged: ((Int) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val hueTouchHeight = HUE_TOUCH_HEIGHT_DP * density
    private val gap = GAP_DP * density
    private val defaultHeight = DEFAULT_HEIGHT_DP * density
    private val backgroundColor = context.getProperBackgroundColor()
    private val borderColor = (context.getProperTextColor() and 0x00FFFFFF) or BORDER_ALPHA

    private var hue = 0f
    private var saturation = 1f
    private var value = 1f

    private val svArea = SaturationValueView(context)
    private val hueSlider = HueSliderView(context)

    init {
        svArea.contentDescription = context.getString(R.string.omp_color_picker_sv_description)
        hueSlider.contentDescription = context.getString(R.string.omp_color_picker_hue_description)
        svArea.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        hueSlider.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        addView(svArea)
        addView(hueSlider)
    }

    /** Setzt die Farbe, ohne [onColorChanged] auszuloesen; Hue bleibt bei S=0 oder V=0 erhalten. */
    fun setColor(argb: Int) {
        val hsv = OmpColors.argbToHsv(argb)
        if (hsv[1] > 0f && hsv[2] > 0f) {
            hue = hsv[0]
        }
        saturation = hsv[1]
        value = hsv[2]
        svArea.invalidate()
        hueSlider.invalidate()
    }

    fun getColor(): Int = OmpColors.hsvToArgb(hue, saturation, value)

    private fun updateSaturationValue(newSaturation: Float, newValue: Float) {
        saturation = newSaturation.coerceIn(0f, 1f)
        value = newValue.coerceIn(0f, 1f)
        svArea.invalidate()
        onColorChanged?.invoke(getColor())
    }

    private fun updateHue(newHue: Float) {
        hue = ((newHue % 360f) + 360f) % 360f
        svArea.invalidate()
        hueSlider.invalidate()
        onColorChanged?.invoke(getColor())
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val defaultSize = defaultHeight.toInt()
        val width = resolveSize(defaultSize, widthMeasureSpec)
        val height = resolveSize(defaultSize, heightMeasureSpec)
        val hueHeight = minOf(hueTouchHeight.toInt(), height)
        val svHeight = (height - hueHeight - gap.toInt()).coerceAtLeast(0)
        svArea.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(svHeight, MeasureSpec.EXACTLY)
        )
        hueSlider.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(hueHeight, MeasureSpec.EXACTLY)
        )
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = measuredWidth
        val svBottom = svArea.measuredHeight
        svArea.layout(0, 0, width, svBottom)
        val hueTop = svBottom + gap.toInt()
        hueSlider.layout(0, hueTop, width, hueTop + hueSlider.measuredHeight)
    }

    private inner class SaturationValueView(context: Context) : View(context) {
        private val areaRect = RectF()
        private val areaPath = Path()
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = density
            color = borderColor
        }
        private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            areaRect.set(0f, 0f, w.toFloat(), h.toFloat())
            areaPath.reset()
            val radius = AREA_RADIUS_DP * density
            areaPath.addRoundRect(areaRect, radius, radius, Path.Direction.CW)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width == 0 || height == 0) return

            val pureHue = OmpColors.hsvToArgb(hue, 1f, 1f)
            val saveCount = canvas.save()
            canvas.clipPath(areaPath)
            fillPaint.shader = LinearGradient(
                0f, 0f, width.toFloat(), 0f, WHITE, pureHue, Shader.TileMode.CLAMP
            )
            canvas.drawRect(areaRect, fillPaint)
            fillPaint.shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(), TRANSPARENT, BLACK, Shader.TileMode.CLAMP
            )
            canvas.drawRect(areaRect, fillPaint)
            canvas.restoreToCount(saveCount)
            fillPaint.shader = null

            val radius = AREA_RADIUS_DP * density
            canvas.drawRoundRect(areaRect, radius, radius, borderPaint)

            val markerX = saturation * width
            val markerY = (1f - value) * height
            val markerRadius = MARKER_RADIUS_DP * density
            markerPaint.strokeWidth = 3f * density
            markerPaint.color = MARKER_SHADOW
            canvas.drawCircle(markerX, markerY, markerRadius, markerPaint)
            markerPaint.strokeWidth = 1.5f * density
            markerPaint.color = WHITE
            canvas.drawCircle(markerX, markerY, markerRadius, markerPaint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    val w = width.toFloat().coerceAtLeast(1f)
                    val h = height.toFloat().coerceAtLeast(1f)
                    updateSaturationValue(
                        (event.x / w).coerceIn(0f, 1f),
                        (1f - event.y / h).coerceIn(0f, 1f)
                    )
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    performClick()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }
    }

    private inner class HueSliderView(context: Context) : View(context) {
        private val trackRect = RectF()
        private val trackPath = Path()
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = density
            color = borderColor
        }
        private val thumbFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val thumbStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private var trackLeft = 0f
        private var trackRight = 0f

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            val thumbRadius = THUMB_RADIUS_DP * density
            trackLeft = minOf(thumbRadius, w / 2f)
            trackRight = maxOf(w - thumbRadius, trackLeft)
            val barHeight = HUE_BAR_HEIGHT_DP * density
            val top = (h - barHeight) / 2f
            trackRect.set(trackLeft, top, trackRight, top + barHeight)
            val radius = barHeight / 2f
            trackPath.reset()
            trackPath.addRoundRect(trackRect, radius, radius, Path.Direction.CW)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width == 0 || height == 0) return

            val colors = IntArray(7) { index -> OmpColors.hsvToArgb(index * 60f, 1f, 1f) }
            val positions = FloatArray(7) { index -> index / 6f }
            fillPaint.shader = LinearGradient(
                trackRect.left, 0f, trackRect.right, 0f, colors, positions, Shader.TileMode.CLAMP
            )
            val saveCount = canvas.save()
            canvas.clipPath(trackPath)
            canvas.drawRect(trackRect, fillPaint)
            canvas.restoreToCount(saveCount)
            fillPaint.shader = null

            val radius = trackRect.height() / 2f
            canvas.drawRoundRect(trackRect, radius, radius, borderPaint)

            val centerY = height / 2f
            val thumbX = trackRect.left + (hue / 360f) * trackRect.width()
            val thumbRadius = THUMB_RADIUS_DP * density
            thumbFillPaint.color = OmpColors.hsvToArgb(hue, 1f, 1f)
            canvas.drawCircle(thumbX, centerY, thumbRadius, thumbFillPaint)
            thumbStrokePaint.strokeWidth = 3f * density
            thumbStrokePaint.color = backgroundColor
            canvas.drawCircle(thumbX, centerY, thumbRadius, thumbStrokePaint)
            thumbStrokePaint.strokeWidth = 1.5f * density
            thumbStrokePaint.color = borderColor
            canvas.drawCircle(thumbX, centerY, thumbRadius + 1.5f * density, thumbStrokePaint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    val span = (trackRight - trackLeft).coerceAtLeast(1f)
                    val fraction = ((event.x - trackLeft) / span).coerceIn(0f, 1f)
                    updateHue(fraction * MAX_HUE)
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    performClick()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }
    }
}
