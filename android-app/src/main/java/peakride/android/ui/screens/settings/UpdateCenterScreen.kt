package peakride.android.ui.screens.settings

import android.content.Context
import peakride.android.BuildConfig
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private data class ReleaseInfo(val versionCode: Int, val versionName: String, val apkUrl: String, val sha256: String, val changelog: String)

@Composable
fun UpdateCenterScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var channel by remember { mutableStateOf("stable") }
    var status by remember { mutableStateOf("Ready to check the selected release channel") }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun checkUpdates() {
        if (busy) return
        busy = true
        status = "Checking $channel channel…"
        scope.launch {
            val result = withContext(Dispatchers.IO) { fetchRelease(channel) }
            release = result.getOrNull()
            status = when {
                result.isFailure -> "Update check failed: ${result.exceptionOrNull()?.message ?: "network error"}"
                release == null -> "No release metadata returned"
                release!!.versionCode <= BuildConfig.VERSION_CODE -> "PeakRide is up to date on $channel"
                else -> "Update available: ${release!!.versionName}"
            }
            busy = false
        }
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("NEXUS UPDATE CENTER", style = MaterialTheme.typography.headlineSmall)
        Text("Installed: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        Text("Choose a release channel")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("stable", "beta", "dev").forEach { item ->
                FilterChip(selected = channel == item, onClick = { channel = item; release = null }, label = { Text(item.uppercase()) })
            }
        }
        Button(onClick = { checkUpdates() }, enabled = !busy) { Text(if (busy) "CHECKING…" else "CHECK FOR UPDATES") }
        Text(status, style = MaterialTheme.typography.bodyMedium)
        release?.let { info ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PeakRide ${info.versionName}", style = MaterialTheme.typography.titleLarge)
                    Text("Build ${info.versionCode}")
                    Text(info.changelog)
                    Button(onClick = {
                        if (!info.apkUrl.startsWith("https://")) {
                            status = "Blocked: release URL must use HTTPS"
                        } else {
                            busy = true
                            status = "Downloading and verifying package…"
                            scope.launch {
                                val fileResult = withContext(Dispatchers.IO) { downloadAndVerify(context, info) }
                                busy = false
                                val file = fileResult.getOrNull()
                                if (file == null) {
                                    status = "Download/verification failed: ${fileResult.exceptionOrNull()?.message ?: "unknown error"}"
                                } else if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                                    status = "Allow PeakRide to install unknown apps, then tap INSTALL UPDATE again"
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } else {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
                                    val install = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(install)
                                    status = "Package verified. Android installation confirmation opened."
                                }
                            }
                        }
                    }, enabled = !busy) { Text("DOWNLOAD & INSTALL UPDATE") }
                }
            }
        }
        Text("Updates are downloaded only over HTTPS and checked against the published SHA-256. Android still requires the user to confirm installation. The app never silently installs an APK.", style = MaterialTheme.typography.bodySmall)
    }
}

private fun fetchRelease(channel: String): Result<ReleaseInfo> = runCatching {
    require(channel in setOf("stable", "beta", "dev"))
    val base = BuildConfig.UPDATE_BASE_URL.trimEnd('/')
    require(base.startsWith("https://") && !base.contains("YOUR-DOMAIN")) { "Configure PEAKRIDE_UPDATE_BASE_URL in gradle.properties" }
    val connection = (URL("$base/$channel.json").openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000; readTimeout = 8000; requestMethod = "GET"
    }
    try {
        require(connection.responseCode in 200..299) { "Update server returned HTTP ${connection.responseCode}" }
        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        ReleaseInfo(json.getInt("versionCode"), json.getString("versionName"), json.getString("apkUrl"), json.getString("sha256"), json.optString("changelog", "No release notes"))
    } finally { connection.disconnect() }
}

private fun downloadAndVerify(context: Context, release: ReleaseInfo): Result<File> = runCatching {
    require(release.sha256.matches(Regex("[A-Fa-f0-9]{64}"))) { "Invalid SHA-256 in release manifest" }
    val connection = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000 }
    val target = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "peakride-update-${release.versionCode}.apk")
    try {
        require(connection.responseCode in 200..299) { "APK download returned HTTP ${connection.responseCode}" }
        connection.inputStream.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
    } finally { connection.disconnect() }
    val digest = MessageDigest.getInstance("SHA-256").digest(target.readBytes()).joinToString("") { "%02x".format(it) }
    require(digest.equals(release.sha256, ignoreCase = true)) { "SHA-256 mismatch; package rejected" }
    target
}
