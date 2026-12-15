package org.chinendar.android

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun AboutClassic() {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick={open=true}) { Text("Acerca de Chinendar y privacidad") }
    if(!open) return
    val assets=LocalContext.current.assets
    var file by remember { mutableStateOf("Privacidad.txt") }
    val content=remember(file) { assets.open(file).bufferedReader().use { it.readText() } }
    AlertDialog(onDismissRequest={open=false},title={Text("Chinendar · 1.0")},
        text={ Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Chinendar y CelestialSystem de Leo Liu. Adaptación independiente para Android por Los Nueve Cielos, 15 de diciembre de 2026. Código libre bajo GPLv3, sin garantía.")
            Text("github.com/cris-ikigai/Chinendar-Android",Modifier.padding(vertical=8.dp))
            TextButton({file="Privacidad.txt"}) { Text("Privacidad") }
            TextButton({file="GPL.txt"}) { Text("Licencia GPLv3") }
            TextButton({file="AstronomyEngine.txt"}) { Text("Astronomy Engine · Don Cross") }
            Text(content,style=MaterialTheme.typography.bodySmall)
        }},confirmButton={TextButton({open=false}) { Text("Cerrar") }})
}
