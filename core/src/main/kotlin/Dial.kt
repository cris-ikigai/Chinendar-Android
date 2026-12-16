package chinendar

import java.time.Duration
import java.time.Instant

data class Mark(val fraction: Float, val label: String, val start: Instant, val end: Instant = start, val nextFull: Instant? = null, val waxing: Boolean = false) {
    val midpoint: Instant get() = start.plusMillis(Duration.between(start,end).toMillis()/2)
    // Only calculate the extra lunar position when a day is opened.
    val illumination: Double get() = SolarSystem.illumination(midpoint)
}
data class Ring(
    val progress: Float, val ticks: List<Float>, val labels: List<Mark>,
    val minor: List<Float> = emptyList(), val events: List<Mark> = emptyList(), val from: Instant, val until: Instant
)
data class Dial(val reading: Reading, val terms: List<Mark>, val rings: List<Ring>, val phase: Float, val astronomy: Astronomy, val moon: LunarInfo)

val termNames = "冬至 小寒 大寒 立春 雨水 驚蟄 春分 清明 穀雨 立夏 小滿 芒種 夏至 小暑 大暑 立秋 處暑 白露 秋分 寒露 霜降 立冬 小雪 大雪".split(" ")
internal class Scale(val from: Instant, val until: Instant) {
    private val length = Duration.between(from,until).toNanos().toDouble()
    fun position(t: Instant) = (Duration.between(from,t).toNanos()/length).toFloat()
    fun inside(t: Instant) = t >= from && t < until
    fun marks(events: List<Pair<Instant,String>>) = events.filter { inside(it.first) }
        .map { Mark(position(it.first),it.second,it.first) }

    fun ring(t: Instant, intervals: List<Pair<Instant,String>>, minor: List<Instant>,
             events: List<Pair<Instant,String>> = emptyList()): Ring {
        val labels = intervals.zipWithNext().mapNotNull { (a,b) ->
            val left = position(a.first).coerceIn(0f,1f)
            val right = position(b.first).coerceIn(0f,1f)
            if (right-left < 0.013f) null else Mark((left+right)/2,a.second,a.first,b.first)
        }
        return Ring(position(t).coerceIn(0f,1f),intervals.map { it.first }.filter(::inside).map(::position),
            labels,minor.filter(::inside).map(::position),marks(events),from,until)
    }
}

data class LunarInfo(val ageDays: Double, val nextFull: Instant, val illumination: Double, val waxing: Boolean)
