package org.chinendar.android

import androidx.core.content.edit

import android.app.DatePickerDialog
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import android.app.TimePickerDialog
import android.os.Bundle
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
import chinendar.pillars
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val accent:Color @Composable get() = MaterialTheme.colorScheme.primary
private val background:Color @Composable get() = MaterialTheme.colorScheme.background
private val interfaceType = Typography().let { base ->
    val heading = base.titleLarge.copy(fontFamily=FontFamily.SansSerif,
        fontWeight=FontWeight.Medium,letterSpacing=.15.sp,fontSize=22.sp)
    base.copy(titleLarge=heading,headlineSmall=heading)
}
private val dayColors = lightColorScheme(
    primary=Color(0xFF913C25), onPrimary=Color.White,
    background=Color.White, onBackground=Color(0xFF231F28),
    surface=Color.White, onSurface=Color(0xFF231F28),
    surfaceContainer=Color(0xFFF5F2F6), surfaceContainerHigh=Color(0xFFFAF7FA),
    primaryContainer=Color(0xFFFFDBCF),onPrimaryContainer=Color(0xFF59200F)
)
private val nightColors = darkColorScheme(
    primary=Color(0xFFFFB49C),background=Color(0xFF110F19),surface=Color(0xFF211E2B),
    onPrimary=Color(0xFF110F19),surfaceContainer=Color(0xFF25212F)
)

// Only adapt the built-in dial background. Keep custom colours and saved palettes intact.
internal fun Appearance.onScreen(dark:Boolean):Appearance {
    if (dark || (this[Pigment.BACK] != android.graphics.Color.BLACK && palettes.none { it[Pigment.BACK] == this[Pigment.BACK] })) return this
    return copy(colors=colors.toMutableList().apply { set(Pigment.BACK.ordinal, 0xffffffff.toInt()) })
}

