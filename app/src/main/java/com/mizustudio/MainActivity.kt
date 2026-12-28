package com.mizustudio

import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.media.MediaMetadataRetriever
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.util.Locale

private val Ink = Color(0xFF0B0D12)
private val Panel = Color(0xFF171B24)
private val Accent = Color(0xFF8B7CFF)
private val Muted = Color(0xFF9AA3B2)

private data class VideoClip(
    val uri: Uri,
    val name: String,
    val durationMs: Long,
    val startMs: Long = 0L,
    val endMs: Long = durationMs,
    val muted: Boolean = false
) {
    val lengthMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MizuStudioApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
fun MizuStudioApp() {
    val context = LocalContext.current
    val clips = remember { mutableStateListOf<VideoClip>() }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Importa varios vídeos para montar tu secuencia.") }
    var exporting by remember { mutableStateOf(false) }
    var exportedPath by remember { mutableStateOf<String?>(null) }
    var rotation by remember { mutableIntStateOf(0) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    selectedIndex = currentMediaItemIndex.coerceAtLeast(0)
                }
            })
        }
    }

    fun mediaItem(clip: VideoClip): MediaItem {
        return MediaItem.Builder()
            .setUri(clip.uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.startMs)
                    .setEndPositionMs(clip.endMs)
                    .build()
            ).build()
    }

    fun refreshPlayer(index: Int = selectedIndex, positionMs: Long = 0L) {
        if (clips.isEmpty()) {
            player.clearMediaItems()
            selectedIndex = 0
            return
        }
        val safeIndex = index.coerceIn(0, clips.lastIndex)
        player.setMediaItems(clips.map { mediaItem(it) }, safeIndex, positionMs)
        player.prepare()
        selectedIndex = safeIndex
    }

    fun readDuration(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }

    val pickVideos = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val added = mutableListOf<VideoClip>()
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val duration = runCatching { readDuration(uri) }.getOrDefault(0L)
                if (duration > 0L) {
                    added.add(VideoClip(uri, uri.lastPathSegment?.substringAfterLast('/') ?: "Video", duration))
                }
            }
            if (added.isNotEmpty()) {
                clips.addAll(added)
                refreshPlayer(clips.lastIndex)
                exportedPath = null
                status = "${added.size} clip(s) añadidos a la línea de tiempo."
            } else {
                status = "No pude leer la duración de esos vídeos."
            }
        }
    }

    DisposableEffect(Unit) { onDispose { player.release() } }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink, surface = Panel, primary = Accent,
            onBackground = Color.White, onSurface = Color.White
        )
    ) {
        Scaffold(containerColor = Ink) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).background(Accent, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Movie, null, tint = Color.White)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("MizuStudio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("EDITOR MULTICLIP • v0.2.0", color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    AssistChip(onClick = { status = "Herramientas IA: aún no conectadas. No simulo que estén funcionando." }, label = { Text("Mizu AI") })
                }

                Box(
                    Modifier.fillMaxWidth().weight(0.9f).background(Color.Black, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (clips.isNotEmpty()) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { PlayerView(it).apply { this.player = player; useController = false } },
                            update = { it.player = player }
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Movie, null, tint = Muted, modifier = Modifier.size(46.dp))
                            Text("Vista previa del proyecto", color = Muted)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { pickVideos.launch(arrayOf("video/*")) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("Añadir vídeos")
                    }
                    OutlinedButton(
                        onClick = { if (player.isPlaying) player.pause() else player.play() },
                        enabled = clips.isNotEmpty(), modifier = Modifier.weight(1f)
                    ) {
                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(5.dp)); Text(if (isPlaying) "Pausar" else "Reproducir")
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().weight(1.15f)) {
                    Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("LÍNEA DE TIEMPO", color = Muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                            Text("${clips.size} clips · ${formatMs(clips.sumOf { it.lengthMs })}", color = Muted, style = MaterialTheme.typography.labelSmall)
                        }
                        if (clips.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Añade dos o más vídeos para crear una secuencia.", color = Muted)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(clips) { index, clip ->
                                    val active = index == selectedIndex
                                    Row(
                                        Modifier.fillMaxWidth().clickable { refreshPlayer(index) }
                                            .background(if (active) Color(0xFF302B4C) else Color(0xFF202631), RoundedCornerShape(10.dp))
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${index + 1}", color = Accent, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(clip.name.take(22), maxLines = 1, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text("${formatMs(clip.lengthMs)} ${if (clip.muted) "· Silenciado" else ""}", color = Muted, style = MaterialTheme.typography.labelSmall)
                                        }
                                        IconButton(onClick = {
                                            val updated = clip.copy(muted = !clip.muted)
                                            clips[index] = updated
                                            refreshPlayer(index)
                                            status = if (updated.muted) "Audio del clip silenciado para exportación." else "Audio del clip activado."
                                        }) { Icon(if (clip.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null, tint = Accent) }
                                        IconButton(onClick = {
                                            if (index > 0) {
                                                val item = clips.removeAt(index)
                                                clips.add(index - 1, item)
                                                refreshPlayer(index - 1)
                                            }
                                        }, enabled = index > 0) { Icon(Icons.Default.ArrowUpward, null) }
                                        IconButton(onClick = {
                                            if (index < clips.lastIndex) {
                                                val item = clips.removeAt(index)
                                                clips.add(index + 1, item)
                                                refreshPlayer(index + 1)
                                            }
                                        }, enabled = index < clips.lastIndex) { Icon(Icons.Default.ArrowDownward, null) }
                                        IconButton(onClick = {
                                            clips.removeAt(index)
                                            refreshPlayer(index.coerceAtMost(clips.lastIndex))
                                            status = "Clip eliminado de la secuencia."
                                        }) { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8585)) }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            if (clips.isNotEmpty()) {
                                val index = player.currentMediaItemIndex.coerceIn(0, clips.lastIndex)
                                val clip = clips[index]
                                val splitAt = clip.startMs + player.currentPosition
                                if (splitAt - clip.startMs >= 500L && clip.endMs - splitAt >= 500L) {
                                    clips[index] = clip.copy(endMs = splitAt)
                                    clips.add(index + 1, clip.copy(startMs = splitAt))
                                    refreshPlayer(index + 1)
                                    status = "Clip dividido en el punto de reproducción."
                                } else {
                                    status = "Reproduce el clip y pausa en el punto donde quieras dividirlo."
                                }
                            }
                        }, enabled = clips.isNotEmpty(), modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCut, null); Spacer(Modifier.width(5.dp)); Text("Dividir")
                    }
                    OutlinedButton(
                        onClick = {
                            rotation = (rotation + 90) % 360
                            status = "Rotación seleccionada: $rotation°. Se aplicará al exportar todos los clips."
                        }, enabled = clips.isNotEmpty(), modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.RotateRight, null); Spacer(Modifier.width(5.dp)); Text("Rotar")
                    }
                }

                Button(
                    onClick = {
                        if (clips.isEmpty()) return@Button
                        val outputDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                        if (outputDir == null) {
                            status = "No se pudo acceder al almacenamiento de la aplicación."
                            return@Button
                        }
                        val output = File(outputDir, "MizuStudio_${System.currentTimeMillis()}.mp4")
                        val editedItems = clips.map { clip ->
                            val videoEffects = if (rotation == 0) {
                                emptyList()
                            } else {
                                listOf(ScaleAndRotateTransformation.Builder()
                                    .setRotationDegrees(rotation.toFloat())
                                    .build())
                            }
                            EditedMediaItem.Builder(mediaItem(clip))
                                .setRemoveAudio(clip.muted)
                                .setEffects(Effects(emptyList(), videoEffects))
                                .build()
                        }
                        val sequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedItems)
                        val composition = Composition.Builder(sequence).build()
                        exporting = true
                        status = "Exportando ${clips.size} clips en una sola secuencia…"
                        val transformer = Transformer.Builder(context)
                            .addListener(object : Transformer.Listener {
                                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                    exporting = false
                                    exportedPath = output.absolutePath
                                    status = "Exportación terminada: ${output.name}"
                                }
                                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                                    exporting = false
                                    status = "Error de exportación: ${exportException.message ?: "desconocido"}"
                                }
                            }).build()
                        transformer.start(composition, output.absolutePath)
                    },
                    enabled = clips.isNotEmpty() && !exporting,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    if (exporting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.SaveAlt, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (exporting) "Exportando proyecto…" else "Exportar vídeo completo")
                }

                Text(status, color = Muted, style = MaterialTheme.typography.bodySmall)
                exportedPath?.let { Text("Guardado en: $it", color = Color(0xFF9DDBB4), style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1000L
    return String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L)
}
