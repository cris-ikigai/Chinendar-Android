package org.chinendar.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chinendar.Dial
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AppearanceEditor(dial: Dial, description: String, original: Appearance, model: CalendarModel, close: ()->Unit) {
    var raw by rememberSaveable { mutableStateOf(original.encode()) }
    val draft = remember(raw) { Appearance.decode(raw) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler { if (!saving) close() }
    Column(Modifier.fillMaxSize().safeDrawingPadding(),horizontalAlignment=Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(close,enabled=!saving) { Icon(Icons.Default.Close,stringResource(R.string.cancel)) }
            PanelTitle(stringResource(R.string.appearance),Modifier.weight(1f))
            TextButton({
                saving=true
                scope.launch {
                    try {
                        model.applyAppearance(draft)
                        close()
                    } catch (_: java.io.IOException) {
                        failed=true
                        saving=false
                    }
                }
            },enabled=!saving) { Text(stringResource(R.string.save)) }
        }
        if (failed) Text(stringResource(R.string.failed),color=MaterialTheme.colorScheme.error)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth > 500.dp
            val h = if (wide) minOf(maxHeight*.95f,maxWidth*.46f) else minOf(320.dp,maxHeight*.38f,maxWidth)
            val preview = @Composable {
                Face(dial,description,draft.seasonal(dial).screenPreview(),Modifier.size(h*396/484,h))
            }
            val panel = @Composable {
                Column(Modifier.widthIn(max=530.dp).fillMaxHeight().padding(horizontal=14.dp)) {
                    val scrollTabs = windowWidthDp() / androidx.compose.ui.platform.LocalDensity.current.fontScale < 225f
                    Row(if (scrollTabs) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth(),
                        horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        stringArrayResource(R.array.categories).forEachIndexed { index,title ->
                            Tab(selected=tab==index,onClick={ tab=index },modifier=if(scrollTabs) Modifier.widthIn(min=76.dp) else Modifier.weight(1f),
                                selectedContentColor=MaterialTheme.colorScheme.primary,
                                unselectedContentColor=MaterialTheme.colorScheme.onSurfaceVariant) {
                                Text(title,Modifier.padding(vertical=14.dp),style=MaterialTheme.typography.labelLarge,
                                    autoSize=androidx.compose.foundation.text.TextAutoSize.StepBased(11.sp,14.sp,0.5.sp),
                                    maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                HorizontalDivider(color=if (tab==index) MaterialTheme.colorScheme.primary else Color.Transparent)
                            }
                        }
                    }
                    HorizontalDivider()
                    key(tab) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=8.dp)) {
                            val update: (Appearance)->Unit = { raw=it.encode() }
                            when (tab) {
                                0 -> GradientPanel(draft,dial,update)
                                1 -> ColorsPanel(draft,dial,update)
                                3 -> ShapePanel(draft.geometry) { update(draft.copy(geometry=it)) }
                                else -> {
                                    Percent(stringResource(R.string.shade),draft.shade) { update(draft.copy(shade=it)) }
                                    Percent(stringResource(R.string.shadow),draft.shadow) { update(draft.copy(shadow=it)) }
                                }
                            }
                            HorizontalDivider(Modifier.padding(top=10.dp))
                            TextButton({
                                update(if (tab==3) draft.copy(geometry=Geometry()) else Appearance(geometry=draft.geometry))
                            },Modifier.fillMaxWidth()) {
                                Text(stringResource(if (tab==3) R.string.restore_shape else R.string.restore))
                            }
                        }
                    }
                }
            }
            if (wide) Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.weight(1f),contentAlignment=Alignment.Center) { preview() }
                Box(Modifier.weight(1.3f)) { panel() }
            } else Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                preview()
                panel()
            }
        }
    }
}

@Composable
internal fun Choice(labels: Array<String>, index: Int, change: (Int)->Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open=true },Modifier.fillMaxWidth()) {
            Text(labels[index],Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown,null)
        }
        DropdownMenu(open,{ open=false },shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) {
            labels.forEachIndexed { i,title ->
                DropdownMenuItem(text={Text(title)},onClick={ change(i); open=false })
            }
        }
    }
}

