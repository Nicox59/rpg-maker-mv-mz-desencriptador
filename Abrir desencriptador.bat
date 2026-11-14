@echo off
setlocal
where javaw.exe >nul 2>nul
if errorlevel 1 goto java_console
start "" javaw.exe -jar "%~dp0RPG Maker MV-MZ Desencriptador.jar"
exit /b

:java_console
where java.exe >nul 2>nul
if errorlevel 1 (
    echo Se requiere Java 8 o posterior para iniciar el desencriptador.
    pause
    exit /b 1
)
java.exe -jar "%~dp0RPG Maker MV-MZ Desencriptador.jar"
