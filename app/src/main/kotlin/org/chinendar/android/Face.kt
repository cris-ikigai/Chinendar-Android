package org.chinendar.android

import androidx.core.graphics.withSave
import androidx.core.graphics.withTranslation

import android.graphics.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.semantics.*
import chinendar.Dial
import kotlin.math.*

import org.chinendar.android.Pigment.*

val LocalVisuals = staticCompositionLocalOf { Visuals() }

@Composable
internal fun Face(dial: Dial, description: String, style: Appearance, modifier: Modifier,
                  expansion:Float=0f, labels:LunarLabels?=null) {
    val visuals=LocalVisuals.current
    val surface=if(labels!=null) moonImage(dial.moon.illumination,dial.moon.waxing) else null
    Canvas(modifier.semantics { contentDescription = description }) {
        val (width,height) = style.geometry.fit(size.width,size.height)
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.withSave {
                canvas.translate((size.width-width)/2,(size.height-height)/2)
                drawFace(canvas,width,height,dial,style,visuals,expansion,labels,surface)
            }
        }
    }
}

// Parameter zero in the Apple layout is bottom centre, increasing towards the right.
internal class Track(
    w: Float, h: Float, inset: Float, radius: Float,
    private val orientation: Orientation = Orientation()
) {
    val path = Path().apply {
        val x = w-inset
        val y = h-inset
        val r = (radius-inset).coerceIn(0f,min(w,h)/2-inset)
        val diameter = 2*r
        moveTo(w/2,y)
        lineTo(x-r,y)
        if (r>0) arcTo(x-diameter,y-diameter,x,y,90f,-90f,false)
        lineTo(x,inset+r)
        if (r>0) arcTo(x-diameter,inset,x,inset+diameter,0f,-90f,false)
        lineTo(inset+r,inset)
        if (r>0) arcTo(inset,inset,inset+diameter,inset+diameter,-90f,-90f,false)
        lineTo(inset,y-r)
        if (r>0) arcTo(inset,y-diameter,inset+diameter,y,180f,-90f,false)
        close()
    }
    private val measure = PathMeasure(path,true)

    fun active(progress: Float) = Path().also { segment ->
        for ((start,end) in orientation.segments(progress)) {
            measure.getSegment(start*measure.length,end*measure.length,segment,true)
        }
    }

    fun gradientMatrix(cx: Float,cy: Float): Matrix {
        measure.getPosTan(orientation.position(0f)*measure.length,point,null)
        val angle = Math.toDegrees(atan2(point[1]-cy,point[0]-cx).toDouble()).toFloat()
        return Matrix().apply {
            if (orientation.reversed) setScale(1f,-1f,cx,cy)
            postRotate(angle,cx,cy)
        }
    }
    private val point = FloatArray(2)
    private val tangent = FloatArray(2)
    fun pointAt(f:Float, normal:Float=0f): androidx.compose.ui.geometry.Offset {
        measure.getPosTan(orientation.position(f)*measure.length,point,tangent)
        return androidx.compose.ui.geometry.Offset(point[0]-normal*tangent[1],point[1]+normal*tangent[0])
    }
    fun at(c: Canvas,f: Float,block: (Boolean)->Unit) {
        measure.getPosTan(orientation.position(f)*measure.length,point,tangent)
        c.withSave {
            c.translate(point[0],point[1])
            c.rotate(Math.toDegrees(atan2(tangent[1],tangent[0]).toDouble()).toFloat())
            block(tangent[0]<0)
        }
    }
}

