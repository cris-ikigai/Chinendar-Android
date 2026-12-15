package org.chinendar.android

import android.app.*
import android.appwidget.*
import android.content.*
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import android.widget.Toast
import chinendar.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

class EventWidget : AppWidgetProvider() {
    override fun onReceive(context:Context,intent:Intent) {
        val result=goAsync()
        scope.launch {
            try { render(context.applicationContext,intent) }
            finally { result.finish() }
        }
    }

    companion object {
        private const val SWITCH="org.chinendar.android.SWITCH_EVENT"
        private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        private val lock=Mutex()
        private val formatter=DateTimeFormatter.ofPattern("d MMM · HH:mm · VV",Locale.forLanguageTag("es"))
        @Volatile private var lastFix=DeviceFix(FixState.MANUAL)
        private fun component(c:Context)=ComponentName(c,EventWidget::class.java)

        private fun dateText(c:Context,now:Instant,event:Instant,zone:ZoneId):String {
            val target=event.atZone(zone)
            val days=target.toLocalDate().toEpochDay()-now.atZone(zone).toLocalDate().toEpochDay()
            val relative=when(days) {
                0L -> c.getString(R.string.widget_today)
                1L -> c.getString(R.string.widget_tomorrow)
                else -> c.getString(R.string.widget_days,days)
            }
            return relative+" · "+target.format(formatter)
        }

        fun pin(c:Context) {
            val manager=AppWidgetManager.getInstance(c)
            if (!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(component(c),null,null))
                Toast.makeText(c,R.string.widget_help,Toast.LENGTH_LONG).show()
        }

        fun updateFix(c:Context,fix:DeviceFix) {
            if (fix.state==FixState.SEARCHING || lastFix==fix) return
            lastFix=fix
            refresh(c)
        }

        fun refresh(c:Context) {
            scope.launch { render(c.applicationContext,Intent()) }
        }

        private suspend fun render(c:Context,intent:Intent) = lock.withLock {
            val manager=AppWidgetManager.getInstance(c)
            val ids=manager.getAppWidgetIds(component(c))
            val prefs=c.getSharedPreferences("widget_groups",Context.MODE_PRIVATE)
            if (intent.action==AppWidgetManager.ACTION_APPWIDGET_DELETED) {
                val removed=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1)
                prefs.edit().remove(removed.toString()).apply()
            }
            val alarm=c.getSystemService(AlarmManager::class.java)!!
            val update=PendingIntent.getBroadcast(c,0,Intent(c,EventWidget::class.java),PendingIntent.FLAG_IMMUTABLE)
            if (ids.isEmpty()) {
                alarm.cancel(update)
                return@withLock
            }
            val p=c.settings.data.first()
            val options=p.calendarOptions()
            val fix=if(c.hasLocationPermission()) lastFix else DeviceFix(FixState.PERMISSION)
            val config=options.config(fix)
            val calendar=ChineseCalendar(config)
            val colors=Appearance.decode(p[appearanceKey]).colors
            val now=Instant.now()
            val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
            val categories=c.resources.getStringArray(R.array.widget_categories)
            val results=mutableMapOf<EventGroup,Upcoming?>()
            for (id in ids) {
                val key=id.toString()
                var index=prefs.getInt(key,0)
                if (intent.action==SWITCH && intent.getIntExtra("widget",-1)==id) {
                    index=(index+1)%EventGroup.entries.size
                    prefs.edit().putInt(key,index).apply()
                }
                val group=EventGroup.entries[index]
                val event=results.getOrPut(group) { calendar.upcoming(group,now) }
                val sky=group==EventGroup.SUN || group==EventGroup.MOON
                val missing=sky && config.location==null
                val label=when {
                    missing -> c.getString(R.string.widget_location)
                    event==null -> c.getString(R.string.widget_none)
                    sky -> c.resources.getStringArray(R.array.pigments)[Pigment.valueOf(event.name).ordinal]
                    group==EventGroup.TERMS -> solarNames.first { it.startsWith(event.name) }
                    event.name=="朔" -> c.getString(R.string.widget_new)
                    event.name=="望" -> c.getString(R.string.widget_full)
                    else -> event.name
                }
                val pigment=when {
                    sky && event!=null -> Pigment.valueOf(event.name)
                    group==EventGroup.PHASES -> Pigment.FULL
                    group==EventGroup.FESTIVALS -> Pigment.LUNAR
                    else -> Pigment.TERM
                }
                val tone=colors[pigment.ordinal] or Color.BLACK
                val switch=Intent(c,EventWidget::class.java).setAction(SWITCH).putExtra("widget",id)
                val views=RemoteViews(c.packageName,R.layout.event_widget).apply {
                    setTextViewText(R.id.category,categories[index]+"  ›")
                    setContentDescription(R.id.category,c.getString(R.string.widget_switch,categories[index]))
                    setTextViewText(R.id.event,label)
                    setTextColor(R.id.event,if(Color.luminance(tone)>.24) tone else Color.rgb(255,230,204))
                    setTextViewText(R.id.when_event,event?.let { dateText(c,now,if(sky) it.instant.plusSeconds(30) else it.instant,config.zone) }
                        ?: if(missing) c.getString(R.string.widget_open) else config.zone.id)
                    setOnClickPendingIntent(R.id.card,open)
                    setOnClickPendingIntent(R.id.category,PendingIntent.getBroadcast(c,id,switch,PendingIntent.FLAG_IMMUTABLE))
                }
                manager.updateAppWidget(id,views)
            }
            val first=results.values.filterNotNull().minOfOrNull { it.instant }
            if(first==null) alarm.cancel(update)
            else {
                val midnight=now.atZone(config.zone).toLocalDate().plusDays(1).atStartOfDay(config.zone).toInstant()
                val time=minOf(first,midnight).toEpochMilli()+1000
                try {
                    if(Build.VERSION.SDK_INT<31 || alarm.canScheduleExactAlarms())
                        alarm.setExact(AlarmManager.RTC,time,update)
                    else alarm.set(AlarmManager.RTC,time,update)
                } catch (_:SecurityException) { alarm.set(AlarmManager.RTC,time,update) }
            }
        }
    }
}
