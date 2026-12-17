// Adapted from Chinendar, Calendar.swift by Leo Liu (GPLv3).
package chinendar

import java.time.*
import kotlin.math.*

data class Location(val latitude: Double, val longitude: Double) {
    init { require(latitude in -90.0..90.0 && longitude in -180.0..180.0) }
}

data class CalendarConfig(
    val zone: ZoneId,
    val location: Location? = null,
    val globalMonth: Boolean = false,
    val apparentTime: Boolean = false,
    val largeHour: Boolean = false,
    val legacySky: Boolean = false
)

data class LunarDate(val month: Int, val day: Int, val leap: Boolean = false)
data class ChineseTime(val hour: Int = 0, val quarter: Int = 0, val minor: Int = 0) {
    init { require(hour in 0..23 && quarter in 0..16 && minor in 0..6) }
}

data class Reading(
    val instant: Instant, val date: LunarDate, val time: ChineseTime, val largeHour: Boolean,
    val startOfDay: Instant, val nextDay: Instant, val startOfHour: Instant, val endOfHour: Instant,
    val monthStart: Instant, val nextMonthStart: Instant, val newMoon: Instant,
    val cycleYear: Int, val monthsInCycle: Int
) {
    val dateString get() = ChineseText.date(date)
    val timeString get() = ChineseText.time(time, largeHour)
}

private data class Month(val number: Int, val leap: Boolean, val moon: Instant, val start: Instant, val end: Instant)

class ChineseCalendar(val config: CalendarConfig, private val sky: Ephemeris = defaultSky) {
    companion object {
        val MIN = Instant.parse("1901-12-23T00:00:00Z")
        val MAX = Instant.parse("2999-12-20T00:00:00Z")
        private val defaultSky by lazy {
            requireNotNull(ChineseCalendar::class.java.getResourceAsStream("/ephemeris.bin")).use(::LocalEphemeris)
        }
    }

    private val longitude = config.location?.longitude?.takeIf { config.apparentTime }
    val effectiveZone: ZoneId = longitude?.let {
        ZoneOffset.ofTotalSeconds((it * 240 + 0.5 * sign(it)).toInt())
    } ?: config.zone

    fun startOfDay(t: Instant): Instant = longitude?.let { sky.apparentDayStart(t, it) }
        ?: t.atZone(config.zone).toLocalDate().atStartOfDay(config.zone).toInstant()

    private val cycles = mutableMapOf<Int, List<Month>>()

    // A cycle starts with the month containing the previous winter solstice.
    @Synchronized private fun cycle(year: Int): List<Month> = cycles.getOrPut(year) {
        // Only month 11 of the last cycle falls within the supported interval.
        if (year == 3000) {
            val annual = sky.events(2999)
            val moons = annual.phases.filterIndexed { i, _ -> (i % 2 == 0) == annual.firstIsNew }
            val a = moons[moons.lastIndex-1]
            val b = moons.last()
            return@getOrPut listOf(Month(11,false,a,startOfDay(a),startOfDay(b)))
        }
        val years = (year-1..year+1).map(sky::events)
        val terms = years[1].terms + years[2].terms.first()
        val moons = years.flatMap { annual ->
            annual.phases.filterIndexed { i, _ -> (i % 2 == 0) == annual.firstIsNew }
        }
        val starts = moons.map(::startOfDay)
        val boundaries = if (config.globalMonth) moons else starts
        val first = boundaries.indexOfLast { it < terms.first() }
        val end = boundaries.indexOfLast { it <= terms.last() }
        val leap = if (end-first > 12) (first until end).firstOrNull { i ->
            (0..24 step 2).none { terms[it] >= boundaries[i] && terms[it] < boundaries[i+1] }
        } else null
        (first until end).map { i ->
            val offset = i-first - if (leap != null && i >= leap) 1 else 0
            Month((10+offset)%12+1, i==leap, moons[i], starts[i], starts[i+1])
        }
    }

    private fun yearAt(t: Instant): Int {
        val y = t.atZone(effectiveZone).year.coerceIn(1901,2999)
        return when {
            t >= cycle(y).last().end -> y+1
            y > 1901 && t < cycle(y).first().start -> y-1
            else -> y
        }
    }

