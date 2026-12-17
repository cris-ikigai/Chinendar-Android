# Chinendar para Android · 3.0

Adaptación independiente de [Chinendar de Leo Liu](https://github.com/LEOYoon-Tsaw/Chinendar) por Los Nueve Cielos.

**[Versión clásica 1.0](https://github.com/cris-ikigai/Chinendar-Android/tree/main)** · [Guía de la 2.0](docs/V2/GUIA.md) · [Notas para la revisión](docs/V2/README.md) · [Privacidad](PRIVACIDAD.md) · [GPLv3](LICENSE.txt)

## Versión 3.0 en pruebas

La [rama 2.0](https://github.com/cris-ikigai/Chinendar-Android/tree/codex/chinendar-2.0) sigue disponible por separado. Esta versión revisa los anillos horarios, unifica las tipografías e incorpora el tema Gānlù 甘露 con cinco colores y transiciones graduales.

En la esfera, abre el engranaje y elige Ajustes. Activa **Modo MTC** y guarda. Abre el selector Esfera y elige **Ciclo 60**. En Ahora se muestra la hora civil del dispositivo. En Manual puedes explorar los anillos, usar las flechas o elegir el día y la hora en los desplegables. Para volver, pulsa Ciclo 60 y elige Esfera.

El módulo de estudio está en español y funciona localmente. Usa la zona del dispositivo, independientemente de la zona manual del calendario. La sección Llaves es experimental y no se debe utilizar para tomar decisiones clínicas. El día 52 en la hora de la Rata y el día 54 en la hora de la Vaca siguen pendientes de validación.

[Esfera](docs/V3/Esfera.png) · [Galería](docs/V3/Ganlu.png) · [Ciclo 60](docs/V3/Ciclo60.png)

## Qué cambia respecto a la versión clásica

- [Esfera interactiva](docs/V2/interaccion/README.md). Toca una marca para consultarla o arrastra un anillo para explorar otro momento.
- [Luna ampliada](docs/V2/luna/README.md), horarios del cielo y próximos eclipses solares y lunares. El máximo mundial de un eclipse no implica que sea visible desde tu ubicación.
- Cuatro Pilares con los troncos, las ramas, el pinyin y los animales de año, mes, día y hora. En tabletas horizontales se pueden consultar junto a la esfera.
- [Temas y colores](docs/V2/VISUAL.md) e interfaz en español, inglés, chino, francés, alemán, portugués e italiano.

![Vista horizontal de la esfera y los Cuatro Pilares](docs/V2/pruebas/tabletfinal-small.png)

La 2.0.1 ajusta el icono de inicio y los controles en móviles pequeños e incorpora la optimización con R8.

## Compilar y revisar

Usa JDK 17 o el JBR de Android Studio, Android SDK 36 y ANDROID_HOME configurado.

```sh
./gradlew :core:test :app:testDebugUnitTest :app:lintRelease :app:assemblePreview
```

La vista previa se instala como `org.chinendar.android.v3` y permite probar los cambios junto a la aplicación de Google Play. La prueba cerrada se actualiza desde Google Play con la misma cuenta que aceptó participar.

Las capturas muestran la aplicación con ilustraciones de animales adquiridas por separado. Sus vectores quedan fuera del repositorio y de la licencia del código. La compilación pública funciona sin ellos y utiliza caracteres chinos como alternativa. Las claves de firma también son privadas.

## Procedencia y modificaciones

Los Nueve Cielos, 15 de diciembre de 2026. La versión 1.0 adapta a Kotlin y Jetpack Compose la lógica y la presentación de [Chinendar](https://github.com/LEOYoon-Tsaw/Chinendar/tree/c50e21bddc0dc5a6b1e1fe3afedb82f7ce846908). Incluye la configuración visual y el icono RectangleIcon del proyecto original, cuyo fuente se conserva en store. La interfaz en español, los permisos, avisos y widgets se han adaptado a Android.

Los cálculos y tablas derivan también de [CelestialSystem de Leo Liu](https://github.com/LEOYoon-Tsaw/CelestialSystem/tree/68b97bfca31a2fc0ba963a66f831afa5b23658f8), bajo [GPLv3](docs/CelestialSystem-LICENSE). Ver [generación de tablas](docs/FASE_0.md). Para reconstruir ephemeris.bin desde los CSV incluidos, ejecutar `bash tools/phase0/check.sh --generate` con Kotlin disponible.

El cálculo local de salidas, puestas y tránsitos emplea [Astronomy Engine 2.1.19 de Don Cross](https://github.com/cosinekitty/astronomy/tree/v2.1.19/source/kotlin), incluido con su [licencia MIT](app/src/main/assets/AstronomyEngine-LICENSE.txt). Los horarios son estimaciones para un horizonte despejado. Las pruebas comparan fechas seleccionadas con el USNO. La consulta opcional al USNO transmite coordenadas únicamente al solicitarla. Consulta la [política de privacidad](PRIVACIDAD.md).

Se permite modificar y redistribuir esta adaptación conforme a la GPL versión 3. Se ofrece sin garantía. Los documentos de fases anteriores describen prototipos de desarrollo.
