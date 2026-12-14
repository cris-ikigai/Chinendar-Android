# Biblioteca de temas

Abre **Temas** en la parte superior de Chinendar. [Ver la biblioteca](phase3c/temas.png).

- Para conservar un diseño, guarda los cambios del lápiz, vuelve a Temas y elige **Guardar como tema**. Elige un nombre de hasta 60 caracteres.
- Para cambiar de diseño, pulsa **Aplicar** y confirma. Si quieres conservar la apariencia que estás usando, guárdala primero. Editar la esfera no modifica automáticamente una copia guardada.
- El [menú de tres puntos](phase3c/menu.png) permite duplicar, renombrar, reemplazar, exportar o eliminar. Reemplazar toma la apariencia actual. Eliminar una copia no altera la esfera activa.
- Para importar, exporta el tema desde Chinendar en iOS y selecciona el archivo en **Importar JSON**. Revisa la [vista previa](phase3c/importar.png), guarda y aplica. Si hay un nombre repetido se propone un sufijo. También puedes probar [Original de iOS](phase3c/ios.png) directamente.
- Para exportar, abre el menú de una tarjeta, selecciona **Exportar JSON** y elige el destino. [Archivo de ejemplo exportado por el emulador](phase3c/ManzanaAndroid.json).

## Datos y compatibilidad

Los temas se guardan en un DataStore local separado de las preferencias del calendario. La selección de documentos usa el selector de Android. La app solo incluye la apariencia en el archivo. No exporta ubicación, hora, zona ni recordatorios. La importación admite documentos de hasta 256 KiB.

El archivo contiene baseLayout de WatchLayout. Se trasladan los degradados de año, mes, día y texto central, la variante oscura de colores, la geometría, los sentidos y los indicadores disponibles. Los valores Display P3 se convierten a RGB opaco. La curvatura, los desplazamientos y las medidas se adaptan a los intervalos de Android. Se redondean las posiciones de los degradados a porcentajes enteros y se admiten hasta 12 puntos. La variante clara, las transparencias individuales y la barra de estado de Apple no se conservan al reexportar. Guarda el original de iOS.

El campo adicional chinendarAndroid permite recuperar la configuración completa entre instalaciones Android, incluido el grosor y la hora personalizada. Swift ignora ese campo al leer y lo descarta al volver a exportar. No hay sincronización con iCloud.

## Comprobaciones

```bash
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
bash tools/themes/verify-swift.sh app/build/theme-check/android.json docs/phase3c/ManzanaAndroid.json
```

El segundo comando usa macOS, Xcode y la copia de Chinendar en ../Chinendar. Extrae los modelos Codable originales en un directorio temporal, excluyendo los accesores de UIFont, y comprueba la lectura y recodificación. No sustituye a una prueba visual en un iPhone.

Se verificaron importación y exportación con el selector de Android API 37, duplicación, cambio de nombre, aplicación y persistencia tras reiniciar. El recurso ios-layout.json procede de iOS/layout.json de Chinendar, Leo Liu, revisión c50e21b, GPLv3.
