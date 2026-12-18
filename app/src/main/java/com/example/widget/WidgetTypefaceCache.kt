package com.example.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.example.model.WidgetFont
import java.util.concurrent.ConcurrentHashMap

object WidgetTypefaceCache {
  private val baseCache = ConcurrentHashMap<WidgetFont, Typeface>()
  private val weightedCache = ConcurrentHashMap<Pair<WidgetFont, Int>, Typeface>()
  private val composeCache = ConcurrentHashMap<WidgetFont, FontFamily>()

  fun get(context: Context, font: WidgetFont, weight: Int = font.defaultWeight): Typeface {
    val clampedWeight = weight.coerceIn(300, 900)
    return weightedCache.getOrPut(font to clampedWeight) {
      val base = baseCache.getOrPut(font) {
        runCatching { ResourcesCompat.getFont(context, font.resId) }.getOrNull()
          ?: Typeface.DEFAULT
      }
      if (font == WidgetFont.ANTON || font == WidgetFont.BEBAS_NEUE) {
        base
      } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Typeface.create(base, clampedWeight, false)
      } else if (clampedWeight >= 600) {
        Typeface.create(base, Typeface.BOLD)
      } else {
        base
      }
    }
  }

  fun apply(paint: Paint, context: Context, font: WidgetFont, weight: Int = font.defaultWeight) {
    val tf = get(context, font, weight)
    paint.typeface = tf
    val needsFakeBold = font != WidgetFont.ANTON &&
      font != WidgetFont.BEBAS_NEUE &&
      weight >= 650 &&
      (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) tf.weight < 600 else !tf.isBold)
    paint.isFakeBoldText = needsFakeBold
  }

  fun composeFamily(font: WidgetFont): FontFamily = composeCache.getOrPut(font) {
    FontFamily(
      Font(font.resId, FontWeight.Normal),
      Font(font.resId, FontWeight.Medium),
      Font(font.resId, FontWeight.SemiBold),
      Font(font.resId, FontWeight.Bold),
      Font(font.resId, FontWeight.ExtraBold),
    )
  }
}
