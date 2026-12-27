package com.mizustudio

import android.net.Uri
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.util.Locale

private val Ink = Color(0xFF0B0D12)
private val Panel = Color(0xFF171B24)
private val Accent = Color(0xFF8B7CFF)
private val Muted = Color(0xFF9AA3B2)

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
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var startMs by remember { mutableFloatStateOf(0f) }
    var endMs by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Importa un vídeo para comenzar") }
    var exporting by remember { mutableStateOf(false) }
    var exportedPath by remember { mutableStateOf<String?>(null) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && duration > 0) {
                        durationMs = duration
                        if (endMs == 0f) endMs = duration.toFloat()
                    }
                }
            })
        }
    }

    val pickVideo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            videoUri = uri
            startMs = 0f
            endMs = 0f
            durationMs = 0L
            exportedPath = null
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            status = "Vídeo cargado. Ajusta el recorte."
        }
    }

    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Accent,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(containerColor = Ink) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(42.dp).background(Accent, RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = Color.White)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("MizuStudio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("VIDEO EDITOR • v0.1.0", color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    AssistChip(
                        onClick = { status = "Mizu AI: integración API pendiente." },
                        label = { Text("Mizu AI") }
                    )
                }

                Text("VISTA PREVIA", color = Muted, style = MaterialTheme.typography.labelMedium)
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .background(Color.Black, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (videoUri != null) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { viewContext ->
                                PlayerView(viewContext).apply {
                                    this.player = player
                                    useController = false
                                }
                            },
                            update = { it.player = player }
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = Muted, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Tu vídeo aparecerá aquí", color = Muted)
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { pickVideo.launch("video/*") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Importar")
                    }
                    OutlinedButton(
                        onClick = {
                            if (player.isPlaying) player.pause() else player.play()
                        },
                        enabled = videoUri != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPlaying) "Pausar" else "Reproducir")
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ContentCut, contentDescription = null, tint = Accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Recorte", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Text(
                                formatMs(endMs.toLong() - startMs.toLong()),
                                color = Muted,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        if (durationMs > 0L) {
                            Text("Inicio · ${formatMs(startMs.toLong())}", color = Muted, style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = startMs.coerceIn(0f, (endMs - 500f).coerceAtLeast(0f)),
                                onValueChange = { startMs = it; player.seekTo(it.toLong()) },
                                valueRange = 0f..(durationMs - 500L).coerceAtLeast(0L).toFloat()
                            )
                            Text("Final · ${formatMs(endMs.toLong())}", color = Muted, style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = endMs.coerceIn(
                                    (startMs + 500f).coerceAtMost(durationMs.toFloat()),
                                    durationMs.toFloat()
                                ),
                                onValueChange = { endMs = it },
                                valueRange = (startMs + 500f).coerceAtMost(durationMs.toFloat())..durationMs.toFloat()
                            )
                        } else {
                            Text("Carga un vídeo para activar los controles de recorte.", color = Muted)
                        }
                    }
                }

                Button(
                    onClick = {
                        val uri = videoUri ?: return@Button
                        val outputDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                        if (outputDir == null) {
                            status = "No se pudo acceder al almacenamiento de la aplicación."
                            return@Button
                        }
                        val output = File(outputDir, "MizuStudio_${System.currentTimeMillis()}.mp4")
                        exporting = true
                        status = "Exportando vídeo…"
                        val end = endMs.toLong().takeIf { it > startMs.toLong() } ?: durationMs
                        val clippedItem = MediaItem.Builder()
                            .setUri(uri)
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(startMs.toLong())
                                    .setEndPositionMs(end)
                                    .build()
                            )
                            .build()
                        val edited = EditedMediaItem.Builder(clippedItem).build()
                        val transformer = Transformer.Builder(context)
                            .addListener(object : Transformer.Listener {
                                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                    exporting = false
                                    exportedPath = output.absolutePath
                                    status = "Exportación completada: ${output.name}"
                                }
                                override fun onError(
                                    composition: Composition,
                                    exportResult: ExportResult,
                                    exportException: ExportException
                                ) {
                                    exporting = false
                                    status = "Error al exportar: ${exportException.message ?: "desconocido"}"
                                }
                            })
                            .build()
                        transformer.start(edited, output.absolutePath)
                    },
                    enabled = videoUri != null && durationMs > 0L && !exporting,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    if (exporting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.SaveAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (exporting) "Exportando…" else "Exportar recorte")
                }

                Text(status, color = Muted, style = MaterialTheme.typography.bodySmall)
                exportedPath?.let { path ->
                    Text(
                        "Guardado en el almacenamiento de MizuStudio. Ruta: $path",
                        color = Color(0xFF9DDBB4),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    return String.format(Locale.US, "%02d:%02d", totalSeconds / 60L, totalSeconds % 60L)
}
