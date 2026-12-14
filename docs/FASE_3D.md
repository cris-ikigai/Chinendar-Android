# Cielo y astronomía

Pulsa la [esfera](phase3d/esfera.png) o **Cielo** para abrir la [leyenda y los horarios](phase3d/cielo.png). La información cambia con la fecha y hora elegidas. Pulsa **Ahora** para volver al seguimiento en vivo.

- **Anillo del año**. Los puntos representan la Luna, Mercurio, Venus, Marte, Júpiter y Saturno. Su posición se calcula a partir de la diferencia de ascensión recta respecto al Sol y la fracción del año solar. El panel expresa la ascensión recta en horas y minutos. No es la hora de salida ni una indicación de visibilidad.
- **Anillos del día y la hora**. Los puntos interiores indican los eventos del Sol y la Luna. El anillo interior solo incluye los que caen dentro de la hora tradicional actual. Los horarios se muestran en la zona civil seleccionada. En modo solar aparente se omiten los pasos del Sol por el meridiano, como en iOS.
- **Ubicación**. En Cielo → Configurar ubicación, introduce latitud y longitud en grados decimales. Para Madrid puedes usar 40,4168 y -3,7038 con Europe/Madrid. Guarda con ambos campos vacíos para quitar la ubicación. [Sin coordenadas](phase3d/sin-ubicacion.png) se muestran posiciones geocéntricas. El modo manual funciona sin permisos. También puedes activar la [ubicación automática](FASE_3D_1.md).
- **Colores**. En el lápiz → Colores se puede modificar cada uno de los 13 indicadores. Los temas anteriores conservan su paleta y reciben valores iniciales para las nuevas marcas. El JSON admite planetIndicator, sunPositionIndicator y moonPositionIndicator.
- Un guion indica que el modelo no encontró un evento ese día. El panel identifica día y noche polares. En casos cercanos al horizonte se limita el número de iteraciones para evitar bloqueos.

## Validación

El motor adapta PlanetModel.swift de CelestialSystem 1.0.3 y Calendar.swift de Chinendar, de Leo Liu, GPLv3. Se mantiene la cancelación de los dos términos de evección lunar de esa revisión para reproducir su comportamiento. El cálculo de los horarios se reutiliza mientras no cambien los límites del día ni la configuración.

El [conjunto de referencia](reference/sky.csv) contiene 108 casos exportados por Swift. Se compararon 648 posiciones y 406 horarios presentes, además de todas las ausencias. Los umbrales de paridad son 10⁻⁸ vueltas y un milisegundo. Son tolerancias frente al código Apple, no medidas de precisión física. El algoritmo original admite correcciones residuales de hasta 14,4 segundos en los horarios.

En el emulador Android API 37 se probó la introducción de coordenadas, la vista sin ubicación, el reinicio en modo avión y el [cambio de día](phase3d/sin-conexion.png). Las pruebas JVM incluyen el solsticio de verano y el de invierno en Tromsø.

Para repetir la validación desde la raíz, el primer comando regenera los CSV a partir de los repositorios locales de la fase 0. Se puede omitir si se usan los datos ya incluidos.

```bash
bash tools/phase0/reference.sh
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
bash tools/themes/verify-swift.sh app/build/theme-check/android.json
```
