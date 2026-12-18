package com.example.widget

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.WeatherIconKind

object WidgetVectorIcons {
  fun drawWeatherIcon(
    canvas: Canvas,
    kind: WeatherIconKind,
    cx: Float,
    cy: Float,
    size: Float,
    color: Int,
  ) {
    if (size <= 2f) return
    val scale = size / 24f
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      this.color = color
      strokeWidth = 1.9f
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      this.color = color.withAlphaFraction(0.20f)
    }

    canvas.save()
    canvas.translate(cx - size / 2f, cy - size / 2f)
    canvas.scale(scale, scale)

    when (kind) {
      WeatherIconKind.SUN -> {
        canvas.drawCircle(12f, 12f, 4.5f, fill)
        canvas.drawCircle(12f, 12f, 4.5f, stroke)
        drawSunRays(canvas, 12f, 12f, 7.5f, 10f, stroke)
      }
      WeatherIconKind.MOON -> {
        val path = Path().apply {
          moveTo(20.5f, 13.0f)
          cubicTo(19.3f, 17.5f, 15.2f, 20.8f, 10.4f, 20.6f)
          cubicTo(5.6f, 20.4f, 2.0f, 16.3f, 2.3f, 11.4f)
          cubicTo(2.6f, 7.0f, 6.0f, 3.4f, 10.4f, 3.0f)
          cubicTo(8.5f, 6.8f, 10.0f, 11.5f, 13.8f, 13.4f)
          cubicTo(16.0f, 14.5f, 18.4f, 14.3f, 20.5f, 13.0f)
          close()
        }
        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)
      }
      WeatherIconKind.CLOUD -> {
        val p = cloudPath(offsetY = 1.5f)
        canvas.drawPath(p, fill)
        canvas.drawPath(p, stroke)
      }
      WeatherIconKind.PARTLY_DAY -> {
        canvas.drawLine(14f, 2.5f, 14f, 4.2f, stroke)
        canvas.drawLine(7.8f, 5.0f, 9.0f, 6.2f, stroke)
        canvas.drawLine(20.2f, 5.0f, 19.0f, 6.2f, stroke)
        canvas.drawLine(21.5f, 11f, 19.8f, 11f, stroke)
        canvas.drawCircle(14f, 10.2f, 3.6f, fill)
        canvas.drawCircle(14f, 10.2f, 3.6f, stroke)
        val p = smallCloudPath()
        canvas.drawPath(p, fill)
        canvas.drawPath(p, stroke)
      }
      WeatherIconKind.PARTLY_NIGHT -> {
        val moon = Path().apply {
          moveTo(20.8f, 9.6f)
          cubicTo(19.9f, 12.6f, 16.9f, 14.3f, 13.9f, 13.5f)
          cubicTo(11.1f, 12.8f, 9.4f, 10.0f, 10.1f, 7.2f)
          cubicTo(10.6f, 5.3f, 12.1f, 3.8f, 14.0f, 3.2f)
          cubicTo(12.9f, 5.6f, 13.9f, 8.5f, 16.3f, 9.6f)
          cubicTo(17.8f, 10.3f, 19.4f, 10.2f, 20.8f, 9.6f)
          close()
        }
        canvas.drawPath(moon, fill)
        canvas.drawPath(moon, stroke)
        val p = smallCloudPath()
        canvas.drawPath(p, fill)
        canvas.drawPath(p, stroke)
      }
      WeatherIconKind.RAIN -> {
        val p = cloudPath(offsetY = -1.8f)
        canvas.drawPath(p, fill)
        canvas.drawPath(p, stroke)
        canvas.drawLine(8f, 18.2f, 7.2f, 21f, stroke)
        canvas.drawLine(12.2f, 17.6f, 11.4f, 21.8f, stroke)
        canvas.drawLine(16.4f, 18.2f, 15.6f, 21f, stroke)
      }
      WeatherIconKind.STORM -> {
        val p = cloudPath(offsetY = -1.8f)
        canvas.drawPath(p, fill)
        canvas.drawPath(p, stroke)
        val bolt = Path().apply {
          moveTo(13.2f, 12.6f)
          lineTo(9.8f, 17.4f)
          lineTo(13.2f, 17.4f)
          lineTo(10.6f, 22.0f)
        }
        canvas.drawPath(bolt, stroke)
      }
      WeatherIconKind.SNOW -> {
        val p = cloudPath(offsetY = -1.8f)
        canvas.drawPath(p, fill)
        canvas.drawPath(p, stroke)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          this.color = color
        }
        canvas.drawCircle(8f, 19.2f, 1.3f, dot)
        canvas.drawCircle(12f, 21.0f, 1.3f, dot)
        canvas.drawCircle(16f, 19.2f, 1.3f, dot)
      }
      WeatherIconKind.FOG -> {
        val p = cloudPath(offsetY = -2.2f)
        canvas.drawPath(p, fill)
        canvas.drawPath(p, stroke)
        canvas.drawLine(6.5f, 17.8f, 16.5f, 17.8f, stroke)
        canvas.drawLine(8.5f, 21.0f, 18.0f, 21.0f, stroke)
      }
      WeatherIconKind.WIND -> {
        val p1 = Path().apply {
          moveTo(2f, 12f)
          lineTo(18f, 12f)
          cubicTo(20.6f, 12f, 21.6f, 8.6f, 19.0f, 7.6f)
          cubicTo(17.5f, 7.0f, 16.0f, 8.2f, 16.3f, 9.6f)
        }
        val p2 = Path().apply {
          moveTo(2f, 8f)
          lineTo(10f, 8f)
          cubicTo(12.2f, 8f, 12.6f, 4.9f, 10.4f, 4.5f)
        }
        val p3 = Path().apply {
          moveTo(2f, 16f)
          lineTo(13.5f, 16f)
          cubicTo(16.0f, 16f, 16.2f, 19.6f, 13.6f, 19.8f)
        }
        canvas.drawPath(p1, stroke)
        canvas.drawPath(p2, stroke)
        canvas.drawPath(p3, stroke)
      }
    }

    canvas.restore()
  }

  fun drawSunHorizonIcon(
    canvas: Canvas,
    isSunrise: Boolean,
    cx: Float,
    cy: Float,
    size: Float,
    color: Int,
  ) {
    val scale = size / 24f
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      this.color = color
      strokeWidth = 2.1f
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    canvas.save()
    canvas.translate(cx - size / 2f, cy - size / 2f)
    canvas.scale(scale, scale)

    // Arrow
    if (isSunrise) {
      canvas.drawLine(12f, 2.5f, 12f, 9.2f, stroke)
      canvas.drawLine(8.5f, 6.0f, 12f, 2.5f, stroke)
      canvas.drawLine(15.5f, 6.0f, 12f, 2.5f, stroke)
    } else {
      canvas.drawLine(12f, 2.5f, 12f, 9.2f, stroke)
      canvas.drawLine(8.5f, 5.8f, 12f, 9.2f, stroke)
      canvas.drawLine(15.5f, 5.8f, 12f, 9.2f, stroke)
    }
    // Rays
    canvas.drawLine(4.9f, 11.2f, 6.4f, 12.7f, stroke)
    canvas.drawLine(19.1f, 11.2f, 17.6f, 12.7f, stroke)
    canvas.drawLine(2.2f, 18f, 4.4f, 18f, stroke)
    canvas.drawLine(19.6f, 18f, 21.8f, 18f, stroke)
    // Dome & horizon
    canvas.drawArc(RectF(8f, 14f, 16f, 22f), 180f, 180f, false, stroke)
    canvas.drawLine(2.5f, 21.5f, 21.5f, 21.5f, stroke)

    canvas.restore()
  }

  fun drawMarkerIcon(
    canvas: Canvas,
    isNight: Boolean,
    cx: Float,
    cy: Float,
    size: Float,
  ) {
    val scale = size / 24f
    canvas.save()
    canvas.translate(cx - size / 2f, cy - size / 2f)
    canvas.scale(scale, scale)

    if (!isNight) {
      val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FFE066")
      }
      val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FF8F00")
        strokeWidth = 1.6f
      }
      val rays = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FFB703")
        strokeWidth = 2.1f
        strokeCap = Paint.Cap.ROUND
      }
      canvas.drawCircle(12f, 12f, 4.8f, fill)
      canvas.drawCircle(12f, 12f, 4.8f, ring)
      drawSunRays(canvas, 12f, 12f, 7.6f, 10.1f, rays)
    } else {
      val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#1E293B")
      }
      val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#E2E8F0")
        strokeWidth = 1.6f
      }
      val crescent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#CBD5E1")
      }
      canvas.drawCircle(12f, 12f, 6.8f, disc)
      canvas.drawCircle(12f, 12f, 6.8f, rim)
      val cPath = Path().apply {
        moveTo(15.2f, 7.6f)
        cubicTo(11.4f, 6.8f, 8.2f, 10.2f, 9.5f, 14.0f)
        cubicTo(9.9f, 15.1f, 10.6f, 16.0f, 11.6f, 16.5f)
        cubicTo(10.8f, 13.0f, 12.2f, 9.6f, 15.2f, 7.6f)
        close()
      }
      canvas.drawPath(cPath, crescent)
    }

    canvas.restore()
  }

  private fun drawSunRays(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    inner: Float,
    outer: Float,
    paint: Paint,
  ) {
    for (i in 0 until 8) {
      val angle = Math.toRadians(i * 45.0)
      val cos = kotlin.math.cos(angle).toFloat()
      val sin = kotlin.math.sin(angle).toFloat()
      canvas.drawLine(cx + cos * inner, cy + sin * inner, cx + cos * outer, cy + sin * outer, paint)
    }
  }

  private fun cloudPath(offsetY: Float): Path = Path().apply {
    moveTo(7.8f, 16.8f + offsetY)
    lineTo(16.8f, 16.8f + offsetY)
    cubicTo(20.0f, 16.8f + offsetY, 21.8f, 14.4f + offsetY, 21.5f, 11.8f + offsetY)
    cubicTo(21.2f, 9.5f + offsetY, 19.3f, 8.1f + offsetY, 17.0f, 8.3f + offsetY)
    cubicTo(16.1f, 5.2f + offsetY, 13.2f, 3.4f + offsetY, 10.1f, 4.0f + offsetY)
    cubicTo(7.3f, 4.5f + offsetY, 5.2f, 6.9f + offsetY, 5.1f, 9.8f + offsetY)
    cubicTo(3.1f, 10.5f + offsetY, 2.2f, 12.6f + offsetY, 2.9f, 14.5f + offsetY)
    cubicTo(3.6f, 16.0f + offsetY, 5.4f, 16.8f + offsetY, 7.8f, 16.8f + offsetY)
    close()
  }

  private fun smallCloudPath(): Path = Path().apply {
    moveTo(6.2f, 20.6f)
    lineTo(13.6f, 20.6f)
    cubicTo(15.9f, 20.6f, 17.2f, 19.0f, 16.9f, 17.0f)
    cubicTo(16.7f, 15.4f, 15.2f, 14.4f, 13.5f, 14.6f)
    cubicTo(12.8f, 12.4f, 10.6f, 11.2f, 8.3f, 11.7f)
    cubicTo(6.2f, 12.2f, 4.7f, 14.0f, 4.7f, 16.1f)
    cubicTo(3.0f, 16.6f, 2.4f, 18.2f, 3.2f, 19.5f)
    cubicTo(3.8f, 20.2f, 4.9f, 20.6f, 6.2f, 20.6f)
    close()
  }
}
