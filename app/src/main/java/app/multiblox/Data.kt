package app.multiblox

import android.content.Context
import android.util.AtomicFile
import org.json.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

fun encode(list: List<Instance>) = JSONArray(list.map {
    JSONObject().put("k", it.id).put("name", it.name).put("d", it.device).put("u", it.username)
        .put("id", it.userId).put("g", it.group).put("notes", it.notes).put("f", it.favorite).put("t", it.lastUsed).put("x", it.expires)
}).toString()

/** Throws on malformed input. Also reads files from version 1. */
fun decode(text: String): List<Instance> {
    val a = JSONArray(text)
    require(a.length() <= 2000) { "Too many entries" }
    return List(a.length()) { i -> a.getJSONObject(i).run {
        val user = optString("u").take(20)
        Instance(optString("k").ifBlank { UUID.randomUUID().toString() },
            optString("name").ifBlank { optString("n").ifBlank { user } }.take(40), optString("d").take(40), user,
            optLong("id").coerceAtLeast(0), optString("g").take(30), optString("notes", optString("l")).take(200),
            optBoolean("f"), optLong("t"), optString("x").take(10))
    } }.distinctBy { it.id }
}

class Store(context: Context) {
    private val raw = File(context.filesDir, "accounts.json")
    private val file = AtomicFile(raw)
    var warning: String? = null

    fun load(): List<Instance> = try { decode(String(file.readFully())) }
        catch (e: java.io.FileNotFoundException) { emptyList() }
        catch (e: Exception) {
            runCatching { raw.copyTo(File(raw.path + ".corrupt"), overwrite = true) }
            warning = "Saved data was damaged. A copy was kept."
            emptyList()
        }

    fun save(list: List<Instance>) {
        val out = file.startWrite()
        try { out.write(encode(list).toByteArray()); file.finishWrite(out) }
        catch (e: Exception) { file.failWrite(out); throw e }
    }
}

// Public, unauthenticated Roblox endpoints. No cookies or tokens.
object Roblox {
    private fun get(url: String, body: String? = null): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        try {
            if (body != null) {
                c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            check(c.responseCode != 429) { "Roblox is rate limiting. Try again later." }
            return c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }

    /** Returns the user ID (null if no such user) and caches the picture. */
    fun lookup(context: Context, name: String): Long? {
        val body = JSONObject().put("usernames", JSONArray().put(name)).put("excludeBannedUsers", false)
        val data = JSONObject(String(get("https://users.roblox.com/v1/usernames/users", body.toString()))).getJSONArray("data")
        if (data.length() == 0) return null
        val id = data.getJSONObject(0).getLong("id")
        val picture = File(context.filesDir, "$id.png")
        if (!picture.exists()) runCatching {
            val json = String(get("https://thumbnails.roblox.com/v1/users/avatar-headshot?userIds=$id&size=150x150&format=Png&isCircular=false"))
            val part = File(picture.path + ".part")
            part.writeBytes(get(JSONObject(json).getJSONArray("data").getJSONObject(0).getString("imageUrl")))
            check(part.renameTo(picture))
        }
        return id
    }
}
