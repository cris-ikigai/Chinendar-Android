// Adapted from Chinendar Calendar.swift, Leo Liu, GPLv3.
package chinendar

import java.time.*
import io.github.cosinekitty.astronomy.Body as Target
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.searchHourAngle
import io.github.cosinekitty.astronomy.searchRiseSet
import kotlin.math.*

enum class Body { MOON, MERCURY, VENUS, MARS, JUPITER, SATURN }
enum class SkyEvent { MIDNIGHT, SUNRISE, NOON, SUNSET, MOONRISE, HIGH_MOON, MOONSET }
enum class PolarState { DAY, NIGHT }
data class BodyPosition(val body: Body, val fraction: Double, val rightAscension: Double)
data class SkyTime(val event: SkyEvent, val instant: Instant, val dayFraction: Float, val hourFraction: Float?)
data class Astronomy(val positions: List<BodyPosition>, val times: List<SkyTime>, val polar: PolarState?)

internal class SkyCalculator(private val config: CalendarConfig) {
    private data class Day(val start: Instant, val end: Instant, val events: Map<SkyEvent,Instant>, val polar: PolarState?)
    private var cached: Day? = null

    fun calculate(r: Reading, annual: Scale): Astronomy {
        val bodies = SolarSystem.frame(r.instant,config.location).bodies
        val baseline = Duration.between(annual.from,r.instant).toNanos().toDouble() /
            Duration.between(annual.from,annual.until).toNanos()
        val positions = Body.entries.map { body ->
            val ra = bodies[body.ordinal+1].ra
            val x = baseline+(ra-bodies[0].ra)/(2*PI)
            BodyPosition(body,x-floor(x),ra)
        }
        val site = config.location ?: return Astronomy(positions,emptyList(),null)
        val day = Scale(r.startOfDay,r.nextDay)
        val hour = Scale(r.startOfHour,r.endOfHour)
        val data = daily(day,site)
        val times = data.events.map { (event,t) ->
            SkyTime(event,t,day.position(t),if (hour.inside(t)) hour.position(t) else null)
        }.sortedBy { it.instant }
        return Astronomy(positions,times,data.polar)
    }

    @Synchronized private fun daily(day: Scale, site: Location): Day {
        cached?.let { if (it.start==day.from && it.end==day.until) return it }
        val middle = fromReference((day.from.referenceSeconds()+day.until.referenceSeconds())/2)
        val events = mutableMapOf<SkyEvent,Instant>()
        for (event in SkyEvent.entries) {
            if (config.apparentTime && event in listOf(SkyEvent.NOON,SkyEvent.MIDNIGHT)) continue
            if (!config.legacySky) {
                horizonEvent(day,site,event)?.let { events[event]=it }
                continue
            }
            val seeds = when (event) {
                SkyEvent.SUNRISE,SkyEvent.NOON,SkyEvent.SUNSET -> listOf(middle)
                else -> listOf(day.from,day.until)
            }
            for (seed in seeds) {
                val time = solve(seed,site,event) ?: continue
                if (day.inside(time)) {
                    events[event]=time
                    break
                }
            }
        }
        val polar = if (SkyEvent.SUNRISE !in events && SkyEvent.SUNSET !in events) {
            val sun = SolarSystem.frame(middle,site,1).bodies.first()
            when {
                horizonCosine(sun,site.latitude*PI/180) < -1 -> PolarState.DAY
                horizonCosine(sun,site.latitude*PI/180) > 1 -> PolarState.NIGHT
                else -> null
            }
        } else null
        return Day(day.from,day.until,events,polar).also { cached=it }
    }

    // Search from the actual day boundary, including solar time and DST transitions.
    private fun horizonEvent(day: Scale, site: Location, event: SkyEvent): Instant? {
        val observer=Observer(site.latitude,site.longitude,0.0)
        val start=Time.fromMillisecondsSince1970(day.from.toEpochMilli())
        val limit=Duration.between(day.from,day.until).toMillis()/86400000.0
        val body=when(event) {
            SkyEvent.MOONRISE, SkyEvent.MOONSET, SkyEvent.HIGH_MOON -> Target.Moon
            else -> Target.Sun
        }
        val time=when(event) {
            SkyEvent.MOONRISE, SkyEvent.SUNRISE -> searchRiseSet(body,observer,Direction.Rise,start,limit)
            SkyEvent.MOONSET, SkyEvent.SUNSET -> searchRiseSet(body,observer,Direction.Set,start,limit)
            SkyEvent.MIDNIGHT -> searchHourAngle(body,observer,12.0,start).time
            SkyEvent.NOON, SkyEvent.HIGH_MOON -> searchHourAngle(body,observer,0.0,start).time
        } ?: return null
        return Instant.ofEpochMilli(time.toMillisecondsSince1970()).takeIf(day::inside)
    }

    private fun horizon(body: Equatorial) = -body.diameter/2 - 29.0/60/180*PI
    private fun horizonCosine(body: Equatorial, lat: Double) =
        (sin(horizon(body))-sin(lat)*sin(body.declination))/(cos(lat)*cos(body.declination))

    private fun solve(seed: Instant, site: Location, event: SkyEvent): Instant? {
        val moon = event==SkyEvent.MOONRISE || event==SkyEvent.HIGH_MOON || event==SkyEvent.MOONSET
        val lat = site.latitude*PI/180
        val midnight = event==SkyEvent.MIDNIGHT
        val direction = when (event) {
            SkyEvent.SUNRISE,SkyEvent.MOONRISE -> -1
            SkyEvent.SUNSET,SkyEvent.MOONSET -> 1
            else -> 0
        }
        var time = seed
        // Bound the Swift iteration near grazing contacts at high latitudes.
        repeat(40) { iteration ->
            val frame = SolarSystem.frame(time,site,if (moon) 2 else 1)
            val body = frame.bodies.last()
            val ha = frame.sidereal-body.ra
            val transit = normalized(-ha + if (midnight) PI else 0.0)
            val cosine = horizonCosine(body,lat)
            if (direction!=0 && abs(cosine)>=1 && iteration>=3) return null
            val angle = if (direction==0) transit else transit+direction*acos(cosine.coerceIn(-1.0,1.0))
            val delta = angle/PI*43082.04
            if (!delta.isFinite()) return null
            if (abs(delta)<14.4) {
                if (direction==0) {
                    val altitude = sin(lat)*sin(body.declination)+cos(lat)*cos(body.declination)*cos(ha)
                    return time.takeIf { (altitude<sin(horizon(body)))==midnight }
                }
                if (abs(cosine)<1) return time
            }
            time = fromReference(time.referenceSeconds()+delta)
        }
        return null
    }
}