internal fun drawFace(c: Canvas,w: Float,h: Float,d: Dial,style: Appearance,visuals: Visuals,
                      expansion:Float=0f,labels:LunarLabels?=null,surface:Bitmap?=null) {
    val g = style.geometry
    val unit = min(w,h)
    val radius = unit*g.rounding/200
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER
        typeface = when(visuals.font) {
            Lettering.SYSTEM -> Typeface.DEFAULT
            Lettering.SERIF -> Typeface.SERIF
            Lettering.BOLD -> Typeface.DEFAULT_BOLD
        }
        textLocale=if(visuals.simplified) java.util.Locale.SIMPLIFIED_CHINESE else java.util.Locale.TRADITIONAL_CHINESE
    }
    fun text(s: String, x: Float, y: Float, size: Float, color: Int) {
        p.style = Paint.Style.FILL
        p.color = color
        p.textSize = size * visuals.size / 100f
        val label=if(visuals.simplified) simplifiedLabel(s) else s
        if (p.shader!=null && p.measureText(label)>unit*.33f) p.textSize*=unit*.33f/p.measureText(label)
        c.drawText(label,x,y-(p.descent()+p.ascent())/2,p)
    }
    p.color = if (expansion>0f) androidx.core.graphics.ColorUtils.blendARGB(style[BACK],style.infoCard()[BACK],expansion.coerceIn(0f,1f)) else style[BACK]
    c.drawRoundRect(0f,0f,w,h,radius,radius,p)
    val rings=(1f-expansion*1.6f).coerceIn(0f,1f)
    if(rings>0f) {
        if(rings<1f) c.saveLayerAlpha(0f,0f,w,h,(255*rings).roundToInt())
        p.color = style[CENTER]
        c.drawPath(Track(w,h,unit*g.centerInset,radius).path,p)
        val rim = Track(w,h,unit*.020f,radius,g.orientations[0])
        val dx = unit*g.labelX/1000
        val dy = unit*g.labelY/1000
        val even=style.legible(style[EVEN])
        val odd=style.legible(style[ODD])
        d.terms.forEachIndexed { index,m ->
            rim.at(c,m.fraction) { flip ->
                if (flip) c.rotate(180f)
                text(m.label,dx,dy,unit*.030f,if (index%2==0) even else odd)
            }
        }
        val band = unit*g.band
        d.rings.forEachIndexed { i,ring ->
            val track = Track(w,h,unit*g.inset(i),radius,g.orientations[i+1])
            val stops = if (i==3 && style.autoHour) {
                val day = style.gradients[2].visible
                val r = d.reading
                val length = java.time.Duration.between(r.startOfDay,r.nextDay).toNanos()
                fun shadeAt(t: java.time.Instant): Int {
                    val elapsed = java.time.Duration.between(r.startOfDay,t).toNanos()
                    val x = Math.floorMod(elapsed,length)*100f/length
                    val (a,b) = day.zipWithNext().first { it.second.percent >= x }
                    val ratio = (x-a.percent)/(b.percent-a.percent)
                    return android.animation.ArgbEvaluator().evaluate(ratio,a.rgb,b.rgb) as Int
                }
                listOf(Stop(0,shadeAt(r.startOfHour)),Stop(100,shadeAt(r.endOfHour)))
            } else style.gradients[i].visible
            val continuous = i==0
            val shader = SweepGradient(w/2,h/2,stops.map { it.rgb }.toIntArray(),
                stops.map { it.percent/100f }.toFloatArray())
            val transform=track.gradientMatrix(w/2,h/2)
            shader.setLocalMatrix(transform)
            val inverse=Matrix()
            transform.invert(inverse)
            val sample=FloatArray(2)
            fun labelColor(fraction:Float):Int {
                // A sweep gradient follows the angle, even on a rounded rectangle.
                val pos=track.pointAt(fraction)
                sample[0]=pos.x
                sample[1]=pos.y
                inverse.mapPoints(sample)
                val angle=atan2(sample[1]-h/2,sample[0]-w/2)
                val percent=((angle/(2*PI)+1)%1*100).toFloat()
                val j=stops.indexOfFirst { it.percent>=percent }.coerceAtLeast(1)
                val a=stops[j-1]
                val b=stops[j]
                val color=androidx.core.graphics.ColorUtils.blendARGB(a.rgb,b.rgb,
                    (percent-a.percent)/(b.percent-a.percent))
                val activeLabel=continuous || fraction<ring.progress
                val background=if (continuous) androidx.core.graphics.ColorUtils.compositeColors(color,style[BACK])
                    else if (activeLabel) color else androidx.core.graphics.ColorUtils.blendARGB(
                    style[BACK],color,style.shade/100f)
                return style.legible(style[if (activeLabel) ACTIVE else INACTIVE],4.5,background)
            }
            p.style = Paint.Style.STROKE
            // Stroke the inner and outer edges separately. Android otherwise applies
            // the sweep shader to the shadow and brightens the unfilled arc.
            if (style.shadow > 0) {
                val spread = unit*.00014f*style.shadow
                p.color = Color.BLACK
                for (j in 1..5) {
                    p.alpha = style.shadow*(6-j)/7
                    p.strokeWidth = spread*j/5
                    for (sign in listOf(-1,1)) {
                        val edge = unit*g.inset(i)+sign*(band+spread*j/5)/2
                        c.drawPath(Track(w,h,edge,radius).path,p)
                    }
                }
            }
            p.strokeWidth = band
            p.shader = shader
            p.alpha = if (continuous) 255 else style.shade*255/100
            c.drawPath(track.path,p)
            p.alpha = 255
            if (!continuous) c.drawPath(track.active(ring.progress),p)
            p.shader = null
            p.color = style[MINOR]
            p.strokeWidth = unit*.002f
            ring.minor.forEach { f -> track.at(c,f) { c.drawLine(0f,band*.29f,0f,band*.5f,p) } }
            p.strokeWidth = unit*.003f
            p.color = style[MAJOR]
            // The hour and quarter names sit on the division itself, as in the Swift dial.
            val gap = unit*.021f*g.thickness/100*visuals.size/100f + abs(dy)
            ring.ticks.forEach { f ->
                val underText = i>=2 && ring.labels.any { it.fraction==f }
                track.at(c,f) {
                    if (!underText) c.drawLine(0f,-band*.51f,0f,band*.51f,p)
                    else if (gap<band*.51f) {
                        c.drawLine(0f,-band*.51f,0f,-gap,p)
                        c.drawLine(0f,gap,0f,band*.51f,p)
                    }
                }
            }
            ring.labels.forEach { label ->
                track.at(c,label.fraction) { flip ->
                    if (flip) c.rotate(180f)
                    val size = if (i==1 && label.label.length>1) .028f else .036f
                    text(label.label,dx,dy,unit*size*g.thickness/100,labelColor(label.fraction))
                }
            }
            p.style = Paint.Style.FILL
            ring.events.forEach { mark ->
                track.at(c,mark.fraction) {
                    p.color = when(mark.label) { "望" -> style[FULL]; "朔" -> style[NEW]; else -> style[TERM] }
                    c.drawCircle(0f,band*.44f,unit*.007f,p)
                }
            }
            fun marker(position: Float, color: Int, outer: Boolean) {
                track.at(c,position) {
                    val y = band * if (outer) .46f else -.46f
                    val radius = unit*.010f
                    p.color = Color.BLACK
                    c.drawCircle(0f,y,radius*1.25f,p)
                    p.color = Color.WHITE
                    c.drawCircle(0f,y,radius,p)
                    p.color = color
                    c.drawCircle(0f,y,radius*.80f,p)
                }
            }
            when (i) {
                0 -> d.astronomy.positions.forEach { marker(it.fraction.toFloat(),style[it.body.pigment],true) }
                2 -> d.astronomy.times.forEach { marker(it.dayFraction,style[it.event.pigment],false) }
                3 -> d.astronomy.times.forEach { event ->
                    event.hourFraction?.let { marker(it,style[event.event.pigment],false) }
                }
            }
            track.at(c,ring.progress) {
                p.color = style[HAND]
                c.drawRoundRect(-unit*.003f,band*.24f,unit*.003f,band*.49f,3f,3f,p)
                c.drawCircle(0f,band*.42f,unit*.008f,p)
            }
        }
        if(rings<1f) c.restore()
    }
    val cx = w/2
    val cy = h/2
    // Keep the moon and the two lines inside the innermost ring on square faces.
    val core = moonCore(w,h,g)
    val textX = cx + unit*g.centerX/1000
    val textY = cy + unit*g.centerY/1000
    val target = unit*.194f
    val r = core*.043f*(1-expansion)+target*expansion
    val y = cy-core*.118f*(1-expansion)-unit*.241f*expansion
    if(expansion>0f) {
        val accent=style.detailTint()
        p.style=Paint.Style.STROKE
        p.strokeWidth=unit*.003f
        p.color=accent
        p.alpha=(expansion*100).toInt()
        val inset=unit*.009f
        c.drawRoundRect(inset,inset,w-inset,h-inset,max(0f,radius-inset),max(0f,radius-inset),p)
    }
    p.style=Paint.Style.FILL
    p.color = style[DARK]
    c.drawCircle(cx,y,r,p)
    // Project the terminator onto the disc, waxing on the right.
    val moon = Path()
    val side = if (d.moon.waxing) 1 else -1
    val k = (1-2*d.moon.illumination).toFloat()
    for (j in 0..96) {
        val angle = PI*(if (j<=48) j else 96-j)/48
        val x = cx + side*r*sin(angle).toFloat()*(if (j<=48) 1f else k)
        val py = y-r*cos(angle).toFloat()
        if (j==0) moon.moveTo(x,py) else moon.lineTo(x,py)
    }
    p.color = style[MOON]
    c.drawPath(moon,p)
    if(surface!=null && expansion>0f) {
        val mix=((expansion-.10f)/.8f).coerceIn(0f,1f)
        p.alpha=(255*mix).roundToInt()
        p.isFilterBitmap=true
        c.drawBitmap(surface,null,RectF(cx-r,y-r,cx+r,y+r),p)
    }
    val ink = ((1-expansion*2.7f).coerceIn(0f,1f)*255).roundToInt()
    p.strokeWidth = core*.002f
    p.alpha=ink
    for (sign in listOf(-1,1)) c.drawLine(cx+sign*r*1.6f,y,cx+sign*r*2.35f,y,p)
    val center = style.gradients[4].visible
    if (expansion>0f && labels!=null) {
        if(expansion>.40f) {
            drawMoonData(c,unit,cx,cy,style.infoCard(),labels,(expansion-.40f)/.60f)
        }
        if (ink==0) return
    }
    p.shader = LinearGradient(textX,textY-.039f*core,textX,textY+.094f*core,
        center.map { style.legible(it.rgb,background=style[CENTER]) }.toIntArray(),center.map { it.percent/100f }.toFloatArray(),Shader.TileMode.CLAMP)
    text(d.reading.dateString,textX,textY-core*.009f,min(.065f,.32f/d.reading.dateString.length)*core,Color.argb(ink,255,255,255))
    text(d.reading.timeString,textX,textY+core*.069f,min(.049f,.32f/d.reading.timeString.length)*core,Color.argb(ink,255,255,255))
}

