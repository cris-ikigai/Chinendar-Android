package org.chinendar.android

import android.location.Geocoder
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.round

internal fun placeName(city: String?, country: String?): String? {
    if (city.isNullOrBlank() || country.isNullOrBlank()) return null
    return listOf(city.trim(), country.trim()).distinct().joinToString(", ")
}

@Composable
internal fun placeLabel(screen: Screen): String {
    val fallback = screen.zone.id.replace('_', ' ')
    if (!screen.options.resolvePlace) return fallback
    val site = screen.site ?: return fallback
    val context = LocalContext.current.applicationContext
    val locale = LocalConfiguration.current.locales[0]
    // Keep fine GPS coordinates out of locality requests and ignore minor GPS jitter.
    val lat = round(site.latitude * 100) / 100
    val lon = round(site.longitude * 100) / 100
    var name by remember(lat, lon, locale) { mutableStateOf<String?>(null) }
    LaunchedEffect(lat, lon, locale) {
        name = withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext null
                @Suppress("DEPRECATION")
                Geocoder(context, locale).getFromLocation(lat, lon, 3)
                    ?.firstNotNullOfOrNull { placeName(it.locality, it.countryName) }
            } catch (_: IOException) {
                null
            } catch (_: RuntimeException) {
                null
            }
        }
    }
    return name ?: fallback
}
