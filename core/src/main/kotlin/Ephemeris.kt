// Adapted from Leo Liu's CelestialSystem and Chinendar. GPL v3. See docs/FASE_0.md.
package chinendar

import java.time.*
import kotlin.math.*

data class AnnualEvents(val terms: List<Instant>, val phases: List<Instant>, val firstIsNew: Boolean)

// Foundation Date stores binary64 seconds relative to 2001-01-01. Matching
// that rounding matters when an hour coincides with a quarter tick.
internal fun Instant.referenceSeconds() = (epochSecond - 978307200L) + nano/1e9
internal fun fromReference(value: Double): Instant {
    val seconds = floor(value).toLong()
    return Instant.ofEpochSecond(seconds+978307200L, ((value-seconds)*1e9).roundToLong())
}

interface Ephemeris {
    fun events(year: Int): AnnualEvents
    fun apparentDayStart(time: Instant, longitude: Double): Instant
}

class LocalEphemeris(input: java.io.InputStream) : Ephemeris {
    // Each year stores the phase count, first phase and 49 signed UTC second offsets.
    private val table = java.nio.ByteBuffer.wrap(input.readBytes())
    init {
        require(table.limit() == 1101 * 198)
    }

    override fun events(year: Int): AnnualEvents {
        require(year in 1900..3000)
        val data = table.duplicate()
        data.position((year - 1900) * 198)
        val count = data.get().toInt()
        require(count in 24..25)
        val firstIsNew = data.get().toInt() == 1
        val base = LocalDate.of(year, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC)
        fun read() = base.plusSeconds(data.int.toLong())
        return AnnualEvents(List(24) { read() }, List(count) { read() }, firstIsNew)
    }

    override fun apparentDayStart(time: Instant, longitude: Double): Instant {
        require(longitude in -180.0..180.0)
        val seconds = longitude * 240
        val offset = ZoneOffset.ofTotalSeconds((seconds + 0.5 * sign(seconds)).toInt())
        var seed = time.atOffset(offset).toLocalDate().atStartOfDay().toInstant(offset)
        var start = midnight(seed, longitude)
        while (start > time) {
            seed = seed.minusSeconds(86400)
            start = midnight(seed, longitude)
        }
        while (time >= start.plusSeconds(82800)) {
            seed = seed.plusSeconds(86400)
            val next = midnight(seed, longitude)
            if (next > time) break
            start = next
        }
        return start
    }

    // PlanetModel.swift, Sun only. Keep the original iteration thresholds.
    private fun midnight(seed: Instant, longitude: Double): Instant {
        var time = seed
        repeat(10) {
            val t = orbitalDays(time)
            val tilt = (23.4393 - 3.563e-7*t)*PI/180
            val perihelion = (282.9404 + 4.70935e-5*t)*PI/180
            val e = 0.016709 - 1.151e-9*t
            val mean = (356.0470 + 0.9856002585*t)*PI/180
            var anomaly = mean + e*sin(mean)*(1 + e*cos(mean))
            for (step in 1..10) {
                val correction = (anomaly - e*sin(anomaly) - mean)/(1 - e*cos(anomaly))
                if (abs(correction) <= 1e-5) break
                anomaly -= correction
            }
            val angle = atan2(sqrt(1-e*e)*sin(anomaly), cos(anomaly)-e) + perihelion
            val ra = atan2(sin(angle)*cos(tilt), cos(angle))
            val sidereal = mean + perihelion + PI + (t-floor(t))*2*PI + longitude*PI/180
            val turns = (ra - sidereal + PI)/PI
            val delta = (turns - 2*floor((turns+1)/2))*43082.04
            if (abs(delta) < 1) return time
            time = fromReference(time.referenceSeconds() + delta)
        }
        error("Solar midnight did not converge for $seed at $longitude")
    }
}

internal fun orbitalDays(time: Instant): Double {
    val utc = time.atOffset(ZoneOffset.UTC)
    val y = utc.year
    val m = utc.monthValue
    val days = 367*y - 7*(y+(m+9)/12)/4 - 3*((y+(m-9)/7)/100+1)/4 +
        275*m/9 + utc.dayOfMonth - 730515
    return days + utc.toLocalTime().toNanoOfDay() / 86_400_000_000_000.0
}
