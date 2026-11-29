package com.example.mymesender.data
import com.example.mymesender.BuildConfig

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class CloudUser(
    val uid: String,
    val emailHash: String,
    val name: String,
    val username: String,
    val lastSeen: Long, val avatarBase64: String = "", val bio: String = "", val birthday: String = ""
)

data class CloudMsg(
    val id: String,
    val senderUid: String,
    val receiverUid: String,
    val text: String,
    val timestamp: Long,
    val isRead: Boolean = false
)

data class CloudChatPreview(
    val peerUid: String,
    val peerName: String,
    val peerUsername: String,
    val lastMessage: String,
    val timestamp: Long,
    val unreadCount: Int, val lastSenderUid: String = ""
)

data class AppReleaseInfo(val versionCode: Int, val versionName: String, val releaseNotes: String, val apkUrl: String); data class CloudStory(val id: String, val authorUid: String, val authorName: String, val imageBase64: String, val caption: String, val bgIndex: Int, val timestamp: Long)

object CloudMessengerApi {
    private const val DB_URL = "https://message-e3f4a-default-rtdb.europe-west1.firebasedatabase.app"

    fun sha256Email(email: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(email.trim().lowercase().toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private suspend fun getToken(): String? = try {
        FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token
    } catch (_: Exception) { null }

    suspend fun registerUser(uid: String, email: String, name: String, username: String): Boolean =
        withContext(Dispatchers.IO) {
            val token = getToken()
            try {
                val cleanUser = username.trim().removePrefix("@").lowercase()
                val json = JSONObject()
                    .put("uid", uid)
                    .put("emailHash", if (email.isNotBlank()) sha256Email(email) else "")
                    .put("name", name.ifBlank { "Пользователь" })
                    .put("username", cleanUser)
                    .put("lastSeen", System.currentTimeMillis())
                patchJson("$DB_URL/users/$uid.json${if (token != null) "?auth=$token" else ""}", json.toString())
            } catch (_: Exception) { false }
        }

    suspend fun updatePresence(uid: String, typingToUid: String = "", action: String = "typing") = withContext(Dispatchers.IO) {
        val token = getToken(); if (uid.isBlank()) return@withContext
        try {
            val auth = if (token != null) "?auth=$token" else ""
            val json = JSONObject()
                .put("lastSeen", System.currentTimeMillis())
                .put("typingTo", typingToUid)
                .put("action", if (typingToUid.isNotBlank()) action else "")
            val conn = java.net.URL("$DB_URL/presence/$uid.json$auth").openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "PUT"; conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); conn.doOutput = true
            conn.outputStream.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }; conn.responseCode; conn.disconnect()
        } catch (_: Exception) {}
    }
    suspend fun fetchPeerStatus(peerUid: String, myUid: String): String = withContext(Dispatchers.IO) {
        val token = getToken(); if (peerUid.isBlank()) return@withContext "был(а) недавно"
        try {
            val auth = if (token != null) "?auth=$token" else ""
            val raw = getJson("$DB_URL/presence/$peerUid.json$auth") ?: return@withContext "был(а) недавно"
            if (raw == "null" || raw.isBlank()) return@withContext "был(а) недавно"
            val obj = JSONObject(raw); val ls = obj.optLong("lastSeen", 0L); val tp = obj.optString("typingTo", ""); val act = obj.optString("action", "typing")
            val diff = System.currentTimeMillis() - ls
            when {
                tp == myUid && diff < 8000L && act == "recording" -> "записывает голосовое..."
                tp == myUid && diff < 8000L -> "печатает..."
                diff < 25000L -> "в сети"
                else -> "был(а) недавно"
            }
        } catch (_: Exception) { "был(а) недавно" }
    }
    suspend fun fetchAllPeerActions(myUid: String): Map<String, String> = withContext(Dispatchers.IO) {
        val token = getToken(); if (myUid.isBlank()) return@withContext emptyMap()
        try {
            val auth = if (token != null) "?auth=$token" else ""
            val raw = getJson("$DB_URL/presence.json$auth") ?: return@withContext emptyMap()
            if (raw == "null" || raw.isBlank()) return@withContext emptyMap()
            val obj = JSONObject(raw); val now = System.currentTimeMillis(); val map = mutableMapOf<String, String>()
            obj.keys().forEach { uid ->
                val item = obj.optJSONObject(uid)
                if (item != null && item.optString("typingTo") == myUid && (now - item.optLong("lastSeen", 0L)) < 8000L) {
                    map[uid] = if (item.optString("action") == "recording") "записывает голосовое..." else "печатает..."
                }
            }
            map
        } catch (_: Exception) { emptyMap() }
    }
    suspend fun setMessageReaction(myUid: String, peerUid: String, msgId: String, emoji: String) = withContext(Dispatchers.IO) {
        val token = getToken(); if (myUid.isBlank() || peerUid.isBlank() || msgId.isBlank()) return@withContext
        val room = if (peerUid.startsWith("group_")) peerUid else if (myUid < peerUid) "${myUid}_${peerUid}" else "${peerUid}_${myUid}"
        try {
            val auth = if (token != null) "?auth=$token" else ""
            val conn = java.net.URL("$DB_URL/reactions/$room/$msgId.json$auth").openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "PUT"; conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); conn.doOutput = true
            conn.outputStream.use { it.write(JSONObject.quote(emoji).toByteArray(Charsets.UTF_8)) }; conn.responseCode; conn.disconnect()
        } catch (_: Exception) {}
    }
    suspend fun fetchRoomReactions(myUid: String, peerUid: String): Map<String, String> = withContext(Dispatchers.IO) {
        val token = getToken(); if (myUid.isBlank() || peerUid.isBlank()) return@withContext emptyMap()
        val room = if (peerUid.startsWith("group_")) peerUid else if (myUid < peerUid) "${myUid}_${peerUid}" else "${peerUid}_${myUid}"
        try {
            val auth = if (token != null) "?auth=$token" else ""
            val raw = getJson("$DB_URL/reactions/$room.json$auth") ?: return@withContext emptyMap()
            if (raw == "null" || raw.isBlank()) return@withContext emptyMap()
            val obj = JSONObject(raw); val map = mutableMapOf<String, String>()
            obj.keys().forEach { k -> val v = obj.optString(k, ""); if (v.isNotBlank()) map[k] = v }
            map
        } catch (_: Exception) { emptyMap() }
    }
    suspend fun updateUserBioAndBirthday(uid: String, bio: String, birthday: String): Boolean = withContext(Dispatchers.IO) { val t = getToken(); if (uid.isBlank()) return@withContext false; val a = if (t != null) "?auth=$t" else ""; try { val j = JSONObject().put("bio", bio).put("birthday", birthday); val cn = URL("$DB_URL/users/$uid.json$a").openConnection() as HttpURLConnection; cn.requestMethod = "PATCH"; cn.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); cn.doOutput = true; cn.outputStream.use { it.write(j.toString().toByteArray(Charsets.UTF_8)) }; val ok = cn.responseCode in 200..299; cn.disconnect(); ok } catch (_: Exception) { false } }
    suspend fun publishUserPost(uid: String, text: String): Boolean = withContext(Dispatchers.IO) { val t = getToken(); if (uid.isBlank() || text.isBlank()) return@withContext false; val a = if (t != null) "?auth=$t" else ""; val id = "post_${System.currentTimeMillis()}"; try { putJson("$DB_URL/user_posts/$uid/$id.json$a", JSONObject().put("id", id).put("text", text).put("timestamp", System.currentTimeMillis()).toString()) } catch (_: Exception) { false } }
    suspend fun fetchUserPosts(uid: String): List<Pair<String, Long>> = withContext(Dispatchers.IO) { val t = getToken(); if (uid.isBlank()) return@withContext emptyList(); val a = if (t != null) "?auth=$t" else ""; try { val raw = getJson("$DB_URL/user_posts/$uid.json$a") ?: return@withContext emptyList(); if (raw == "null" || raw.isBlank()) return@withContext emptyList(); val o = JSONObject(raw); val l = mutableListOf<Pair<String, Long>>(); o.keys().forEach { k -> o.optJSONObject(k)?.let { l.add(Pair(it.optString("text"), it.optLong("timestamp", 0L))) } }; l.sortedByDescending { it.second } } catch (_: Exception) { emptyList() } }

    private fun getJson(urlStr: String): String? = try { val cn = URL(urlStr).openConnection() as HttpURLConnection; cn.connectTimeout = 6000; cn.readTimeout = 6000; val code = cn.responseCode; val txt = if (code in 200..299) cn.inputStream.bufferedReader().use { it.readText() } else null; cn.disconnect(); txt } catch (_: Exception) { null }
    private fun patchJson(urlStr: String, body: String): Boolean = try { val cn = URL(urlStr).openConnection() as HttpURLConnection; cn.requestMethod = "PATCH"; cn.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); cn.doOutput = true; cn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }; val ok = cn.responseCode in 200..299; cn.disconnect(); ok } catch (_: Exception) { false }; private fun putJson(urlStr: String, body: String): Boolean = try { val cn = URL(urlStr).openConnection() as HttpURLConnection; cn.requestMethod = "PUT"; cn.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); cn.doOutput = true; cn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }; val ok = cn.responseCode in 200..299; cn.disconnect(); ok } catch (_: Exception) { false }
    private fun deleteJson(urlStr: String) { try { val cn = URL(urlStr).openConnection() as HttpURLConnection; cn.requestMethod = "DELETE"; cn.connectTimeout = 5000; cn.readTimeout = 5000; cn.responseCode; cn.disconnect() } catch (_: Exception) {} }
        @Volatile private var usersCacheList: List<CloudUser> = emptyList()
    @Volatile private var usersCacheTs: Long = 0L
    suspend fun fetchAllUsers(force: Boolean = false): List<CloudUser> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && usersCacheList.isNotEmpty() && (now - usersCacheTs) < 60000L) return@withContext usersCacheList; val t = getToken(); val a = if (t != null) "?auth=$t" else ""; try { val raw = getJson("$DB_URL/users.json$a") ?: return@withContext emptyList(); if (raw == "null" || raw.isBlank()) return@withContext emptyList(); val o = JSONObject(raw); val l = mutableListOf<CloudUser>(); o.keys().forEach { k -> o.optJSONObject(k)?.let { u -> l.add(CloudUser(u.optString("uid", k), u.optString("emailHash"), u.optString("name", "Пользователь"), u.optString("username"), u.optLong("lastSeen", 0L), u.optString("avatarBase64", ""), u.optString("bio", ""), u.optString("birthday", ""))) } }; if (l.isNotEmpty()) { usersCacheList = l; usersCacheTs = System.currentTimeMillis() }; l } catch (_: Exception) { usersCacheList } }
    suspend fun fetchUserPresence(query: String): String = withContext(Dispatchers.IO) { val u = fetchAllUsers().find { it.name.equals(query, true) || it.username.equals(query.trimStart('@'), true) }; if (u != null && (System.currentTimeMillis() - u.lastSeen) < 30000L) "в сети" else "был(а) недавно" }
    suspend fun sendCloudMessage(fromUid: String, toUid: String, text: String, senderName: String = "", senderUsername: String = "", receiverName: String = "", receiverUsername: String = ""): Boolean = withContext(Dispatchers.IO) { val t = getToken(); val a = if (t != null) "?auth=$t" else ""; val room = if (fromUid < toUid) "${fromUid}_${toUid}" else "${toUid}_${fromUid}"; val now = System.currentTimeMillis(); val id = "m_${now}_${(100..999).random()}"; try { val j = JSONObject().put("id", id).put("senderUid", fromUid).put("receiverUid", toUid).put("text", text).put("timestamp", now).put("isRead", false); val ok = putJson("$DB_URL/rooms/$room/messages/$id.json$a", j.toString()); if (ok) { val prev = if (text.startsWith("[VOICE")) "Голосовое сообщение" else if (text.startsWith("[IMG_B64:")) "Фотография" else if (text.startsWith("[VID_B64:")) "Видеозапись" else text; putJson("$DB_URL/user_chats/$fromUid/$toUid.json$a", JSONObject().put("peerUid", toUid).put("peerName", receiverName).put("peerUsername", receiverUsername).put("lastMessage", prev).put("timestamp", now).put("unreadCount", 0).put("lastSenderUid", fromUid).toString()); putJson("$DB_URL/user_chats/$toUid/$fromUid.json$a", JSONObject().put("peerUid", fromUid).put("peerName", senderName).put("peerUsername", senderUsername).put("lastMessage", prev).put("timestamp", now).put("unreadCount", 1).put("lastSenderUid", fromUid).toString()) }; ok } catch (_: Exception) { false } }

    suspend fun fetchRoomMessages(myUid: String, peerUid: String): List<CloudMsg> = withContext(Dispatchers.IO) { val t = getToken(); val q = if (t != null) "?auth=$t&orderBy=%22%24key%22&limitToLast=35" else "?orderBy=%22%24key%22&limitToLast=35"; val room = if (peerUid.startsWith("group_")) peerUid else if (myUid < peerUid) "${myUid}_${peerUid}" else "${peerUid}_${myUid}"; try { val raw = getJson("$DB_URL/rooms/$room/messages.json$q") ?: return@withContext emptyList(); if (raw == "null" || raw.isBlank()) return@withContext emptyList(); val o = JSONObject(raw); val l = mutableListOf<CloudMsg>(); o.keys().forEach { k -> o.optJSONObject(k)?.let { m -> l.add(CloudMsg(m.optString("id", k), m.optString("senderUid"), m.optString("receiverUid"), m.optString("text"), m.optLong("timestamp", 0L), m.optBoolean("isRead", false))) } }; l.sortedBy { it.timestamp } } catch (_: Exception) { emptyList() } }
    suspend fun markChatRead(myUid: String, peerUid: String) { markRoomRead(myUid, peerUid); withContext(Dispatchers.IO) { val t = getToken(); val a = if (t != null) "?auth=$t" else ""; try { val cn = URL("$DB_URL/user_chats/$myUid/$peerUid/unreadCount.json$a").openConnection() as HttpURLConnection; cn.requestMethod = "PUT"; cn.setRequestProperty("Content-Type", "application/json"); cn.doOutput = true; cn.outputStream.use { it.write("0".toByteArray()) }; cn.responseCode; cn.disconnect() } catch (_: Exception) {} } }; suspend fun markRoomRead(myUid: String, peerUid: String) = withContext(Dispatchers.IO) { val t = getToken(); val a = if (t != null) "?auth=$t" else ""; val room = if (peerUid.startsWith("group_")) peerUid else if (myUid < peerUid) "${myUid}_${peerUid}" else "${peerUid}_${myUid}"; fetchRoomMessages(myUid, peerUid).filter { it.receiverUid == myUid && !it.isRead }.forEach { m -> try { val cn = URL("$DB_URL/rooms/$room/messages/${m.id}/isRead.json$a").openConnection() as HttpURLConnection; cn.requestMethod = "PUT"; cn.setRequestProperty("Content-Type", "application/json"); cn.doOutput = true; cn.outputStream.use { it.write("true".toByteArray()) }; cn.responseCode; cn.disconnect() } catch (_: Exception) {} } }
        suspend fun createCloudGroup(creatorUid: String, title: String, memberUids: List<String>, avatarB64: String = ""): String = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""; val gid = "group_${System.currentTimeMillis()}"; val all = (memberUids + creatorUid).distinct()
        val gJson = JSONObject().put("id", gid).put("title", title).put("avatarBase64", avatarB64).put("avatarBase64", avatarB64).put("members", org.json.JSONArray(all)).put("timestamp", System.currentTimeMillis())
        putJson("$DB_URL/groups/$gid.json$a", gJson.toString())
        all.forEach { mUid -> putJson("$DB_URL/user_chats/$mUid/$gid.json$a", JSONObject().put("peerUid", gid).put("peerName", title).put("lastMessage", "Группа создана").put("timestamp", System.currentTimeMillis()).put("unreadCount", if (mUid == creatorUid) 0 else 1).toString()) }
        sendCloudMessage(creatorUid, gid, "Группа «$title» создана"); gid
    }
            suspend fun fetchGroupInfo(groupId: String): Triple<String, String, List<String>> = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try {
            val raw = getJson("$DB_URL/groups/$groupId.json$a") ?: return@withContext Triple("Группа", "", emptyList())
            val o = JSONObject(raw); val arr = o.optJSONArray("members")
            val mems = if (arr != null) List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() } else emptyList()
            Triple(o.optString("title", "Группа"), o.optString("avatarBase64", ""), mems)
        } catch (_: Exception) { Triple("Группа", "", emptyList()) }
    }
    suspend fun leaveCloudGroup(uid: String, groupId: String) = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try {
            val info = fetchGroupInfo(groupId); val left = info.third.filterNot { it == uid }
            putJson("$DB_URL/groups/$groupId/members.json$a", org.json.JSONArray(left).toString())
            deleteJson("$DB_URL/user_chats/$uid/$groupId.json$a")
        } catch (_: Exception) {}
    }
    suspend fun fetchGroupTitle(groupId: String): String = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try { val raw = getJson("$DB_URL/groups/$groupId/title.json$a").orEmpty().trim('"'); if (raw == "null" || raw.isBlank()) "Группа" else raw } catch (_: Exception) { "Группа" }
    }
    suspend fun updateAvatarHistoryCloud(uid: String, list: List<String>) = withContext(Dispatchers.IO) {
        val t = getToken(); if (uid.isBlank()) return@withContext; val a = if (t != null) "?auth=$t" else ""
        putJson("$DB_URL/users/$uid/avatarHistory.json$a", org.json.JSONArray(list).toString())
    }
    suspend fun fetchUserChats(myUid: String): List<CloudChatPreview> = withContext(Dispatchers.IO) {
        val users = fetchAllUsers(); val l = mutableListOf<CloudChatPreview>()
        users.forEach { u ->
            val msgs = fetchRoomMessages(myUid, u.uid)
            if (msgs.isNotEmpty()) {
                val last = msgs.last(); val isSelf = u.uid == myUid
                val prev = last.text.let { if (it.startsWith("[VOICE")) "Голосовое сообщение" else if (it.startsWith("[IMG_B64:")) "Фотография" else if (it.startsWith("[VID_B64:")) "Видеозапись" else it }
                val unread = if (isSelf) 0 else msgs.count { it.receiverUid == myUid && !it.isRead }
                l.add(CloudChatPreview(u.uid, if (isSelf) "Избранное" else u.name, u.username, prev, last.timestamp, unread, last.senderUid))
            }
        }
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        val gRaw = getJson("$DB_URL/groups.json$a")
        if (!gRaw.isNullOrBlank() && gRaw != "null") {
            val gObj = JSONObject(gRaw)
            gObj.keys().forEach { gid ->
                val g = gObj.optJSONObject(gid); val mems = g?.optJSONArray("members")
                val isMember = mems != null && (0 until mems.length()).any { mems.optString(it) == myUid }
                if (g != null && isMember) {
                    val msgs = fetchRoomMessages(myUid, gid)
                    val last = msgs.lastOrNull()
                    val prev = last?.text?.let { if (it.startsWith("[VOICE")) "Голосовое сообщение" else if (it.startsWith("[IMG_B64:")) "Фотография" else if (it.startsWith("[VID_B64:")) "Видеозапись" else it } ?: "Группа создана"
                    l.add(CloudChatPreview(gid, g.optString("title", "Группа"), "", prev, last?.timestamp ?: g.optLong("timestamp", 0L), 0, last?.senderUid.orEmpty()))
                }
            }
        }
        l.sortedWith(compareByDescending<CloudChatPreview> { it.peerUid == myUid }.thenByDescending { it.timestamp })
    }
    suspend fun updateAvatarBase64(uid: String, avatarB64: String): Boolean = withContext(Dispatchers.IO) { val t = getToken(); if (uid.isBlank()) return@withContext false; val a = if (t != null) "?auth=$t" else ""; try { val cn = URL("$DB_URL/users/$uid/avatarBase64.json$a").openConnection() as HttpURLConnection; cn.requestMethod = "PUT"; cn.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); cn.doOutput = true; cn.outputStream.use { it.write(JSONObject.quote(avatarB64).toByteArray(Charsets.UTF_8)) }; val ok = cn.responseCode in 200..299; cn.disconnect(); ok } catch (_: Exception) { false } }
    suspend fun publishStory(authorUid: String, authorName: String, imageBase64: String, caption: String, bgIndex: Int = 0): Boolean = withContext(Dispatchers.IO) { val t = getToken(); if (authorUid.isBlank()) return@withContext false; val a = if (t != null) "?auth=$t" else ""; val now = System.currentTimeMillis(); val id = "st_${now}_${(100..999).random()}"; try { putJson("$DB_URL/stories/$id.json$a", JSONObject().put("id", id).put("authorUid", authorUid).put("authorName", authorName.ifBlank { "Пользователь" }).put("imageBase64", imageBase64).put("caption", caption).put("bgIndex", bgIndex).put("timestamp", now).toString()) } catch (_: Exception) { false } }
        suspend fun fetchLatestRelease(): AppReleaseInfo? = withContext(Dispatchers.IO) { val gh = fetchGithubReleases().lastOrNull(); if (gh != null) return@withContext gh;
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try {
            val raw = getJson("$DB_URL/app_release.json$a") ?: return@withContext null
            if (raw == "null" || raw.isBlank()) return@withContext null
            val o = JSONObject(raw)
            AppReleaseInfo(o.optInt("versionCode", 0), o.optString("versionName", ""), o.optString("releaseNotes", ""), o.optString("apkUrl", ""))
        } catch (_: Exception) { null }
    }
                data class ActiveCallSignal(val callId: String, val callerUid: String, val callerName: String, val callerAv: String, val calleeUid: String, val isVideo: Boolean, val status: String, val timestamp: Long)
    suspend fun startCallSignal(callerUid: String, callerName: String, callerAv: String, calleeUid: String, isVideo: Boolean): String = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""; val cid = "call_${System.currentTimeMillis()}"
        val j = JSONObject().put("callId", cid).put("callerUid", callerUid).put("callerName", callerName).put("callerAv", callerAv).put("calleeUid", calleeUid).put("isVideo", isVideo).put("status", "ringing").put("timestamp", System.currentTimeMillis())
        putJson("$DB_URL/calls/$calleeUid.json$a", j.toString()); putJson("$DB_URL/call_state/$cid.json$a", j.toString()); cid
    }
    suspend fun updateCallStatus(cid: String, calleeUid: String, status: String) = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        patchJson("$DB_URL/call_state/$cid.json$a", JSONObject().put("status", status).toString())
        if (status == "ended" || status == "declined") { deleteJson("$DB_URL/calls/$calleeUid.json$a"); deleteJson("$DB_URL/call_audio/$cid.json$a") }
    }
    suspend fun fetchCallStatus(cid: String): String = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try { JSONObject(getJson("$DB_URL/call_state/$cid.json$a") ?: "{}").optString("status", "ended") } catch (_: Exception) { "ended" }
    }
    suspend fun pollIncomingCall(myUid: String): ActiveCallSignal? = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try {
            val raw = getJson("$DB_URL/calls/$myUid.json$a") ?: return@withContext null
            if (raw == "null" || raw.isBlank()) return@withContext null
            val o = JSONObject(raw); val ts = o.optLong("timestamp", 0L)
            if (System.currentTimeMillis() - ts > 45000L) { deleteJson("$DB_URL/calls/$myUid.json$a"); return@withContext null }
            val st = o.optString("status", "")
            if (st == "ringing" || st == "active") ActiveCallSignal(o.optString("callId"), o.optString("callerUid"), o.optString("callerName", "Звонок"), o.optString("callerAv"), myUid, o.optBoolean("isVideo"), st, ts) else null
        } catch (_: Exception) { null }
    }
    suspend fun pushVoiceChunk(cid: String, senderUid: String, b64: String) = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        putJson("$DB_URL/call_audio/$cid/$senderUid.json$a", JSONObject().put("b64", b64).put("ts", System.currentTimeMillis()).toString())
    }
    suspend fun pullVoiceChunk(cid: String, peerUid: String): Pair<String, Long>? = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try { val o = JSONObject(getJson("$DB_URL/call_audio/$cid/$peerUid.json$a") ?: return@withContext null); Pair(o.optString("b64"), o.optLong("ts")) } catch (_: Exception) { null }
    }
        val CREATOR_EMAIL_HASH: String = sha256Email("maksiisokol2000@gmail.com")
    @Volatile var cachedCreatorUid: String = ""
    fun isVerifiedCreator(uid: String, emailHash: String = ""): Boolean {
        if (uid == "messege_official") return true
        if (emailHash.isNotBlank() && emailHash.equals(CREATOR_EMAIL_HASH, ignoreCase = true)) return true
        if (cachedCreatorUid.isNotBlank() && uid == cachedCreatorUid) return true
        val cur = FirebaseAuth.getInstance().currentUser
        if (cur != null && cur.uid == uid && cur.email?.trim()?.equals("maksiisokol2000@gmail.com", ignoreCase = true) == true) return true
        return false
    }
    suspend fun isCreatorAccount(): Boolean = withContext(Dispatchers.IO) {
        val user = FirebaseAuth.getInstance().currentUser ?: return@withContext false
        val uid = user.uid; if (uid.isBlank()) return@withContext false
        val isCreatorEmail = user.email?.trim()?.equals("maksiisokol2000@gmail.com", ignoreCase = true) == true
        if (!isCreatorEmail) return@withContext false
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try {
            val raw = getJson("$DB_URL/app_config/creator_uid.json$a").orEmpty().trim('"')
            cachedCreatorUid = uid; if (raw != uid) putJson("$DB_URL/app_config/creator_uid.json$a", JSONObject.quote(uid))
        } catch (_: Exception) {}
        true
    }
        suspend fun ensureBotChatPreview(myUid: String, previewText: String) = withContext(Dispatchers.IO) {
        if (myUid.isBlank()) return@withContext
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        putJson("$DB_URL/user_chats/$myUid/messege_official.json$a", JSONObject().put("peerUid", "messege_official").put("peerName", "Messege").put("peerUsername", "messege_bot").put("lastMessage", previewText).put("timestamp", System.currentTimeMillis()).put("unreadCount", 1).put("lastSenderUid", "messege_official").toString())
    }
    suspend fun fetchGithubReleases(): List<AppReleaseInfo> = withContext(Dispatchers.IO) {
        try {
            val host = "api." + "github.com"
            val conn = URL("https://$host/repos/maksiisokol2000-pixel/Messege-updates/releases?per_page=10").openConnection() as HttpURLConnection
            conn.connectTimeout = 7000; conn.readTimeout = 7000
            conn.setRequestProperty("User-Agent", "MessegeAndroidApp")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode != 200) return@withContext emptyList()
            val raw = conn.inputStream.bufferedReader().readText()
            val arr = org.json.JSONArray(raw)
            val list = mutableListOf<AppReleaseInfo>()
            for (i in 0 until arr.length()) {
                val rel = arr.optJSONObject(i) ?: continue
                if (rel.optBoolean("draft", false)) continue
                val tag = rel.optString("tag_name").removePrefix("v").trim()
                val body = rel.optString("body").ifBlank { rel.optString("name") }
                val assets = rel.optJSONArray("assets")
                var apkUrl = ""
                if (assets != null && assets.length() > 0) {
                    apkUrl = assets.optJSONObject(0)?.optString("browser_download_url").orEmpty()
                }
                if (apkUrl.isBlank()) apkUrl = com.example.mymesender.util.AppUpdaterHelper.GITHUB_DIRECT_APK
                val numCode = tag.filter { it.isDigit() }.toIntOrNull() ?: (100 + i)
                list.add(AppReleaseInfo(numCode, tag.ifBlank { "1.0" }, body, apkUrl))
            }
            list.reversed()
        } catch (_: Exception) { emptyList() }
    }
    suspend fun fetchBotBroadcasts(): List<CloudMsg> = withContext(Dispatchers.IO) {
        val rels = fetchGithubReleases()
        rels.mapIndexed { idx, r ->
            val card = "[UPDATE_CARD:${r.versionName}|${r.apkUrl}]\nДорогие пользователи! Новое обновление Messege v${r.versionName}\n\n${r.releaseNotes}"
            CloudMsg("gh_rel_${r.versionName}", "messege_official", "all", card, 1700000000000L + idx * 1000L, true)
        }
    }
    suspend fun publishAppRelease(code: Int, name: String, notes: String, url: String): Boolean = withContext(Dispatchers.IO) {
        val t = getToken(); val a = if (t != null) "?auth=$t" else ""
        try { putJson("$DB_URL/app_release.json$a", JSONObject().put("versionCode", code).put("versionName", name).put("releaseNotes", notes).put("apkUrl", url).put("timestamp", System.currentTimeMillis()).toString()) } catch (_: Exception) { false }
    }
    suspend fun fetchActiveStories(): List<CloudStory> = withContext(Dispatchers.IO) { val t = getToken(); val a = if (t != null) "?auth=$t" else ""; try { val raw = getJson("$DB_URL/stories.json$a") ?: return@withContext emptyList(); if (raw == "null" || raw.isBlank()) return@withContext emptyList(); val o = JSONObject(raw); val cutoff = System.currentTimeMillis() - 86400000L; val l = mutableListOf<CloudStory>(); o.keys().forEach { k -> o.optJSONObject(k)?.let { s -> if (s.optLong("timestamp", 0L) < cutoff) deleteJson("$DB_URL/stories/$k.json$a") else l.add(CloudStory(s.optString("id", k), s.optString("authorUid"), s.optString("authorName", "Пользователь"), s.optString("imageBase64"), s.optString("caption"), s.optInt("bgIndex", 0), s.optLong("timestamp", 0L))) } }; l.sortedByDescending { it.timestamp } } catch (_: Exception) { emptyList() } }    suspend fun broadcastToAllUsers(messageText: String, apkUrl: String = "", verCode: Int = 0, verName: String = ""): Int = withContext(Dispatchers.IO) {
        if (!isCreatorAccount()) return@withContext 0
        val users = fetchAllUsers(force = true); var sent = 0
        val vLabel = verName.ifBlank { com.example.mymesender.BuildConfig.VERSION_NAME }
        val fullText = "[UPDATE_CARD:$vLabel|$apkUrl]\n$messageText"
        users.forEach { u ->
            if (u.uid.isNotBlank()) {
                val ok = sendCloudMessage("messege_official", u.uid, fullText, "Messege Bot", "messege_bot", u.name, u.username)
                if (ok) sent++
            }
        }
        sent
    }
}