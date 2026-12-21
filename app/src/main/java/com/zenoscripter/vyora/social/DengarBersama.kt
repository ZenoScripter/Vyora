package com.zenoscripter.vyora.social

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pemutar di perangkat ini, dikirim dari Beranda/pemutar. Null kalau belum ada lagu. */
data class LocalNowPlaying(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
)

private val Card = RoundedCornerShape(22.dp)

/**
 * Dengar bersama: buat atau gabung ruang lewat Firebase. Host mengirim status
 * lagu (lewat [nowPlaying]) dan anggota melihat posisi yang berjalan secara langsung.
 */
@Composable
fun DengarBersamaScreen(
    me: String,
    myName: String,
    myPhoto: String,
    nowPlaying: LocalNowPlaying?,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit = {},
    onSeekMs: (Long) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val rooms by ListenRooms.activeRooms().collectAsState(initial = emptyList())
    var openCode by remember { mutableStateOf<String?>(null) }
    var joinCode by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    AnimatedContent(
        targetState = openCode,
        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
        label = "dengar-bersama",
    ) { code ->
        if (code == null) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("< Kembali") }
                }
                LiveHeader()
                Spacer(Modifier.height(14.dp))
                Button(onClick = { showCreate = !showCreate }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Buka ruang")
                }
                AnimatedVisibility2(showCreate) {
                    Column(Modifier.padding(top = 10.dp)) {
                        OutlinedTextField(newTitle, { newTitle = it.take(40) }, label = { Text("Nama ruang") },
                            singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            scope.launch {
                                message = runCatching {
                                    ListenRooms.create(me, myName, newTitle.ifBlank { "Dengar bersama" }, myPhoto)
                                }.fold({ c -> openCode = c; null }, { it.message })
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Buat ruang") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(joinCode, { joinCode = it.uppercase().take(6) }, label = { Text("Kode ruang") },
                        singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        scope.launch {
                            message = runCatching {
                                ListenRooms.join(joinCode, me, myName, myPhoto)
                            }.fold({ openCode = joinCode; null }, { it.message })
                        }
                    }) { Text("Gabung") }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp)) }

                Spacer(Modifier.height(18.dp))
                Text("Ruang aktif", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                if (rooms.isEmpty()) {
                    Text("Belum ada ruang aktif. Buka ruang atau gabung dengan kode.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(rooms, key = { it.code }) { r ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                .clip(Card)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { openCode = r.code }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(r.title, fontWeight = FontWeight.SemiBold)
                                Text("oleh ${r.hostName} · ${r.songTitle.ifBlank { "belum ada lagu" }}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            if (r.playing) Text("● live", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            RoomView(
                code = code,
                me = me,
                myName = myName,
                myPhoto = myPhoto,
                nowPlaying = nowPlaying,
                onLeave = { openCode = null },
                onTogglePlay = onTogglePlay,
                onSeekMs = onSeekMs,
            )
        }
    }
}

