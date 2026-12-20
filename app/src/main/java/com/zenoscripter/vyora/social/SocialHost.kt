package com.zenoscripter.vyora.social

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The social area of the Kamu tab. Signed out: login. No profile yet: profile setup.
 * Otherwise three sections: Teman (friends), Obrolan (chats) and Profil.
 */
@Composable
fun SocialHost(activity: Activity, onClose: () -> Unit) {
    val uid by AccountService.uid.collectAsState()
    var profile by remember { mutableStateOf<Profile?>(null) }
    var needsProfile by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var chatWith by remember { mutableStateOf<FriendEntry?>(null) }
    var section by remember { mutableStateOf(0) } // 0 teman, 1 obrolan, 2 profil

    LaunchedEffect(uid) {
        profile = null; needsProfile = false; checked = false; chatWith = null
        val u = uid
        if (u != null) {
            val p = ProfileRepository.get(u)
            profile = p
            needsProfile = p == null
        }
        checked = true
    }

    Column(Modifier.fillMaxSize()) {
        val u = uid
        val me = profile
        if (u != null && me != null && chatWith == null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("Teman", "Obrolan", "Profil").forEachIndexed { i, label ->
                    TextButton(onClick = { section = i }) {
                        Text(label, fontWeight = if (section == i) FontWeight.Bold else FontWeight.Normal,
                            color = if (section == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { AccountService.signOut() }) { Text("Keluar") }
            }
        }
        when {
            !checked -> Unit
            u == null -> AuthScreen(activity = activity, onSignedIn = {})
            needsProfile || (section == 2 && chatWith == null) -> ProfileEditScreen(uid = u, onDone = {
                needsProfile = false
                section = 0
            })
            chatWith != null -> {
                val m = profile
                if (m != null) {
                    TextButton(onClick = { chatWith = null }) { Text("< Kembali") }
                    ChatScreen(me = u, friend = chatWith!!, myName = m.displayName,
                        myUsername = m.username, myPhoto = m.photo)
                }
            }
            section == 1 -> ChatThreadsList(me = u, onOpen = { chatWith = it })
            else -> FriendsScreen(me = u, onOpenChat = { chatWith = it })
        }
    }
}

/** Obrolan tab: every conversation with the friend's photo, newest first. */
@Composable
private fun ChatThreadsList(me: String, onOpen: (FriendEntry) -> Unit) {
    val threads by ChatRepository.threads(me).collectAsState(initial = emptyList())
    if (threads.isEmpty()) {
        Text("Belum ada obrolan. Buka tab Teman lalu pilih Chat.", modifier = Modifier.padding(20.dp))
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        items(threads, key = { it.uid }) { t ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp)
                    .clickable { onOpen(FriendEntry(t.uid, t.username, t.displayName, t.photo)) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(t.displayName.ifBlank { t.username }, t.photo)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(t.displayName.ifBlank { "@${t.username}" }, fontWeight = FontWeight.SemiBold)
                    Text(t.lastText, maxLines = 1)
                }
                if (t.unread > 0) Text("${t.unread}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