@Composable
internal fun Appearance.screenPreview() = onScreen(LocalVisuals.current.mode.dark(isSystemInDarkTheme()))

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase.inAppLanguage())
    }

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
            val visuals by model.visuals.collectAsStateWithLifecycle()
            var previewMode by remember { mutableStateOf<ScreenMode?>(null) }
            val dark = (previewMode ?: visuals.mode).dark(isSystemInDarkTheme())
            val view = androidx.compose.ui.platform.LocalView.current
            DisposableEffect(view,dark) {
                val bars = androidx.core.view.WindowCompat.getInsetsController(window,view)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
                onDispose { }
            }
            MaterialTheme(colorScheme = if (dark) nightColors else dayColors, typography=interfaceType) {
                val screen by model.state.collectAsStateWithLifecycle()
                val style by model.appearance.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalVisuals provides visuals) {
                    Surface(Modifier.fillMaxSize(),color=background) {
                        style?.let { theme -> screen?.let { CalendarPage(it,model,theme) { previewMode=it } } }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarPage(local: Screen, model: CalendarModel, base: Appearance, previewMode:(ScreenMode?)->Unit) {
    val query=local.usnoQuery()
    val scope=rememberCoroutineScope()
    var official by remember(query) { mutableStateOf<Map<chinendar.SkyEvent,Instant>?>(null) }
    var pending by remember(query) { mutableStateOf(false) }
    var failed by remember(query) { mutableStateOf(false) }
    val s=official?.let { local.withUsno(it) } ?: local
    val visuals=LocalVisuals.current
    val dark=visuals.mode.dark(isSystemInDarkTheme())
    val style=visuals.resolve(base,s.dial).onScreen(dark)
    var pillarsOpen by rememberSaveable { mutableStateOf(false) }
    var gallery by rememberSaveable { mutableStateOf(false) }
    var full by rememberSaveable { mutableStateOf(false) }
    var alerts by rememberSaveable { mutableStateOf(false) }
    if (alerts) AlertPanel(s) { alerts=false }
    var showSky by rememberSaveable { mutableStateOf(false) }
    var themes by rememberSaveable { mutableStateOf(false) }
    var editor by rememberSaveable { mutableStateOf(false) }
    val contextMtc=LocalContext.current
    val prefsMtc=remember(contextMtc){ contextMtc.getSharedPreferences("study",0) }
    var mtc by remember { mutableStateOf(prefsMtc.getBoolean("mtc",false)) }
    var cycle by rememberSaveable { mutableStateOf(false) }
    if(mtc && cycle){
        CycleScreen(dark) { cycle=false }
        return
    }
    var settings by rememberSaveable { mutableStateOf(false) }
    if (showSky) SkyPanel(s,style,pending,failed,{
        if(query!=null && !pending) scope.launch {
            pending=true
            failed=false
            try {
                official=query.fetch()
            } catch (cancel:kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_:Exception) {
                failed=true
            } finally { pending=false }
        }
    },{ showSky=false }) { showSky=false; settings=true }
    if (settings) Settings(s.options,s.fix,model::refreshLocation,{ settings=false },mtc) { options,enabled ->
        prefsMtc.edit { putBoolean("mtc",enabled) }
        mtc=enabled
        model.save(options)
        settings=false
    }
    val r = s.dial.reading
    val desc = stringResource(R.string.dial,r.date.month,if (r.date.leap) stringResource(R.string.leap) else "",
        r.date.day,r.timeString,r.dateString)
    if (full) {
        ImmersiveFace(androidx.activity.compose.LocalActivity.current as MainActivity,s,desc,style,model::select) { full=false }
        return
    }
    if (gallery) {
        Gallery(s,base,model,previewMode,{ gallery=false }) { gallery=false; themes=true }
        return
    }
    if (themes) {
        ThemeLibrary(s.dial,base,model) { themes=false }
        return
    }
    if (editor) {
        AppearanceEditor(s.dial,desc,base,model) { editor=false }
        return
    }
    BoxWithConstraints(Modifier.safeDrawingPadding().padding(horizontal=if (windowWidthDp() < 360) 8.dp else 14.dp)) {
        val wide = maxWidth > maxHeight && maxWidth > 530.dp
        val split = wide && maxWidth >= 840.dp && maxHeight >= 480.dp
        var selected by remember(split, s.live, if (s.live) null else s.dateTime, s.options) {
            mutableStateOf<Detail?>(null)
        }
        val panel: ((Detail?) -> Unit)? = if (split) {
            { hit -> selected = if (hit == selected) null else hit }
        } else null
        androidx.activity.compose.BackHandler(enabled=pillarsOpen && selected==null) { pillarsOpen=false }
        androidx.activity.compose.BackHandler(enabled=selected!=null) { selected=null }
        val width = if (wide) minOf(maxWidth*.53f,maxHeight*396/484) else minOf(maxWidth,510.dp,maxOf(260.dp,maxHeight * .52f))
        // Reserve room for the first action when it would otherwise be cut in half.
        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val reserve = 232.dp + 48.dp * (fontScale - 1f).coerceIn(0f, .5f)
        // Keep the first action visible without shrinking the dial below 210 dp.
        val fitPillars = !wide && maxHeight >= reserve + 257.dp && maxHeight - width*484/396 < reserve + 34.dp
        val dialWidth = if (fitPillars) minOf(width,(maxHeight-reserve)*396/484) else width
        val height = dialWidth*484/396
        val pageScope = rememberCoroutineScope()
        val shortPage = !wide && maxHeight < height + 200.dp
        val compactFooter = fitPillars || shortPage && (pillarsOpen || maxHeight > height + 128.dp)
        // Open the card at its heading on short phones. The date remains reachable above it.
        val startOffset = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.roundToPx() }
        val pageScroll = key(pillarsOpen, shortPage) {
            rememberScrollState(if (pillarsOpen && shortPage) startOffset else 0)
        }
        val face = @Composable {
            val skyTitle = stringResource(R.string.sky)
            AnimatedContent(s,contentKey={ if(it.live) null else it.dateTime },
                transitionSpec={
                    val ms=if(visuals.animate) 310 else 0
                    (fadeIn(tween(ms))+scaleIn(tween(ms),initialScale=.965f)) togetherWith fadeOut(tween(ms))
                },label="Calendar") { frame ->
                LunarFace(frame,desc,visuals.resolve(base,frame.dial).onScreen(dark),
                    Modifier.size(dialWidth,height),skyTitle,model::select,{ showSky=true },panel, openSettings={ settings=true })
            }
        }
        val values=s.dial.pillars(s.zone, s.site?.longitude?.takeIf { s.options.apparent })
        if (pillarsOpen && !wide && maxWidth<270.dp) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.Center) {
                PillarPanel(values,style,r.dateString,compact=true) { pillarsOpen=false }
            }
            return@BoxWithConstraints
        }
        val controls = @Composable {
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Header(mtc,{cycle=true},{ gallery=true },{ editor=true }) { settings=true }
                DateBar(s,model)
                if (pillarsOpen) PillarPanel(values,style,r.dateString) { pillarsOpen=false }
                else if (!wide) Box(
                    Modifier.fillMaxWidth().padding(vertical=if (fitPillars || height<400.dp) 3.dp else 10.dp),
                    contentAlignment=Alignment.Center
                ) {
                    face()
                    // Use the empty corner outside the dial, leaving the rings draggable.
                    if (pageScroll.canScrollForward) {
                        IconButton(
                            onClick={ pageScope.launch { pageScroll.animateScrollTo(pageScroll.maxValue) } },
                            modifier=Modifier.align(Alignment.BottomEnd)
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown,stringResource(R.string.theme_more),tint=accent)
                        }
                    }
                }
                else Text(r.dateString+"  "+r.timeString,Modifier.padding(12.dp),color=accent)
                Footer(s,model,compactFooter)
                if (!pillarsOpen || !wide) PillarButton(values,style,pillarsOpen) { pillarsOpen = !pillarsOpen }
                SkyButton(s,style) { showSky=true }
                FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,
                    itemVerticalAlignment=Alignment.CenterVertically) {
                    TextButton({ alerts=true }) {
                        Icon(Icons.Default.Notifications,null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.alerts))
                    }
                    val context = LocalContext.current
                    TextButton({ full=true }) { Text(stringResource(R.string.full_face)) }
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        TextButton({ menu=true }) { Text(stringResource(R.string.desktop)) }
                        DropdownMenu(menu,{ menu=false },shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) {
                            DropdownMenuItem({ Text(stringResource(R.string.face_widget)) },{ menu=false; FaceWidget.pin(context,s.dial,style,visuals) })
                            DropdownMenuItem({ Text(stringResource(R.string.widget_name)) },{ menu=false; EventWidget.pin(context) })
                            DropdownMenuItem({ Text(stringResource(R.string.live_dial)) },{ menu=false; openWallpaper(context) })
                        }
                    }
                }
            }
        }
        if (wide) Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically) {
            face()
            val card = selected
            if (card == null) {
                Box(Modifier.weight(1f).verticalScroll(rememberScrollState()),contentAlignment=Alignment.Center) {
                    if (pillarsOpen) Box(Modifier.padding(horizontal=12.dp).widthIn(max=414.dp)) { controls() }
                    else controls()
                }
            } else {
                Column(Modifier.weight(1f).padding(start=16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    DetailFace(card,style,Modifier.weight(1f).fillMaxWidth()) { selected=null }
                    TextButton({ selected=null }) { Text(stringResource(R.string.theme_back)) }
                }
            }
        } else Column(Modifier.fillMaxSize().verticalScroll(pageScroll),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Box(Modifier.widthIn(max=510.dp)) { controls() }
        }
    }
}

