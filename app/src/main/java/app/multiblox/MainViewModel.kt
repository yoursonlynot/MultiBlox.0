package app.multiblox

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    var items by mutableStateOf(store.load()); private set
    var message by mutableStateOf(store.warning)
    var pictures by mutableIntStateOf(0); private set

    var draft by mutableStateOf<Instance?>(null)
    var opening by mutableStateOf<Instance?>(null)
    var looking by mutableStateOf(setOf<String>()); private set
    fun edit(x: Instance) { message = null; draft = x }

    private fun commit(list: List<Instance>) =
        runCatching { store.save(list); items = list }.onFailure { message = "Save failed: ${it.message}" }.isSuccess

    fun save(x: Instance): Boolean {
        message = problem(x, items)
        if (message != null || !commit(items.filter { it.id != x.id } + x)) return false
        if (x.username.isNotEmpty() && x.userId == 0L) viewModelScope.launch {
            looking = looking + x.id
            withContext(Dispatchers.IO) { runCatching { Roblox.lookup(getApplication(), x.username) } }
                .onSuccess { id ->
                    if (id == null) message = "Roblox has no user named ${x.username}."
                    else { commit(items.map { if (it.id == x.id && it.username == x.username) it.copy(userId = id) else it }); pictures++ }
                }
                .onFailure { message = "Saved. Picture lookup failed; open Edit and save to retry." }
            looking = looking - x.id
        }
        return true
    }

    fun delete(x: Instance) { commit(items.filter { it.id != x.id }) }
    fun used(x: Instance) { commit(items.map { if (it.id == x.id) it.copy(lastUsed = System.currentTimeMillis()) else it }) }

    private val resolver get() = getApplication<Application>().contentResolver

    fun export(uri: Uri) {
        val text = encode(items)
        viewModelScope.launch {
            message = withContext(Dispatchers.IO) {
                runCatching { resolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }
            }.fold({ "Exported." }, { "Export failed: ${it.message}" })
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            val read = withContext(Dispatchers.IO) { runCatching {
                resolver.openInputStream(uri)!!.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val n = input.read(buffer); if (n < 0) break
                        out.write(buffer, 0, n); require(out.size() <= 2_000_000) { "File too large" }
                    }
                    decode(out.toString("UTF-8"))
                }
            } }
            read.onSuccess { incoming ->
                var merged = items
                incoming.forEach { x -> if (merged.none { it.id == x.id } && problem(x, merged) == null) merged = merged + x }
                val added = merged.size - items.size
                if (commit(merged)) message = "Imported $added, skipped ${incoming.size - added}."
            }.onFailure { message = "Import failed: ${it.message}" }
        }
    }
}
