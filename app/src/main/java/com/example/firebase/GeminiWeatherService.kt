package com.example.firebase

import android.util.Log
import com.example.model.AppearanceMode
import com.example.model.TemperatureUnit
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.model.WidgetFont
import com.example.model.WidgetThemePreset
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiWeatherService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val STRUCTURED_MAX_OUTPUT_TOKENS = 4096

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

sealed interface AiBriefingState {
  data object Idle : AiBriefingState
  data object Loading : AiBriefingState
  data class Streaming(val text: String) : AiBriefingState
  data class Success(val text: String) : AiBriefingState
  data class Error(val message: String) : AiBriefingState
}

data class AiStyleSuggestion(
  val title: String,
  val rationale: String,
  val appearanceMode: AppearanceMode,
  val themePreset: WidgetThemePreset,
  val clockFont: WidgetFont,
  val bodyFont: WidgetFont,
  val backgroundOpacity: Float,
  val cornerRadiusDp: Float,
  val twoToneClock: Boolean,
  val ambientGlow: Boolean,
  val textShadow: Boolean,
) {
  fun applyTo(base: WidgetConfig): WidgetConfig = base.copy(
    appearanceMode = appearanceMode,
    themePreset = themePreset,
    clockFont = clockFont,
    bodyFont = bodyFont,
    backgroundOpacity = backgroundOpacity.coerceIn(0f, 1f),
    hasCustomOpacity = true,
    cornerRadiusDp = cornerRadiusDp.coerceIn(0f, 40f),
    twoToneClock = twoToneClock,
    ambientGlow = ambientGlow,
    textShadow = textShadow,
  )
}

sealed interface AiStyleUiState {
  data object Idle : AiStyleUiState
  data object Loading : AiStyleUiState
  data class Success(val suggestion: AiStyleSuggestion) : AiStyleUiState
  data class Error(val message: String) : AiStyleUiState
}

class GeminiWeatherService {
  private val briefingInstruction by lazy {
    content {
      text(
        "You are the concise weather assistant inside Solstice, a home screen weather widget app. " +
          "Write 3 to 4 crisp, friendly plain-text sentences (no markdown bullets, headings, or asterisks). " +
          "Cover what the weather feels like right now, what to wear, and one practical outdoor or air-quality tip. " +
          "Use the exact temperature unit requested."
      )
    }
  }

  private val styleInstruction by lazy {
    content {
      text(
        "You are an Android home screen widget designer for Solstice. " +
          "Pick a cohesive, tasteful visual configuration matching the user's mood prompt and current weather. " +
          "Ensure strong readability over wallpapers and return strictly valid JSON matching the schema."
      )
    }
  }

  private val styleSchema by lazy {
    Schema.obj(
      properties = mapOf(
        "title" to Schema.string(description = "Short evocative 2 to 3 word style title"),
        "rationale" to Schema.string(description = "One brief sentence explaining the visual pairing"),
        "appearanceMode" to Schema.enumeration(
          values = AppearanceMode.entries.map { it.id },
          description = "Widget light/dark/auto mode",
        ),
        "themePreset" to Schema.enumeration(
          values = WidgetThemePreset.entries
            .filter { it != WidgetThemePreset.DYNAMIC }
            .map { it.id },
          description = "Widget color palette preset",
        ),
        "clockFont" to Schema.enumeration(
          values = WidgetFont.entries.map { it.id },
          description = "Display typeface ID for the widget clock",
        ),
        "bodyFont" to Schema.enumeration(
          values = WidgetFont.bodyFonts.map { it.id },
          description = "Clean readable typeface ID for weather and labels",
        ),
        "backgroundOpacity" to Schema.double(
          description = "Glass background opacity between 0.15 and 0.90",
        ),
        "cornerRadiusDp" to Schema.integer(
          description = "Corner radius in dp between 8 and 38",
        ),
        "twoToneClock" to Schema.boolean(
          description = "Whether minutes are tinted with the active accent color",
        ),
        "ambientGlow" to Schema.boolean(
          description = "Whether soft radial corner accent glow is enabled",
        ),
        "textShadow" to Schema.boolean(
          description = "Whether subtle text contrast shadow is enabled",
        ),
      ),
    )
  }

