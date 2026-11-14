# Desencriptador de RPG Maker MV/MZ

Adaptación en español del desencriptador de Petschko para RPG Maker MV y MZ. La pantalla principal muestra el juego seleccionado, la ruta de destino y el resultado de la extracción.

## Abrir en Windows

1. Descarga el ZIP de Windows de la [última versión](https://github.com/Nicox59/rpg-maker-mv-mz-desencriptador/releases/latest) y extrae su contenido.
2. Haz doble clic en **Abrir desencriptador.bat**. También puedes abrir directamente **RPG Maker MV-MZ Desencriptador.jar**. Se requiere Java 8 o posterior.
3. Elige la carpeta del juego y pulsa **Desencriptar archivos**. El destino inicial es `output` junto al JAR. Usa **Cambiar…** para elegir otro destino o **Abrir carpeta** para ver el resultado.

La extracción conserva la estructura de carpetas, omite archivos existentes por defecto y muestra los archivos guardados, omitidos y con errores.

## Compilar

Con Java y Maven, ejecuta `mvn package`. El JAR se genera en `target`.

Basado en [Java RPG Maker MV Decrypter](https://gitlab.com/Petschko/Java-RPG-Maker-MV-Decrypter), versión 0.4.2. Copyright Peter Dragicevic. Consulta la [licencia MIT](LICENCE).
