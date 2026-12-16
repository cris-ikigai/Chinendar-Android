package chinendar

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

data class Pillar(val stem: Int, val branch: Int) {
    init { require(stem in 0..9 && branch in 0..11 && stem%2==branch%2) }
    val stemSign get() = "甲乙丙丁戊己庚辛壬癸"[stem]
    val branchSign get() = "子丑寅卯辰巳午未申酉戌亥"[branch]
    override fun toString() = "$stemSign$branchSign"
}

data class Pillars(val year:Pillar, val month:Pillar, val day:Pillar, val hour:Pillar,
                   val date: LocalDate, val time: LocalTime, val apparent: Boolean)

// Jia-Zi starts the 60-day cycle. 10 Feb 2026 is Yi-Mao (index 51).
private val anchor = LocalDate.of(2026,2,10).toEpochDay()
private fun cycle(n:Int) = Pillar(Math.floorMod(n,10),Math.floorMod(n,12))

/** Gan-Zhi solar months start at the odd terms, indexed from the winter solstice.
 * The day stem changes at midnight, including during the Zi double hour.
 * The display-only large-hour grouping does not shift traditional branch boundaries.
 */
fun Dial.pillars(zone: ZoneId, apparentLongitude: Double? = null): Pillars {
    val r=reading
    val spring=terms.single { it.label=="立春" }.start
    val yearNumber=spring.atOffset(ZoneOffset.UTC).year - if (r.instant<spring) 1 else 0
    val year=cycle(yearNumber-4)
    val jie=terms.lastOrNull { it.start<=r.instant && termNames.indexOf(it.label)%2==1 }
    // Before Minor Cold the preceding Major Snow still governs the Rat month.
    val monthIndex=if(jie==null) 10 else Math.floorMod((termNames.indexOf(jie.label)-3)/2,12)
    val month=Pillar((year.stem*2+2+monthIndex)%10,(monthIndex+2)%12)
    val date:LocalDate
    val time:LocalTime
    if(apparentLongitude==null) {
        val local=r.instant.atZone(zone)
        date=local.toLocalDate()
        time=local.toLocalTime()
    } else {
        // Use the same two solar midnights as the dial, even across a civil DST change.
        val span=Duration.between(r.startOfDay,r.nextDay).toNanos()
        val elapsed=Duration.between(r.startOfDay,r.instant).toNanos()
        date=r.startOfDay.plusNanos(span/2).plusSeconds((apparentLongitude*240).toLong())
            .atOffset(ZoneOffset.UTC).toLocalDate()
        time=LocalTime.ofNanoOfDay((elapsed.toDouble()/span*86_400_000_000_000L).toLong()
            .coerceIn(0L,86_399_999_999_999L))
    }
    val day=cycle((date.toEpochDay()-anchor+51).toInt())
    val branch=(time.hour+1)/2%12
    val hour=Pillar((day.stem*2+branch)%10,branch)
    return Pillars(year,month,day,hour,date,time,apparentLongitude!=null)
}
