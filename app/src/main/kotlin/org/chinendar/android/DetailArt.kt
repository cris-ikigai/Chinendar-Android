package org.chinendar.android

import androidx.core.graphics.withSave

import android.graphics.*
import kotlin.math.*

private val planetPaths = listOf(
    "M162 100 A74 74 0 0 0 310 100 M236 174 A70 70 0 1 1 235.99 174 M236 314 V390 M185 354 H287",
    "M236 93 A98 98 0 1 1 235.99 93 M236 289 V389 M173 340 H299",
    "M278 194 A101 101 0 1 1 277.99 193.99 M278 194 L364 108 M266 108 H364 V206",
    "M126 176 C102 99 222 80 222 162 C222 208 173 253 114 291 H355 M291 107 V369",
    "M182 90 V291 M121 151 H243 M182 281 C186 195 314 178 314 256 C314 300 267 318 267 350 C267 379 301 386 325 361"
)

// Optional local artwork. Builds without licensed paths retain the character fallback.
internal fun emblemPath(assets: android.content.res.AssetManager, art: Int): Path? {
    if (art == 12) return Path().apply {
        addCircle(236f,236f,130f,Path.Direction.CW)
        addCircle(185f,204f,30f,Path.Direction.CW)
        addCircle(275f,271f,48f,Path.Direction.CW)
        transform(Matrix().apply { setRotate(-19f,236f,236f) })
    }
    if (art in 13..17) {
        return androidx.core.graphics.PathParser.createPathFromPathData(planetPaths[art-13]).apply {
            // Scale only the path around the emblem center, preserving the stroke width.
            transform(Matrix().apply { setScale(.88f, .88f, 236f, 236f) })
        }
    }
    if (art !in 0..11) return null
    return try {
        assets.open("zodiac-private/$art.txt").bufferedReader().use { reader ->
            val x = reader.readLine().toFloat()
            val y = reader.readLine().toFloat()
            androidx.core.graphics.PathParser.createPathFromPathData(reader.readLine()).apply { offset(x,y) }
        }
    } catch (_: java.io.IOException) { null }
}

internal const val EMBLEM_RING = 7f
internal const val PLANET_STROKE = 25f

// Keep the saved swatch intact. Only adjust the rendered colour on low-contrast backgrounds.
internal fun Appearance.legible(rgb:Int, minimum:Double=4.5, background:Int=this[Pigment.BACK]):Int {
    val back = background or Color.BLACK
    val opaque = rgb or Color.BLACK
    fun contrast(color:Int) = androidx.core.graphics.ColorUtils.calculateContrast(color,back)
    if (contrast(opaque) >= minimum) return opaque
    val target = if (contrast(Color.WHITE) > contrast(Color.BLACK)) Color.WHITE else Color.BLACK
    for (i in 1..19) {
        val candidate = androidx.core.graphics.ColorUtils.blendARGB(opaque,target,i/20f)
        if (contrast(candidate) >= minimum) return candidate
    }
    return target
}

internal fun Appearance.cardInk() = legible(if (Color.luminance(this[Pigment.BACK] or Color.BLACK)<.18f)
    0xfffff6e8.toInt() else 0xff191323.toInt())
internal fun Appearance.detailTint() = legible(gradients[4].visible.last().rgb)
private val discInks = intArrayOf(0x492451,0x153F36,0x253762,0x6A2644,0x563810,0x303846)

internal fun Appearance.emblemColor(): Int {
    iconTint?.let { return legible(it,3.0) }
    if (Color.luminance(this[Pigment.BACK]) < .5f) return detailTint()
    val index = palettes.indexOfFirst { it.gradients == gradients }
    return legible(discInks.getOrNull(index) ?: gradients.first().visible.first().rgb)
}

