import chinendar.*
import java.io.*
import java.time.*
import kotlin.math.*

fun main(args: Array<String>) {
    fun csv(name: String) = File("docs/$name.csv").readLines().drop(1).map { it.split(',') }
    val rows = csv("reference/events")
    val years = rows.groupBy { it[0].toInt() }
    val resource = File("core/src/main/resources/ephemeris.bin")
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use { out ->
        for (year in 1900..3000) {
            val group = years.getValue(year)
            check(group.size in 48..49)
            val base = LocalDate.of(year,1,1).toEpochDay()*86400
            out.writeByte(group.size - 24)
            out.writeByte(if (group[24][1]=="new") 1 else 0)
            for (row in group) out.writeInt(Math.toIntExact(row[3].toLong()-base))
            if (group.size == 48) out.writeInt(0)
        }
    }
    val data = bytes.toByteArray()
    val eph = LocalEphemeris(data.inputStream())
    for ((year, group) in years) {
        val events = eph.events(year)
        for (row in group) {
            val index = row[2].toInt()
            val actual = if (row[1]=="term") events.terms[index] else {
                check(row[1] == if ((index%2==0)==events.firstIsNew) "new" else "full")
                events.phases[index]
            }
            check(actual == Instant.ofEpochSecond(row[3].toLong()))
        }
    }
    val cases = csv("reference/calendar")
    fun key(row: List<String>) = row.take(8).map { it.toDoubleOrNull() ?: it }
    for (sample in csv("conversiones")) check(cases.count { key(it)==key(sample) } == 1)
    var maxError = 0.0
    for (row in cases) {
        val instant = Instant.parse(row[0])
        val zone = ZoneId.of(row[1])
        fun start(t: Instant) = if (row[5].toBooleanStrict())
            eph.apparentDayStart(t, row[3].toDouble())
        else t.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        val first = start(instant)
        val next = start(first.plusSeconds(129600))
        check(first <= instant && instant < next)
        for ((i,value) in listOf(first,next).withIndex()) {
            val diff = abs(value.epochSecond + value.nano/1e9 - row[11+i].toDouble())
            check(diff <= 0.001) { "$row $value diff=$diff" }
            maxError = max(maxError,diff)
        }
    }
    if (args.contentEquals(arrayOf("--generate"))) resource.writeBytes(data)
    check(resource.readBytes().contentEquals(data))
    println("OK: ${rows.size} events, ${cases.size} day ranges, max error ${maxError}s")
}
