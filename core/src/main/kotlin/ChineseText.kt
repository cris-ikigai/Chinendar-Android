package chinendar

internal object ChineseText {
    private const val months = "正二三四五六七八九十冬臘"
    private const val branches = "子丑寅卯辰巳午未申酉戌亥"
    private const val digits = "初一二三四五六七八九十"
    fun number(n: Int): String = when (n) {
        in 0..10 -> digits[n].toString()
        in 11..19 -> "十" + digits[n-10]
        20 -> "二十"
        in 21..29 -> "廿" + digits[n-20]
        30 -> "三十"
        else -> error("Invalid numeral $n")
    }

    fun date(d: LunarDate): String {
        val month = if (d.leap && d.month == 1) '一' else months[d.month-1]
        return (if (d.leap) "閏" else "") + month + "月" + number(d.day) + if (d.day <= 10) "日" else ""
    }

    fun time(t: ChineseTime, large: Boolean): String {
        val quarter = number(t.quarter) + "刻" + if (t.minor > 0) number(t.minor) else ""
        val hour = if (large) branches[t.hour/2].toString() + if (quarter.length < 4) "時" else ""
            else branches[((t.hour+1)/2)%12].toString() + if (t.hour%2 == 0) "正" else "初"
        return hour + quarter
    }
}
