# MizuStudio

Editor de vídeo para Android. El nombre del repositorio es **MisuStudio**; el nombre visible de la aplicación es **MizuStudio**.

## Estado: MVP 0.1.0
- Importación de vídeos desde el selector de Android.
- Vista previa con Media3 ExoPlayer.
- Recorte inicial/final.
- Exportación MP4 con Media3 Transformer.
- Interfaz oscura con Jetpack Compose.

## Compilar
Requiere JDK 17, Android SDK 35 y Gradle 8.9.

```bash
gradle assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.

## Alcance previsto
Línea de tiempo multipista, audio, transiciones, títulos, efectos, keyframes, subtítulos automáticos y herramientas IA. Las funciones IA se conectarán mediante un backend seguro; nunca se guardarán claves API dentro del APK.

> Este MVP es una base inicial. Debe probarse en un dispositivo Android real antes de considerarlo una versión estable.
