# Fase 2 · Esfera y navegación

[Esfera](phase2/esfera.png) · [Ajustes](phase2/ajustes.png) · [Pantalla estrecha con texto ampliado](phase2/texto-grande.png)

## Uso

Seleccionar el módulo app y pulsar Run en Android Studio. Si el IDE detecta cambios de Gradle, pulsar Sync Now. Las flechas desplazan un día civil. La fecha superior y la hora inferior abren selectores del sistema en el idioma de Android. Cualquier selección fija el instante. Pulsar Ahora para volver al seguimiento en vivo.

El engranaje permite elegir la zona civil, introducir latitud y longitud en grados decimales y activar hora solar, mes global u horas dobles. Eliminar ambas coordenadas y guardar para borrar la ubicación manual. La hora solar requiere coordenadas. Al activarla, la esfera depende de la longitud y la hora inferior sigue siendo civil.

## Implementación

- El núcleo calcula los 24 términos solares, el progreso de año, mes, día y hora tradicional y las marcas de fases y términos. El disco central ilustra la fracción transcurrida entre dos lunas nuevas. No es una medición de iluminación.
- Jetpack Compose dibuja los anillos con Canvas y PathMeasure. Las proporciones y la paleta se basan en iOS/layout.json y Shared/Views de Leo Liu. La curva de Android y los colores sRGB son aproximaciones. El encabezado, el disco lunar y los controles son adaptaciones para Android.
- CalendarModel combina la selección y las preferencias de DataStore. Calcula en segundo plano y detiene el reloj al dejar la pantalla o seleccionar una fecha. No requiere red ni permisos de ubicación.

## Verificación

Se ejecutó `./gradlew :core:test :app:assembleDebug` con las 11 pruebas superadas. La prueba dialPositions cubre los extremos de fechas, cambios de hora y modos solar y global.

En un emulador API 37 independiente se verificaron navegación, retorno al presente, apertura de selectores, validación de coordenadas, cambio a Asia/Tokyo y restauración de ajustes al reiniciar en modo avión. Se revisó la pantalla a 820 × 1600 con texto al 140 % y la descripción de la esfera en el árbol de accesibilidad.

Quedan por verificar la lectura hablada con TalkBack y la comparación visual con capturas sincronizadas de iOS. Los indicadores planetarios y las salidas y puestas están previstos para la fase 3.