  private fun createBriefingModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = briefingInstruction,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
    )

  private fun createStyleModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = styleInstruction,
      generationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = styleSchema
        maxOutputTokens = STRUCTURED_MAX_OUTPUT_TOKENS
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
    )

  private val primaryBriefingModel by lazy {
    createBriefingModel(PRIMARY_MODEL, ThinkingLevel.LOW)
  }

  private val fallbackBriefingModel by lazy {
    createBriefingModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
  }

  private val primaryStyleModel by lazy {
    createStyleModel(PRIMARY_MODEL, ThinkingLevel.LOW)
  }

  private val fallbackStyleModel by lazy {
    createStyleModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun streamWeatherBriefing(
    weather: WeatherData,
    unit: TemperatureUnit,
    use24Hour: Boolean,
    onAttemptStart: () -> Unit,
    onPartialText: (String) -> Unit,
  ): String {
    val city = weather.cityName?.takeIf { it.isNotBlank() } ?: "Current location"
    val temp = "${unit.convert(weather.tempCelsius)}${unit.symbol}"
    val high = "${unit.convert(weather.highCelsius)}${unit.symbol}"
    val low = "${unit.convert(weather.lowCelsius)}${unit.symbol}"
    val aqiText = weather.aqi?.toString() ?: "unavailable"
    val prompt = buildString {
      append("Location: $city. ")
      append("Condition: ${weather.condition}. ")
      append("Temperature: $temp (high $high, low $low). ")
      append("US AQI: $aqiText. ")
      append("Sunrise: ${weather.sunriseLabel(use24Hour)}, Sunset: ${weather.sunsetLabel(use24Hour)}. ")
      append("Give a brief, practical weather briefing.")
    }

    val fullText = runWithFallback(primaryBriefingModel, fallbackBriefingModel) { model ->
      onAttemptStart()
      val accumulated = StringBuilder()
      model.generateContentStream(prompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          onPartialText(accumulated.toString())
        }
      }
      accumulated.toString().trim()
    }
    require(fullText.isNotBlank()) { "Gemini returned an empty briefing." }
    return fullText
  }

  suspend fun generateWidgetStyle(
    vibePrompt: String,
    weather: WeatherData?,
    unit: TemperatureUnit,
  ): AiStyleSuggestion {
    val cleanedPrompt = vibePrompt.trim().take(240)
    val weatherContext = if (weather != null) {
      val city = weather.cityName?.takeIf { it.isNotBlank() } ?: "current location"
      "Current weather in $city: ${weather.condition}, ${unit.convert(weather.tempCelsius)}${unit.symbol}."
    } else {
      "Current weather is not loaded yet."
    }
    val prompt = if (cleanedPrompt.isNotEmpty()) {
      "User mood or style request: \"$cleanedPrompt\". $weatherContext"
    } else {
      "Design a widget style tailored to the current weather. $weatherContext"
    }

    val jsonString = runWithFallback(primaryStyleModel, fallbackStyleModel) { model ->
      val buffer = StringBuilder()
      model.generateContentStream(prompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          buffer.append(delta)
        }
      }
      buffer.toString().trim()
    }
    require(jsonString.isNotBlank()) { "Gemini returned an empty style suggestion." }

    // Structured output with responseSchema guarantees raw JSON without markdown fences.
    val json = JSONObject(jsonString)
    val rawPreset = WidgetThemePreset.fromId(json.optString("themePreset"))
    val safePreset = if (rawPreset == WidgetThemePreset.DYNAMIC) WidgetThemePreset.OBSIDIAN_MINT else rawPreset
    val bodyFontCandidate = WidgetFont.fromId(json.optString("bodyFont"), WidgetFont.PLUS_JAKARTA_SANS)
    val safeBodyFont = if (bodyFontCandidate.allowBody) bodyFontCandidate else WidgetFont.PLUS_JAKARTA_SANS

    return AiStyleSuggestion(
      title = json.optString("title", "Custom Vibe").trim().ifEmpty { "Custom Vibe" }.take(MAX_PRESET_NAME_LENGTH),
      rationale = json.optString("rationale", "Balanced for legibility and mood.").trim(),
      appearanceMode = AppearanceMode.fromId(json.optString("appearanceMode")),
      themePreset = safePreset,
      clockFont = WidgetFont.fromId(json.optString("clockFont"), WidgetFont.ANTON),
      bodyFont = safeBodyFont,
      backgroundOpacity = json.optDouble("backgroundOpacity", 0.46).coerceIn(0.15, 0.90).toFloat(),
      cornerRadiusDp = json.optInt("cornerRadiusDp", 28).coerceIn(8, 38).toFloat(),
      twoToneClock = json.optBoolean("twoToneClock", true),
      ambientGlow = json.optBoolean("ambientGlow", true),
      textShadow = json.optBoolean("textShadow", true),
    )
  }
}
