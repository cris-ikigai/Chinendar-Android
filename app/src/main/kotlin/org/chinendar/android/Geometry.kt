package org.chinendar.android

import kotlin.math.floor
import kotlin.math.min

/** A turn is measured along the perimeter, starting at bottom centre. */
data class Orientation(val degrees: Int = 0, val reversed: Boolean = false) {
    init { require(degrees in 0..359) }
    fun position(fraction: Float): Float {
        val x = degrees/360f + if (reversed) -fraction else fraction
        return x-floor(x)
    }

    /** A wrapped arc needs two segments on Android's closed PathMeasure. */
    fun segments(progress: Float): List<Pair<Float,Float>> {
        val length = progress.coerceIn(0f,1f)
        if (length==0f) return emptyList()
        val start = position(if (reversed) length else 0f)
        val end = start+length
        return if (end<=1f) listOf(start to end) else listOf(start to 1f,0f to end-1f)
    }
}

data class Geometry(
    val width: Int = 396, val height: Int = 484, val rounding: Int = 100,
    val thickness: Int = 100, val spacing: Int = 100,
    val centerX: Int = 0, val centerY: Int = 0,
    val labelX: Int = 0, val labelY: Int = 0,
    val orientations: List<Orientation> = List(5) { Orientation() }
) {
    init {
        require(width in 270..484 && height in 270..484)
        require(rounding in 0..100 && thickness in 75..100 && spacing in 80..110)
        require(centerX in -10..10 && centerY in -10..10)
        require(labelX in -6..6 && labelY in -6..6 && orientations.size==5)
    }

    fun fit(maxWidth: Float, maxHeight: Float): Pair<Float,Float> {
        val scale = min(maxWidth/396f,maxHeight/484f)
        val factor = min(scale,min(maxWidth/width,maxHeight/height))
        return width*factor to height*factor
    }

    val band get() = .063f*thickness/100
    val gap get() = .006f + (spacing-100)*.0002f
    fun inset(index: Int) = .0505f + band/2 + index*(band+gap)
    val centerInset get() = inset(3)+band/2

    fun encode() = (listOf(width,height,rounding,thickness,spacing,centerX,centerY,labelX,labelY) +
        orientations.map { if (it.reversed) -it.degrees-1 else it.degrees }).joinToString(",")

    companion object {
        fun decode(raw: String): Geometry {
            val n = raw.split(',').map(String::toInt)
            require(n.size==14)
            return Geometry(n[0],n[1],n[2],n[3],n[4],n[5],n[6],n[7],n[8],
                n.drop(9).map { if (it<0) Orientation(-it-1,true) else Orientation(it) })
        }
    }
}
