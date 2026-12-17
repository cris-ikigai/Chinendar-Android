package org.chinendar.android

import android.content.Intent
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
internal fun CyclePicker(inStudy:Boolean, change:()->Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(onClick={menu=true},contentPadding=PaddingValues(horizontal=12.dp)) {
            Text(stringResource(if(inStudy) R.string.study_cycle else R.string.study_dial))
            Icon(Icons.Default.ArrowDropDown,null)
        }
        DropdownMenu(menu,{menu=false}){
            listOf(stringResource(R.string.study_dial),stringResource(R.string.study_cycle)).forEachIndexed { index,title ->
                DropdownMenuItem(text={Text(title)},onClick={menu=false;if((index==1)!=inStudy)change()})
            }
        }
    }
}

@Composable
internal fun CycleScreen(dark:Boolean,close:()->Unit) {
    BackHandler(onBack=close)
    Column(Modifier.fillMaxSize().safeDrawingPadding()){
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
            PanelTitle(stringResource(R.string.app_name),Modifier.weight(1f))
            CyclePicker(true,close)
        }
        AndroidView(modifier=Modifier.fillMaxWidth().weight(1f),factory={context->
            WebView(context).apply {
                settings.allowFileAccess=false
                settings.allowContentAccess=false
                settings.blockNetworkLoads=true
                // Only the packaged wheel runs here. CSP blocks external scripts and data access.
                @android.annotation.SuppressLint("SetJavaScriptEnabled")
                settings.javaScriptEnabled=true
                webViewClient=object:WebViewClient(){
                    override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean {
                        val uri=request.url
                        if(request.isForMainFrame && request.hasGesture() && uri.scheme=="https" &&
                            uri.host in setOf("www.hko.gov.hk","zhizhou.app","www.tjwsrc.com","jiaofengshuigo.com")){
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,uri)) }
                        }
                        return true
                    }
                }
                val html=context.assets.open("ciclo60.html").bufferedReader().use { it.readText() }
                loadDataWithBaseURL("https://appassets.androidplatform.net/",if(dark) html.replace("<html lang=", "<html class=dark lang=") else html,"text/html","UTF-8",null)
            }
        },onRelease={it.destroy()})
    }
}
