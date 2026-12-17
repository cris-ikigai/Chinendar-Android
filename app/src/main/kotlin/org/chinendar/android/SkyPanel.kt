package org.chinendar.android

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import chinendar.*
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.roundToInt

internal val Body.pigment: Pigment get() = when (this) {
    Body.MOON -> Pigment.LUNAR
    Body.MERCURY -> Pigment.MERCURY
    Body.VENUS -> Pigment.VENUS
    Body.MARS -> Pigment.MARS
    Body.JUPITER -> Pigment.JUPITER
    Body.SATURN -> Pigment.SATURN
}
internal val SkyEvent.pigment: Pigment get() = Pigment.valueOf(name)

internal fun Screen.timeOf(event: SkyEvent): String {
    val instant = dial.astronomy.times.find { it.event==event }?.instant ?: return "—"
    val local = instant.plusSeconds(30).atZone(zone)
    val pattern = if (local.toLocalDate()==dateTime.toLocalDate()) "HH:mm" else "dd/MM HH:mm"
    return local.format(DateTimeFormatter.ofPattern(pattern))
}

@Composable
private fun Dot(color: Int) {
    Box(Modifier.size(12.dp).background(Color(color),CircleShape).border(1.dp,Color.White,CircleShape))
}

@Composable
fun SkyButton(s: Screen, style: Appearance, open: ()->Unit) {
    Surface(onClick=open,shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surfaceContainer,contentColor=MaterialTheme.colorScheme.onSurface,
        modifier=Modifier.padding(horizontal=6.dp,vertical=4.dp).fillMaxWidth()) {
        Row(Modifier.padding(horizontal=14.dp,vertical=13.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.sky),Modifier.weight(1f),color=MaterialTheme.colorScheme.primary)
            when {
                s.site==null && s.options.automatic -> Text(
                    if (s.fix.state==FixState.SEARCHING) stringResource(R.string.auto_wait)
                    else stringResource(R.string.sky_edit),style=MaterialTheme.typography.bodySmall)
                s.site==null -> s.dial.astronomy.positions.forEach { Dot(style[it.body.pigment]) }
                s.dial.astronomy.polar!=null -> Text(stringResource(
                    if (s.dial.astronomy.polar==PolarState.DAY) R.string.sky_day else R.string.sky_night))
                else -> for (event in listOf(SkyEvent.SUNRISE,SkyEvent.SUNSET)) {
                    val time = s.timeOf(event)
                    val hint = stringResource(if (event==SkyEvent.SUNRISE) R.string.sky_rise else R.string.sky_set,time)
                    Dot(style[event.pigment])
                    Text(time.takeLast(5),Modifier.semantics { contentDescription=hint },
                        style=MaterialTheme.typography.bodyMedium)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,stringResource(R.string.sky_open))
        }
    }
}

@Composable
private fun SkyRow(label: String, value: String, color: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical=5.dp).semantics(mergeDescendants=true) {},
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Dot(color)
        Text(label,Modifier.weight(1f))
        Text(value,fontFamily=FontFamily.SansSerif)
    }
}

@Composable
fun SkyPanel(s: Screen, style: Appearance, pending:Boolean, failed:Boolean, verify:()->Unit, close: ()->Unit, location: ()->Unit) {
    val sky = s.dial.astronomy
    val labels = stringArrayResource(R.array.pigments)
    val site = s.site
    AlertDialog(onDismissRequest=close,
        title={ Text(stringResource(R.string.sky)+" · "+s.dateTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
            style=MaterialTheme.typography.titleLarge) },
        text={
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.sky_times),style=MaterialTheme.typography.titleMedium,
                    color=MaterialTheme.colorScheme.primary)
                if (s.options.automatic) {
                    Text(s.fix.description(),Modifier.padding(top=6.dp))
                    if (site==null && s.options.apparent) Text(stringResource(R.string.auto_paused))
                }
                if (site==null && !s.options.automatic) {
                    Text(stringResource(R.string.sky_site),Modifier.padding(top=6.dp))
                } else if (site!=null) {
                    Text(stringResource(R.string.sky_civil,s.zone.id),Modifier.padding(vertical=6.dp),
                        style=MaterialTheme.typography.bodySmall)
                    sky.polar?.let {
                        Text(stringResource(if (it==PolarState.DAY) R.string.sky_day else R.string.sky_night),
                            color=MaterialTheme.colorScheme.primary)
                    }
                    val apparent = s.options.apparent
                    for (event in SkyEvent.entries) {
                        if (apparent && (event==SkyEvent.MIDNIGHT || event==SkyEvent.NOON)) continue
                        SkyRow(labels[event.pigment.ordinal],s.timeOf(event),style[event.pigment])
                    }
                    val query=s.usnoQuery()
                    val note=when {
                        s.official -> stringResource(R.string.usno_ok)
                        pending -> stringResource(R.string.usno_pending)
                        failed -> stringResource(R.string.usno_failed)
                        query==null -> stringResource(R.string.usno_limit)
                        else -> stringResource(R.string.usno_notice)
                    }
                    Text(note,Modifier.padding(top=6.dp),style=MaterialTheme.typography.bodySmall)
                    if(query!=null && !s.official) TextButton(onClick=verify,enabled=!pending) {
                        Text(stringResource(R.string.usno_query))
                    }
                    if (apparent) Text(stringResource(R.string.sky_apparent),style=MaterialTheme.typography.bodySmall)
                }
                TextButton(location) { Text(stringResource(R.string.sky_edit)) }
                HorizontalDivider(Modifier.padding(vertical=8.dp))
                EclipseList(s)
                HorizontalDivider(Modifier.padding(vertical=8.dp))
                Text(stringResource(R.string.sky_bodies),style=MaterialTheme.typography.titleMedium,
                    color=MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.sky_positions),Modifier.padding(vertical=6.dp),
                    style=MaterialTheme.typography.bodySmall)
                for (p in sky.positions) {
                    val minutes = Math.floorMod((p.rightAscension*720/PI).roundToInt(),1440)
                    val label = if (p.body==Body.MOON) stringResource(R.string.sky_luna) else labels[p.body.pigment.ordinal]
                    SkyRow(label,"%02dh %02dm".format(minutes/60,minutes%60),style[p.body.pigment])
                }
            }
        },
        confirmButton={ TextButton(close) { Text(stringResource(R.string.sky_done)) } })
}

@Composable
private fun EclipseList(s: Screen) {
    val day = s.dateTime.toLocalDate()
    val events = androidx.compose.runtime.remember(day,s.zone) { chinendar.Eclipses.from(day,s.zone) }
    val names = androidx.compose.ui.res.stringArrayResource(R.array.eclipse_names)
    Text(stringResource(R.string.eclipse_title),style=MaterialTheme.typography.titleMedium,
        color=MaterialTheme.colorScheme.primary)
    for (event in events) {
        val time=event.peak.atZone(s.zone)
        val index=listOf("ST","SA","SP","SH","LT","LP","LN").indexOf(event.code)
        Text(names[index],Modifier.padding(top=8.dp),style=MaterialTheme.typography.titleSmall)
        Text(time.format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm")))
    }
    Text(stringResource(R.string.eclipse_hint)+" · "+s.zone.id,Modifier.padding(top=6.dp),
        style=MaterialTheme.typography.bodySmall)
}