    fun at(input: Instant): Reading {
        val t = input.coerceIn(MIN, MAX)
        val year = yearAt(t)
        val months = cycle(year)
        val m = months.last { it.start <= t }
        val start = startOfDay(t)
        val next = startOfDay(start.plusSeconds(129600))
        val date = LunarDate(m.number, days(m.start,start)+1, m.leap)
        val clock = clockAt(t,start,next)
        return Reading(t,date,clock.time,config.largeHour,start,next,clock.start,clock.end,
            m.start,m.end,m.moon,year,months.size)
    }

    private fun days(a: Instant,b: Instant) = (Duration.between(a,b).seconds/86400.0).roundToInt()

    private data class ClockRange(val time: ChineseTime, val start: Instant, val end: Instant)

    private fun clockAt(t: Instant, start: Instant, next: Instant): ClockRange {
        val step = if (longitude == null) 3600.0 else (next.referenceSeconds()-start.referenceSeconds())/24
        var position = start.referenceSeconds() - 2*step
        var branch = -1
        var hour = 0
        var begin = start
        var small = start
        var end = next
        // Walk elapsed hours so repeated civil hours on DST transitions keep their branch.
        for (i in -2..28) {
            val tick = fromReference(position)
            position += step
            val h = if (longitude == null) tick.atZone(config.zone).hour else Math.floorMod(i,24)
            val id = ((h + if (config.largeHour) 0 else 1)/2)%12
            if (tick > t) {
                if (branch != id) {
                    end = tick
                    break
                }
                continue
            }
            if (branch != id) begin = tick
            val label = if (config.largeHour) id*2 else h
            if (branch != id || hour != label) small = tick
            branch = id
            hour = label
        }
        var major = 0
        var tick = start.minusSeconds(6*864)
        var last = small
        while (tick <= t && tick < end.minusSeconds(16)) {
            if (tick > small) {
                major++
                last = tick
            }
            tick = tick.plusSeconds(864)
        }
        val grid = start.minusSeconds(6*864)
        val minor = ((Duration.between(grid,t).seconds/144) - (Duration.between(grid,last).seconds/144)).toInt()
        return ClockRange(ChineseTime(hour,major,minor),begin,end)
    }

    private fun resolve(m: Month, day: Int, time: ChineseTime): Instant? {
        if (day !in 1..30) return null
        val offset = min(day, days(m.start,m.end))-1
        val start = startOfDay(m.start.plusSeconds(offset*86400L+43200))
        val next = startOfDay(start.plusSeconds(129600))
        fun seconds(h: Int): Double {
            if (longitude != null) return Duration.between(start,next).toNanos()/1e9*h/24
            val target = start.atZone(config.zone).toLocalDate().atStartOfDay().plusHours(h.toLong())
            return Duration.between(start,target.atZone(config.zone).toInstant()).seconds.toDouble()
        }
        val lower = seconds(time.hour)
        val upper = seconds(time.hour + if (config.largeHour) 2 else 1)
        val quarter = (floor(lower/864)+time.quarter)*864
        val base = min(upper-1,max(lower,quarter))
        val minor = (floor(base/144)+time.minor)*144
        val delta = min(min(upper,quarter+864)-1,max(base,minor))
        return start.plusNanos((max(0.0,delta)*1e9).roundToLong()).takeIf { it in MIN..MAX && it < next }
    }

    /** Cycle year Y begins with month 11 around the December solstice of Y-1. */
    fun find(year: Int, date: LunarDate, time: ChineseTime = ChineseTime()): Instant? {
        if (year !in 1901..3000) return null
        val m = cycle(year).find { it.number == date.month && it.leap == date.leap } ?: return null
        return resolve(m,date.day,time)
    }

    fun findNext(after: Instant, date: LunarDate, time: ChineseTime = ChineseTime()): Instant? {
        val y = yearAt(after.coerceIn(MIN,MAX))
        return (y..y+1).firstNotNullOfOrNull { find(it,date,time)?.takeIf { t -> t > after } }
    }

