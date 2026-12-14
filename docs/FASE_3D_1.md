# 3D.1 · Ubicación automática

En Ajustes, activa **Ubicación automática**, elige ubicación precisa para usar GPS, permite el acceso mientras usas la aplicación y pulsa **Guardar**. Abre **Cielo** para consultar las coordenadas y los horarios. Android también puede proporcionar una posición aproximada según los proveedores disponibles. La zona horaria sigue siendo la elegida en Ajustes.

La opción está desactivada inicialmente. La app solo escucha cambios mientras está visible. Acepta posiciones recientes de hasta cinco minutos y conserva en preferencias el modo y las coordenadas manuales anteriores. Las coordenadas automáticas se usan en memoria. Desactiva el interruptor para volver al modo manual.

Si [deniegas el permiso](phase3d1/gps-denied.png), puedes volver a solicitarlo o usar el modo manual. Si [desactivas la ubicación](phase3d1/gps-off.png) o falta una posición válida, se suspenden los horarios locales y la hora solar aparente hasta recuperar la ubicación.

## Verificación

Emulador API 37, 14 de diciembre de 2026, Europe/Madrid. Al pasar de [Madrid](phase3d1/gps-madrid.png) a [Barcelona](phase3d1/gps-bcn.png) con Cielo abierto, el amanecer cambió de 08:30 a 08:09. [Al reabrir](phase3d1/gps-reopen.png) se mantuvo el modo automático. Pruebas unitarias con ./gradlew :core:test :app:testDebugUnitTest y compilación con ./gradlew :app:assembleDebug.
