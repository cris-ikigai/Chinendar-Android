# Chinendar para Android · Revisión de la serie 2.0

Desarrollo de la 2.0.1 en la rama `codex/chinendar-2.0`. La [versión clásica](https://github.com/cris-ikigai/Chinendar-Android/tree/main) se conserva por separado. Consulta las [instrucciones de compilación](../../README.md) para probar la aplicación sin los recursos privados.

[Guía de uso](GUIA.md) · [Interacción](interaccion/README.md) · [Aspecto](VISUAL.md) · [Luna](luna/README.md) · [Privacidad](../../app/src/main/assets/Privacidad.txt)

## Qué revisar en esta versión

- Comparar la esfera y sus anillos con la versión clásica. Probar la navegación entre fechas y el regreso al instante actual.
- Tocar la Luna, la fecha, la hora, los animales y los planetas. Comprobar la legibilidad al cambiar el tema y el color conjunto de cada símbolo y su aro.
- Revisar el criterio de cálculo de los cuatro pilares y la relación entre fecha lunar y año solar. La guía recoge las convenciones empleadas.
- Abrir Cielo para consultar eclipses solares y lunares, incluso en modo avión.
- Revisar los idiomas, los avisos y la vista de tableta.

![Pilares y esfera](pruebas/tabletfinal-small.png)

## Verificación y fuentes

Ejecutar `./gradlew :core:test :app:testDebugUnitTest :app:lintPreview :app:assemblePreview` con Android SDK 36 y JDK 17 o compatible. La variante preview usa una firma local de pruebas. El código puede mostrar caracteres en ausencia de los dibujos privados. Los archivos vectoriales originales y las claves quedan fuera del repositorio.

Las referencias para los pilares incluyen las capturas del calendario agrícola de febrero de 2026, [Rili](https://www.rili.com.cn/wannianli/2024/0210.html), [BaZi](https://www.19495.com/bazi/2025/1/29) y [Nongli](https://www.nongli.info/huangli/days/index.php?date=29&month=1&year=2025). La prueba de ciclo verifica coherencia interna en 60 días y cuatro zonas. La comparación externa cubre fechas concretas.

Predicciones de Fred Espenak, NASA/GSFC · [catálogo solar](https://eclipse.gsfc.nasa.gov/SEcat5/SE2001-2100.html) y [catálogo lunar](https://eclipse.gsfc.nasa.gov/LEcat5/LE2001-2100.html). El generador tools/eclipses.py usa las tablas de 1901 a 3000 y resta ΔT al tiempo dinámico para aproximar UT. La incertidumbre de la hora aumenta en fechas lejanas. No se calcula visibilidad local.

Queda pendiente comprobar la entrega de avisos con ahorro de batería, la experiencia en dispositivos físicos y la revisión lingüística especializada. La política de la 2.0 está en español y requiere revisión antes de distribución pública.

## Móviles pequeños en la 2.0.1

[Esfera de 320 × 480](pruebas/revision201/end16.png) · [Controles inferiores](pruebas/revision201/down2.png) · [Cuatro Pilares](pruebas/revision201/checkpillars.png) · [Vista de 360 × 640](pruebas/revision201/med2.png)