    /** Annual reminders use the civil zone even when the dial shows apparent solar time. */
    fun nextAlert(after: Instant, date: LunarDate, term: Int, minute: Int, advance: Int): Instant? {
        require(term in -1..23 && minute in 0..1439 && advance in 0..30)
        require(!config.apparentTime)
        val year = after.atZone(config.zone).year
        for (y in maxOf(1902,year-1)..3000) {
            val event = if (term >= 0) sky.events(y).terms[term]
                else find(y,date) ?: continue
            if (event !in MIN..MAX) continue
            val local = event.atZone(config.zone)
            val trigger = if (term >= 0) local.minusDays(advance.toLong())
                else local.toLocalDate().minusDays(advance.toLong())
                    .atTime(minute/60,minute%60).atZone(config.zone)
            if (trigger.toInstant() > after) return trigger.toInstant()
        }
        return null
    }

    fun shiftYear(t: Instant, direction: Int): Instant? {
        require(direction == -1 || direction == 1)
        val r = at(t)
        val y = r.cycleYear+direction
        return find(y,r.date,r.time) ?: if (r.date.leap) find(y,r.date.copy(leap=false),r.time) else null
    }

    fun shiftMonth(t: Instant, direction: Int): Instant? {
        require(direction == -1 || direction == 1)
        val r = at(t)
        val probe = if (direction > 0) r.nextMonthStart else r.monthStart.minusSeconds(1)
        if (probe !in MIN..MAX) return null
        val m = cycle(yearAt(probe)).last { it.start <= probe }
        return resolve(m,r.date.day,r.time)
    }

    /** All positions start at the bottom of the dial and follow elapsed time. */
    private val skyCalculator = SkyCalculator(config)

    /** Strictly future events. A bounded local search also covers days without a moonrise. */
    fun upcoming(group:EventGroup, after:Instant): Upcoming? {
        if (after !in MIN..MAX) return null
        val candidates = when (group) {
            EventGroup.TERMS, EventGroup.PHASES -> {
                val year = after.atZone(ZoneOffset.UTC).year
                (year-1..minOf(year+2,3000)).flatMap { sky.events(it).namedEvents(group) }
            }
            EventGroup.FESTIVALS -> festivals.mapNotNull { (date,name) ->
                findNext(after,date)?.let { Upcoming(it,name) }
            }
            EventGroup.SUN, EventGroup.MOON -> {
                if (config.location==null) return null
                val wanted = if (group==EventGroup.SUN) setOf(SkyEvent.SUNRISE,SkyEvent.SUNSET)
                    else setOf(SkyEvent.MOONRISE,SkyEvent.MOONSET)
                var cursor = after
                repeat(3) {
                    if (cursor>MAX) return null
                    val day = dial(cursor)
                    day.astronomy.times.firstOrNull { it.event in wanted && it.instant>after && it.instant<=MAX }
                        ?.let { return Upcoming(it.instant,it.event.name) }
                    cursor=day.reading.nextDay
                }
                return null
            }
        }
        return candidates.filter { it.instant>after && it.instant<=MAX }.minByOrNull { it.instant }
    }

    private fun Ring.withOrigin() = if (ticks.firstOrNull()==0f) this else copy(ticks=listOf(0f)+ticks)

