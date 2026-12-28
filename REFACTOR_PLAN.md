# MizuStudio — REFACTOR_PLAN

Estado: propuesta para aprobación. Este documento no modifica el código de la aplicación.

## Principios no negociables

1. `Project` es la única fuente de verdad del estado de edición.
2. `evaluate(project, tMs)` es la única función que resuelve el estado visual y temporal de un instante.
3. Preview y exportación usan el mismo evaluador. Ninguna capa vuelve a calcular por su cuenta posición, clip activo, transformaciones, volumen, velocidad o parámetros de efectos.
4. `core/model` y `core/eval` son Kotlin puro: sin Android, Compose, ExoPlayer ni Media3.
5. La UI escribe cambios en `Project`; no mantiene una copia paralela del estado de edición.
6. Una tarea por turno. Cada tarea especificará archivos tocados, diff y resultado de compilación. No se inicia la siguiente hasta que `./gradlew assembleDebug` termine correctamente.
7. No se inventan APIs. Las firmas de dependencias se verifican contra la versión resuelta del proyecto.
8. Si un archivo supera 200 líneas de lógica de negocio, se detiene la tarea y se divide la responsabilidad.

## Fase 0 — Auditoría (completada, sin cambios de código)

Archivos inspeccionados:
- `app/src/main/java/com/mizustudio/MainActivity.kt`
- `app/build.gradle.kts`

Hallazgos:
- La edición está concentrada en `MainActivity.kt` y en la lista Compose `clips`.
- `VideoClip` contiene URI, nombre, duración, recorte y mute.
- El orden de la lista define el orden de reproducción/exportación.
- La rotación es una variable global y solo se aplica al exportar.
- Preview y exportación no comparten un modelo/evaluador visual.
- El bloque de composición Media3 presenta errores de compilación. La documentación oficial consultada declara `EditedMediaItemSequence.withAudioAndVideoFrom(List<EditedMediaItem>)`, `Composition.Builder(List<EditedMediaItemSequence>)` y `build()`. La firma exacta del artefacto 1.5.1 resuelto en el build debe confirmarse con el classpath/bytecode de ese build antes de modificar código. No se ha aplicado ningún fix.

## Fase 1 — Refactor de arquitectura

### Paso 1 — Reparar y estabilizar Media3

Objetivo: recuperar una compilación verde sin introducir funciones nuevas.

- Inspeccionar la resolución real de dependencias Media3 y confirmar que todos los artefactos Transformer/Effect/ExoPlayer están en 1.5.1.
- Verificar las firmas de `EditedMediaItemSequence` y `Composition.Builder` para esa versión.
- HIPÓTESIS — pendiente de verificación: la llamada candidata `Composition.Builder(listOf(sequence)).build()` podría resolver el error del constructor porque la referencia oficial documenta un constructor que recibe `List<EditedMediaItemSequence>`. No aplicar hasta verificar la API 1.5.1 resuelta y recibir aprobación explícita.
- Ejecutar `./gradlew assembleDebug`.
- No avanzar hasta obtener compilación verde.

### Paso 2 — Crear `core/model` (Kotlin puro)

Modelos previstos:
- `Project`
- `Timeline`
- `Track` y tipo de pista
- `Clip` e identificadores estables
- `Keyframe<T>`
- `AnimationTrack<T>`
- `Easing`
- `SpeedCurve` y `CurvePoint`
- `EffectInstance`
- `TextLayer`
- Tipos puros de transformación, volumen y parámetros animables.

Reglas:
- Cero imports Android/Compose/Media3.
- Modelos inmutables siempre que sea práctico.
- Validar rangos, IDs, referencias a pistas y límites temporales.
- Definir explícitamente si los tiempos de animación son relativos al clip o a la línea de tiempo; evitar mezclar ambos dominios.
- `SpeedCurve` define una conversión determinista playback-time → content-time, con comportamiento de límites especificado.

Pruebas: JUnit para validación de modelos y casos límite.

### Paso 3 — Crear `core/eval/Evaluator.kt`

Contrato central:
```kotlin
fun evaluate(project: Project, tMs: Long): FrameState
```

`FrameState` debe contener, por pista:
- clip activo (o ausencia de clip),
- tiempo local de timeline,
- `contentMs` después de aplicar `SpeedCurve`,
- transformaciones resueltas,
- volumen resuelto,
- efectos con parámetros resueltos,
- capas de texto/overlay activas y sus propiedades resueltas.

Reglas:
- Función determinista y sin efectos secundarios.
- Mismo `Project` y mismo `tMs` producen el mismo `FrameState`.
- Definir límites exactos de intervalos, clips solapados y pistas vacías.
- Resolver keyframes, easing y curvas solo aquí.
- Tests unitarios para interpolación, easing, límites, velocidad, clips consecutivos y pistas simultáneas.

### Paso 4 — Crear `export/RenderPipeline.kt`

Separación de responsabilidades:
- Un coordinador de exportación puede recorrer los tiempos de salida y llamar a `evaluate(project, tMs)`.
- `RenderPipeline` recibe exclusivamente `FrameState` por frame y aplica composición, transformaciones y efectos ya resueltos.
- El pipeline no recibe `Project`, no busca keyframes y no evalúa curvas.
- La tecnología de render (Media3, Surface/MediaCodec u otra) se decide tras verificar qué permite implementar el contrato de frame de forma real y compatible. No se promete que Transformer por sí solo cubra un renderizador arbitrario de frames.

