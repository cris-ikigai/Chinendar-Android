# Chinendar para Android

Adaptación independiente de [Chinendar de Leo Liu](https://github.com/LEOYoon-Tsaw/Chinendar) por Los Nueve Cielos. Calendario lunisolar chino en español para móviles Android 8 o posterior. Incluye una esfera configurable, horarios solares y lunares, avisos y widgets. Funciona sin conexión. La ubicación es opcional.

[Privacidad](PRIVACIDAD.md) · [Licencia GPLv3](LICENSE.txt) · [Capturas](store/phone)

## Compilar

Con JDK 17 o el JBR de Android Studio, Android SDK 36 y ANDROID_HOME configurado, ejecutar desde la raíz del proyecto

```sh
./gradlew :core:test :app:testDebugUnitTest :app:lintRelease :app:assembleDebug :app:bundleRelease
```

El paquete de publicación se genera sin firmar. Las claves de subida son privadas y se mantienen fuera del repositorio.

## Procedencia y modificaciones

Los Nueve Cielos, 15 de diciembre de 2026. La versión 1.0 adapta a Kotlin y Jetpack Compose la lógica y la presentación de [Chinendar](https://github.com/LEOYoon-Tsaw/Chinendar/tree/c50e21bddc0dc5a6b1e1fe3afedb82f7ce846908). Incluye la configuración visual y el icono RectangleIcon del proyecto original, cuyo fuente se conserva en store. La interfaz en español, los permisos, avisos y widgets se han adaptado a Android.

Los cálculos y tablas derivan también de [CelestialSystem de Leo Liu](https://github.com/LEOYoon-Tsaw/CelestialSystem/tree/68b97bfca31a2fc0ba963a66f831afa5b23658f8), bajo [GPLv3](docs/CelestialSystem-LICENSE). Ver [generación de tablas](docs/FASE_0.md). Para reconstruir ephemeris.bin desde los CSV incluidos, ejecutar `bash tools/phase0/check.sh --generate` con Kotlin disponible.

El cálculo local de salidas, puestas y tránsitos emplea [Astronomy Engine 2.1.19 de Don Cross](https://github.com/cosinekitty/astronomy/tree/v2.1.19/source/kotlin), incluido con su [licencia MIT](app/src/main/assets/AstronomyEngine.txt). Los horarios son estimaciones para un horizonte despejado. Las pruebas comparan fechas seleccionadas con el USNO. La app no transmite coordenadas al observatorio.

Se permite modificar y redistribuir esta adaptación conforme a la GPL versión 3. Se ofrece sin garantía. Los documentos de fases anteriores describen prototipos de desarrollo.
