# Chinendar 2.0 · Experiencia visual

En **Temas** abre la [galería](visual/vis-gallery.png). Desliza las miniaturas para ver Clásico, Jade, Índigo, Peonía, Ámbar y Niebla. Actual conserva los colores existentes. Guarda un diseño propio en Mis temas antes de sustituirlo. El lápiz sigue editando el tema base. Las opciones de tipografía, escritura, movimiento y horario se guardan por dispositivo y quedan fuera del JSON de temas de Apple.

- **Cambiar al anochecer** permite elegir una paleta para la noche. Las horas salen del motor astronómico con las coordenadas de Ajustes y la fecha mostrada. En días polares se aplica la fase solar disponible. Si faltan datos se mantiene el tema base. La forma se conserva.
- **Caracteres** ofrece original, serif y negrita con tamaño del 85 al 115 %. Los glifos dependen del sistema. El selector de escritura cambia las variantes tradicionales usadas en la esfera.
- **Animar cambios de fecha y hora** suaviza la navegación manual. La esfera en vivo avanza sin transiciones entre cada segundo.
- **Ampliar** oculta los controles y las barras de Android. Pulsa la pantalla o vuelve atrás para salir.
- **Escritorio** ofrece el [widget completo](visual/vis-widget.png), el widget de próximo evento y el [fondo animado](visual/vis-final.png). Android pide confirmar el anclaje y el fondo. También puedes buscar Chinendar 2.0 en el selector de widgets y fondos del teléfono.

El escritorio usa el momento real. La ubicación automática depende de la última posición en memoria obtenida con la app visible. Tras reiniciar el proceso, abre la app o utiliza coordenadas manuales. No se piden permisos de ubicación adicionales. El widget solicita una actualización aproximada cada cinco minutos y en eventos solares sin despertar el dispositivo. Android puede aplazarla. El fondo actualiza la esfera cada minuto y anima un indicador de segundos mientras está visible si se permite el movimiento.

## Validación

40 pruebas JVM superadas. En el emulador API 37 se comprobó la selección de Jade con negrita, cambio de fecha, pantalla completa, anclaje y apertura del widget, fondo aplicado y persistencia tras actualizar. Madrid simulado el 14 de diciembre de 2026 a las 17:48 pasó de [Jade](visual/vis-before.png) a [Índigo](visual/vis-night.png). Al simular la mañana siguiente volvió a [Jade](visual/vis-dawn.png). Pendiente medir autonomía y comprobar otros lanzadores en dispositivos físicos.