@Composable
private fun ColorsPanel(style: Appearance, dial: Dial, update: (Appearance)->Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val labels = stringArrayResource(R.array.pigments)
    Choice(arrayOf(stringResource(R.string.icon_color)) + labels,index) { index=it }
    if (index == 0) {
        val preview = style.seasonal(dial).screenPreview().infoCard()
        val rgb = preview.emblemColor()
        val auto = style.iconTint == null
        fun set(color: Int?) = update(style.copy(iconTint=color))
        Toggle(stringResource(R.string.emblem_auto),auto) { set(if (it) null else rgb) }
        Box(Modifier.fillMaxWidth().background(Color(preview[Pigment.BACK]),RoundedCornerShape(12.dp)),
            contentAlignment=Alignment.Center) {
            val assets = androidx.compose.ui.platform.LocalContext.current.assets
            Row(Modifier.padding(8.dp)) {
                for (id in listOf(4,16)) {
                    val path = remember(id) { emblemPath(assets,id) }
                    Canvas(Modifier.size(76.dp)) {
                        val scale = size.width/472f
                        drawContext.canvas.save()
                        drawContext.canvas.scale(scale,scale)
                        if (path!=null) drawEmblem(drawContext.canvas.nativeCanvas,path,id==4,rgb,preview[Pigment.BACK],scale)
                        else drawContext.canvas.nativeCanvas.drawText("龍",236f,310f,android.graphics.Paint(1).apply {
                            textAlign=android.graphics.Paint.Align.CENTER
                            textSize=224f
                            this.color=rgb
                        })
                        drawContext.canvas.restore()
                    }
                }
            }
        }
        if (!auto) Picker(style.iconTint) { set(it) }
        return
    }
    val pigment = index-1
    Picker(style.colors[pigment]) { rgb ->
        update(style.copy(colors=style.colors.toMutableList().apply { set(pigment,rgb) }))
    }
}

@Composable
private fun GradientPanel(style: Appearance, dial: Dial, update: (Appearance)->Unit) {
    var ring by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Choice(stringArrayResource(R.array.rings),ring) { ring=it; selected=0 }
    if (ring==3) {
        Toggle(stringResource(R.string.follow),style.autoHour) { update(style.copy(autoHour=it)) }
        if (style.autoHour) return
    }
    val g = if (ring==0 && style.annualMode==AnnualMode.ORIGINAL) style.seasonal(dial).gradients[0] else style.gradients[ring]
    fun change(value: Gradient) {
        update(style.copy(gradients=style.gradients.toMutableList().apply { set(ring,value) }))
    }
    if (ring==0) {
        Choice(stringArrayResource(R.array.annual_modes),style.annualMode.ordinal) {
            selected=0
            update(style.selectYear(AnnualMode.entries[it]))
        }
    }
    val last = g.stops.lastIndex
    val i = selected.coerceIn(0,if (g.loop) last-1 else last)
    val stop = g.stops[i]
    val brush = Brush.horizontalGradient(*g.visible.map { it.percent/100f to Color(it.rgb) }.toTypedArray())
    Box(Modifier.fillMaxWidth().padding(vertical=8.dp).height(18.dp).clip(CircleShape).background(brush))
    if (ring==0 && style.annualMode!=AnnualMode.CUSTOM) return
    Row(verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            g.stops.take(if (g.loop) last else last+1).forEachIndexed { n,s ->
                val label = stringResource(R.string.stop,n+1,s.coordinate)
                IconButton({ selected=n },Modifier.semantics { contentDescription=label; this.selected=n==i }) {
                    Box(Modifier.size(38.dp).border(if (n==i) 2.dp else 1.dp,
                        if (n==i) Color.White else Color.Gray,CircleShape).padding(4.dp).background(Color(s.rgb),CircleShape))
                }
            }
        }
        IconButton({
            val (newGradient,index) = g.insert()
            selected=index
            change(newGradient)
        },enabled=g.stops.size<12) { Icon(Icons.Default.Add,stringResource(R.string.insert)) }
        IconButton({
            change(g.copy(stops=g.stops.filterIndexed { n,_ -> n!=i }))
            selected=i-1
        },enabled=i in 1 until last) { Icon(Icons.Default.Delete,stringResource(R.string.remove)) }
    }
    if (i in 1 until last) {
        val title = stringResource(R.string.position)
        val min = g.stops[i-1].position+1f
        val max = g.stops[i+1].position-.5f
        Text("$title · ${stop.coordinate} %",Modifier.padding(top=8.dp))
        EditorSlider(stop.percent,{ change(g.change(i,stop.copy(percent=(it*2).roundToInt()/2f))) },
            Modifier.semantics { contentDescription=title },valueRange=min..max)
    }
    Picker(stop.rgb) { change(g.change(i,stop.copy(rgb=it))) }
    if (ring!=4) Toggle(stringResource(R.string.cycle),g.loop) {
        if (it && i==last) selected=0
        change(g.copy(loop=it))
    }
}

@Composable
private fun Toggle(title: String, value: Boolean, change: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(title,Modifier.weight(1f))
        Switch(value,change,Modifier.semantics { contentDescription=title })
    }
}

@Composable
private fun Percent(title: String,value: Int,min: Int=0,max: Int=100,change: (Int)->Unit) {
    Text("$title · $value %",Modifier.padding(top=8.dp))
    if (min<max) EditorSlider(value.toFloat(),{ change(it.roundToInt()) },
        Modifier.semantics { contentDescription=title },valueRange=min.toFloat()..max.toFloat())
}

