package app.multiblox

import android.app.ActivityManager
import android.os.Debug
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*

private data class Stats(val used: Long, val total: Long, val low: Boolean, val own: Long, val free: Long)

private fun gb(bytes: Long) = "%.1f GB".format(bytes / 1_073_741_824.0)

/** Figures for the device this app runs on. Refreshes only while the screen is visible. */
@Composable
fun DeviceStats() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val stats by produceState<Stats?>(null, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = withContext(Dispatchers.IO) {
                    val info = ActivityManager.MemoryInfo()
                    context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
                    Stats(info.totalMem - info.availMem, info.totalMem, info.lowMemory,
                        Debug.getPss() / 1024, StatFs(Environment.getDataDirectory().path).availableBytes)
                }
                delay(3000)
            }
        }
    }
    stats?.let { s ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("This device: RAM ${gb(s.used)} of ${gb(s.total)} in use")
                LinearProgressIndicator({ s.used.toFloat() / s.total }, Modifier.fillMaxWidth())
                Text("MultiBlox ${s.own} MB, storage free ${gb(s.free)}", style = MaterialTheme.typography.bodySmall)
                if (s.low) Text("Android reports low memory.", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
