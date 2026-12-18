package com.example

import com.example.model.AqiCalculator
import com.example.model.TemperatureUnit
import com.example.model.TimeFormatUtils
import com.example.model.WeatherIconKind
import com.example.model.WmoWeatherMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SolsticeLogicUnitTest {

  @Test
  fun pm25ConvertsToUsAqiBreakpoints() {
    assertEquals(0, AqiCalculator.pm25ToUsAqi(0.0))
    assertEquals(50, AqiCalculator.pm25ToUsAqi(12.0))
    assertEquals(100, AqiCalculator.pm25ToUsAqi(35.4))
    assertEquals(150, AqiCalculator.pm25ToUsAqi(55.4))
    assertEquals(500, AqiCalculator.pm25ToUsAqi(600.0))
  }

  @Test
  fun temperatureUnitConvertsAndRounds() {
    assertEquals(24, TemperatureUnit.CELSIUS.convert(24.4))
    assertEquals(32, TemperatureUnit.FAHRENHEIT.convert(0.0))
    assertEquals(212, TemperatureUnit.FAHRENHEIT.convert(100.0))
  }

  @Test
  fun timeFormatUtilsParsesAndFormatsSolarTimes() {
    assertEquals(394, TimeFormatUtils.parseTimeToMinutes("2026-12-18T06:34"))
    assertEquals(1076, TimeFormatUtils.parseTimeToMinutes("5:56 PM"))
    assertEquals("6:34 AM", TimeFormatUtils.formatMinutesLabel(394, use24Hour = false))
    assertEquals("06:34", TimeFormatUtils.formatMinutesLabel(394, use24Hour = true))
    assertEquals("5:56 PM", TimeFormatUtils.formatMinutesLabel(1076, use24Hour = false))
  }

  @Test
  fun wmoMapperResolvesConditionsAndDayNightIcons() {
    assertEquals("Clear", WmoWeatherMapper.codeToCondition(0))
    assertEquals("Thunderstorm", WmoWeatherMapper.codeToCondition(95))
    assertEquals(WeatherIconKind.SUN, WmoWeatherMapper.resolveIconKind("Clear", isNight = false))
    assertEquals(WeatherIconKind.MOON, WmoWeatherMapper.resolveIconKind("Clear", isNight = true))
    assertEquals(WeatherIconKind.PARTLY_NIGHT, WmoWeatherMapper.resolveIconKind("Partly Cloudy", isNight = true))
    assertEquals(WeatherIconKind.STORM, WmoWeatherMapper.resolveIconKind("Thunderstorm", isNight = false))
    assertEquals(WeatherIconKind.CLOUD, WmoWeatherMapper.resolveIconKind("Cloudy", isNight = false))
    assertEquals(WeatherIconKind.RAIN, WmoWeatherMapper.resolveIconKind("Heavy Showers", isNight = false))

    val noon = TimeFormatUtils.zonedParts(1_700_049_600_000L, "UTC") // 12:00 UTC
    assertFalse(TimeFormatUtils.isNight(noon, sunriseMinutes = 360, sunsetMinutes = 1080))
    assertTrue(TimeFormatUtils.isNight(noon, sunriseMinutes = 900, sunsetMinutes = 1200))
  }
}
