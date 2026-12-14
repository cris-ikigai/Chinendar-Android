package chinendar

import java.time.Instant

enum class EventGroup { TERMS, PHASES, FESTIVALS, SUN, MOON }
data class Upcoming(val instant:Instant, val name:String)

// Calendar.swift, Chinendar by Leo Liu (GPLv3). Day 30 falls back to the last day.
internal val festivals = mapOf(
    LunarDate(1,1) to "元旦", LunarDate(1,15) to "上元", LunarDate(2,2) to "春社",
    LunarDate(3,3) to "上巳", LunarDate(5,5) to "端午", LunarDate(7,7) to "七夕",
    LunarDate(7,15) to "中元", LunarDate(9,9) to "重陽", LunarDate(8,15) to "中秋",
    LunarDate(10,15) to "下元", LunarDate(12,8) to "臘祭", LunarDate(12,30) to "除夕"
)

internal fun AnnualEvents.namedEvents(group:EventGroup) = when(group) {
    EventGroup.TERMS -> terms.zip(termNames,::Upcoming)
    EventGroup.PHASES -> phases.mapIndexed { i,t ->
        Upcoming(t,if ((i%2==0)==firstIsNew) "朔" else "望")
    }
    else -> error("Expected an annual ephemeris")
}
