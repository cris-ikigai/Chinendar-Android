# Apariencia de la esfera

Pulsa el lápiz junto al engranaje. La vista previa utiliza la misma fecha, hora y configuración que la pantalla principal.

- **Anillos**. Elige año, mes, día, hora o texto central. Pulsa una muestra para editarla mediante los controles rojo, verde y azul, o toca el código hexadecimal para escribir seis dígitos. El botón + añade un punto en el intervalo más amplio. Selecciona un punto interior para moverlo o eliminarlo. La fila de muestras se desplaza horizontalmente.
- **Degradado circular**. El último color coincide con el primero. Desactiva esta opción para elegir un final distinto. Los extremos del degradado permanecen en 0 y 100 %. Se admiten hasta doce puntos contando los extremos.
- **Hora**. Por defecto sigue el color del día al inicio y final de la hora tradicional. Desactiva «Usar colores del día» para darle un degradado propio.
- **Colores**. Personaliza los fondos, caracteres, divisiones, términos solares, indicadores de progreso y luna.
- **Efectos**. Ajusta la opacidad del tramo pendiente y la sombra de los bordes.

Pulsa **Guardar** para conservar la apariencia localmente. La X o el gesto Atrás descartan el borrador. Restaurar los colores originales también requiere guardar. Cambiar la apariencia no modifica las coordenadas, la zona ni los modos del calendario.

## Implementación y validación

El estilo se almacena como una preferencia versionada en DataStore. El editor conserva su borrador al rotar el dispositivo. Los colores usan RGB de ocho bits por canal. La opacidad se controla para el tramo pendiente. La geometría, los temas con nombre y el intercambio con iOS quedan fuera de esta entrega.

Ejecutar `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug`. Las pruebas de apariencia cubren la serialización, la recuperación de valores originales, los extremos circulares y la inserción ordenada de colores.

[Anillos](phase3a/editor3a.png) · [Posición de un color](phase3a/stops3a.png) · [Colores](phase3a/solid3a.png) · [Efectos](phase3a/effects3a.png)
