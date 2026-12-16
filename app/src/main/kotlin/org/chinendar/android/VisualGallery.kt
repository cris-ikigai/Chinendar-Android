package org.chinendar.android

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import androidx.core.view.*
import kotlinx.coroutines.launch

@Composable
fun Gallery(s:Screen,base:Appearance,model:CalendarModel,previewMode:(ScreenMode?)->Unit,close:()->Unit,library:()->Unit) {
    BackHandler(onBack=close)
    val current=LocalVisuals.current
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    var night by rememberSaveable { mutableIntStateOf(current.night) }
    var size by rememberSaveable { mutableIntStateOf(current.size) }
    var font by rememberSaveable { mutableIntStateOf(current.font.ordinal) }
    var simple by rememberSaveable { mutableStateOf(current.simplified) }
    var motion by rememberSaveable { mutableStateOf(current.animate) }
    var previewNight by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(current.mode) }
    DisposableEffect(mode) {
        previewMode(mode)
        onDispose { previewMode(null) }
    }
    val draft=Visuals(Lettering.entries[font],size,simple,night,motion,mode)
    val dark=mode.dark(isSystemInDarkTheme())
    val dayStyle=palettes.getOrNull(selected)?.copy(geometry=base.geometry,iconTint=base.iconTint)
    val preview=if(previewNight && night>=0) palettes[night].copy(geometry=base.geometry,iconTint=base.iconTint) else dayStyle ?: base
    val names=stringArrayResource(R.array.palettes)
    val scope=rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val accent=MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=16.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            TextButton(close) { Text(stringResource(R.string.cancel)) }
            Text(stringResource(R.string.gallery),Modifier.weight(1f),fontFamily=FontFamily.Serif,fontSize=22.sp)
            Button({
                saving=true
                scope.launch {
                    try { model.applyVisuals(draft,dayStyle); close() }
                    catch (_:java.io.IOException) { failed=true; saving=false }
                }
            },enabled=!saving) { Text(stringResource(R.string.save)) }
        }
        if(failed) Text(stringResource(R.string.failed))
        CompositionLocalProvider(LocalVisuals provides draft) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val wide=maxWidth>maxHeight
                val faceSize=if(wide) minOf(maxWidth*.39f,maxHeight*.8f) else minOf(232.dp,maxHeight*.32f)
                val sample=@Composable {
                    Face(s.dial,s.dial.reading.dateString,preview.onScreen(dark),Modifier.size(faceSize,faceSize*484/396))
                }
                val panel=@Composable {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.screen_mode),color=accent)
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            stringArrayResource(R.array.screen_modes).forEachIndexed { index, label ->
                                val option=ScreenMode.entries[index]
                                FilterChip(mode==option, { mode=option }, { Text(label) })
                            }
                        }
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text(stringResource(R.string.base_theme),Modifier.weight(1f))
                            TextButton(library) { Text(stringResource(R.string.my_themes)) }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            for (i in -1..palettes.lastIndex) {
                                val name=if(i<0) stringResource(R.string.present_style) else names[i]
                                val style=(palettes.getOrNull(i) ?: base).onScreen(dark)
                                val shape=RoundedCornerShape(15.dp)
                                Column(Modifier.width(90.dp).background(Color(style[Pigment.BACK]),shape)
                                    .border(if(selected==i) 2.dp else 1.dp,if(selected==i) accent else MaterialTheme.colorScheme.outlineVariant,shape)
                                    .clickable { selected=i; previewNight=false }.padding(6.dp),
                                    horizontalAlignment=Alignment.CenterHorizontally) {
                                    Face(s.dial,name,style.copy(geometry=base.geometry,iconTint=base.iconTint),Modifier.size(68.dp,82.dp))
                                    Text(name,fontSize=12.sp,color=Color(style.cardInk()))
                                }
                            }
                        }
                        ToggleLine(R.string.solar_theme,night>=0) {
                            night=if(it) 2 else -1
                            previewNight=it
                        }
                        if(night>=0) {
                            Text(stringResource(if(s.site==null) R.string.needs_sun else R.string.solar_info),
                                style=MaterialTheme.typography.bodySmall)
                            Chips(names,night) { night=it; previewNight=true }
                            TextButton({ previewNight=!previewNight }) {
                                Text(stringResource(if(previewNight) R.string.show_day else R.string.show_night))
                            }
                        }
                        HorizontalDivider()
                        Text(stringResource(R.string.dial_font),color=accent)
                        Chips(stringArrayResource(R.array.fonts),font) { font=it }
                        Text(stringResource(R.string.glyph_size,size))
                        Slider(size.toFloat(),{ size=it.toInt() },valueRange=85f..115f,steps=5)
                        ToggleLine(R.string.simplified,simple) { simple=it }
                        ToggleLine(R.string.motion,motion) { motion=it }
                        Spacer(Modifier.height(20.dp))
                    }
                }
                if(wide) Row(verticalAlignment=Alignment.CenterVertically) {
                    sample()
                    Box(Modifier.weight(1f)) { panel() }
                } else Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    sample()
                    panel()
                }
            }
        }
    }
}

@Composable
private fun ToggleLine(title:Int,value:Boolean,change:(Boolean)->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text(stringResource(title),Modifier.weight(1f))
        Switch(value,change)
    }
}

@Composable
private fun Chips(names:Array<String>,selected:Int,change:(Int)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i,name -> FilterChip(selected==i,{ change(i) },{ Text(name) }) }
    }
}

@Composable
fun ImmersiveFace(activity:Activity,s:Screen,description:String,style:Appearance,select:(java.time.Instant)->Unit,close:()->Unit) {
    BackHandler(onBack=close)
    val view=LocalView.current
    DisposableEffect(view) {
        val bars=WindowInsetsCompat.Type.systemBars()
        val controller=WindowCompat.getInsetsController(activity.window,view)
        val old=controller.systemBarsBehavior
        controller.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(bars)
        onDispose { controller.show(bars); controller.systemBarsBehavior=old }
    }
    Box(Modifier.fillMaxSize().background(Color(style[Pigment.BACK])),contentAlignment=Alignment.Center) {
        LunarFace(s,description,style,Modifier.fillMaxSize().padding(6.dp),stringResource(R.string.exit_full),select,close)
    }
}
