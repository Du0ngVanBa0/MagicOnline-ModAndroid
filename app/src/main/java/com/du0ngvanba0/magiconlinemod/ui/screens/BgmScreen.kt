package com.du0ngvanba0.magiconlinemod.ui.screens

import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.core.AppHolder
import com.du0ngvanba0.magiconlinemod.core.BgmPlaybackMode
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.core.PlaylistTrack
import com.du0ngvanba0.magiconlinemod.ui.AppState
import com.du0ngvanba0.magiconlinemod.ui.SectionCard
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Composable
fun BgmScreen(state: AppState) {
    val ctx = LocalContext.current
    val cat = remember(ctx) { AppHolder.catalog(ctx) }

    var mode by remember { mutableStateOf(cat.getBgmMode()) }
    var volume by remember { mutableIntStateOf(cat.getBgmVolume()) }
    var playlist by remember { mutableStateOf<List<PlaylistTrack>>(cat.getPlaylist()) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopAudio() {
        runCatching { player?.stop(); player?.release() }
        player = null
        playingId = null
    }

    DisposableEffect(Unit) {
        onDispose { stopAudio() }
    }

    val pickMp3 = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            var title = "track_${playlist.size + 1}.mp3"
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) title = c.getString(idx) ?: title
            }
            val id = UUID.randomUUID().toString().take(8)
            val dst = File(cat.bgmDir, "bgm_$id.mp3")
            ctx.contentResolver.openInputStream(uri)?.use { inp ->
                FileOutputStream(dst).use { out -> inp.copyTo(out, 65536) }
            }
            val durSec = runCatching {
                val mmr = MediaMetadataRetriever()
                mmr.setDataSource(dst.absolutePath)
                val d = ((mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000L).toInt()
                mmr.release()
                d
            }.getOrDefault(0)
            val next = playlist + PlaylistTrack(id, title.removeSuffix(".mp3"), dst.absolutePath, durSec)
            playlist = next
            cat.savePlaylist(next)
            state.bumpMods()
        }.onFailure { e ->
            Toast.makeText(ctx, e.message ?: "Import MP3 failed", Toast.LENGTH_SHORT).show()
        }
    }

    val modes = listOf(
        BgmPlaybackMode.PURE_ASSET_ONLY to L10n.t("Giữ nguyên nhạc gốc của game", "Keep original game music"),
        BgmPlaybackMode.SINGLE_LOOP_FOREVER to L10n.t("1 bài nhạc lặp vô tận xuyên suốt game", "Loop 1 track continuously"),
        BgmPlaybackMode.PLAYLIST_SEQUENTIAL to L10n.t("Phát Playlist lần lượt (1 → 2 → 3...)", "Playlist sequential (1 → 2 → 3...)"),
        BgmPlaybackMode.PLAYLIST_SHUFFLE to L10n.t("Phát Playlist ngẫu nhiên (Shuffle)", "Playlist shuffle forever")
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(title = L10n.t("CHẾ ĐỘ PHÁT NHẠC NỀN TRONG GAME", "IN-GAME BGM MODE")) {
            modes.forEach { (m, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            mode = m
                            cat.setBgmMode(m)
                            state.bumpMods()
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = mode == m, onClick = {
                        mode = m
                        cat.setBgmMode(m)
                        state.bumpMods()
                    })
                    Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L10n.t("Âm lượng:", "Volume:"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = volume.toFloat(),
                    onValueChange = {
                        volume = it.toInt()
                        cat.setBgmVolume(volume)
                    },
                    valueRange = 10f..100f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Text("${volume}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }

        SectionCard(title = L10n.t("DANH SÁCH NHẠC MP3 (${playlist.size})", "MP3 PLAYLIST (${playlist.size})")) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = { pickMp3.launch(arrayOf("audio/mpeg", "audio/*")) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(L10n.t(" Thêm MP3", " Add MP3"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))

            if (playlist.isEmpty()) {
                Text(
                    L10n.t("Chưa có bài nhạc nào. Bấm 'Thêm MP3' để chọn nhạc từ máy.", "No tracks yet. Tap 'Add MP3' to pick music from phone."),
                    fontSize = 12.sp,
                    color = AppColors.extra.textMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    playlist.forEachIndexed { idx, tr ->
                        val isPlaying = playingId == tr.id
                        val dur = if (tr.durationSec > 0) "${tr.durationSec / 60}:${String.format("%02d", tr.durationSec % 60)}" else "--:--"
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${tr.title}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                                    Text(dur, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = {
                                    if (isPlaying) {
                                        stopAudio()
                                    } else {
                                        stopAudio()
                                        runCatching {
                                            player = MediaPlayer().apply {
                                                setDataSource(tr.filePath)
                                                prepare()
                                                setOnCompletionListener { playingId = null }
                                                start()
                                            }
                                            playingId = tr.id
                                        }.onFailure { stopAudio() }
                                    }
                                }) {
                                    if (isPlaying) {
                                        Text("■", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                                    } else {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                IconButton(onClick = {
                                    if (isPlaying) stopAudio()
                                    File(tr.filePath).delete()
                                    val next = playlist.filterIndexed { i, _ -> i != idx }
                                    playlist = next
                                    cat.savePlaylist(next)
                                    state.bumpMods()
                                }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove", tint = AppColors.extra.danger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