@Composable
private fun Header(mtc:Boolean,cycle:()->Unit,themes: () -> Unit, edit: () -> Unit, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start=12.dp),verticalAlignment=Alignment.CenterVertically) {
        if (windowWidthDp()<300)
            Spacer(Modifier.weight(1f))
        else BoxWithConstraints(Modifier.weight(1f)) {
            val size = (maxWidth.value / (5.1f * androidx.compose.ui.platform.LocalDensity.current.fontScale))
                .coerceIn(14f, 22f)
            Text(stringResource(R.string.app_name),style=MaterialTheme.typography.titleLarge,
                fontSize=size.sp,color=MaterialTheme.colorScheme.onBackground)
        }
        if(mtc) CyclePicker(false,cycle)
        Box {
            var expanded by remember { mutableStateOf(false) }
            IconButton(onClick={expanded=true}) { Icon(Icons.Default.Settings,stringResource(R.string.settings),tint=accent) }
            DropdownMenu(expanded,{ expanded=false },shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) {
                for((id,action) in listOf(R.string.themes to themes,R.string.appearance to edit,R.string.settings to open)){
                    DropdownMenuItem(text={Text(stringResource(id))},onClick={expanded=false;action()})
                }
            }
        }
    }
}

@Composable
private fun DateBar(s: Screen,model: CalendarModel) {
    val context = LocalContext.current
    val dt = s.dateTime
    val date = dt.toLocalDate()
    val narrow = windowWidthDp() < 360
    val label = date.format(DateTimeFormatter.ofLocalizedDate(if (narrow) java.time.format.FormatStyle.MEDIUM else java.time.format.FormatStyle.LONG)
        .withLocale(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]))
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
private fun Footer(s: Screen,model: CalendarModel,compact:Boolean) {
    val context = LocalContext.current
    val dt = s.dateTime
    Row(Modifier.fillMaxWidth().padding(vertical=if (compact) 0.dp else 8.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable {
            TimePickerDialog(context,{ _,h,m ->
                model.select(dt.toLocalDate().atTime(h,m).atZone(s.zone).toInstant())
            },dt.hour,dt.minute,true).show()
        }.padding(horizontal=12.dp,vertical=5.dp)) {
            val time = dt.format(DateTimeFormatter.ofPattern("HH:mm"))
            val timeHint = stringResource(R.string.time)
            Text(time,Modifier.semantics { contentDescription = "$timeHint, $time" },fontSize=26.sp)
            Text(placeLabel(s),maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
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

@Composable
internal fun windowWidthDp(): Float {
    val width = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    return width / androidx.compose.ui.platform.LocalDensity.current.density
}

@Composable
internal fun PanelTitle(title:String, modifier:Modifier) {
    Text(title, modifier, style=MaterialTheme.typography.titleLarge, maxLines=1,
        autoSize=androidx.compose.foundation.text.TextAutoSize.StepBased(14.sp,22.sp,1.sp),
        overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
}
