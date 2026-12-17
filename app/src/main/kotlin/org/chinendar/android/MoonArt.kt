package org.chinendar.android

import android.content.res.Resources
import android.graphics.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*


// Project the LROC cylindrical map onto a north-up disc. Coordinates are normalized
// to the unit sphere; z points toward the viewer. No libration or local tilt.
internal object LunarSurface {
    private const val N=448
    private val depth=FloatArray(N*N)
    private val tone=FloatArray(N*N)
    private var ready=false

    @Synchronized private fun project(resources:Resources) {
        if(ready) return
        val source=BitmapFactory.decodeResource(resources,R.drawable.lroc_color)
        val pixels=IntArray(source.width*source.height)
        source.getPixels(pixels,0,source.width,0,0,source.width,source.height)
        var sum=0.0
        var count=0
        for(i in tone.indices) {
            val x=(i%N+.5)*2/N-1
            val y=(i/N+.5)*2/N-1
            val z2=1-x*x-y*y
            if(z2<=0) continue
            val z=sqrt(z2)
            depth[i]=z.toFloat()
            val u=((.5+atan2(x,z)/(2*PI))*source.width).toInt()
            val v=((.5+asin(y)/PI)*source.height).toInt()
            val gray=Color.green(pixels[v*source.width+u]).toFloat()
            tone[i]=gray
            sum+=gray
            count++
        }
        val mean=(sum/count).coerceAtLeast(1.0).toFloat()
        for(i in tone.indices) tone[i]=(tone[i]/mean-1f).coerceIn(-.65f,.65f)
        ready=true
    }

    fun render(resources:Resources,light:Double,waxing:Boolean):Bitmap {
        project(resources)
        val pixels=IntArray(N*N)
        val sz=2*light-1
        val sx=sqrt(max(0.0,1-sz*sz))*if(waxing) 1 else -1
        for(i in pixels.indices) {
            val x=(i%N+.5)*2/N-1
            val z=depth[i].toDouble()
            if(z<=0) continue
            val incidence=x*sx+z*sz
            val strength=if(incidence>0) .38+.62*sqrt(incidence) else .16
            val value=(214*strength*(1+tone[i]*1.65)*(.85+.15*z)).roundToInt().coerceIn(0,250)
            pixels[i]=Color.rgb(value+3,value+2,if(incidence>0) value else value+5)
        }
        return Bitmap.createBitmap(pixels,N,N,Bitmap.Config.ARGB_8888)
    }

}

@Composable
internal fun moonImage(illumination:Double,waxing:Boolean):Bitmap? {
    val resources=androidx.compose.ui.platform.LocalResources.current
    val light=(illumination*10000).roundToInt()
    val image by produceState<Bitmap?>(null,light,waxing) {
        value=withContext(Dispatchers.Default) {
            LunarSurface.render(resources,light/10000.0,waxing)
        }
    }
    return image
}
