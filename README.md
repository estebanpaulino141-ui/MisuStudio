# MizuStudio

Editor de vídeo Android. El nombre del repositorio es **MisuStudio**; el nombre visible de la aplicación es **MizuStudio**.

## Estado: MVP 0.2.0 — editor multiclip inicial

- Importar varios vídeos al mismo proyecto.
- Línea de tiempo secuencial con duración total.
- Reproducir la secuencia completa en la vista previa.
- Tocar un clip de la línea de tiempo para saltar a él.
- Reordenar clips, subirlos o bajarlos.
- Eliminar clips.
- Dividir un clip en el punto de reproducción.
- Silenciar el audio de clips individuales.
- Rotar el vídeo exportado en pasos de 90 grados.
- Exportar todos los clips editados como un solo MP4.

## Pendiente

- Vista previa en tiempo real de efectos y rotación.
- Recorte fino con tiradores de inicio y final por clip.
- Pistas independientes de audio, imagen y texto.
- Transiciones, filtros de color, keyframes y subtítulos.
- Guardar y reabrir proyectos.
- Herramientas IA conectadas a servicios reales mediante un backend seguro.

## Compilar

Requiere JDK 17, Android SDK 35 y Gradle 8.9.

```bash
gradle assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Esta versión es una base funcional en desarrollo; debe compilarse y probarse en un dispositivo Android real antes de considerarse estable.
