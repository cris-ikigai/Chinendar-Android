# Chinendar para Android

Referencia de partida en `../Chinendar`, revisión `c50e21b`. Este documento propone el orden de implementación. Las rutas Swift se refieren al proyecto de Apple.

## Primera entrega

En un teléfono sin conexión, abrir la esfera, consultar la fecha y hora chinas, explorar otra fecha y volver a «Ahora». Permitir cambiar zona, ubicación manual, modo de mes, hora aparente y división de horas. Conservar los ajustes al reiniciar. Mostrar una descripción textual accesible de la esfera. Usar iOS como referencia de comportamiento y diseño.

El primer hito técnico es reproducir en Kotlin [cuatro conversiones de Swift](docs/conversiones.csv). El mismo instante corresponde a días lunares diferentes en Nueva York y Shanghái. Una esfera visualmente correcta podría ocultar este error.

## Decisiones propuestas

- Kotlin y Jetpack Compose para teléfono y tableta. Empezar con dos módulos Gradle. `:core` será Kotlin/JVM puro con pruebas locales. `:app` contendrá Android, Compose, almacenamiento y permisos. Extraer widgets y Wear OS cuando se aborden.
- En `:core`, recibir un instante, zona IANA, coordenadas opcionales y los tres indicadores de `CalendarConfigure`. Devolver valores de calendario, eventos con instante y posiciones normalizadas para los anillos. Separar el formato de texto del cálculo. Usar `java.time` y un reloj inyectable. Conservar por separado la zona civil y la derivada de la longitud.
- En `:app`, un ViewModel expondrá el estado mediante StateFlow. Calcular fuera del hilo de interfaz, invalidar la caché al cambiar fecha, zona, ubicación o modo y suspender las actualizaciones al salir de pantalla. Mantener fija la fecha elegida mientras se explora.
- Mantener el funcionamiento local, sin cuenta ni servicio externo. DataStore para preferencias. Incorporar Room al introducir colecciones editables de temas y recordatorios. Posponer la elección de versiones de SDK hasta comprobar el entorno y los dispositivos objetivo.

## Fases y criterios de salida

### 0. Resolver la dependencia astronómica

**Prototipo verificado en JVM.** Consultar [resultados, decisiones y reproducción](docs/FASE_0.md).

Aunque el README describe una aplicación sin dependencias de terceros, `Shared/DataModel/Calendar.swift` importa `CelestialSystem`. El archivo Package.resolved fija la versión 1.0.3, revisión `68b97bfca31a2fc0ba963a66f831afa5b23658f8`.

1. Revisar el código y la licencia de esa revisión, las tablas de datos, el intervalo de años y los usos de Sol, Luna y planetas. Confirmar las condiciones de reutilización de recursos y conservar la licencia GPLv3 y los créditos del original.
2. Ejecutar las pruebas Swift en una copia de trabajo aislada. Exportar resultados de referencia con instantes UTC, zonas, coordenadas, modos y valores intermedios. Registrar la revisión de ambas fuentes.
3. Definir una interfaz de efemérides. Probar primero la traducción a Kotlin de lo necesario para lunaciones, términos solares y medianoche aparente. Si la dependencia impide esa vía, evaluar otra implementación local contra los mismos casos antes de ampliar el desarrollo.

**Salida** — Documentar qué se puede reutilizar, qué habrá que implementar y con qué precisión. Estimar plazos tras esta prueba. La estructura Gradle puede prepararse en paralelo.

### 1. Construir el calendario verificable

**Motor implementado y validado.** Consultar [uso, pruebas y límites](docs/FASE_1.md).

- Crear el wrapper Gradle, los dos módulos y una compilación de depuración mínima. Integrar el CSV como recurso de pruebas JVM. El origen es `dateString` en `Chinendar-Tests/Chinendar_Tests.swift`. Las 11:43 del 9 de octubre de 2024 en Nueva York son las 15:43 UTC. Comparar la concatenación de fecha y hora sin separador.
- Portar por orden los límites del día, lunaciones y términos solares, año y mes intercalar, día, horas y cuartos. Después añadir búsqueda inversa y navegación por meses y años. Tomar las reglas de `Shared/DataModel/Calendar.swift`.
- Trasladar las demás pruebas Swift, incluidos el mes 11 alrededor del solsticio, cambio de año, conservación de zona, longitudes extremas y ambos modos horarios. Añadir cambios de horario de verano y casos inmediatamente antes, durante y después de cada límite.