    fun dial(input: Instant): Dial {
        val r = at(input)
        val t = r.instant
        val civil = t.atZone(effectiveZone).year
        val year = if (sky.events(civil+1).terms.first() <= t) civil+1 else civil
        val data = (year-1..year+1).map(sky::events)
        val annual = Scale(data[1].terms.first(),data[2].terms.first())
        val terms = data.flatMap { it.terms.zip(termNames) }
        val phases = data.flatMap { a -> a.phases.mapIndexed { i,moon ->
            moon to if ((i%2 == 0) == a.firstIsNew) "朔" else "望"
        } }
        val events = phases + terms
        val months = (year..year+1).flatMap(::cycle)
        val edges = months.map { m ->
            val name = ChineseText.date(LunarDate(m.number,1,m.leap)).removeSuffix("一日")
            (if (config.globalMonth) m.moon else m.start) to name
        }
        val moons = phases.filter { it.second == "朔" }.map { it.first }
        val moon = moons.last { it <= t }
        val nextMoon = moons.first { it > t }
        val full = phases.first { it.second=="望" && it.first>t }.first
        val lunar = LunarInfo(Duration.between(moon,t).toMillis()/86400000.0,full,
            SolarSystem.illumination(t),full<nextMoon)
        val month = if (config.globalMonth) Scale(moon,nextMoon) else Scale(r.monthStart,r.nextMonthStart)
        val firstDay = startOfDay(month.from)
        val nextFirstDay = if (config.globalMonth) startOfDay(month.until) else month.until
        val dayLabels = mutableListOf<Pair<Instant,String>>()
        var date = firstDay
        while (date < month.until) {
            val day = if (date == nextFirstDay) 1 else days(firstDay,date)+1
            dayLabels += date to if (day > 30) "一" else ChineseText.number(day)
            date = startOfDay(date.plusSeconds(129600))
        }
        dayLabels += month.until to ""
        val day = Scale(r.startOfDay,r.nextDay)
        val hour = Scale(r.startOfHour,r.endOfHour)
        // Use the same elapsed-hour sequence as clockAt, including DST and solar rounding.
        val hours = mutableListOf<Mark>()
        val divisions = mutableListOf<Float>()
        val names = mutableMapOf<Instant,String>()
        val step = if (longitude == null) 3600.0 else
            (r.nextDay.referenceSeconds()-r.startOfDay.referenceSeconds())/24
        var position = r.startOfDay.referenceSeconds()-2*step
        var previous = -1
        var previousName = ""
        val branches = "子丑寅卯辰巳午未申酉戌亥"
        for (i in -2..28) {
            val tick = fromReference(position)
            position += step
            val h = if (longitude == null) tick.atZone(config.zone).hour else Math.floorMod(i,24)
            val group = h/2
            val name = if (config.largeHour) branches[group].toString()
                else branches[((h+1)/2)%12].toString() + if (h%2==0) "正" else "初"
            if (name != previousName) {
                if (day.inside(tick)) divisions += day.position(tick)
                if (hour.inside(tick)) names[tick] = name
            }
            if (group != previous && day.inside(tick)) {
                val range = clockAt(tick.plusSeconds(1),r.startOfDay,r.nextDay)
                hours += Mark(day.position(tick),branches[group].toString(),range.start,range.end)
            }
            previous = group
            previousName = name
        }
        fun grid(step: Long) = generateSequence(r.startOfDay.minusSeconds(5184)) { it.plusSeconds(step) }
            .takeWhile { it < maxOf(r.nextDay,r.endOfHour) }.toList()
        val quarters = grid(864)
        val ticks = (names.keys + quarters.filter {
            it > r.startOfHour.plusSeconds(16) && it < r.endOfHour.minusSeconds(16)
        }).sorted()
        val fractions = mutableListOf<Mark>()
        var count = 1
        for ((i,x) in ticks.withIndex()) {
            val end = ticks.getOrNull(i+1) ?: hour.until
            val label = names[x]?.also { count=1 } ?: run {
                val number = ChineseText.number(count++)
                val gap = min(hour.position(x)-hour.position(ticks.getOrNull(i-1) ?: hour.from),hour.position(end)-hour.position(x))
                number.takeIf { gap > .03f }
            }
            if (label != null) fractions += Mark(hour.position(x),label,x,end)
        }
        val monthRing = month.ring(t,dayLabels,emptyList(),events)
        val daysWithPhase = monthRing.labels.map { mark ->
            val midpoint = mark.midpoint
            val next = phases.firstOrNull { it.second=="望" && it.first>midpoint }?.first
            val new = moons.firstOrNull { it>midpoint }
            mark.copy(nextFull=next,waxing=next!=null && (new==null || next<new))
        }
        return Dial(r,annual.marks(terms),listOf(
            annual.ring(t,edges,phases.filter { it.second=="望" }.map { it.first }).withOrigin(),
            monthRing.copy(labels=daysWithPhase).withOrigin(),
            Ring(day.position(t),divisions,hours,quarters.filter(day::inside).map(day::position),day.marks(events),day.from,day.until),
            Ring(hour.position(t),ticks.map(hour::position),fractions,
                grid(144).filter { hour.inside(it) && it !in ticks }.map(hour::position),
                hour.marks(events),hour.from,hour.until)
        ),Scale(moon,nextMoon).position(t),skyCalculator.calculate(r,annual),lunar)
    }
}
