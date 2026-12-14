package org.chinendar.android

import android.graphics.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.semantics.*
import chinendar.Dial
import kotlin.math.*

import org.chinendar.android.Pigment.*

@Composable
fun Face(dial: Dial, description: String, style: Appearance, modifier: Modifier) {
    Canvas(modifier.semantics { contentDescription = description }) {
        val (width,height) = style.geometry.fit(size.width,size.height)
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.translate((size.width-width)/2,(size.height-height)/2)
            drawFace(canvas,width,height,dial,style)
            canvas.restore()
        }
    }
}

// Parameter zero in the Apple layout is bottom centre, increasing towards the right.
private class Track(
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
    fun at(c: Canvas,f: Float,block: (Boolean)->Unit) {
        measure.getPosTan(orientation.position(f)*measure.length,point,tangent)
        c.save()
        c.translate(point[0],point[1])
        c.rotate(Math.toDegrees(atan2(tangent[1],tangent[0]).toDouble()).toFloat())
        block(tangent[0]<0)
        c.restore()
    }
}

private fun drawFace(c: Canvas,w: Float,h: Float,d: Dial,style: Appearance) {
    val g = style.geometry
    val unit = min(w,h)
    val radius = unit*g.rounding/200
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    fun text(s: String, x: Float, y: Float, size: Float, color: Int) {
        p.style = Paint.Style.FILL
        p.color = color
        p.textSize = size
        c.drawText(s,x,y-(p.descent()+p.ascent())/2,p)
    }
    p.color = style[BACK]
    c.drawRoundRect(0f,0f,w,h,radius,radius,p)
    p.color = style[CENTER]
    c.drawPath(Track(w,h,unit*g.centerInset,radius).path,p)
    val rim = Track(w,h,unit*.020f,radius,g.orientations[0])
    val dx = unit*g.labelX/1000
    val dy = unit*g.labelY/1000
    d.terms.forEachIndexed { index,m ->
        rim.at(c,m.fraction) { flip ->
            if (flip) c.rotate(180f)
            text(m.label,dx,dy,unit*.030f,if (index%2==0) style[EVEN] else style[ODD])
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
                val (a,b) = day.zipWithNext().first { it.second.position >= x }
                val ratio = (x-a.position)/(b.position-a.position)
                return android.animation.ArgbEvaluator().evaluate(ratio,a.rgb,b.rgb) as Int
            }
            listOf(Stop(0,shadeAt(r.startOfHour)),Stop(100,shadeAt(r.endOfHour)))
        } else style.gradients[i].visible
        val shader = SweepGradient(w/2,h/2,stops.map { it.rgb }.toIntArray(),
            stops.map { it.position/100f }.toFloatArray())
        shader.setLocalMatrix(track.gradientMatrix(w/2,h/2))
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
        p.alpha = style.shade*255/100
        c.drawPath(track.path,p)
        val active = track.active(ring.progress)
        p.alpha = 255
        c.drawPath(active,p)
        p.shader = null
        p.color = style[MINOR]
        p.strokeWidth = unit*.002f
        ring.minor.forEach { f -> track.at(c,f) { c.drawLine(0f,band*.29f,0f,band*.5f,p) } }
        p.strokeWidth = unit*.003f
        p.color = style[MAJOR]
        ring.ticks.forEach { f -> track.at(c,f) { c.drawLine(0f,-band*.51f,0f,band*.51f,p) } }
        ring.labels.forEach { label ->
            track.at(c,label.fraction) { flip ->
                if (flip) c.rotate(180f)
                val size = if (i==1 && label.label.length>1) .028f else .036f
                text(label.label,dx,dy,unit*size*g.thickness/100,if (label.fraction<ring.progress) style[ACTIVE] else style[INACTIVE])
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
    val cx = w/2
    val cy = h/2
    // Keep the moon and the two lines inside the innermost ring on square faces.
    val core = min(unit,(h-2*g.centerInset*unit)/.50f)
    val textX = cx + unit*g.centerX/1000
    val textY = cy + unit*g.centerY/1000
    val r = core*.043f
    val y = cy-core*.118f
    p.color = style[DARK]
    c.drawCircle(cx,y,r,p)
    // Project the terminator onto the disc, waxing on the right.
    val moon = Path()
    val side = if (d.phase < .5f) 1 else -1
    val k = cos(2*PI*d.phase).toFloat()
    for (j in 0..96) {
        val angle = PI*(if (j<=48) j else 96-j)/48
        val x = cx + side*r*sin(angle).toFloat()*(if (j<=48) 1f else k)
        val py = y-r*cos(angle).toFloat()
        if (j==0) moon.moveTo(x,py) else moon.lineTo(x,py)
    }
    p.color = style[MOON]
    c.drawPath(moon,p)
    p.strokeWidth = core*.002f
    for (sign in listOf(-1,1)) c.drawLine(cx+sign*r*1.6f,y,cx+sign*r*2.35f,y,p)
    val center = style.gradients[4].visible
    p.shader = LinearGradient(textX,textY-.039f*core,textX,textY+.094f*core,
        center.map { it.rgb }.toIntArray(),center.map { it.position/100f }.toFloatArray(),Shader.TileMode.CLAMP)
    text(d.reading.dateString,textX,textY-core*.009f,min(.065f,.32f/d.reading.dateString.length)*core,Color.WHITE)
    text(d.reading.timeString,textX,textY+core*.069f,min(.049f,.32f/d.reading.timeString.length)*core,Color.WHITE)
}
