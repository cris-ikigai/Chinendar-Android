package org.chinendar.android

import androidx.core.net.toUri

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.*
import chinendar.*
import java.time.*

@Composable
fun AlertPanel(s:Screen, close:()->Unit) {
    val c = LocalContext.current
    val resources=androidx.compose.ui.platform.LocalResources.current
    val entries by remember(c) { Alerts.entries(c) }.collectAsStateWithLifecycle(emptyList())
    var allowed by remember { mutableStateOf(Alerts.allowed(c)) }
    var exact by remember { mutableStateOf(Alerts.exact(c)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed=Alerts.allowed(c)
        Alerts.refresh(c)
    }
    LifecycleResumeEffect(Unit) {
        allowed=Alerts.allowed(c)
        exact=Alerts.exact(c)
        onPauseOrDispose {}
    }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val existing = entries.find { it.id==editing }
    if (editing!=null) {
        if (editing=="" || existing!=null) AlertEditor(s,existing,{ editing=null }) { a ->
            Alerts.refresh(c) { list -> list.filterNot { it.id==a.id } + a }
            editing=null
            if (!allowed && !asked && Build.VERSION.SDK_INT>=33) {
                asked=true
                request.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        return
    }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    if (deleting!=null) {
        val id=deleting
        AlertDialog({ deleting=null },title={ Text(resources.getString(R.string.alert_delete)) },confirmButton={
            TextButton({
                Alerts.refresh(c) { list -> list.filterNot { it.id==id } }
                deleting=null
            }) { Text(resources.getString(R.string.theme_delete)) }
        },dismissButton={ TextButton({ deleting=null }) { Text(resources.getString(R.string.cancel)) } })
        return
    }
    AlertDialog(close,title={ Text(resources.getString(R.string.alerts)) },text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(resources.getString(R.string.civil_time,s.zone.id),color=MaterialTheme.colorScheme.primary)
            if (!allowed) {
                Text(resources.getString(R.string.notify_off))
                TextButton({
                    if (Build.VERSION.SDK_INT>=33 && !asked) {
                        asked=true
                        request.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.packageName))
                }) { Text(resources.getString(R.string.notify_on)) }
            } else if (!exact && Build.VERSION.SDK_INT>=31) {
                Text(resources.getString(R.string.alarm_warning))
                val intent=Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,("package:${c.packageName}").toUri())
                TextButton({
                    try {
                        c.startActivity(intent)
                    } catch (e: RuntimeException) {
                        if (e !is android.content.ActivityNotFoundException && e !is SecurityException) throw e
                        runCatching { c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,intent.data)) }
                            .onFailure { android.widget.Toast.makeText(c,R.string.alarm_warning,android.widget.Toast.LENGTH_LONG).show() }
                    }
                }) { Text(resources.getString(R.string.alarm_setup)) }
            }
            if (entries.isEmpty()) Text(resources.getString(R.string.alert_hint))
            for (a in entries.sortedBy { it.due }) {
                HorizontalDivider()
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(a.name,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    Switch(a.enabled,{ on -> Alerts.refresh(c) { list ->
                        list.map { if(it.id==a.id) it.copy(enabled=on,due=0) else it }
                    } })
                }
                Text(a.label(c))
                if (a.due>0) Text(alertFormat.format(Instant.ofEpochMilli(a.due).atZone(s.zone)),color=MaterialTheme.colorScheme.primary)
                else Text(if(a.enabled) resources.getString(R.string.alert_none) else resources.getString(R.string.paused))
                Row {
                    TextButton({ editing=a.id }) { Text(resources.getString(R.string.edit_alert_short)) }
                    TextButton({ deleting=a.id }) { Text(resources.getString(R.string.theme_delete)) }
                }
            }
        }
    },confirmButton={ Button({ editing="" }) { Text(resources.getString(R.string.alert_add)) } },
        dismissButton={ TextButton(close) { Text(resources.getString(R.string.sky_done)) } })
}

@Composable
private fun AlertEditor(s:Screen, old:Alert?, close:()->Unit, save:(Alert)->Unit) {
    val c=LocalContext.current
    val resources=androidx.compose.ui.platform.LocalResources.current
    val initial=old?.date ?: s.dial.reading.date
    val month=rememberSaveable { initial.month }
    val day=rememberSaveable { initial.day }
    val leap=rememberSaveable { initial.leap }
    val date=LunarDate(month,day,leap)
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var term by rememberSaveable { mutableIntStateOf(old?.term ?: -1) }
    var minute by rememberSaveable { mutableIntStateOf(old?.minute ?: 540) }
    var advance by rememberSaveable { mutableIntStateOf(old?.advance ?: 0) }
    var expanded by remember { mutableStateOf(false) }
    val draft=(old ?: Alert("",date,term,minute,advance)).copy(name=name.trim(),term=term,minute=minute,advance=advance,due=0)
    val next=remember(date,term,minute,advance,s.zone,s.options.global,s.dateTime.toEpochSecond()/60) {
        ChineseCalendar(CalendarConfig(s.zone,globalMonth=s.options.global))
            .nextAlert(Instant.now(),date,term,minute,advance)?.atZone(s.zone)
    }
    AlertDialog(close,title={ Text(if(old==null) resources.getString(R.string.alert_new) else resources.getString(R.string.alert_edit)) },text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name,{ name=it.take(80) },label={ Text(resources.getString(R.string.alert_name)) },singleLine=true)
            Text(resources.getString(R.string.annual))
            Box {
                OutlinedButton({ expanded=true },Modifier.fillMaxWidth()) { Text(draft.label(c)+" ▾") }
                DropdownMenu(expanded,{ expanded=false }) {
                    DropdownMenuItem({ Text(resources.getString(R.string.alert_lunar)+" · "+draft.copy(term=-1).label(c)) },{ term=-1; expanded=false })
                    chinendar.termNames.indices.forEach { i ->
                        val label=c.solarName(i)
                        DropdownMenuItem({ Text(label) },{ term=i; expanded=false })
                    }
                }
            }
            if (term<0) {
                OutlinedButton({ TimePickerDialog(c,{ _,h,m -> minute=h*60+m },minute/60,minute%60,true).show() }) {
                    Text(resources.getString(R.string.alert_time).format(minute/60,minute%60))
                }
                if (day==30) Text(resources.getString(R.string.short_month))
                if (leap) Text(resources.getString(R.string.leap_only))
            } else Text(resources.getString(R.string.at_term))
            Row(verticalAlignment=Alignment.CenterVertically) {
                TextButton({ advance-- },enabled=advance>0) { Text("−") }
                Text(when(advance) { 0 -> resources.getString(R.string.same_day); 1 -> resources.getString(R.string.day_before); else -> resources.getString(R.string.days_before,advance) },Modifier.weight(1f))
                TextButton({ advance++ },enabled=advance<30) { Text("+") }
            }
            Text(resources.getString(R.string.next_alert,s.zone.id))
            Text(next?.format(alertFormat) ?: resources.getString(R.string.alert_none),color=MaterialTheme.colorScheme.primary)
        }
    },confirmButton={ Button({ save(draft) },enabled=next!=null && name.isNotBlank()) { Text(resources.getString(R.string.save)) } },
        dismissButton={ TextButton(close) { Text(resources.getString(R.string.cancel)) } })
}