**Salida** — Las cuatro cadenas y los campos discretos coinciden exactamente. Para tiempos astronómicos, registrar el error máximo por evento y aplicar la tolerancia acordada en la fase 0. Rechazar cualquier desviación que cambie el día o mes esperado. Ejecutar `./gradlew :core:test :app:assembleDebug` en cada cambio.

### 2. Entregar la primera aplicación utilizable

**Versión navegable implementada.** Consultar [capturas, pruebas y límites](docs/FASE_2.md).

- Reproducir la geometría de `Shared/Views/RoundedRect.swift`, `WatchFaceBasics.swift` y `WatchFaceView.swift` con Canvas y Path. Empezar por un tema fijo. Verificar posiciones, etiquetas y áreas táctiles contra capturas de iOS con la misma hora y tamaño.
- Adaptar `iOS/Views/WatchFace.swift`, `Shared/Views/DatePicker.swift` y `Shared/Setting/Datetime.swift` a navegación, selección de fecha y retorno al presente.
- Implementar ajustes siguiendo `CalendarConfigure` de `Shared/DataModel/DataStructs.swift`. Ofrecer zona del sistema y coordenadas manuales. Explicar qué datos requiere la hora aparente cuando falta ubicación. Preparar recursos traducibles desde el inicio.

**Salida** — Completar el recorrido de la primera entrega en modo avión, sin permisos, tras reiniciar y con cambios de zona. Comprobar TalkBack, texto ampliado y pantallas estrechas.

### 3. Ampliar la paridad con iOS

**3A · Apariencia.** [Editor de degradados, colores y efectos](docs/FASE_3A.md) implementado.

**3B · Forma.** [Geometría, orientación y distribución](docs/FASE_3B.md) implementadas.

**3C · Temas.** [Biblioteca local e intercambio JSON con iOS](docs/FASE_3C.md) implementados.

**3D · Astronomía.** [Posiciones de la Luna y los planetas y horarios locales](docs/FASE_3D.md) implementados con ubicación manual y [automática mediante GPS](docs/FASE_3D_1.md).

**3E · Avisos.** [Recordatorios lunares y términos solares](docs/FASE_3E.md) con programación local y permisos de Android.

| Área | Referencia Apple | Entrega y comprobación |
| --- | --- | --- |
| Astronomía y localización | Calendar.swift, LocationManager.swift | Indicadores y horarios verificados con y sin coordenadas, incluidos días polares. Ubicación automática implementada. |
| Personalización | DataStructs.swift, Shared/Setting, iOS/Layout.swift | Añadir colores, gradientes, anillos y temas guardados. Ensayar importación y exportación con archivos reales de Apple antes de declarar compatibilidad. |
| Avisos | Reminders.swift, Notification.swift | Resolver la siguiente ocurrencia en el núcleo. Programar avisos con AlarmManager según precisión y permisos disponibles. Recalcular tras reinicio y cambios de hora o zona. Probar duplicados y permisos revocados. |
| Idiomas y ayuda | Shared/Localizable.xcstrings, Locale.swift, Documentation.swift | Migrar inglés, japonés, coreano, vietnamita y las dos variantes de chino. Revisar plurales, glifos y textos truncados. El español sería una ampliación. |

**Salida** — Verificar persistencia y migraciones, medir consumo y fluidez en dispositivo físico y documentar diferencias conocidas con iOS.

### 4. Extensiones y distribución

**0.2 · Widget implementado.** [Pruebas, límites y preparación de distribución](docs/FASE_4.md). Wear OS queda separado y la publicación está pendiente.

1. Empezar por un widget de próximo evento inspirado en `Widget/Event.swift`. Compartir cálculos con la app y comprobar la actualización al cambiar ajustes y al pasar el evento. Evaluar la esfera completa según el coste de redibujado.
2. Tratar Wear OS como entrega independiente con referencia en `Watch` y `WatchWidget`. Dejar fuera del alcance inicial iCloud, Siri, Spotlight y las interfaces específicas de macOS y visionOS.
3. Antes de distribuir, verificar instalación y actualización, permisos, privacidad, licencias, créditos y disponibilidad del código fuente correspondiente. Adjuntar la matriz de pruebas y las diferencias pendientes a cada versión.
