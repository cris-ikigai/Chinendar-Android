# Fase 0 · Viabilidad del motor local

**Decisión** — Usar la tabla binaria generada con Swift para los eventos independientes de la ubicación y Kotlin para la medianoche aparente. La app podrá trabajar sin Swift, red ni permisos de ubicación. El prototipo se ejecutó en JVM con las herramientas de Android Studio. Falta integrarlo en Gradle y probarlo en Android.

## Fuentes y créditos

- Chinendar de Leo Liu, revisión `c50e21bddc0dc5a6b1e1fe3afedb82f7ce846908`. De `Shared/DataModel/Calendar.swift` proceden la regla de zona por longitud y la búsqueda iterativa de medianoche. Se conserva la [licencia GPLv3 original](../LICENSE.txt).
- [CelestialSystem 1.0.3 de Leo Liu](https://github.com/LEOYoon-Tsaw/CelestialSystem/tree/68b97bfca31a2fc0ba963a66f831afa5b23658f8), revisión fijada en Package.resolved. Se conserva su [licencia GPLv3](CelestialSystem-LICENSE). La adaptación Kotlin y las tablas derivadas se mantienen bajo GPLv3. Conservar estos créditos, los avisos de cambios, los generadores y las fuentes de las revisiones usadas al preparar la distribución.
- Este prototipo solo incorpora datos astronómicos, fórmulas adaptadas y casos de prueba. Los iconos, traducciones y demás recursos gráficos quedan fuera. Revisar su procedencia y posibles avisos propios antes de incorporarlos.

## Resultados reproducibles

| Comprobación | Resultado local |
| --- | --- |
| Swift Testing en Xcode 27.2 | 15 pruebas originales y 1 exportación superadas |
| 1.101 años de tablas | 26.424 términos solares y 27.235 fases, todos idénticos al segundo al leer el binario |
| 392 casos, inicio y fin del día | Error máximo observado de 0,000003815 s, umbral de 0,001 s |
| Cuatro ejemplos iniciales | Coinciden con el texto generado por Swift. La generación de texto en Kotlin queda para la fase 1 |

La comparación mide fidelidad al original. La precisión física de las efemérides queda fuera de esta prueba. Los 392 casos cruzan siete instantes, siete ubicaciones y ocho combinaciones de modos. Incluyen cambios de hora en Nueva York y longitudes de ±180°. Las variantes de mes y hora comparten límites de día. Aún hay que probar los instantes inmediatamente adyacentes a cada cambio y exigir igualdad de fecha, mes intercalar y texto.

## Diseño

`Data.swift` guarda correcciones comprimidas. `SolarLunar.swift` las decodifica con polinomios, series trigonométricas y Delta T, e interpreta las fechas en Asia/Shanghai. Precalcular las salidas evita duplicar ese decodificador y las reglas históricas de zona. Se guardan segundos UTC porque algunas fechas históricas tienen segundos distintos de cero. Cada año conserva el orden de Swift, incluido el término inicial del diciembre anterior. No reagrupar por año UTC.

[Ephemeris.kt](../core/src/main/kotlin/Ephemeris.kt) lee [217.998 bytes](../core/src/main/resources/ephemeris.bin). Cada registro anual ocupa 198 bytes en orden big endian. Los dos primeros bytes indican número de fases y si la primera es nueva. Siguen 24 términos y 24 o 25 fases alternas como enteros de 32 bits con signo relativos al 1 de enero UTC. Se rellena con cero el último espacio libre. El llamante cierra el flujo tras construir LocalEphemeris.

El rango interno 1900–3000 aporta años auxiliares. La fase 1 debe limitar la entrada como Chinendar, del 23 de diciembre de 1901 al 20 de diciembre de 2999, ambos a las 00:00 UTC. Mantener la zona civil separada del desfase aparente de 240 segundos por grado.

De `PlanetModel.swift` se ha traducido la parte solar necesaria para ascensión recta y tiempo sidéreo. Para salidas y puestas faltan declinación, diámetro, refracción, latitud y corrección lunar. Para los indicadores faltan Luna, Mercurio, Venus, Marte, Júpiter y Saturno. Las fases tabuladas no proporcionan posiciones.

## Repetir desde la raíz

Con Android Studio en macOS, ejecutar la comprobación sin regenerar archivos.

```bash
bash tools/phase0/check.sh
```

Para regenerar, usar Xcode con Swift 6.2 o posterior y ambos repositorios Git locales con las revisiones indicadas. El script extrae los commits en un directorio temporal, incluye únicamente el modelo GeoLocation del gestor de ubicación y ejecuta el archivo de pruebas original junto al exportador. No compila las interfaces Apple. Los comandos siguientes sustituyen los CSV de referencia y el binario. Revisar diferencias, especialmente si cambia la base de zonas horarias.

```bash
bash tools/phase0/reference.sh
bash tools/phase0/check.sh --generate
bash tools/phase0/check.sh
```

Se pueden indicar CHINENDAR y CELESTIAL para apuntar a otros clones, DEVELOPER_DIR para Xcode y JAVA_HOME y KOTLINC para el JDK y el ejecutable del compilador. Solo el binario va en recursos de producción. [Eventos](reference/events.csv) y [calendario](reference/calendar.csv) son referencias de prueba.

## Siguiente hito

Estimación provisional para una persona familiarizada con Kotlin, de 7 a 12 jornadas para la fase 1. Reservar 1–2 para Gradle y pruebas, 3–5 para meses, intercalación y horas, y 3–5 para navegación, conversión inversa y casos límite. Revisar al comparar las primeras cuatro conversiones completas. La interfaz y las extensiones se estimarán aparte.
