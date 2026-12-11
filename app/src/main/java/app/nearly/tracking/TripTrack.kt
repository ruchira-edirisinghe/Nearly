package app.nearly.tracking

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import app.nearly.data.TravelMode

/**
 * The little journey line in the trip notification: start dot, the stretch you've covered,
 * the zone where the alarm rings, your vehicle riding along it, and the stop at the end.
 * Drawn as a bitmap because notification layouts can't place a view at an arbitrary position.
 */
object TripTrack {
    fun emoji(mode: TravelMode) = when (mode) {
        TravelMode.TRAIN -> "🚆"
        TravelMode.BUS -> "🚌"
        TravelMode.CAR -> "🚗"
        TravelMode.MOTORBIKE -> "🏍️"
        TravelMode.BICYCLE -> "🚲"
        TravelMode.WALK -> "🚶"
    }

    /**
     * @param progress share of the trip done, 0..1.
     * @param ringFrom where along the line the alarm zone starts, 0..1, or null if unknown.
     */
    fun draw(
        widthPx: Int,
        heightPx: Int,
        progress: Float,
        ringFrom: Float?,
        mode: TravelMode,
        dark: Boolean,
        warn: Boolean = false,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val h = heightPx.toFloat()
        val bubble = h * 0.42f
        val left = bubble
        val right = widthPx - h * 0.42f
        val cy = h * 0.55f
        val thick = h * 0.16f
        val track = RectF(left, cy - thick / 2, right, cy + thick / 2)

        val blue = if (dark) 0xFF6E95FF.toInt() else 0xFF1F5EFF.toInt()
        val violet = if (dark) 0xFFA493FF.toInt() else 0xFF7C6CF5.toInt()
        val coral = 0xFFFF5268.toInt()
        val amber = 0xFFFFB020.toInt()

        // Empty track.
        p.color = if (dark) 0xFF2B3352.toInt() else 0xFFE3E8F5.toInt()
        c.drawRoundRect(track, thick, thick, p)

        // Alarm zone: a soft coral stretch before the stop.
        ringFrom?.coerceIn(0f, 0.97f)?.let { f ->
            val x = left + (right - left) * f
            p.color = coral
            p.alpha = if (dark) 110 else 80
            c.drawRoundRect(RectF(x, track.top, right, track.bottom), thick, thick, p)
            p.alpha = 255
        }

        // Covered stretch.
        val prog = progress.coerceIn(0f, 1f)
        val px = left + (right - left) * prog
        if (prog > 0.005f) {
            p.shader = LinearGradient(left, 0f, px.coerceAtLeast(left + 1), 0f, blue, if (warn) amber else violet, Shader.TileMode.CLAMP)
            c.drawRoundRect(RectF(left, track.top, px.coerceAtLeast(left + thick), track.bottom), thick, thick, p)
            p.shader = null
        }

        // Start dot.
        p.color = blue
        c.drawCircle(left, cy, thick * 0.95f, p)

        // The stop: a coral pin head with a white heart.
        p.color = coral
        c.drawCircle(right, cy, h * 0.2f, p)
        p.color = 0xFFFFFFFF.toInt()
        c.drawCircle(right, cy, h * 0.08f, p)

        // Vehicle bubble riding the line.
        val bx = px.coerceIn(left + bubble * 0.2f, right - bubble * 0.2f)
        p.color = if (dark) 0xFF1A2140.toInt() else 0xFFFFFFFF.toInt()
        p.setShadowLayer(h * 0.06f, 0f, h * 0.02f, 0x40000000)
        c.drawCircle(bx, cy, bubble * 0.92f, p)
        p.clearShadowLayer()
        p.style = Paint.Style.STROKE
        p.strokeWidth = h * 0.05f
        p.color = if (warn) amber else blue
        c.drawCircle(bx, cy, bubble * 0.92f, p)
        p.style = Paint.Style.FILL

        p.textSize = bubble * 0.95f
        p.typeface = Typeface.DEFAULT
        p.textAlign = Paint.Align.CENTER
        val fm = p.fontMetrics
        c.drawText(emoji(mode), bx, cy - (fm.ascent + fm.descent) / 2, p)
        return bmp
    }
}