@Composable
private fun LiveHeader() {
    val t = rememberInfiniteTransition(label = "live")
    val a by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "live-dot")
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary.copy(alpha = a)))
        Spacer(Modifier.size(8.dp))
        Text("Dengar bersama", fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AnimatedVisibility2(visible: Boolean, content: @Composable () -> Unit) {
    if (visible) content()
}

@Composable
private fun RoomView(
    code: String,
    me: String,
    myName: String,
    myPhoto: String,
    nowPlaying: LocalNowPlaying?,
    onLeave: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekMs: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val room by ListenRooms.room(code).collectAsState(initial = null)
    val members by ListenRooms.members(code).collectAsState(initial = emptyList())
    val chat by ListenRooms.chat(code).collectAsState(initial = emptyList())
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val isHost = room?.hostUid == me

    // Host: kirim status pemutar tiap kali berubah.
    LaunchedEffect(isHost, nowPlaying?.title, nowPlaying?.playing, (nowPlaying?.positionMs ?: 0L) / 5000L) {
        if (isHost && nowPlaying != null) {
            runCatching {
                ListenRooms.publish(code, HostPlayback(nowPlaying.title, nowPlaying.artist,
                    nowPlaying.playing, nowPlaying.positionMs, nowPlaying.durationMs))
            }
        }
    }

    // Anggota: posisi yang berjalan dihitung dari waktu update host.
    var liveMs by remember { mutableStateOf(0L) }
    LaunchedEffect(room?.updatedAtMs, room?.playing, room?.positionMs) {
        val r = room ?: return@LaunchedEffect
        while (true) {
            val elapsed = if (r.playing && r.updatedAtMs > 0) System.currentTimeMillis() - r.updatedAtMs else 0L
            liveMs = (r.positionMs + elapsed).coerceAtMost(if (r.durationMs > 0) r.durationMs else Long.MAX_VALUE)
            delay(500)
        }
    }

    // Anggota ikut host hanya kalau lagu di pemutar ini sama dengan lagu host.
    val sameSong = !isHost && nowPlaying?.title == room?.songTitle
    LaunchedEffect(sameSong, room?.playing) {
        val np = nowPlaying
        if (sameSong && np != null && np.playing != (room?.playing ?: false)) onTogglePlay()
    }
    LaunchedEffect(sameSong, liveMs, nowPlaying?.positionMs) {
        val np = nowPlaying
        if (sameSong && np != null && room?.playing == true && kotlin.math.abs(liveMs - np.positionMs) > 3000L) {
            onSeekMs(liveMs)
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onLeave) { Text("< Ruang") }
            Spacer(Modifier.weight(1f))
            Text("Kode $code", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(room?.title ?: "Memuat ruang...", fontSize = 22.sp, fontWeight = FontWeight.Bold)

        // Kartu lagu dengan animasi berdenyut saat sedang diputar.
        val t = rememberInfiniteTransition(label = "now")
        val pulse by t.animateFloat(1f, 1.04f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "now-pulse")
        Column(
            Modifier.fillMaxWidth().padding(top = 12.dp).clip(Card)
                .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), MaterialTheme.colorScheme.surfaceContainer)))
                .padding(18.dp),
        ) {
            Text(room?.songTitle?.ifBlank { "Belum ada lagu" } ?: "", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(room?.songArtist.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            val dur = (room?.durationMs ?: 0L).coerceAtLeast(1L)
            LinearProgressIndicator(progress = { (liveMs.toFloat() / dur).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            Text(if (room?.playing == true) "Sedang diputar host" else "Dijeda",
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }

        // Anggota dengan foto profil.
        Text("Anggota (${members.size})", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
            items(members, key = { it.uid }) { m ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ProfileAvatar(m.name, m.photo, size = 52.dp)
                    Text(m.name, maxLines = 1, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }

        // Obrolan ruang.
        Text("Obrolan", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp)) {
            items(chat, key = { it.id }) { m ->
                val mine = m.fromUid == me
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer)
                            .padding(10.dp)
                    ) {
                        if (!mine) Text(m.fromName, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        Text(m.text, color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(text, { text = it.take(300) }, placeholder = { Text("Tulis pesan") },
                modifier = Modifier.weight(1f), maxLines = 3)
            Button(onClick = {
                scope.launch {
                    error = null
                    runCatching { ListenRooms.sendChat(code, me, myName, text) }
                        .onSuccess { text = "" }
                        .onFailure { error = it.message }
                }
            }) { Text("Kirim") }
        }

        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isHost) {
                OutlinedButton(onClick = { scope.launch { runCatching { ListenRooms.close(code) }; onLeave() } }, modifier = Modifier.weight(1f)) {
                    Text("Tutup ruang")
                }
            } else {
                OutlinedButton(onClick = { scope.launch { runCatching { ListenRooms.leave(code, me) }; onLeave() } }, modifier = Modifier.weight(1f)) {
                    Text("Keluar")
                }
            }
        }
    }
}
