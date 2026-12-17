package org.chinendar.android

import androidx.core.graphics.withSave

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import chinendar.SkyEvent
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.pluralStringResource
import java.time.format.DateTimeFormatter
import kotlin.math.*

internal data class LunarLabels(val phase:String,val light:String,val rise:String,val set:String,
                                val remaining:String,val missing:String?)

internal fun moonCore(w:Float,h:Float,g:Geometry)=min(min(w,h),(h-2*g.centerInset*min(w,h))/.50f)

@Composable
internal fun LunarFace(screen:Screen,description:String,style:Appearance,modifier:Modifier,
                       outsideLabel:String,select:(java.time.Instant)->Unit,outside:()->Unit, sidePanel:((Detail?)->Unit)? = null,
                       openSettings:(()->Unit)? = null) {
    var open by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var preview by remember { mutableStateOf<Pair<Int,Float>?>(null) }
    BackHandler(enabled=open || detail!=null) { open=false; detail=null }
    val motion=LocalVisuals.current.animate
    val amount by animateFloatAsState(if(open) 1f else 0f,tween(if(motion) 620 else 0),label="Luna")
    val resources=androidx.compose.ui.platform.LocalResources.current
    val detailText=remember(androidx.compose.ui.platform.LocalConfiguration.current) { resources.detailText() }
    val dial=screen.dial
    val moon=dial.moon
    val percent=(moon.illumination*100).roundToInt()
    val seconds=moon.nextFull.epochSecond-dial.reading.instant.epochSecond
    val duration=when {
        seconds>=86400 -> (seconds/86400.0).roundToInt().let { pluralStringResource(R.plurals.moon_days,it,it) }
        seconds>=3600 -> (seconds/3600.0).roundToInt().let { pluralStringResource(R.plurals.moon_hours,it,it) }
        else -> stringResource(R.string.lunar_minutes,max(1,(seconds+59)/60))
    }
    val phase=stringArrayResource(R.array.moon_phases)[phaseIndex(moon.illumination,moon.waxing)]
    val labels=LunarLabels(phase,stringResource(R.string.lunar_light,percent),
        screen.timeOf(SkyEvent.MOONRISE),screen.timeOf(SkyEvent.MOONSET),
        stringResource(R.string.lunar_remaining,duration),
        if(screen.site==null) stringResource(R.string.moon_location) else null)
    val details=stringResource(R.string.lunar_details,phase,percent,
        labels.missing ?: stringResource(R.string.moon_times,labels.rise,labels.set),
        moon.nextFull.atZone(screen.zone).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
    val closeLabel=stringResource(R.string.lunar_close)
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center) {
        val (w,h)=style.geometry.fit(constraints.maxWidth.toFloat(),constraints.maxHeight.toFloat())
        val touch=remember(style.geometry,constraints) {
            DialTouch(style.geometry,constraints.maxWidth.toFloat(),constraints.maxHeight.toFloat())
        }
        val current by rememberUpdatedState(screen)
        val panel by rememberUpdatedState(sidePanel)
        val settingsLabel=stringResource(R.string.settings)
        val currentSettings by rememberUpdatedState(openSettings)
        val gestures=if(open) Modifier.clickable(onClickLabel=closeLabel) { open=false } else Modifier
            .semantics {
                onClick(outsideLabel) { outside(); true }
                if (openSettings != null) onLongClick(settingsLabel) { openSettings(); true }
            }
            .pointerInput(touch,detailText) {
                detectTapGestures(onLongPress=if (openSettings == null) null else { _ -> currentSettings?.invoke() }) { point ->
                    val hit=touch.hit(point,current,detailText)
                    val target=panel
                    if (target!=null) target(hit) else detail=hit
                    if(hit==null) outside()
                }
            }.pointerInput(touch) {
                detectDragGestures(
                    onDragStart={ panel?.invoke(null); preview=touch.nearest(it) },
                    onDragCancel={ preview=null },
                    onDragEnd={
                        preview?.let { (i,f) ->
                            val r=current.dial.rings[i]
                            val ms=java.time.Duration.between(r.from,r.until).toMillis()
                            select(r.from.plusMillis((ms*f.toDouble()).toLong()))
                        }
                        preview=null
                    }
                ) { change,_ ->
                    preview?.let { (i,_) -> touch.nearest(change.position,i)?.let { preview=it } }
                }
            }
        val shown=preview?.let { (i,f) ->
            dial.copy(rings=dial.rings.mapIndexed { j,r -> if(i==j) r.copy(progress=f) else r })
        } ?: dial
        val card=detail
        if(card!=null) {
            DetailFace(card,style,Modifier.fillMaxSize()) { detail=null }
        } else Face(shown,if(open) details else description,style,Modifier.fillMaxSize().then(gestures),amount,labels)
        if (!open && card==null) {
            val core=moonCore(w,h,style.geometry)
            val label=stringResource(R.string.lunar_open)
            with(LocalDensity.current) {
                Box(Modifier.offset(y=(-core*.118f).toDp()).size(maxOf(48.dp,(core*.12f).toDp()))
                    .semantics { contentDescription=label }
                    .combinedClickable(interactionSource=remember { MutableInteractionSource() },indication=null,
                        onLongClick=openSettings,onLongClickLabel=settingsLabel,
                        role=Role.Button) { panel?.invoke(null); open=true })
            }
        }
    }
}

@Composable
internal fun DetailFace(card:Detail,style:Appearance,modifier:Modifier,close:()->Unit) {
    BoxWithConstraints(modifier) {
        val (w,h)=style.geometry.fit(constraints.maxWidth.toFloat(),constraints.maxHeight.toFloat())
        val simple=LocalVisuals.current.simplified
        val assets = androidx.compose.ui.platform.LocalContext.current.assets
        val emblem = remember(assets, card.art) { emblemPath(assets, card.art) }
        Canvas(Modifier.fillMaxSize().semantics {
            contentDescription=(listOf(card.symbol,card.title) + (if (card.art in 12..17) listOf(card.reading()) else emptyList())+card.lines).joinToString(", ")
        }.clickable(onClickLabel=stringResource(R.string.theme_back)) { close() }) {
            drawIntoCanvas {
                val c=it.nativeCanvas
                c.withSave {
                    c.translate((size.width-w)/2,(size.height-h)/2)
                    drawDetail(c,w,h,style.infoCard(),card,simple,emblem)
                }
            }
        }
    }
}

// Give the four principal phases a narrow display window around their extrema.
internal fun phaseIndex(light:Double,waxing:Boolean):Int = when {
    light<.005 -> 0
    light>=.995 -> 4
    light in .475.. .525 -> if(waxing) 2 else 6
    light<.5 -> if(waxing) 1 else 7
    else -> if(waxing) 3 else 5
}
