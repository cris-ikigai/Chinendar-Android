# Forma de la esfera

Abre el lápiz de la pantalla principal y pulsa **Forma**. El desplegable bajo la vista previa permite cambiar entre cuatro secciones.

- [Forma y tamaño](phase3b/forma.png). Los botones Óvalo, Círculo y Cuadrado ajustan las proporciones y la curvatura. Puedes intercambiar ancho y alto. Los valores son unidades de diseño relativas a la esfera inicial de 396 × 484. La esfera se reduce proporcionalmente cuando no cabe en el espacio disponible.
- [Distribución de anillos](phase3b/anillos.png). El grosor y la separación se aplican conjuntamente a los cuatro anillos. Los límites preservan el espacio central.
- [Inicio y sentido](phase3b/inicio.png). Elige el borde solar, año, mes, día u hora. El inicio se mide sobre el perímetro. 0° corresponde al centro inferior, 90° a la derecha, 180° arriba y 270° a la izquierda. Invertir el sentido conserva el punto de inicio.
- [Posición del texto](phase3b/texto.png). Ajusta el texto central y las etiquetas por separado. Los desplazamientos están en milésimas del lado corto, en los ejes locales de cada texto.

Pulsa **Guardar** para aplicar los cambios. La X descarta el borrador completo. **Restaurar forma original** conserva los colores y **Restaurar colores originales** conserva la geometría.

## Validación

El lector de preferencias admite la versión 1 de la fase 3A y guarda la geometría en la versión 2. Las pruebas de GeometryTest cubren la migración, la persistencia, la separación entre anillos y la longitud de los arcos cuando cruzan el origen.

Se probaron [círculo](phase3b/circulo.png), [cuadrado](phase3b/cuadrado.png), cambio de sentido, grosor y persistencia tras reiniciar en un emulador Android API 37. Las esquinas usan arcos circulares en Android. El diseño no reproduce exactamente las curvas Bézier de Apple.
