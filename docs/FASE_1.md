# Fase 1 · Calendario chino en Kotlin

El módulo `:core` funciona en JVM con java.time. El módulo `:app` usa el mismo motor y muestra la fecha y la hora chinas en la zona del dispositivo. Esta pantalla de prueba no requiere permisos. La esfera, sus posiciones gráficas y los ajustes interactivos corresponden a la fase 2.

## Compilación y validación

Se usaron Gradle 9.3.1, Android Gradle Plugin 9.1.0, Kotlin/JVM 2.3.10, Java 25 de Android Studio y SDK 36. El mínimo propuesto es API 26 para usar java.time directamente. El identificador provisional es org.chinendar.android.

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :core:test :app:assembleDebug
```

El [informe de pruebas](../core/build/reports/tests/test/index.html) y el [APK de depuración](../app/build/outputs/apk/debug/app-debug.apk) se generan localmente. Para regenerar los datos de comparación desde los commits de Apple y CelestialSystem, seguir [las instrucciones de la fase 0](FASE_0.md). El exportador incluye ahora una segunda prueba para los límites. Los CSV solo se usan en las pruebas.

## Uso del motor

```kotlin
val engine = ChineseCalendar(CalendarConfig(
    zone = ZoneId.of("Asia/Shanghai"),
    location = Location(34.52, 108.94),
    globalMonth = true,
    apparentTime = true,
    largeHour = true
))
val reading = engine.at(Instant.parse("2024-10-09T15:43:00Z"))
check(reading.dateString + reading.timeString == "九月七日亥時五刻三")
val next = engine.findNext(reading.instant, LunarDate(1, 1))
val previousMonth = engine.shiftMonth(reading.instant, -1)
```

- Reutilizar la instancia para aprovechar la caché de ciclos. Al cambiar de configuración crear una instancia nueva. Sin coordenadas se usa la hora civil.
- El ciclo Y comienza en el mes 11 que contiene el solsticio de diciembre de Y−1. No equivale al año gregoriano ni al año que comienza en el Año Nuevo chino. El ciclo 3000 solo expone el último mes compatible. La consulta directa restringe el instante al intervalo del original, de 1901-12-23 a 2999-12-20 a medianoche UTC.
- El modo global usa el instante de luna nueva para asignar términos solares. El día lunar se cuenta desde la medianoche correspondiente. La hora aparente deriva su zona de la longitud. El motor conserva el redondeo de Foundation al comparar horas y cuartos.
- Para buscar por fecha usar `find(cycleYear, LunarDate, ChineseTime)`. El día 30 se ajusta al último día en meses cortos. La hora se expresa de 0 a 23, con horas pares para el modo de dos horas. El cuarto dura 864 segundos y la subdivisión 144. `findNext` considera el ciclo actual y el siguiente. Las búsquedas sin resultado devuelven null.
- `shiftMonth` y `shiftYear` admiten −1 o +1 y conservan la hora tradicional hasta la resolución de una subdivisión. Cuando el año destino carece del mes intercalar solicitado se usa el mes ordinario.

## Alcance de las pruebas

Las 10 pruebas de [CalendarTest.kt](../core/src/test/kotlin/CalendarTest.kt) pasaron. Las comparaciones directas con Swift y las comprobaciones internas cubren aspectos distintos.

| Referencia | Resultado |
| --- | --- |
| 53.659 eventos | Instantes y tipos exactos |
| 4 conversiones originales y 392 combinaciones | Texto exacto, mes, día e indicador intercalar correctos en la matriz. Error máximo de los límites de día inferior a 0,001 s |
| 3.984 filas de [límites](reference/boundaries.csv) | Coincidencia de mes, día, indicador intercalar, hora, cuarto, subdivisión y texto. Incluye 2024, 2025, 2033 y 2034 en ocho modos |
| Ejemplos originales de navegación | Solsticio, cambio de mes y año, búsqueda siguiente y desfase entre zona y longitud |
| Comprobaciones internas | Recorrido de todos los inicios de mes en UTC en ambos modos, conversión inversa anual, cambios de zona y medianoche aparente |

La comparación comprueba la concordancia con Swift en las muestras exportadas. El recorrido del intervalo completo comprueba la coherencia interna de Kotlin. Quedan fuera la exactitud física independiente, las posiciones planetarias, las salidas y puestas y el diseño de la esfera.
