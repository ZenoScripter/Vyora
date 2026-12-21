package com.zenoscripter.vyora.social

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/** Ruang Dengar bersama (Firebase). Beda dengan Unison, yang lewat Wi-Fi yang sama. */
data class ListenRoom(
    val code: String,
    val title: String,
    val hostUid: String,
    val hostName: String,
    val songTitle: String,
    val songArtist: String,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
    val open: Boolean,
)

data class ListenMember(val uid: String, val name: String, val photo: String)
data class ListenChatMsg(val id: String, val fromUid: String, val fromName: String, val text: String, val createdAtMs: Long)

/** Status pemutar yang dikirim host ke ruang. */
data class HostPlayback(
    val songTitle: String,
    val songArtist: String,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
)

object ListenRooms {
    private val db = FirebaseFirestore.getInstance()
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun newCode(): String = (1..6).map { ALPHABET[Random.nextInt(ALPHABET.length)] }.joinToString("")

    private fun DocumentSnapshot.toRoom() = ListenRoom(
        code = id,
        title = getString("title").orEmpty(),
        hostUid = getString("hostUid").orEmpty(),
        hostName = getString("hostName").orEmpty(),
        songTitle = getString("songTitle").orEmpty(),
        songArtist = getString("songArtist").orEmpty(),
        playing = getBoolean("playing") ?: false,
        positionMs = getLong("positionMs") ?: 0L,
        durationMs = getLong("durationMs") ?: 0L,
        updatedAtMs = getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
        open = getBoolean("open") ?: false,
    )

    fun activeRooms(): Flow<List<ListenRoom>> = callbackFlow {
        val reg = db.collection("listenRooms").whereEqualTo("open", true).addSnapshotListener { snap, _ ->
            trySend(snap?.documents?.map { it.toRoom() }.orEmpty().sortedByDescending { it.updatedAtMs })
        }
        awaitClose { reg.remove() }
    }

    fun room(code: String): Flow<ListenRoom?> = callbackFlow {
        val reg = db.collection("listenRooms").document(code).addSnapshotListener { snap, _ ->
            trySend(snap?.takeIf { it.exists() }?.toRoom())
        }
        awaitClose { reg.remove() }
    }

    fun members(code: String): Flow<List<ListenMember>> = callbackFlow {
        val reg = db.collection("listenRooms").document(code).collection("members").addSnapshotListener { snap, _ ->
            trySend(snap?.documents?.map {
                ListenMember(it.id, it.getString("name").orEmpty(), it.getString("photo").orEmpty())
            }.orEmpty())
        }
        awaitClose { reg.remove() }
    }

    fun chat(code: String): Flow<List<ListenChatMsg>> = callbackFlow {
        val reg = db.collection("listenRooms").document(code).collection("chat")
            .orderBy("createdAt").limitToLast(100)
            .addSnapshotListener { snap, _ ->
                trySend(snap?.documents?.map {
                    ListenChatMsg(
                        id = it.id,
                        fromUid = it.getString("fromUid").orEmpty(),
                        fromName = it.getString("fromName").orEmpty(),
                        text = it.getString("text").orEmpty(),
                        createdAtMs = it.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis(),
                    )
                }.orEmpty())
            }
        awaitClose { reg.remove() }
    }

    /** Host membuat ruang dengan kode 6 karakter. */
    suspend fun create(uid: String, name: String, title: String, photo: String): String {
        val code = newCode()
        val room = db.collection("listenRooms").document(code)
        room.set(mapOf(
            "hostUid" to uid, "hostName" to name, "title" to title.trim().take(40), "open" to true,
            "songTitle" to "", "songArtist" to "", "playing" to false, "positionMs" to 0L, "durationMs" to 0L,
            "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
        )).await()
        room.collection("members").document(uid).set(mapOf("name" to name, "photo" to photo)).await()
        return code
    }

    suspend fun join(code: String, uid: String, name: String, photo: String) {
        val snap = db.collection("listenRooms").document(code).get().await()
        check(snap.exists() && snap.getBoolean("open") == true) { "Ruang tidak ditemukan atau sudah ditutup" }
        db.collection("listenRooms").document(code).collection("members").document(uid)
            .set(mapOf("name" to name, "photo" to photo)).await()
    }

    suspend fun leave(code: String, uid: String) {
        db.collection("listenRooms").document(code).collection("members").document(uid).delete().await()
    }

    /** Host menutup ruang. Anggota otomatis keluar saat ruang tidak lagi terbuka. */
    suspend fun close(code: String) {
        db.collection("listenRooms").document(code).update(mapOf("open" to false, "updatedAt" to FieldValue.serverTimestamp())).await()
    }

    /** Host mengirim status pemutar. Anggota menerima lewat listener room(code). */
    suspend fun publish(code: String, playback: HostPlayback) {
        db.collection("listenRooms").document(code).set(mapOf(
            "songTitle" to playback.songTitle.take(120),
            "songArtist" to playback.songArtist.take(120),
            "playing" to playback.playing,
            "positionMs" to playback.positionMs,
            "durationMs" to playback.durationMs,
            "updatedAt" to FieldValue.serverTimestamp(),
        ), SetOptions.merge()).await()
    }

    suspend fun sendChat(code: String, uid: String, name: String, text: String) {
        val body = text.trim()
        require(body.isNotEmpty()) { "Pesan kosong" }
        require(body.length <= 300) { "Pesan terlalu panjang" }
        db.collection("listenRooms").document(code).collection("chat").add(mapOf(
            "fromUid" to uid, "fromName" to name, "text" to body, "createdAt" to FieldValue.serverTimestamp(),
        )).await()
    }
}
