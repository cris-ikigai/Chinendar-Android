package org.chinendar.android

import androidx.core.graphics.createBitmap

import android.app.*
import android.appwidget.*
import android.content.*
import android.graphics.*
import android.os.Bundle
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.widget.*
import androidx.datastore.preferences.core.Preferences
import chinendar.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.*
import java.time.Instant
import kotlin.math.*

private class DesktopFrame(c:Context,p:Preferences,fix:DeviceFix,now:Instant) {
    private val config=p.calendarOptions().config(if(c.hasLocationPermission()) fix else DeviceFix(FixState.PERMISSION))
    val dial=ChineseCalendar(config).dial(now)
    val visuals=p.visuals()
    val style=visuals.resolve(Appearance.decode(p[appearanceKey]),dial)
    fun bitmap(edge:Int):Bitmap {
        val geometry=style.geometry
        val scale=edge.toFloat()/max(geometry.width,geometry.height)
        val image=createBitmap((geometry.width*scale).roundToInt(),(geometry.height*scale).roundToInt(),Bitmap.Config.ARGB_8888)
        drawFace(Canvas(image),image.width.toFloat(),image.height.toFloat(),dial,style,visuals)
        return image
    }
}

class FaceWidget: AppWidgetProvider() {
    override fun onReceive(context:Context,intent:Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED, AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED, AppWidgetManager.ACTION_APPWIDGET_ENABLED,
            AppWidgetManager.ACTION_APPWIDGET_DELETED, AppWidgetManager.ACTION_APPWIDGET_RESTORED,
            AppWidgetManager.ACTION_APPWIDGET_DISABLED,
            null -> Unit // Explicit, immutable refresh alarm with no action.
            else -> return
        }
        val result=goAsync()
        worker.launch {
            try { update(context.applicationContext) }
            finally { result.finish() }
        }
    }

    companion object {
        private val worker=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        private val lock=Mutex()
        private fun component(c:Context)=ComponentName(c,FaceWidget::class.java)
        fun pin(c:Context,dial:Dial,style:Appearance,v:Visuals) {
            val manager=AppWidgetManager.getInstance(c)
            val image=createBitmap(style.geometry.width,style.geometry.height,Bitmap.Config.ARGB_8888)
            drawFace(Canvas(image),image.width.toFloat(),image.height.toFloat(),dial,style,v)
            val preview=RemoteViews(c.packageName,R.layout.face_widget).apply { setImageViewBitmap(R.id.dial_image,image) }
            val extras=Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,preview) }
            if(!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(component(c),extras,null))
                Toast.makeText(c,R.string.widget_help,Toast.LENGTH_LONG).show()
        }
        fun refresh(c:Context) { worker.launch { update(c.applicationContext) } }

        private suspend fun update(c:Context) = lock.withLock {
            val manager=AppWidgetManager.getInstance(c)
            val ids=manager.getAppWidgetIds(component(c))
            val alarm=c.getSystemService(AlarmManager::class.java)!!
            val update=PendingIntent.getBroadcast(c,0,Intent(c,FaceWidget::class.java),PendingIntent.FLAG_IMMUTABLE)
            if(ids.isEmpty()) {
                alarm.cancel(update)
                return@withLock
            }
            val now=Instant.now()
            val frame=DesktopFrame(c,c.settings.data.first(),EventWidget.currentFix.value,now)
            val metrics=c.resources.displayMetrics
            // Keep the bitmap below the launcher's per-widget memory limit, including split screen.
            val edge=minOf(metrics.widthPixels,metrics.heightPixels,900).coerceAtLeast(1)
            val r=frame.dial.reading
            val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
            val views=RemoteViews(c.packageName,R.layout.face_widget).apply {
                setImageViewBitmap(R.id.dial_image,frame.bitmap(edge))
                setContentDescription(R.id.dial_image,r.dateString+" · "+r.timeString)
                setOnClickPendingIntent(R.id.dial_image,open)
            }
            manager.updateAppWidget(ids,views)
            // Non-waking, coalescible refresh. Do not request exact alarms for a widget.
            val next=(now.epochSecond/300+1)*300
            val solar=frame.dial.astronomy.times.filter { it.instant>now }.minOfOrNull { it.instant.epochSecond+1 }
            alarm.set(AlarmManager.RTC,minOf(next,solar ?: next)*1000,update)
        }
    }
}

fun openWallpaper(c:Context) {
    val intent=Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(c,DialWallpaper::class.java))
    try { c.startActivity(intent) }
    catch (_:ActivityNotFoundException) { Toast.makeText(c,R.string.no_wallpaper,Toast.LENGTH_LONG).show() }
}

class DialWallpaper: WallpaperService() {
    override fun onCreateEngine():Engine=DialEngine()

    private inner class DialEngine:Engine() {
        private val scope=CoroutineScope(Dispatchers.Main.immediate+SupervisorJob())
        private var job:Job?=null
        private var ready=false
        private val brush=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        override fun onVisibilityChanged(visible:Boolean) { restart(visible) }
        override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int) {
            ready=true
            restart(isVisible)
        }
        override fun onSurfaceDestroyed(holder:SurfaceHolder) {
            ready=false
            job?.cancel()
            super.onSurfaceDestroyed(holder)
        }
        override fun onDestroy() {
            scope.cancel()
            super.onDestroy()
        }

        private fun restart(visible:Boolean) {
            job?.cancel()
            if(!visible || !ready) return
            val context=this@DialWallpaper
            job=scope.launch {
                combine(context.settings.data,EventWidget.currentFix) { p,fix -> p to fix }
                    .collectLatest { (p,fix) ->
                        while(isActive) {
                            val (frame,image)=withContext(Dispatchers.Default) {
                                val f=DesktopFrame(context,p,fix,Instant.now())
                                f to f.bitmap(min(1440,context.resources.displayMetrics.widthPixels))
                            }
                            val start=System.currentTimeMillis()/60000
                            do {
                                val canvas=surfaceHolder.lockCanvas() ?: return@collectLatest
                                try { paint(canvas,frame,image) }
                                finally { surfaceHolder.unlockCanvasAndPost(canvas) }
                                delay(if(frame.visuals.animate) 1000L else 60000L)
                            } while(isActive && System.currentTimeMillis()/60000==start)
                        }
                    }
            }
        }

        private fun paint(c:Canvas,frame:DesktopFrame,image:Bitmap) {
            val w=c.width.toFloat()
            val h=c.height.toFloat()
            val unit=min(w,h)
            c.drawColor(frame.style[Pigment.BACK])
            val scale=min(w*.86f/image.width,h*.72f/image.height)
            val x=w/2
            val y=h * (if (h>w*1.6f) .40f else .46f)
            val dx=image.width*scale/2
            val dy=image.height*scale/2
            brush.alpha=255
            c.drawBitmap(image,null,RectF(x-dx,y-dy,x+dx,y+dy),brush)
            if(frame.visuals.animate) {
                val angle=System.currentTimeMillis()%60000*2*PI/60000
                val sx=x+(dx+unit*.035f)*sin(angle).toFloat()
                val sy=y-(dy+unit*.035f)*cos(angle).toFloat()
                brush.color=frame.style[Pigment.TERM]
                brush.alpha=50
                c.drawCircle(sx,sy,unit*.016f,brush)
                brush.alpha=255
                c.drawCircle(sx,sy,unit*.006f,brush)
            }
        }
    }
}
