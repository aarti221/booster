package peakride.android.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import peakride.android.BuildConfig
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private data class ReleaseInfo(
    val channel: String,
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val changelog: String
)

@Composable
fun UpdateCenterScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("peakride_update_center", 0) }
    var channel by remember { mutableStateOf(prefs.getString("channel", "stable") ?: "stable") }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var message by remember { mutableStateOf("Choose a channel and check for updates.") }
    var busy by remember { mutableStateOf(false) }
    var updateReady by remember { mutableStateOf(false) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    val installedCode = remember {
        runCatching {
            PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))
        }.getOrDefault(0L)
    }
    val baseUrl = BuildConfig.UPDATE_BASE_URL.trim().trimEnd('/')

    fun checkUpdates() {
        if (baseUrl.isBlank()) {
            message = "Update server is not configured in this build. Set PEAKRIDE_UPDATE_BASE_URL in Gradle properties before publishing."
            return
        }
        busy = true
        message = "Checking $channel channel…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val endpoint = "$baseUrl/$channel.json"
                    require(endpoint.startsWith("https://")) { "Update manifest must use HTTPS." }
                    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 12000
                        readTimeout = 12000
                        requestMethod = "GET"
                        setRequestProperty("Accept", "application/json")
                    }
                    try {
                        check(connection.url.protocol.equals("https", true)) { "Manifest request redirected away from HTTPS." }
                        check(connection.responseCode in 200..299) { "Update server returned HTTP ${connection.responseCode}." }
                        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                        val info = ReleaseInfo(
                            channel = json.getString("channel"),
                            versionCode = json.getLong("versionCode"),
                            versionName = json.getString("versionName"),
                            apkUrl = json.getString("apkUrl"),
                            sha256 = json.getString("sha256").lowercase(),
                            changelog = json.optString("changelog", "No release notes provided.")
                        )
                        require(info.channel.equals(channel, true)) { "Manifest channel does not match selected channel." }
                        require(info.apkUrl.startsWith("https://")) { "APK URL must use HTTPS." }
                        require(info.sha256.matches(Regex("[a-f0-9]{64}"))) { "Manifest SHA-256 is invalid." }
                        info
                    } finally { connection.disconnect() }
                }
            }
            busy = false
            result.onSuccess {
                release = it
                updateReady = it.versionCode > installedCode
                message = if (updateReady) "Update available: ${it.versionName}" else "You're up to date on $channel."
            }.onFailure {
                release = null
                updateReady = false
                message = it.message ?: "Unable to check for updates."
            }
        }
    }

    LaunchedEffect(channel) { checkUpdates() }

    fun downloadAndInstall(info: ReleaseInfo) {
        busy = true
        message = "Downloading and verifying ${info.versionName}…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 30000
                        instanceFollowRedirects = true
                    }
                    val targetDir = File(context.cacheDir, "verified-updates").apply { mkdirs() }
                    val target = File(targetDir, "peakride-${info.channel}-${info.versionCode}.apk")
                    try {
                        check(connection.url.protocol.equals("https", true)) { "APK download redirected away from HTTPS." }
                        check(connection.responseCode in 200..299) { "Download failed: HTTP ${connection.responseCode}." }
                        val digest = MessageDigest.getInstance("SHA-256")
                        connection.inputStream.use { input ->
                            target.outputStream().buffered().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var total = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    require(total <= 300L * 1024L * 1024L) { "APK exceeds 300 MB safety limit." }
                                    digest.update(buffer, 0, count)
                                    output.write(buffer, 0, count)
                                }
                            }
                        }
                        val actual = digest.digest().joinToString("") { "%02x".format(it) }
                        check(actual == info.sha256) { "SHA-256 verification failed. APK was not installed." }
                        target
                    } finally { connection.disconnect() }
                }
            }
            busy = false
            result.onSuccess { file ->
                downloadedApk = file
                message = "Download verified. Android installation confirmation is required."
                launchInstaller(context, file)
            }.onFailure {
                message = it.message ?: "Download failed."
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PeakGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            spec = GlassSpec(depth = GlassDepth.HOLOGRAPHIC, glow = 0.30f, cornerRadius = 22f),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NEXUS UPDATE CENTER", color = PeakTokens.Color.TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                Spacer(Modifier.height(6.dp))
                Text("Installed build · ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = PeakTokens.Color.TextSecondary, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))
                Text("RELEASE CHANNEL", color = PeakTokens.Color.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("stable", "beta", "dev").forEach { item ->
                        if (channel == item) Button(onClick = {}, modifier = Modifier.weight(1f), enabled = false) { Text(item.uppercase()) }
                        else OutlinedButton(onClick = { channel = item; prefs.edit().putString("channel", item).apply(); release = null; updateReady = false }, modifier = Modifier.weight(1f)) { Text(item.uppercase()) }
                    }
                }
            }
        }
        GlassSection(title = "Release status", subtitle = "Signed release metadata and verified APK delivery") {
            Text(message, color = PeakTokens.Color.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
            if (busy) { Spacer(Modifier.height(8.dp)); CircularProgressIndicator() }
            release?.let { info ->
                Spacer(Modifier.height(10.dp))
                Text("${info.versionName} · build ${info.versionCode}", color = PeakTokens.Color.TextPrimary, fontWeight = FontWeight.Bold)
                Text(info.changelog, color = PeakTokens.Color.TextSecondary, fontSize = 11.sp, lineHeight = 17.sp)
                Text("SHA-256: ${info.sha256}", color = PeakTokens.Color.TextMuted, fontSize = 9.sp)
                if (updateReady) {
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { downloadAndInstall(info) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("DOWNLOAD & VERIFY UPDATE") }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { checkUpdates() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("CHECK FOR UPDATES") }
            downloadedApk?.let { apk ->
                OutlinedButton(onClick = { launchInstaller(context, apk) }, modifier = Modifier.fillMaxWidth()) { Text("OPEN VERIFIED APK INSTALLER") }
            }
        }
        GlassSection(title = "Publisher setup", subtitle = "Configure once, then publish releases from your repository") {
            Text(
                "Set PEAKRIDE_UPDATE_BASE_URL in Gradle properties to an HTTPS folder containing stable.json, beta.json and dev.json. Upload each signed APK and matching SHA-256 manifest. The app checks the selected channel.",
                color = PeakTokens.Color.TextSecondary, fontSize = 11.sp, lineHeight = 17.sp
            )
            Text("Android always asks the user to confirm installation. Updates must be signed with the same signing key as the installed app.", color = PeakTokens.Color.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
        }
    }
}

private fun launchInstaller(context: android.content.Context, apk: File) {
    if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
        val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(settings)
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
