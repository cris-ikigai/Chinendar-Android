# Chinendar Android 0.2 · Widget y verificación previa

Compilación de prueba 2, 14 de diciembre de 2026. Abre [Añadir widget](phase4/widget-clean.png) debajo de Cielo y [confirma](phase4/widget-pin.png) en el lanzador. Si no ofrece anclaje, mantén pulsado el escritorio y busca Chinendar en Widgets. La tarjeta abre la app. El botón superior derecho alterna términos solares, lunas nuevas y llenas, festividades, Sol y Luna. Puedes añadir varias tarjetas y elegir categorías distintas.

Cada tarjeta usa la fecha real aunque estés explorando otra fecha en la app. Cuenta días civiles en la zona elegida. Los colores proceden del tema con un color de reserva para mantener el contraste. Para Sol y Luna el núcleo busca en el día actual y los dos siguientes. En regiones polares puede no encontrar un evento en ese intervalo.

## Matriz de verificación

| Prueba | Resultado |
| --- | --- |
| Gradle, JVM | 19 pruebas del núcleo y 17 de la app superadas. Se comprueba antes y en el instante de transición para las cinco categorías. |
| Emulador API 37 | Instalación limpia y actualización de 0.1 a 0.2 correctas. Se conservó la categoría elegida y la ubicación manual. |
| Ubicación | [Sin coordenadas](phase4/widget-missing.png) se pide configurar la ubicación. Al guardar Madrid aparece el [atardecer](phase4/widget-upgrade.png). |
| Transición en el escritorio | Con alarma exacta, reloj simulado y pantalla activa el 14/12, se pasó de atardecer 17:48 a [amanecer del 15/12 a las 08:31](phase4/widget-after.png). |
| Navegación y zona | Probadas cinco categorías y apertura de la app. [Puesta lunar](phase4/widget-lunar.png) y [solsticio en Shanghái](phase4/widget-zone.png) tras cambiar la zona del sistema. |
| Pendiente | Teléfono físico, otros lanzadores, ahorro de batería, reinicio, accesibilidad con texto grande y medición de consumo. |

La actualización utiliza una alarma sin despertar el dispositivo al llegar al primer evento o la medianoche, y una revisión cada seis horas. Android puede retrasarla cuando el dispositivo duerme o sin permiso de alarmas exactas. No se piden permisos adicionales para el widget. La ubicación automática se obtiene solo con la app visible y se mantiene en memoria. Si el proceso termina o cambias de ciudad, abre Chinendar para actualizarla. Para una ubicación fija puedes guardar coordenadas manuales.

## Diferencias y alcance

Frente a Widget/Event.swift se comparte el tema y calendario de la app. El botón cambia de categoría, sin navegación histórica. Algunos nombres tradicionales permanecen en chino. Se eligió una tarjeta de texto con RemoteViews para evitar generar mapas de bits de la esfera y mantener un reloj de actualización continua. Evaluar la esfera tras medir consumo y redibujado en un teléfono. Wear OS queda como proyecto independiente según el plan.

## Fuentes, privacidad y distribución

Adaptación Kotlin de Chinendar y CelestialSystem de Leo Liu bajo GPLv3. Ver [créditos, revisiones y generadores](FASE_0.md), [licencia de Chinendar](../LICENSE.txt) y [licencia de CelestialSystem](CelestialSystem-LICENSE). Esta versión añade Upcoming.kt, EventWidget.kt y sus recursos. Desde la raíz, con JDK 17 o superior y SDK Android 36, ejecutar ./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug. Gradle genera app/build/outputs/apk/debug/app-debug.apk.

El manifiesto combinado conserva ubicación aproximada y precisa, notificaciones, reinicio y alarmas exactas. No declara acceso a Internet ni ubicación en segundo plano. La fecha y zona del widget quedan visibles en el escritorio. El archivo de fuentes excluye ajustes locales, claves y cachés. El APK usa firma de depuración. Antes de publicar quedan la firma de producción, revisión de copias de seguridad y privacidad, inventario completo de dependencias y licencias, incorporación de las fuentes originales de las revisiones fijadas para regenerar tablas y verificación del paquete final. No se ha publicado esta compilación.