### Paso 5 — Migrar la aplicación a Project

- Reemplazar `VideoClip` y la lista editable paralela por un `Project` como estado de edición.
- La Activity/Compose presenta el estado y envía acciones al controlador/ViewModel.
- ExoPlayer recibe la selección temporal derivada del evaluador; no decide qué clip debería estar activo.
- Preview solicita `FrameState` al evaluador para el tiempo actual.
- Exportación usa el mismo evaluador y entrega cada `FrameState` al pipeline.
- Eliminar gradualmente la lógica de edición de `MainActivity.kt`.

### Paso 6 — Solo después: interfaces de edición

En este orden:
1. Timeline visual basada en `Project`.
2. Pistas y clips manipulables.
3. UI de keyframes para editar `AnimationTrack`.
4. UI de curvas para editar `SpeedCurve`.
5. Herramientas de texto, overlays y efectos.

La interfaz solo modifica el modelo; nunca contiene una segunda implementación de la evaluación.

## Acceptance tests

Estos tests se escriben en el commit 2, antes de extraer/refactorizar modelos. Se permite que fallen inicialmente por falta de la arquitectura definitiva; no se permite omitirlos ni posponerlos hasta después del refactor.

### 1. EvaluatorTest

Preparar un `Project` con dos clips ubicados en intervalos de reproducción no ambiguos:
- Clip A: `mute = true`.
- Clip B: `transform.rotation = 90°`.

Verificar en los tiempos correspondientes:
- `evaluate(project, tA).activeClip` identifica Clip A y su `volume` resuelto es `0f`.
- `evaluate(project, tB).activeClip` identifica Clip B y su `transform.rotation` resuelta es `90f`.

El test debe comprobar también los límites temporales de ambos clips para evitar falsos positivos por solapamientos.

### 2. PreviewEqualsExportTest

Para el mismo `Project` y el mismo `tMs`:
- Obtener el `FrameState` del camino de preview a través de `evaluate(project, tMs)`.
- Obtener el `FrameState` que recibe `RenderPipeline` a través del mismo evaluador.
- Verificar igualdad estructural completa de ambos estados, incluyendo clip activo, tiempos, volumen, transformación y efectos.

El test debe verificar que PreviewPlayer y el coordinador de exportación consumen el resultado del evaluador, no que cada uno reconstruya un estado equivalente por separado. Si se usan interfaces/adaptadores, deben permitir inyectar el mismo evaluador determinista y capturar el estado recibido.

### 3. MainActivityNoStateTest

Añadir una prueba de arquitectura (por ejemplo, inspección del código fuente o regla equivalente de arquitectura) que falle si `MainActivity` declara:
- `mutableStateListOf<VideoClip>`,
- una colección paralela de clips editable,
- estado propio de edición como orden, mute, recorte, rotación, keyframes o velocidad.

Se permite estado estrictamente de presentación/infraestructura (por ejemplo, estado de diálogo, indicador de exportación o conexión del reproductor), pero no una segunda fuente de verdad del proyecto. Todo estado de edición debe proceder de `Project`.

### Condición de aprobación de los tests

- Los tres tests existen desde el commit 2.
- Pueden quedar inicialmente fallidos hasta que se implemente `Project` y `Evaluator`.
- Deben pasar después del commit 4 y mantenerse verdes durante las migraciones de exportación y UI.
- La igualdad se evalúa sobre el `FrameState` completo, no sobre una selección parcial de campos.

## Fase 2 — Ejecución por tareas

Cada turno tendrá:
1. Objetivo único.
2. Archivos exactos que se van a tocar.
3. Diff o resumen preciso de cambios.
4. Ejecución de `./gradlew assembleDebug`.
5. Resultado real de compilación y enlace al commit.
6. Pausa para revisión antes de la tarea siguiente.

Orden de commits previsto (obligatorio):
1. `fix(media3): Composition.Builder(listOf(sequence)) + assembleDebug verde` — HIPÓTESIS hasta verificar la firma exacta de Media3 1.5.1 y obtener aprobación; no es un fix autorizado todavía.
2. `test(core): EvaluatorTest, PreviewEqualsExportTest, MainActivityNoStateTest` — escribir primero los tests, aunque fallen por falta de implementación.
3. `refactor(core): extraer Project/Timeline/Track/Clip/Keyframe/AnimationTrack/SpeedCurve a core/model`.
4. `feat(core): Evaluator.evaluate(project, t) — los tests del commit 2 deben pasar aquí`.
5. `refactor(export): RenderPipeline consume FrameState`.
6. `refactor(ui): MainActivity lee de Project, sin estado propio`.
7. `feat(timeline): TimelineView multipista desde Project`.
8. `feat(keyframes): AnimationTrack editable`.
9. `feat(speed): SpeedCurve editable`.

## Criterios de aceptación

- La compilación debe estar verde después de cada tarea.
- Los tests del evaluador deben pasar antes de conectar nuevas funciones de UI.
- Preview y exportación deben obtener el estado visual desde el mismo `evaluate(project, tMs)`.
- No se aceptan cálculos duplicados de estado visual en UI, reproductor o exportador.
- Los tres Acceptance tests son obligatorios: se escriben en el commit 2 y pasan desde el commit 4 en adelante.
- Cualquier propuesta concreta de fix no verificada se etiqueta `HIPÓTESIS — pendiente de verificación`; no se aplica sin aprobación explícita.
- No se declara una APK lista hasta que el workflow termine correctamente y exista un artefacto verificable.
