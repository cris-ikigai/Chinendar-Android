package org.chinendar.android

import androidx.core.net.toUri

import android.Manifest.permission.*
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chinendar.Location
import java.time.ZoneId

@Composable
fun Settings(initial: Options, fix: DeviceFix, refresh: ()->Unit, close: () -> Unit, mtc:Boolean, save: (Options,Boolean)->Unit) {
    var study by rememberSaveable { mutableStateOf(mtc) }
    val context = LocalContext.current
    val initialLanguage = context.languageTag()
    var language by rememberSaveable { mutableIntStateOf(languageTags.indexOf(initialLanguage).coerceAtLeast(0)) }
    var resolvePlace by rememberSaveable { mutableStateOf(initial.resolvePlace) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    if (privacy) {
        AlertDialog(onDismissRequest={privacy=false},title={Text(stringResource(R.string.privacy_title))},
            text={Text(remember { context.assets.open("Privacidad.txt").bufferedReader().use { it.readText() } },Modifier.verticalScroll(rememberScrollState()))},
            confirmButton={TextButton({privacy=false}) {Text(stringResource(R.string.sky_done))}})
        return
    }
    var automatic by rememberSaveable { mutableStateOf(initial.automatic) }
    var permitted by remember { mutableStateOf(context.hasLocationPermission()) }
    LifecycleResumeEffect(Unit) {
        permitted=context.hasLocationPermission()
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        permitted=context.hasLocationPermission()
        refresh()
    }
    fun request() = permission.launch(arrayOf(ACCESS_COARSE_LOCATION,ACCESS_FINE_LOCATION))
    var zone by rememberSaveable { mutableStateOf(initial.zone) }
    var chooseZone by rememberSaveable { mutableStateOf(false) }
    var lat by rememberSaveable { mutableStateOf(initial.location?.latitude?.toString().orEmpty()) }
    var lon by rememberSaveable { mutableStateOf(initial.location?.longitude?.toString().orEmpty()) }
    var apparent by rememberSaveable { mutableStateOf(initial.apparent) }
    var global by rememberSaveable { mutableStateOf(initial.global) }
    var large by rememberSaveable { mutableStateOf(initial.large) }
    val a = lat.trim().replace(',','.').toDoubleOrNull()
    val b = lon.trim().replace(',','.').toDoubleOrNull()
    val location = if (a!=null && b!=null && a in -90.0..90.0 && b in -180.0..180.0) Location(a,b) else null
    val error = !automatic && location==null && (lat.isNotBlank() || lon.isNotBlank())
    if (chooseZone) {
        ZoneList({ chooseZone=false }) { zone=it; chooseZone=false }
        return
    }
    AlertDialog(onDismissRequest=close,title={ Text(stringResource(R.string.settings)) },
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.interface_language))
                Choice(arrayOf(stringResource(R.string.language_system),"Español","English","简体中文","繁體中文","Français","Deutsch","Português (Portugal)","Português (Brasil)","Italiano"),language) { language=it }
                Option(R.string.study_mode,R.string.study_help,study){study=it}
                Text(stringResource(R.string.zone))
                OutlinedButton({ chooseZone=true },Modifier.fillMaxWidth()) {
                    Text(zone.ifEmpty { stringResource(R.string.system) })
                }
                Option(R.string.auto_location,R.string.auto_help,automatic) {
                    automatic=it
                    if (it && !context.hasLocationPermission()) request()
                }
                if (automatic) {
                    when {
                        !permitted -> {
                            Text(stringResource(R.string.auto_denied))
                            TextButton({ request() }) { Text(stringResource(R.string.grant_location)) }
                            TextButton({
                                context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    ("package:"+context.packageName).toUri()))
                            }) { Text(stringResource(R.string.app_permissions)) }
                        }
                        !initial.automatic -> Text(stringResource(R.string.auto_pending))
                        else -> {
                            Text(fix.description())
                            if (fix.state==FixState.DISABLED) {
                                TextButton({ context.startActivity(Intent(AndroidSettings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
                                    Text(stringResource(R.string.device_location))
                                }
                            } else if (fix.state==FixState.UNAVAILABLE) {
                                TextButton(refresh) { Text(stringResource(R.string.auto_retry)) }
                            }
                        }
                    }
                } else {
                    Text(stringResource(R.string.location))
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(lat,{ lat=it },Modifier.weight(1f),singleLine=true,
                            label={ Text(stringResource(R.string.lat)) })
                        OutlinedTextField(lon,{ lon=it },Modifier.weight(1f),singleLine=true,
                            label={ Text(stringResource(R.string.lon)) })
                    }
                    if (error) Text(stringResource(R.string.invalid),color=MaterialTheme.colorScheme.error)
                }
                Option(R.string.place_title,R.string.place_help,resolvePlace) { resolvePlace=it }
                Option(R.string.apparent,if (!automatic && location==null) R.string.location_hint else R.string.solar_hint,
                    apparent && (automatic || location!=null),automatic || location!=null) { apparent=it }
                Option(R.string.global,R.string.global_hint,global) { global=it }
                Option(R.string.large,R.string.large_hint,large) { large=it }
                TextButton({privacy=true}) { Text(stringResource(R.string.privacy_title)) }
            }
        },
        confirmButton={ TextButton({ save(Options(zone,if (automatic) initial.location else location,global,apparent && (automatic || location!=null),large,automatic,resolvePlace),study)
            if (languageTags[language]!=initialLanguage) context.changeLanguage(languageTags[language])
        },
            enabled=!error && (!automatic || permitted)) { Text(stringResource(R.string.save)) } },
        dismissButton={ TextButton(close) { Text(stringResource(R.string.cancel)) } })
}

@Composable
private fun Option(label: Int,detail: Int,value: Boolean,enabled: Boolean=true,onChange: (Boolean)->Unit) {
    Column(Modifier.toggleable(value=value,enabled=enabled,role=Role.Switch,onValueChange=onChange)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(stringResource(label),Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
            Switch(value,null,enabled=enabled)
        }
        Text(stringResource(detail),style=MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ZoneList(close: ()->Unit, select: (String)->Unit) {
    val zones = remember { ZoneId.getAvailableZoneIds().sorted() }
    var query by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest=close,title={ Text(stringResource(R.string.zone)) },text={
        Column {
            OutlinedTextField(query,{ query=it },singleLine=true,label={ Text(stringResource(R.string.search)) })
            LazyColumn(Modifier.heightIn(max=340.dp)) {
                item { TextButton({ select("") }) { Text(stringResource(R.string.system)) } }
                items(zones.filter { it.contains(query.trim().replace(' ','_'),ignoreCase=true) }) { id ->
                    Text(id,Modifier.fillMaxWidth().clickable { select(id) }.padding(vertical=15.dp))
                }
            }
        }
    },confirmButton={ TextButton(close) { Text(stringResource(R.string.cancel)) } })
}

@Composable
internal fun DeviceFix.description(): String = when (state) {
    FixState.MANUAL -> stringResource(R.string.location)
    FixState.PERMISSION -> stringResource(R.string.auto_denied)
    FixState.DISABLED -> stringResource(R.string.auto_off)
    FixState.SEARCHING -> stringResource(R.string.auto_wait)
    FixState.UNAVAILABLE -> stringResource(R.string.auto_unavailable)
    FixState.APPROXIMATE,FixState.PRECISE -> stringResource(
        if (state==FixState.APPROXIMATE) R.string.auto_approx else R.string.auto_precise,
        requireNotNull(point).latitude,point.longitude)
}