// Coordinates live in the inscribed square, also safe inside a circular watch face.
private fun drawMoonData(c:Canvas,u:Float,cx:Float,cy:Float,style:Appearance,l:LunarLabels,fade:Float) {
    val p=Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign=Paint.Align.CENTER }
    val text=style.cardInk()
    val accent=style.detailTint()
    c.withTranslation(cx,cy+u*.026f*(1-fade)) {
        fun label(value:String,x:Float,y:Float,size:Float,width:Float,color:Int) {
            p.color=color
            p.alpha=(255*fade).roundToInt().coerceIn(0,255)
            p.style=Paint.Style.FILL
            p.typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
            p.textSize=size
            p.textSize*=min(1f,width/p.measureText(value))
            c.drawText(value,x,y-(p.ascent()+p.descent())/2,p)
        }
        // Draw text in physical pixels so small-font hinting remains accurate.
        label(l.phase,0f,.011f*u,.078f*u,.87f*u,text)
        label(l.light,0f,.113f*u,.092f*u,.52f*u,accent)
        fun horizon(x:Float,up:Boolean,value:String) {
            c.withSave {
                c.translate((x-.106f)*u,.226f*u)
                c.scale(u,u)
                p.color=accent
                p.alpha=(255*fade).roundToInt().coerceIn(0,255)
                p.style=Paint.Style.STROKE
                p.strokeCap=Paint.Cap.ROUND
                p.strokeWidth=.005f
                c.drawLine(-.036f,.026f,.036f,.026f,p)
                c.drawArc(-.023f,.003f,.023f,.049f,180f,180f,false,p)
                val top=if(up) -.039f else -.008f
                val bottom=if(up) -.008f else -.039f
                c.drawLine(0f,top,0f,bottom,p)
                for(sign in listOf(-1,1)) c.drawLine(0f,top,sign*.012f,top+(bottom-top)*.39f,p)
            }
            label(value,(x+.046f)*u,.226f*u,.075f*u,.213f*u,text)
        }
        if(l.missing!=null) label(l.missing,0f,.226f*u,.061f*u,.76f*u,text)
        else {
            horizon(-.181f,true,l.rise)
            horizon(.181f,false,l.set)
        }
        label(l.remaining,0f,.339f*u,.064f*u,.606f*u,accent)
    }
}
