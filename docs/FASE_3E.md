# Fase 3E · Avisos locales

En la [pantalla principal](phase3e/alerts-home.png), selecciona la fecha que quieras recordar. Abre **Avisos** debajo de Cielo y pulsa **Añadir**. Introduce un nombre. El [editor](phase3e/alerts-edit.png) toma el mes y día lunar de la esfera. En el desplegable puedes elegir cualquiera de los 24 términos solares. La vista previa se calcula desde el momento actual, incluso si la esfera muestra una fecha pasada o futura.

- Los avisos lunares usan una hora civil elegida. El día 30 se ajusta al 29 en meses cortos. Un mes intercalar solo se repite en los años que lo contienen.
- Los términos solares usan el instante de las efemérides. Puedes adelantar cualquier aviso hasta 30 días civiles.
- La zona y el modo de mes proceden de Ajustes. La hora solar aparente queda limitada a la esfera. Los avisos no consultan el GPS.
- Guarda y permite las notificaciones. Puedes [editar, pausar o eliminar](phase3e/alerts-saved.png) cada aviso. Si Android [bloquea las notificaciones](phase3e/alerts-revoked.png), los avisos se conservan. Tras cambiar permisos vuelve a abrir la app. Sin acceso a alarmas exactas Android puede retrasar la entrega.
- La implementación usa DataStore, una alarma para la próxima entrega y un identificador de notificación por aviso. Recalcula al recibir la alarma, reiniciar, actualizar la aplicación o cambiar la hora o zona. Al recuperar el proceso se admiten entregas pendientes de hasta 24 horas.

## Alcance respecto a Apple

Lista local única. Quedan fuera las listas compartidas, la importación de recordatorios y los desplazamientos por cuartos tradicionales. Para cambiar el día lunar crea un aviso desde otra fecha de la esfera y elimina el anterior.

## Validación

Pruebas del núcleo para año nuevo lunar, antelación, exclusión del instante ya entregado y solsticio de invierno. En el emulador API 37 se comprobó la persistencia, la sustitución de la alarma al editar, la ausencia de duplicados al reabrir y la retirada del permiso.

La [notificación de prueba](phase3e/alerts-delivered.png) llegó con la app en segundo plano a las 15:37 del 14/12/2026. La siguiente quedó programada para el 03/12/2027 a las 15:37, en ambos casos el día 6 del mes lunar 11. Quedan por validar el reinicio y los cambios de hora y zona en dispositivo físico.