@Composable
private fun Picker(rgb: Int, change: (Int)->Unit) {
    val code = "%06X".format(rgb and 0xffffff)
    var input by rememberSaveable { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(32.dp).border(1.dp,Color.White.copy(alpha=.32f),RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(Color(rgb)))
        TextButton({ input=code }) {
            Text("#$code",fontFamily=FontFamily.Monospace)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Default.Edit,stringResource(R.string.hex),Modifier.size(16.dp))
        }
    }
    stringArrayResource(R.array.channels).forEachIndexed { index,name ->
        val shift = 16-index*8
        val component = (rgb ushr shift) and 255
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(name,Modifier.widthIn(min=56.dp))
            EditorSlider(component.toFloat(),{ value ->
                change((rgb and (255 shl shift).inv()) or (value.roundToInt() shl shift))
            },Modifier.weight(1f).semantics { contentDescription=name },valueRange=0f..255f,
                colors=SliderDefaults.colors(activeTrackColor=listOf(Color(0xffff7278),Color(0xff76db9d),Color(0xff81aaff))[index]))
            Text(component.toString(),Modifier.padding(start=8.dp).widthIn(min=34.dp))
        }
    }
    input?.let { hex ->
        val valid = hex.matches(Regex("[A-Fa-f0-9]{6}"))
        AlertDialog(onDismissRequest={ input=null },title={Text(stringResource(R.string.hex))},
            text={ OutlinedTextField(hex,{ input=it.trim().removePrefix("#") },singleLine=true,
                prefix={ Text("#") },isError=!valid) },
            confirmButton={ TextButton({
                change(hex.toInt(16) or 0xff000000.toInt())
                input=null
            },enabled=valid) { Text(stringResource(R.string.apply_color)) } },
            dismissButton={ TextButton({ input=null }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
private fun ShapePanel(g: Geometry, change: (Geometry)->Unit) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    var ring by rememberSaveable { mutableIntStateOf(0) }
    Choice(stringArrayResource(R.array.geometry_sections),section) { section=it }
    when (section) {
        0 -> {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.SpaceEvenly) {
                TextButton({ change(g.copy(width=396,height=484,rounding=100)) }) { Text(stringResource(R.string.oval)) }
                TextButton({ change(g.copy(width=396,height=396,rounding=100)) }) { Text(stringResource(R.string.circle)) }
                TextButton({ change(g.copy(width=396,height=396,rounding=22)) }) { Text(stringResource(R.string.square)) }
            }
            Measure(R.string.width,g.width,270..484) { change(g.copy(width=it)) }
            Measure(R.string.height,g.height,270..484) { change(g.copy(height=it)) }
            Percent(stringResource(R.string.curvature),g.rounding) { change(g.copy(rounding=it)) }
            TextButton({ change(g.copy(width=g.height,height=g.width)) },Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.swap))
            }
        }
        1 -> {
            Percent(stringResource(R.string.thickness),g.thickness,75,100) { change(g.copy(thickness=it)) }
            Percent(stringResource(R.string.spacing),g.spacing,80,110) { change(g.copy(spacing=it)) }
        }
        2 -> {
            Choice(stringArrayResource(R.array.tracks),ring) { ring=it }
            val orientation = g.orientations[ring]
            fun setOrientation(o: Orientation) {
                change(g.copy(orientations=g.orientations.toMutableList().apply { set(ring,o) }))
            }
            Measure(R.string.start_at,orientation.degrees,0..359,"°") {
                setOrientation(orientation.copy(degrees=it))
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                for (degrees in listOf(0,90,180,270)) {
                    TextButton({ setOrientation(orientation.copy(degrees=degrees)) },
                        modifier=Modifier.weight(1f).semantics { selected=orientation.degrees==degrees }) {
                        Text("$degrees°")
                    }
                }
            }
            Text(stringResource(R.string.start_hint),style=MaterialTheme.typography.bodySmall)
            Toggle(stringResource(R.string.reversed),orientation.reversed) {
                setOrientation(orientation.copy(reversed=it))
            }
        }
        else -> {
            Measure(R.string.center_x,g.centerX,-10..10,"‰") { change(g.copy(centerX=it)) }
            Measure(R.string.center_y,g.centerY,-10..10,"‰") { change(g.copy(centerY=it)) }
            Measure(R.string.label_x,g.labelX,-6..6,"‰") { change(g.copy(labelX=it)) }
            Measure(R.string.label_y,g.labelY,-6..6,"‰") { change(g.copy(labelY=it)) }
        }
    }
}

@Composable
private fun Measure(label: Int,value: Int,range: IntRange,unit: String="",change: (Int)->Unit) {
    val title = stringResource(label)
    Text("$title · $value$unit",Modifier.padding(top=6.dp))
    EditorSlider(value.toFloat(),{ change(it.roundToInt()) },Modifier.semantics { contentDescription=title },
        valueRange=range.first.toFloat()..range.last.toFloat())
}

@Composable
internal fun EditorSlider(
    value: Float, change: (Float) -> Unit, modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float>, steps: Int = 0,
    colors: SliderColors = SliderDefaults.colors()
) {
    val state = remember(valueRange, steps) { SliderState(value, steps, valueRange) }
    androidx.compose.runtime.SideEffect { if (state.value != value) state.value = value }
    Slider(state, change, modifier, colors = colors)
}
