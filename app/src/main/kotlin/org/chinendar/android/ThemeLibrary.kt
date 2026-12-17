package org.chinendar.android

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import chinendar.Dial
import kotlinx.coroutines.*

private enum class Action(val title: Int) {
    CREATE(R.string.theme_save), IMPORT(R.string.theme_import), COPY(R.string.theme_duplicate),
    RENAME(R.string.theme_rename), UPDATE(R.string.theme_update), DELETE(R.string.theme_delete),
    APPLY(R.string.theme_apply), EXPORT(R.string.theme_export)
}

@Composable
fun ThemeLibrary(dial: Dial, current: Appearance, model: CalendarModel, close: ()->Unit) {
    val context = LocalContext.current
    val resources=androidx.compose.ui.platform.LocalResources.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    val themes by model.themes.collectAsStateWithLifecycle()
    val apple = remember {
        requireNotNull(ThemeJson::class.java.getResourceAsStream("/ios-layout.json")).use(::readTheme)
    }
    val snackbar = remember { SnackbarHostState() }
    var action by rememberSaveable { mutableStateOf<Action?>(null) }
    var source by rememberSaveable { mutableStateOf("") }
    var encoded by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val names = themes.map { it.name }
    val original = stringResource(R.string.theme_apple)
    val today = stringResource(R.string.current_style)
    val reserved = names + listOf(original,today)

    fun message(id: Int) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(resources.getString(id))
        }
    }
    fun start(task: Action, item: NamedTheme) {
        source = item.name
        encoded = item.style.encode()
        name = when(task) {
            Action.CREATE -> ""
            Action.COPY,Action.IMPORT -> availableName(source,reserved)
            else -> source
        }
        error=0
        action=task
    }
    val importer = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri!=null) scope.launch {
            busy=true
            try {
                val theme = withContext(Dispatchers.IO) { resolver.importTheme(uri) }
                start(Action.IMPORT,theme)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message(R.string.theme_invalid) }
            finally { busy=false }
        }
    }
    val exporter = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri!=null) scope.launch {
            busy=true
            try {
                val style=Appearance.decode(encoded)
                withContext(Dispatchers.IO) { resolver.exportTheme(uri,style) }
                message(R.string.theme_exported)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message(R.string.theme_write_error) }
            finally { busy=false }
        }
    }
    fun handle(task: Action, item: NamedTheme) {
        if (task==Action.EXPORT) {
            encoded=item.style.encode()
            exporter.launch(item.name+".json")
        } else start(task,item)
    }
    BackHandler { if (!busy) close() }
    Scaffold(modifier=Modifier.safeDrawingPadding(),contentWindowInsets=WindowInsets(0),
        snackbarHost={ SnackbarHost(snackbar) },topBar={
            Row(Modifier.fillMaxWidth().padding(end=12.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(close,enabled=!busy) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,stringResource(R.string.theme_back))
                }
                PanelTitle(stringResource(R.string.themes),Modifier.weight(1f))
                TextButton({ importer.launch(arrayOf("application/json","text/plain","application/octet-stream")) },
                    enabled=!busy) { Text(stringResource(R.string.theme_import)) }
            }
        }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(),contentPadding=PaddingValues(16.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item {
                ThemeCard(dial,NamedTheme(today,current),listOf(Action.EXPORT),Action.CREATE,::handle)
            }
            item { Text(stringResource(R.string.my_themes),style=MaterialTheme.typography.titleMedium) }
            if (themes.isEmpty()) item {
                Text(stringResource(R.string.theme_empty),color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(themes,key={it.name}) { item ->
                ThemeCard(dial,item,listOf(Action.RENAME,Action.COPY,Action.UPDATE,Action.EXPORT,Action.DELETE),
                    Action.APPLY,::handle)
            }
            item { Text(stringResource(R.string.theme_builtin),style=MaterialTheme.typography.titleMedium) }
            item { ThemeCard(dial,NamedTheme(original,apple),listOf(Action.COPY,Action.EXPORT),Action.APPLY,::handle) }
        }
    }

    action?.let { task ->
        val editable = task in listOf(Action.CREATE,Action.IMPORT,Action.RENAME,Action.COPY)
        val valid = !editable || validThemeName(name.trim(),reserved,source.takeIf { task==Action.RENAME })
        val style = remember(encoded) { Appearance.decode(encoded) }
        val preview = if (task==Action.UPDATE) current else style
        AlertDialog(onDismissRequest={ if (!busy) action=null },title={Text(stringResource(task.title))},
            text={
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Face(dial,source,preview.seasonal(dial).screenPreview(),Modifier.size(112.dp,137.dp))
                    if (editable) {
                        OutlinedTextField(name,{ if (it.length<=60) name=it },singleLine=true,
                            label={ Text(stringResource(R.string.theme_name)) },isError=name.isNotBlank() && !valid)
                        if (!valid && name.isNotBlank()) Text(stringResource(R.string.theme_exists),
                            color=MaterialTheme.colorScheme.error)
                    }
                    when(task) {
                        Action.IMPORT -> Text(stringResource(R.string.theme_import_hint))
                        Action.DELETE -> Text(stringResource(R.string.theme_delete_confirm,source))
                        Action.UPDATE -> Text(stringResource(R.string.theme_update_confirm,source))
                        Action.APPLY -> Text(stringResource(R.string.theme_apply_confirm))
                        else -> Unit
                    }
                    if (error!=0) Text(stringResource(error),color=MaterialTheme.colorScheme.error)
                }
            },
            dismissButton={TextButton({action=null},enabled=!busy) { Text(stringResource(R.string.cancel)) }},
            confirmButton={
                TextButton({
                    scope.launch {
                        busy=true
                        try {
                            when(task) {
                                Action.APPLY -> model.applyAppearance(style)
                                Action.DELETE -> model.writeTheme(source,null,source)
                                Action.RENAME -> model.writeTheme(name.trim(),style,source)
                                Action.UPDATE -> model.writeTheme(source,current,source)
                                else -> model.writeTheme(name.trim(),style)
                            }
                            action=null
                            if (task==Action.APPLY) close()
                            else message(if (task==Action.DELETE) R.string.theme_removed else R.string.theme_saved)
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { error=R.string.failed }
                        finally { busy=false }
                    }
                },enabled=valid && !busy) {
                    Text(stringResource(if (editable || task==Action.UPDATE) R.string.save else task.title))
                }
            })
    }
}

@Composable
private fun ThemeCard(dial: Dial,item: NamedTheme,menu: List<Action>,primary: Action,
                      onAction: (Action,NamedTheme)->Unit) {
    var open by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
            Face(dial,item.name,item.style.seasonal(dial).screenPreview(),Modifier.size(82.dp,100.dp))
            Column(Modifier.weight(1f).padding(start=12.dp)) {
                Text(item.name,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                TextButton({ onAction(primary,item) }) { Text(stringResource(primary.title)) }
            }
            Box {
                IconButton({open=true}) { Icon(Icons.Default.MoreVert,stringResource(R.string.theme_actions,item.name)) }
                DropdownMenu(open,{open=false}) {
                    menu.forEach { task ->
                        DropdownMenuItem(text={ Text(stringResource(task.title)) },
                            onClick={open=false; onAction(task,item)})
                    }
                }
            }
        }
    }
}
