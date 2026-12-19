package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CitySearchResult
import com.example.model.LocationMode
import com.example.model.RefreshInterval
import com.example.model.TemperatureUnit
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.model.WidgetTapAction
import com.example.ui.CloudSyncStatus
import java.util.Locale

@Composable
fun LayoutTabPanel(
  config: WidgetConfig,
  onUpdate: ((WidgetConfig) -> WidgetConfig) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .navigationBarsPadding(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      SectionLabel(stringResource(R.string.section_time_elements))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        ToggleRow(
          title = stringResource(R.string.label_show_clock),
          icon = Icons.Rounded.Schedule,
          checked = config.showClock,
          testTag = "toggle_show_clock",
          onCheckedChange = { c -> onUpdate { it.copy(showClock = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_show_weekday),
          icon = Icons.Rounded.CalendarToday,
          checked = config.showWeekday,
          enabled = config.showClock,
          testTag = "toggle_show_weekday",
          onCheckedChange = { c -> onUpdate { it.copy(showWeekday = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_show_date),
          icon = Icons.Rounded.DateRange,
          checked = config.showDate,
          enabled = config.showClock,
          testTag = "toggle_show_date",
          onCheckedChange = { c -> onUpdate { it.copy(showDate = c) } },
        )
      }
    }

    item {
      SectionLabel(stringResource(R.string.section_weather_elements))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        ToggleRow(
          title = stringResource(R.string.label_show_condition),
          icon = Icons.Rounded.Cloud,
          checked = config.showCondition,
          testTag = "toggle_show_condition",
          onCheckedChange = { c -> onUpdate { it.copy(showCondition = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_show_weather_icon),
          icon = Icons.Rounded.WbSunny,
          checked = config.showWeatherIcon,
          testTag = "toggle_show_weather_icon",
          onCheckedChange = { c -> onUpdate { it.copy(showWeatherIcon = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_show_aqi),
          icon = Icons.Rounded.Air,
          checked = config.showAqi,
          testTag = "toggle_show_aqi",
          onCheckedChange = { c -> onUpdate { it.copy(showAqi = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_show_high_low),
          icon = Icons.Rounded.SwapVert,
          checked = config.showHighLow,
          testTag = "toggle_show_high_low",
          onCheckedChange = { c -> onUpdate { it.copy(showHighLow = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_show_city),
          icon = Icons.Rounded.LocationCity,
          checked = config.showCity,
          testTag = "toggle_show_city",
          onCheckedChange = { c -> onUpdate { it.copy(showCity = c) } },
        )
      }
    }

    item {
      SectionLabel(stringResource(R.string.section_solar_elements))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        ToggleRow(
          title = stringResource(R.string.label_show_solar),
          icon = Icons.Rounded.WbTwilight,
          checked = config.showSolarTrack,
          testTag = "toggle_show_solar",
          onCheckedChange = { c -> onUpdate { it.copy(showSolarTrack = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_show_sun_times),
          icon = Icons.Rounded.WbSunny,
          checked = config.showSunTimes,
          enabled = config.showSolarTrack,
          testTag = "toggle_show_sun_times",
          onCheckedChange = { c -> onUpdate { it.copy(showSunTimes = c) } },
        )
        CardDivider()
        ToggleRow(
          title = stringResource(R.string.label_show_day_progress),
          icon = Icons.Rounded.Percent,
          checked = config.showDayProgress,
          enabled = config.showSolarTrack,
          testTag = "toggle_show_day_progress",
          onCheckedChange = { c -> onUpdate { it.copy(showDayProgress = c) } },
        )
      }
    }

    item {
      SectionLabel(stringResource(R.string.section_units_tap))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.label_temp_unit),
              style = MaterialTheme.typography.bodyLarge,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              TemperatureUnit.entries.forEachIndexed { idx, unit ->
                SegmentedButton(
                  selected = config.temperatureUnit == unit,
                  onClick = { onUpdate { it.copy(temperatureUnit = unit) } },
                  shape = SegmentedButtonDefaults.itemShape(idx, TemperatureUnit.entries.size),
                  modifier = Modifier.testTag("unit_${unit.id}"),
                ) {
                  Text(unit.symbol)
                }
              }
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.label_tap_action),
              style = MaterialTheme.typography.bodyLarge,
            )
            val tapOptions = listOf(
              WidgetTapAction.REFRESH to stringResource(R.string.tap_refresh),
              WidgetTapAction.CUSTOMIZE to stringResource(R.string.tap_customize),
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              tapOptions.forEachIndexed { idx, (action, label) ->
                SegmentedButton(
                  selected = config.tapAction == action,
                  onClick = { onUpdate { it.copy(tapAction = action) } },
                  shape = SegmentedButtonDefaults.itemShape(idx, tapOptions.size),
                  modifier = Modifier.testTag("tap_action_${action.id}"),
                ) {
                  Text(label)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun DataTabPanel(
  config: WidgetConfig,
  weather: WeatherData?,
  isRefreshing: Boolean,
  cityQuery: String,
  cityResults: List<CitySearchResult>,
  isSearchingCity: Boolean,
  hasSearchedCity: Boolean,
  userDisplayName: String?,
  userEmail: String?,
  syncStatus: CloudSyncStatus,
  onCityQueryChange: (String) -> Unit,
  onClearCitySearch: () -> Unit,
  onSelectCity: (CitySearchResult) -> Unit,
  onUseAutoIp: () -> Unit,
  onRequestGps: () -> Unit,
  onUpdate: ((WidgetConfig) -> WidgetConfig) -> Unit,
  onRefreshNow: () -> Unit,
  onResetDefaults: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .navigationBarsPadding(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      SectionLabel(stringResource(R.string.section_location))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Place,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              val modeLabel = when (config.locationMode) {
                LocationMode.AUTO_IP -> stringResource(R.string.location_mode_auto)
                LocationMode.GPS -> stringResource(R.string.location_mode_gps)
                LocationMode.CUSTOM -> stringResource(R.string.location_mode_custom)
              }
              val activeName = config.customCityName?.takeIf { it.isNotBlank() }
                ?: weather?.cityName?.takeIf { it.isNotBlank() }
                ?: weather?.let { String.format(Locale.US, "%.2f, %.2f", it.lat, it.lon) }
                ?: modeLabel
              Text(
                text = activeName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val tz = weather?.timezone ?: config.customTimeZone ?: "auto"
              Text(
                text = "$modeLabel · $tz",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = config.locationMode == LocationMode.AUTO_IP,
              onClick = onUseAutoIp,
              label = { Text(stringResource(R.string.action_auto_ip)) },
              leadingIcon = {
                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
              },
              modifier = Modifier.testTag("location_auto_ip_chip"),
            )
            FilterChip(
              selected = config.locationMode == LocationMode.GPS,
              onClick = onRequestGps,
              label = { Text(stringResource(R.string.action_use_gps)) },
              leadingIcon = {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
              },
              modifier = Modifier.testTag("location_gps_chip"),
            )
          }

          OutlinedTextField(
            value = cityQuery,
            onValueChange = onCityQueryChange,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
              Text(
                text = stringResource(R.string.hint_search_city),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            leadingIcon = {
              Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
            },
            trailingIcon = {
              if (isSearchingCity) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
              } else if (cityQuery.isNotEmpty()) {
                IconButton(onClick = onClearCitySearch) {
                  Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = stringResource(R.string.action_clear_search),
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("city_search_input"),
          )

          if (cityResults.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column {
                cityResults.forEachIndexed { idx, city ->
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 52.dp)
                      .clickable { onSelectCity(city) }
                      .padding(horizontal = 14.dp, vertical = 8.dp)
                      .testTag("city_result_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Place,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                      Text(
                        text = city.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      if (city.subtitle.isNotBlank()) {
                        Text(
                          text = city.subtitle,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                  if (idx < cityResults.lastIndex) {
                    CardDivider()
                  }
                }
              }
            }
          } else if (hasSearchedCity && !isSearchingCity && cityQuery.trim().length >= 2) {
            Text(
              text = stringResource(R.string.location_no_results),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
          }
        }
      }
    }

    item {
      SectionLabel(stringResource(R.string.section_refresh_interval))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val rows = RefreshInterval.entries.chunked(3)
          rows.forEach { row ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              row.forEach { interval ->
                val selected = config.refreshIntervalMinutes == interval.minutes
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.surfaceContainerHigh,
                  border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onUpdate { it.copy(refreshIntervalMinutes = interval.minutes) } }
                    .testTag("refresh_interval_${interval.minutes}"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = interval.label,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = if (selected) MaterialTheme.colorScheme.onPrimary
                      else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }
          }
          Text(
            text = stringResource(R.string.desc_refresh_interval),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      SectionLabel(stringResource(R.string.section_live_status))
      Spacer(modifier = Modifier.height(8.dp))
      StudioCard {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (weather != null) {
            val unit = config.temperatureUnit
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              MetricChip("TEMP", "${unit.convert(weather.tempCelsius)}${unit.symbol}")
              MetricChip("AQI", weather.aqi?.toString() ?: "--")
              MetricChip("RISE", weather.sunriseLabel(config.use24Hour))
              MetricChip("SET", weather.sunsetLabel(config.use24Hour))
            }
          } else {
            Text(
              text = stringResource(if (isRefreshing) R.string.status_updating else R.string.status_not_synced),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            FilledTonalButton(
              onClick = onRefreshNow,
              enabled = !isRefreshing,
              shape = CircleShape,
              modifier = Modifier
                .weight(1f)
                .testTag("data_refresh_now_button"),
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_refresh_now))
            }
            OutlinedButton(
              onClick = onResetDefaults,
              shape = CircleShape,
              modifier = Modifier.testTag("reset_defaults_button"),
            ) {
              Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_reset_defaults))
            }
          }
        }
      }
    }

    item {
      AccountSyncCard(
        userDisplayName = userDisplayName,
        userEmail = userEmail,
        syncStatus = syncStatus,
        onSignOut = onSignOut,
      )
    }
  }
}

@Composable
private fun MetricChip(label: String, value: String) {
  Column(horizontalAlignment = Alignment.Start) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
