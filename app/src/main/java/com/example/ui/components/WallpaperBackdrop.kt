package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WallpaperPreset(
  val id: String,
  val label: String,
  val swatchTop: Color,
  val swatchBottom: Color,
  val isBrightTop: Boolean,
)

val WallpaperPresets = listOf(
  WallpaperPreset("forest", "Emerald Dusk", Color(0xFF0E3D37), Color(0xFF071614), false),
  WallpaperPreset("twilight", "Twilight Dunes", Color(0xFF28204B), Color(0xFFC26444), false),
  WallpaperPreset("aurora", "Aurora Night", Color(0xFF0B152C), Color(0xFF1D7A6E), false),
  WallpaperPreset("alpine", "Bright Alpine", Color(0xFF9AC5E8), Color(0xFFEAF1F6), true),
  WallpaperPreset("obsidian", "Carbon Studio", Color(0xFF1E2226), Color(0xFF0B0D0F), false),
)

@Composable
fun WallpaperBackdrop(
  presetId: String,
  customUri: String?,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val decodedBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = customUri) {
    value = if (customUri.isNullOrBlank()) null else loadSampledBitmap(context, customUri)
  }

  Box(modifier = modifier) {
    val bmp = decodedBitmap
    if (bmp != null) {
      Image(
        bitmap = bmp,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      ProceduralWallpaper(presetId = presetId, modifier = Modifier.fillMaxSize())
    }
  }
}

@Composable
private fun ProceduralWallpaper(presetId: String, modifier: Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    when (presetId) {
      "twilight" -> {
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(
              Color(0xFF181533),
              Color(0xFF3E2654),
              Color(0xFF8C4552),
              Color(0xFFD97E54),
            )
          )
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0xAAFFD08A), Color.Transparent),
            center = Offset(w * 0.72f, h * 0.42f),
            radius = w * 0.48f,
          ),
          center = Offset(w * 0.72f, h * 0.42f),
          radius = w * 0.48f,
        )
        val backDune = Path().apply {
          moveTo(0f, h * 0.72f)
          cubicTo(w * 0.30f, h * 0.56f, w * 0.65f, h * 0.80f, w, h * 0.62f)
          lineTo(w, h)
          lineTo(0f, h)
          close()
        }
        drawPath(backDune, Color(0x6622132B))
        val frontDune = Path().apply {
          moveTo(0f, h * 0.84f)
          cubicTo(w * 0.38f, h * 0.74f, w * 0.72f, h * 0.90f, w, h * 0.76f)
          lineTo(w, h)
          lineTo(0f, h)
          close()
        }
        drawPath(frontDune, Color(0x99160C1C))
      }
      "aurora" -> {
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(Color(0xFF060B18), Color(0xFF0D1E38), Color(0xFF071B24)),
            start = Offset.Zero,
            end = Offset(w, h),
          )
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0x9942F5C5), Color(0x331B9E85), Color.Transparent),
            center = Offset(w * 0.25f, h * 0.32f),
            radius = w * 0.62f,
          ),
          center = Offset(w * 0.25f, h * 0.32f),
          radius = w * 0.62f,
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0x886C7CFF), Color(0x224148B8), Color.Transparent),
            center = Offset(w * 0.82f, h * 0.28f),
            radius = w * 0.56f,
          ),
          center = Offset(w * 0.82f, h * 0.28f),
          radius = w * 0.56f,
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0x5536C7F0), Color.Transparent),
            center = Offset(w * 0.52f, h * 0.86f),
            radius = w * 0.58f,
          ),
          center = Offset(w * 0.52f, h * 0.86f),
          radius = w * 0.58f,
        )
      }
      "alpine" -> {
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(
              Color(0xFF6EAAD9),
              Color(0xFFAAD0EC),
              Color(0xFFDCEBF5),
              Color(0xFFF3F7FA),
            )
          )
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0xCCFFF8E1), Color.Transparent),
            center = Offset(w * 0.20f, h * 0.22f),
            radius = w * 0.45f,
          ),
          center = Offset(w * 0.20f, h * 0.22f),
          radius = w * 0.45f,
        )
        val ridge1 = Path().apply {
          moveTo(0f, h * 0.78f)
          lineTo(w * 0.28f, h * 0.58f)
          lineTo(w * 0.56f, h * 0.74f)
          lineTo(w * 0.84f, h * 0.54f)
          lineTo(w, h * 0.68f)
          lineTo(w, h)
          lineTo(0f, h)
          close()
        }
        drawPath(ridge1, Color(0x886E92B2))
        val ridge2 = Path().apply {
          moveTo(0f, h * 0.86f)
          lineTo(w * 0.36f, h * 0.72f)
          lineTo(w * 0.68f, h * 0.84f)
          lineTo(w, h * 0.70f)
          lineTo(w, h)
          lineTo(0f, h)
          close()
        }
        drawPath(ridge2, Color(0xAA4A6A87))
      }
      "obsidian" -> {
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(Color(0xFF1A1D21), Color(0xFF0E1013), Color(0xFF171A1E)),
            start = Offset.Zero,
            end = Offset(w, h),
          )
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0x33FFFFFF), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.15f),
            radius = w * 0.65f,
          ),
          center = Offset(w * 0.5f, h * 0.15f),
          radius = w * 0.65f,
        )
      }
      else -> {
        // Emerald Dusk
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(Color(0xFF061311), Color(0xFF0D2E29), Color(0xFF081A17)),
            start = Offset(0f, 0f),
            end = Offset(w, h),
          )
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0x802FC4AE), Color(0x22106B5E), Color.Transparent),
            center = Offset(w * 0.18f, h * 0.24f),
            radius = w * 0.62f,
          ),
          center = Offset(w * 0.18f, h * 0.24f),
          radius = w * 0.62f,
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0x70E8A44A), Color(0x22784812), Color.Transparent),
            center = Offset(w * 0.88f, h * 0.78f),
            radius = w * 0.58f,
          ),
          center = Offset(w * 0.88f, h * 0.78f),
          radius = w * 0.58f,
        )
        val hill = Path().apply {
          moveTo(0f, h * 0.80f)
          cubicTo(w * 0.34f, h * 0.64f, w * 0.68f, h * 0.88f, w, h * 0.70f)
          lineTo(w, h)
          lineTo(0f, h)
          close()
        }
        drawPath(hill, Color(0x6604100E))
      }
    }
  }
}

private suspend fun loadSampledBitmap(context: Context, uriStr: String): ImageBitmap? =
  withContext(Dispatchers.IO) {
    runCatching {
      val uri = Uri.parse(uriStr)
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
      val maxSide = 1200
      var sample = 1
      while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
        sample *= 2
      }
      val opts = BitmapFactory.Options().apply { inSampleSize = sample }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
      }
    }.getOrNull()
  }