internal fun drawEmblem(canvas:Canvas, path:Path, animal:Boolean, color:Int, paper:Int, scale:Float) {
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color=color
        style=if(animal && Color.luminance(paper) >= .5f) Paint.Style.FILL else Paint.Style.STROKE
        strokeWidth=max(EMBLEM_RING,1.25f/scale)
        strokeJoin=Paint.Join.ROUND
        strokeCap=Paint.Cap.ROUND
    }
    canvas.drawCircle(236f,236f,224.65f,paint)
    if (animal) {
        if (paint.style == Paint.Style.FILL) paint.color=paper
        paint.style=Paint.Style.FILL
    } else paint.strokeWidth=PLANET_STROKE
    canvas.drawPath(path,paint)
}

internal fun drawDetail(c:Canvas,w:Float,h:Float,style:Appearance,card:Detail,simple:Boolean, emblem:Path? = null) {
    val u=min(w,h)
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    val radius=u*style.geometry.rounding/200
    val ink=style.cardInk()
    val tint=style.detailTint()
    // 3 px at the approved 340 px reference width. Paint inward to avoid a halo.
    val edge=u*3f/340f
    p.color=tint
    c.drawRoundRect(0f,0f,w,h,radius,radius,p)
    p.color=style[Pigment.BACK]
    c.drawRoundRect(edge,edge,w-edge,h-edge,max(0f,radius-edge),max(0f,radius-edge),p)
    c.translate(w/2,h/2)
    p.style=Paint.Style.FILL
    p.textAlign=Paint.Align.CENTER
    fun line(text:String,y:Float,size:Float,width:Float,color:Int) {
        p.color=color
        p.textSize=u*size
        p.textSize*=min(1f,width*u/p.measureText(text))
        c.drawText(text,0f,u*y-(p.ascent()+p.descent())/2,p)
    }
    if (emblem != null) {
        val animal = card.art < 12
        val top = if (animal) -.305f else -.245f
        val diameter = .31f
        val scale = u * diameter / 472f
        c.withSave {
            c.translate(-236f*scale, u*top-236f*scale)
            c.scale(scale,scale)
            drawEmblem(c,emblem,animal,style.emblemColor(),style[Pigment.BACK],scale)
        }
        p.style = Paint.Style.FILL
        val y = if (animal) -.098f else -.022f
        val symbol = card.symbol.substringBefore(" · ")
        line(if(simple) simplifiedLabel(symbol) else symbol,y,.089f,.52f,tint)
        line(card.reading(),y+.084f,.061f,.75f,ink)
        p.typeface = Typeface.create("sans-serif-medium",Typeface.NORMAL)
        line(card.title,y+.179f,.086f,.82f,ink)
        p.typeface = Typeface.DEFAULT
        if (animal) {
            line(card.lines[0],.186f,.059f,.82f,ink)
            line(card.lines[1],.265f,.059f,.75f,tint)
            line(card.lines[2].substringBefore(" ·"),.35f,.059f,.61f,ink)
        } else {
            line(card.lines.single(),.283f,.064f,.75f,tint)
        }
        return
    }
    val art=card.art>=0
    if(card.art in 0..11) {
        val names=if(simple) "鼠牛虎兔龙蛇马羊猴鸡狗猪" else "鼠牛虎兔龍蛇馬羊猴雞狗豬"
        line(names[card.art].toString(),-.293f,.201f,.42f,style.emblemColor())
    }
    line(if(simple) simplifiedLabel(card.symbol) else card.symbol,if(art) -.111f else -.25f,
        if(art) .074f else .143f,.68f,tint)
    p.typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    line(card.title,if(art) -.003f else -.06f,.091f,.88f,ink)
    p.typeface=Typeface.DEFAULT
    card.lines.forEachIndexed { i,s ->
        val y = .19f + (i-(card.lines.size-1)/2f)*.098f
        // Leave the bottom corners clear on a circular face.
        val width = if (y>.3f) .59f else if (y>.21f) .76f else .86f
        line(s,y,.063f,width,if(i==1 || (card.lines.size==4 && i==2)) tint else ink)
    }
}
