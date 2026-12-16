package org.chinendar.android

import androidx.compose.ui.graphics.toArgb

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import chinendar.Pillars
import java.time.format.DateTimeFormatter

private val stems="Jiǎ Yǐ Bǐng Dīng Wù Jǐ Gēng Xīn Rén Guǐ".split(" ")
private val stemMovements=listOf(2,3,1,4,0)
private fun Pillars.columns()=listOf(year,month,day,hour)

@Composable
internal fun PillarButton(values:Pillars,style:Appearance,showingPillars:Boolean,open:()->Unit) {
    Surface(onClick=open,shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surfaceContainer,contentColor=MaterialTheme.colorScheme.onSurface,
        modifier=Modifier.padding(horizontal=6.dp,vertical=4.dp).fillMaxWidth()) {
        Row(Modifier.padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
            if (showingPillars) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft,null,Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.theme_back),color=MaterialTheme.colorScheme.primary)
                return@Row
            }
            Text(stringResource(R.string.pillar_title),Modifier.weight(1f),color=MaterialTheme.colorScheme.primary)
            if (LocalDensity.current.fontScale<=1.2f && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=340) {
                val tint=style.legible(style.detailTint(),background=MaterialTheme.colorScheme.surfaceContainer.toArgb())
                Text(values.columns().joinToString("  "),fontSize=14.sp,color=Color(tint))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun PillarPanel(values:Pillars,style:Appearance,lunar:String,compact:Boolean=false,close:()->Unit) {
    val context=LocalContext.current
    val resources=context.resources
    val t=remember(androidx.compose.ui.platform.LocalConfiguration.current) { resources.detailText() }
    val names=stringArrayResource(R.array.rings)
    val entries=values.columns()
    val panelStyle=style.infoCard()
    val tint=Color(panelStyle.detailTint())
    val ink=Color(panelStyle.cardInk())
    val emblem=panelStyle.emblemColor()
    val scale=LocalDensity.current.fontScale
    var detail by remember(values.date,entries) { mutableStateOf<Detail?>(null) }
    val pager=rememberPagerState(pageCount={4})
    val card=detail
    if(card!=null) {
        BackHandler { detail=null }
        DetailFace(card,style,Modifier.fillMaxWidth().aspectRatio(.91f)) { detail=null }
        return
    }
    Surface(shape=RoundedCornerShape(28.dp),color=Color(panelStyle[Pigment.BACK]),contentColor=ink,
        border=BorderStroke(1.dp,tint.copy(alpha=.45f)),modifier=Modifier.padding(vertical=6.dp).fillMaxWidth()
            .clickable(onClickLabel=stringResource(R.string.theme_back),onClick=close)) {
        Column(Modifier.padding(horizontal=8.dp,vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            if (!compact) {
                Text(stringResource(R.string.pillar_title),fontSize=20.sp,fontWeight=FontWeight.Medium,color=tint)
                val stamp=values.date.atTime(values.time).format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm"))
                val solar=if (values.apparent) " · "+stringResource(R.string.apparent) else ""
                Text(lunar,fontSize=15.sp,lineHeight=19.sp,textAlign=TextAlign.Center)
                Text("$stamp$solar",fontSize=13.sp,lineHeight=17.sp,color=ink.copy(alpha=.85f),textAlign=TextAlign.Center)
                HorizontalDivider(Modifier.padding(vertical=6.dp,horizontal=8.dp),color=tint.copy(alpha=.24f))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val single=compact || maxWidth<260.dp*scale
                val width=if(single) maxWidth else maxWidth/4
                val small=width<84.dp*scale
                val column = @Composable { i:Int ->
                    val pillar=entries[i]
                    val branch=branchDetail(pillar.branchSign.toString(),t)
                    val movement=t.movements[stemMovements[pillar.stem/2]]
                    val polarity=stringResource(if(pillar.stem%2==0) R.string.detail_yang else R.string.detail_yin)
                    val stemLabel=stringResource(R.string.pillar_stem)
                    val path=remember(pillar.branch) { emblemPath(context.assets,pillar.branch) }
                    val caption=if(small || single) 12.sp else 14.sp
                    val animal = @Composable {
                        if(path!=null) Canvas(Modifier.padding(vertical=6.dp).size(if(small && !single) 46.dp else 54.dp)) {
                            val canvas=drawContext.canvas.nativeCanvas
                            val factor=size.minDimension/472f
                            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                            paint.color=emblem
                            canvas.save()
                            canvas.scale(factor,factor)
                            paint.style=android.graphics.Paint.Style.STROKE
                            paint.strokeWidth=EMBLEM_RING
                            canvas.drawCircle(236f,236f,224.65f,paint)
                            paint.style=android.graphics.Paint.Style.FILL
                            canvas.drawPath(path,paint)
                            canvas.restore()
                        }
                        else Text((if(LocalVisuals.current.simplified) "鼠牛虎兔龙蛇马羊猴鸡狗猪" else "鼠牛虎兔龍蛇馬羊猴雞狗豬")[pillar.branch].toString(),
                            fontSize=30.sp,color=tint)
                    }
                    Column(Modifier.width(width),horizontalAlignment=Alignment.CenterHorizontally) {
                        val heading=if(single) "‹   ${names[i]}   ·   ${i+1}/4   ›" else names[i]
                        Text(heading,fontWeight=FontWeight.Medium,fontSize=15.sp,color=tint)
                        if (single) {
                            Box(Modifier.clickable(onClickLabel=branch.title) { detail=branch }) { animal() }
                        }
                        val stemContent = @Composable {
                            Column(Modifier.fillMaxWidth().clickable(onClickLabel=stemLabel) {
                                detail=Detail(pillar.stemSign.toString(),stems[pillar.stem],
                                    listOf(stemLabel,"$movement · $polarity"))
                            }.padding(vertical=if(single) 0.dp else 5.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                Text(pillar.stemSign.toString(),fontSize=if(single) 27.sp else 34.sp,lineHeight=if(single) 32.sp else 41.sp)
                                Text(stems[pillar.stem],fontSize=14.sp,color=tint)
                                Text(if(single) "$movement · $polarity" else movement,fontSize=caption,textAlign=TextAlign.Center)
                                if(!single) Text(polarity,fontSize=caption)
                            }
                        }
                        val branchContent = @Composable {
                            Column(Modifier.fillMaxWidth().clickable(onClickLabel=stringResource(R.string.pillar_branch)) {
                                detail=branch
                            },horizontalAlignment=Alignment.CenterHorizontally) {
                                Text(pillar.branchSign.toString(),fontSize=if(single) 27.sp else 32.sp,lineHeight=if(single) 32.sp else 40.sp)
                                Text(branch.reading(),fontSize=14.sp,color=tint)
                                if (!single) animal()
                                Text(branch.title,fontSize=caption,textAlign=TextAlign.Center,color=tint)
                            }
                        }
                        if (single) {
                            Row(Modifier.height(IntrinsicSize.Min)) {
                                Box(Modifier.weight(1f)) { stemContent() }
                                VerticalDivider(color=tint.copy(alpha=.25f))
                                Box(Modifier.weight(1f)) { branchContent() }
                            }
                        } else {
                            stemContent()
                            HorizontalDivider(Modifier.fillMaxWidth(.56f).padding(vertical=3.dp),color=tint.copy(alpha=.3f))
                            branchContent()
                        }
                    }
                }
                if(single) {
                    HorizontalPager(pager) { column(it) }
                } else Row(Modifier.height(IntrinsicSize.Min)) {
                    for(i in 0..3) {
                        Box(Modifier.weight(1f)) { column(i) }
                        if(i<3) VerticalDivider(color=tint.copy(alpha=.18f))
                    }
                }
            }
        }
    }
}
