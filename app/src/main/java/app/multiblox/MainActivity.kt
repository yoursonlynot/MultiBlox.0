package app.multiblox

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFFFFB020), secondary = Color(0xFF3DD6C4),
                background = Color(0xFF12141C), surface = Color(0xFF1C2030))
                else lightColorScheme(primary = Color(0xFF855300), secondary = Color(0xFF00695C))
            MaterialTheme(colors) { App() }
        }
    }

    private fun open(pkg: String, vm: MainViewModel): Boolean {
        val ok = runCatching { startActivity(packageManager.getLaunchIntentForPackage(pkg)!!) }.isSuccess
        if (!ok) vm.message = "Could not open $pkg. Check that it is installed."
        return ok
    }

    @Composable
    private fun App(vm: MainViewModel = viewModel()) {
        var query by rememberSaveable { mutableStateOf("") }
        var group by rememberSaveable { mutableStateOf<String?>(null) }
        var recent by rememberSaveable { mutableStateOf(false) }
        var clicker by rememberSaveable { mutableStateOf(false) }
        val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let(vm::export) }
        val import = rememberLauncherForActivityResult(OpenDocument()) { it?.let(vm::import) }
        val groups = vm.items.map { it.group }.filter { it.isNotBlank() }.distinct().sorted()
        val active = group.takeIf { it in groups }
        val shown = remember(vm.items, query, active, recent) { visible(vm.items, query, active, recent) }

        Scaffold(floatingActionButton = {
            ExtendedFloatingActionButton({ vm.edit(Instance(UUID.randomUUID().toString(), "")) }) { Text("Add instance") }
        }) { pad ->
            LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("MultiBlox", style = MaterialTheme.typography.headlineMedium)
                    Text("${vm.items.size} instances. Connection status cannot be checked from this app.")
                    vm.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                    Row {
                        TextButton({ export.launch("multiblox.json") }) { Text("Export") }
                        TextButton({ import.launch(arrayOf("*/*")) }) { Text("Import") }
                        TextButton({ clicker = true }) { Text("Auto clicker") }
                    }
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search") }, singleLine = true)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(recent, { recent = !recent }, { Text("Recent first") })
                        groups.forEach { g -> FilterChip(active == g, { group = if (active == g) null else g }, { Text(g) }) }
                    }
                }
                if (shown.isEmpty()) item {
                    Text(if (vm.items.isEmpty()) "No instances yet. Tap Add instance to start." else "Nothing matches your search or group.")
                }
                item { DeviceStats() }
                items(shown, key = { it.id }) { x ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp)) {
                            Avatar(x.userId, vm.pictures)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text((if (x.favorite) "★ " else "") + x.name, style = MaterialTheme.typography.titleMedium)
                                Text(listOf(x.device, x.username, x.group).filter { it.isNotBlank() }.joinToString(", "))
                                expiryText(x.expires, java.time.LocalDate.now())?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
                                if (x.notes.isNotBlank()) Text(x.notes, style = MaterialTheme.typography.bodySmall)
                                if (x.lastUsed > 0) Text("Opened ${android.text.format.DateUtils.getRelativeTimeSpanString(x.lastUsed)}",
                                    style = MaterialTheme.typography.bodySmall)
                                if (x.id in vm.looking) LinearProgressIndicator()
                                Row {
                                    Button({ vm.opening = x }) { Text("Open") }
                                    TextButton({ vm.edit(x) }) { Text("Edit") }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Redfinger offers no verified way to target one device, so the person confirms which to pick.
        vm.opening?.let { x ->
            AlertDialog(onDismissRequest = { vm.opening = null },
                title = { Text("Pick ${x.device.ifBlank { x.name }}") },
                text = { Text("In Redfinger, select this device, then open Roblox inside it. If MultiBlox is already inside that device, open Roblox here.") },
                confirmButton = { TextButton({ if (open("com.redfinger.global", vm)) vm.used(x); vm.opening = null }) { Text("Open Redfinger") } },
                dismissButton = { TextButton({ if (open("com.roblox.client", vm)) vm.used(x); vm.opening = null }) { Text("Open Roblox here") } })
        }
        if (clicker) AlertDialog(onDismissRequest = { clicker = false },
            title = { Text("Auto clicker") },
            text = { Text("1. Tap Open settings and turn on MultiBlox auto clicker.\n2. If Android blocks it, open this app's App info, use the menu to allow restricted settings, then retry.\n3. Open Roblox or Redfinger. Drag the yellow ring to the spot, then press Start.\n\nIt stops when you leave that app. Roblox may act against automated input.") },
            confirmButton = { TextButton({
                runCatching { startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    .onFailure { vm.message = "Accessibility settings are not available here." }
                clicker = false
            }) { Text("Open settings") } },
            dismissButton = { TextButton({ clicker = false }) { Text("Close") } })
        vm.draft?.let { Editor(it, vm) { vm.draft = null } }
    }

    @Composable
    private fun Avatar(id: Long, version: Int) {
        val image by produceState<ImageBitmap?>(null, id, version) {
            value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(File(filesDir, "$id.png").path)?.asImageBitmap() }
        }
        Box(Modifier.size(56.dp)) { image?.let { Image(it, null, Modifier.fillMaxSize()) } }
    }

    @Composable
    private fun Editor(x: Instance, vm: MainViewModel, close: () -> Unit) {
        var confirm by remember { mutableStateOf(false) }
        @Composable fun field(label: String, value: String, max: Int, set: (String) -> Unit) =
            OutlinedTextField(value, { set(it.take(max)) }, label = { Text(label) }, singleLine = max < 100)
        AlertDialog(onDismissRequest = close,
            title = { Text("Instance") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    vm.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                    field("Name", x.name, 40) { vm.draft = x.copy(name = it) }
                    field("Redfinger device name or number", x.device, 40) { vm.draft = x.copy(device = it) }
                    field("Roblox username", x.username, 20) { vm.draft = x.copy(username = it, userId = 0) }
                    field("Expiry date (YYYY-MM-DD)", x.expires, 10) { vm.draft = x.copy(expires = it.trim()) }
                    field("Group", x.group, 30) { vm.draft = x.copy(group = it) }
                    field("Notes", x.notes, 200) { vm.draft = x.copy(notes = it) }
                    FilterChip(x.favorite, { vm.draft = x.copy(favorite = !x.favorite) }, { Text("Favorite") })
                    if (vm.items.any { it.id == x.id }) TextButton({ if (confirm) { vm.delete(x); close() } else confirm = true }) {
                        Text(if (confirm) "Tap again to delete" else "Delete instance")
                    }
                }
            },
            confirmButton = { TextButton({
                if (vm.save(x.copy(name = x.name.trim(), device = x.device.trim(), username = x.username.trim(), group = x.group.trim()))) close()
            }) { Text("Save") } },
            dismissButton = { TextButton(close) { Text("Cancel") } })
    }
}
