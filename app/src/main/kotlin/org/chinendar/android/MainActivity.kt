package org.chinendar.android

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import chinendar.ChineseCalendar
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val accent @Composable get() = MaterialTheme.colorScheme.primary
private val background @Composable get() = MaterialTheme.colorScheme.background

class MainActivity : ComponentActivity() {
    private val model by viewModels<CalendarModel>()
    override fun onResume() {
        super.onResume()
        model.refreshLocation()
        Alerts.refresh(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val night=isSystemInDarkTheme()
            val colors=if(night) darkColorScheme(primary=Color(0xFFFFB49C),background=Color(0xFF110F19),
                surface=Color(0xFF211E2B),onPrimary=Color(0xFF110F19))
            else lightColorScheme(primary=Color(0xFF83427D),background=Color.White,
                surface=Color.White, surfaceContainer=Color(0xFFF6F2F8))
            MaterialTheme(colorScheme=colors) {
                val screen by model.state.collectAsStateWithLifecycle()
                val style by model.appearance.collectAsStateWithLifecycle()
                Surface(Modifier.fillMaxSize(),color=background) {
                    style?.let { theme -> screen?.let { CalendarPage(it,model,if(!night && theme==Appearance()) theme.daylight() else theme) } }
                }
            }
        }
    }
}

@Composable
private fun CalendarPage(s: Screen, model: CalendarModel, style: Appearance) {
    var alerts by rememberSaveable { mutableStateOf(false) }
    if (alerts) AlertPanel(s) { alerts=false }
    var showSky by rememberSaveable { mutableStateOf(false) }
    var themes by rememberSaveable { mutableStateOf(false) }
    var editor by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    if (showSky) SkyPanel(s,style,{ showSky=false }) { showSky=false; settings=true }
    if (settings) Settings(s.options,s.fix,model::refreshLocation,{ settings=false }) { model.save(it); settings=false }
    val r = s.dial.reading
    val desc = stringResource(R.string.dial,r.date.month,if (r.date.leap) stringResource(R.string.leap) else "",
        r.date.day,r.timeString,r.dateString)
    if (themes) {
        ThemeLibrary(s.dial,style,model) { themes=false }
        return
    }
    if (editor) {
        AppearanceEditor(s.dial,desc,style,model) { editor=false }
        return
    }
    BoxWithConstraints(Modifier.safeDrawingPadding().padding(horizontal=14.dp)) {
        val wide = maxWidth > maxHeight && maxWidth > 530.dp
        val width = if (wide) minOf(maxWidth*.53f,maxHeight*396/484) else minOf(maxWidth,510.dp)
        val height = width*484/396
        val face = @Composable {
            val skyTitle = stringResource(R.string.sky)
            Face(s.dial,desc,style,Modifier.size(width,height).clickable(onClickLabel=skyTitle) { showSky=true })
        }
        val controls = @Composable {
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Header({ themes=true },{ editor=true }) { settings=true }
                DateBar(s,model)
                if (!wide) Box(Modifier.padding(vertical=10.dp)) { face() }
                else Text(r.dateString+"  "+r.timeString,Modifier.padding(12.dp),color=accent)
                Footer(s,model)
                SkyButton(s,style) { showSky=true }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                    TextButton({ alerts=true }) {
                        Icon(Icons.Default.Notifications,null)
                        Spacer(Modifier.width(8.dp))
                        Text("Avisos")
                    }
                    val context = LocalContext.current
                    TextButton({ EventWidget.pin(context) }) { Text(stringResource(R.string.widget_pin)) }
                }
                AboutClassic()
            }
        }
        if (wide) Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically) {
            face()
            Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { controls() }
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Box(Modifier.widthIn(max=510.dp)) { controls() }
        }
    }
}

@Composable
private fun Header(themes: () -> Unit, edit: () -> Unit, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start=12.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(stringResource(R.string.app_name),Modifier.weight(1f),fontFamily=FontFamily.Serif,
            fontSize=30.sp,letterSpacing=(-.7).sp,color=MaterialTheme.colorScheme.onBackground)
        TextButton(themes) { Text(stringResource(R.string.themes)) }
        IconButton(onClick=edit) {
            Icon(Icons.Default.Edit,stringResource(R.string.appearance),tint=accent)
        }
        IconButton(onClick=open) { Icon(Icons.Default.Settings,stringResource(R.string.settings),tint=accent) }
    }
}

@Composable
private fun DateBar(s: Screen,model: CalendarModel) {
    val context = LocalContext.current
    val dt = s.dateTime
    val date = dt.toLocalDate()
    val label = date.format(DateTimeFormatter.ofPattern("d MMMM yyyy",Locale.forLanguageTag("es-ES")))
    val min = ChineseCalendar.MIN.atZone(s.zone).toLocalDate()
    val max = ChineseCalendar.MAX.atZone(s.zone).toLocalDate()
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        IconButton({ model.select(dt.minusDays(1).toInstant()) },enabled=date>min) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft,stringResource(R.string.prev))
        }
        TextButton(onClick={
            DatePickerDialog(context,{ _,y,m,d ->
                model.select(LocalDate.of(y,m+1,d).atTime(dt.toLocalTime()).atZone(s.zone).toInstant())
            },date.year,date.monthValue-1,date.dayOfMonth).apply {
                datePicker.minDate = min.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                datePicker.maxDate = max.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.show()
        },modifier=Modifier.weight(1f)) {
            Icon(Icons.Default.DateRange,stringResource(R.string.date),Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label,fontSize=16.sp)
        }
        IconButton({ model.select(dt.plusDays(1).toInstant()) },enabled=date<max) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,stringResource(R.string.next))
        }
    }
}

@Composable
private fun Footer(s: Screen,model: CalendarModel) {
    val context = LocalContext.current
    val dt = s.dateTime
    Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable {
            TimePickerDialog(context,{ _,h,m ->
                model.select(dt.toLocalDate().atTime(h,m).atZone(s.zone).toInstant())
            },dt.hour,dt.minute,true).show()
        }.padding(horizontal=12.dp,vertical=5.dp)) {
            val time = dt.format(DateTimeFormatter.ofPattern("HH:mm"))
            val timeHint = stringResource(R.string.time)
            Text(time,Modifier.semantics { contentDescription = "$timeHint, $time" },fontSize=26.sp)
            Text(s.zone.id.replace('_',' '),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalButton({ model.select(null) },enabled=!s.live,
            colors=ButtonDefaults.filledTonalButtonColors(containerColor=accent,contentColor=background,
                disabledContainerColor=MaterialTheme.colorScheme.surfaceContainer,disabledContentColor=accent)) {
            if (s.live) Box(Modifier.size(7.dp).background(accent,CircleShape))
            else Icon(Icons.Default.Refresh,null,Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.now))
        }
        Spacer(Modifier.width(6.dp))
    }
}
