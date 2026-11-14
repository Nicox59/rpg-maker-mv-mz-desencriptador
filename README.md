# Desencriptador de RPG Maker MV/MZ

Adaptación en español del desencriptador de Petschko para RPG Maker MV y MZ. La pantalla principal muestra el juego seleccionado, la ruta de destino y el resultado de la extracción.

## Abrir en Windows

1. Descarga el ZIP de Windows de la [última versión](https://github.com/Nicox59/rpg-maker-mv-mz-desencriptador/releases/latest) y extrae su contenido.
2. Haz doble clic en **Abrir desencriptador.bat**. También puedes abrir directamente **RPG Maker MV-MZ Desencriptador.jar**. Se requiere Java 8 o posterior.
3. Elige la carpeta del juego. Usa **Cambiar carpeta base…** para seleccionar dónde reunir las extracciones. La carpeta base inicial es `output` junto al JAR.
4. Pulsa **Desencriptar archivos**. El programa crea una subcarpeta con el nombre de la carpeta del juego. Por ejemplo, si la base es `D:\Imagenes\resultados desencriptador` y el juego está en una carpeta llamada `Mi juego`, el destino será `D:\Imagenes\resultados desencriptador\Mi juego`. **Abrir carpeta** abre ese destino.

La extracción conserva la estructura de carpetas, omite archivos existentes por defecto y muestra los archivos guardados, omitidos y con errores.

## Compilar

Con Java y Maven, ejecuta `mvn package`. El JAR se genera en `target`.

Basado en [Java RPG Maker MV Decrypter](https://gitlab.com/Petschko/Java-RPG-Maker-MV-Decrypter), versión 0.4.2. Copyright Peter Dragicevic. Consulta la [licencia MIT](LICENCE).
