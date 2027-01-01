package com.ded4minside.songlinker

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.data.SongLinkCodec
import com.ded4minside.songlinker.domain.SongLinkRepository
import com.ded4minside.songlinker.spotify.auth.SpotifyClientSettingsStorage
import com.ded4minside.songlinker.spotify.auth.SpotifyAuthorizationLauncher
import com.ded4minside.songlinker.spotify.auth.SpotifyOAuth
import com.ded4minside.songlinker.spotify.auth.SpotifyOAuthCallback
import com.ded4minside.songlinker.spotify.auth.SpotifyCallbackResult
import com.ded4minside.songlinker.spotify.auth.SpotifyTokenClient
import com.ded4minside.songlinker.spotify.auth.SpotifyCatalogClient
import com.ded4minside.songlinker.spotify.SpotifyAutomationEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class AppTab(val label: String) {
    HOME("Home"),
    LINKS("Links"),
    SETTINGS("Settings")
}

private enum class AppTheme(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

private data class AppPalette(
    val sage: Color,
    val ink: Color,
    val mutedInk: Color,
    val canvas: Color,
    val card: Color,
    val warningBackground: Color,
    val warningInk: Color
)

private val LightPalette = AppPalette(
    sage = Color(0xFF718879),
    ink = Color(0xFF26312D),
    mutedInk = Color(0xFF758078),
    canvas = Color(0xFFF6F5F0),
    card = Color(0xFFFFFFFF),
    warningBackground = Color(0xFFF3EBDD),
    warningInk = Color(0xFF735A37)
)

private val DarkPalette = AppPalette(
    sage = Color(0xFF9AB5A2),
    ink = Color(0xFFE8EEE9),
    mutedInk = Color(0xFFA3ADA6),
    canvas = Color(0xFF171D1A),
    card = Color(0xFF242D28),
    warningBackground = Color(0xFF3A3327),
    warningInk = Color(0xFFE0C99E)
)

private val LocalPalette = staticCompositionLocalOf { LightPalette }
internal val Sage: Color @Composable get() = LocalPalette.current.sage
internal val Ink: Color @Composable get() = LocalPalette.current.ink
internal val MutedInk: Color @Composable get() = LocalPalette.current.mutedInk
internal val Canvas: Color @Composable get() = LocalPalette.current.canvas
internal val Card: Color @Composable get() = LocalPalette.current.card
private val WarningBackground: Color @Composable get() = LocalPalette.current.warningBackground
internal val WarningInk: Color @Composable get() = LocalPalette.current.warningInk

@Composable
fun App(repository: SongLinkRepository, spotifySettings: SpotifyClientSettingsStorage, authLauncher: SpotifyAuthorizationLauncher, callbackUri: String? = null, nowMillis: () -> Long, monitoringController: MonitoringController? = null, backupController: BackupController? = null, startupController: StartupController? = null) {
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var selectedTheme by remember { mutableStateOf(AppTheme.SYSTEM) }
    var pollingIntervalSeconds by remember { mutableStateOf(5) }
    var launchAtStartup by remember { mutableStateOf(false) }
    var startAtBoot by remember { mutableStateOf(false) }
    val darkTheme = when (selectedTheme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }
    val palette = if (darkTheme) DarkPalette else LightPalette
    var links by remember { mutableStateOf<List<SongLink>>(emptyList()) }
    var storageMessage by remember { mutableStateOf<String?>(null) }
    var spotifyClientId by remember { mutableStateOf("") }
    var settingsMessage by remember { mutableStateOf<String?>(null) }
    var spotifyConnected by remember { mutableStateOf(false) }
    var isMonitoring by remember { mutableStateOf(false) }
    var automationMessage by remember { mutableStateOf("Monitoring is stopped.") }
    var monitoringJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val automationEngine = remember(repository, spotifySettings) { SpotifyAutomationEngine(repository, spotifySettings, nowMillis) }
    DisposableEffect(Unit) { onDispose { monitoringJob?.cancel() } }

    LaunchedEffect(startupController) {
        launchAtStartup = runCatching { startupController?.isEnabled() == true }.getOrDefault(false)
    }

    LaunchedEffect(monitoringController) {
        if (monitoringController == null) return@LaunchedEffect
        startAtBoot = monitoringController.startAtBootEnabled
        while (true) {
            val running = monitoringController.isRunning
            if (running != isMonitoring) {
                isMonitoring = running
                automationMessage = if (running) {
                    "Background monitoring is running."
                } else {
                    "Monitoring is stopped."
                }
            }
            if (running) {
                monitoringController.statusMessage?.let { automationMessage = it }
            }
            delay(1_000L)
        }
    }

    LaunchedEffect(spotifySettings) {
        runCatching {
            spotifyClientId = spotifySettings.readClientId().orEmpty()
            runCatching { spotifySettings.readTheme() }.getOrNull()?.let { savedTheme ->
                AppTheme.entries.firstOrNull { it.name == savedTheme }?.let { selectedTheme = it }
            }
            pollingIntervalSeconds = (runCatching { spotifySettings.readPollingIntervalSeconds() }.getOrNull() ?: 5).coerceIn(5, 30)
            val tokens = spotifySettings.readTokens()
            if (tokens != null) {
                if (tokens.isExpired(nowMillis())) {
                    val refreshed = SpotifyTokenClient.refresh(spotifyClientId, tokens.refreshToken, nowMillis())
                    spotifySettings.saveTokens(refreshed)
                }
                spotifyConnected = true
            }
        }.onFailure { settingsMessage = "Could not restore Spotify connection. Reconnect from Settings if needed." }
    }

    LaunchedEffect(callbackUri) {
        val uri = callbackUri ?: return@LaunchedEffect
        when (val result = SpotifyOAuthCallback.handle(uri, spotifySettings, nowMillis())) {
            SpotifyCallbackResult.Connected -> {
                spotifyConnected = true
                settingsMessage = "Spotify connected successfully."
            }
            is SpotifyCallbackResult.Failed -> settingsMessage = result.message
        }
    }

    LaunchedEffect(repository) {
        runCatching { repository.getAll() }
            .onSuccess { links = it }
            .onFailure { storageMessage = "Could not load saved links: ${it.message ?: "unknown error"}" }
    }

    CompositionLocalProvider(LocalPalette provides palette) {
    Box(modifier = Modifier.fillMaxSize().background(Canvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Header()

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    AppTab.HOME -> HomeScreen(
                        savedLinkCount = links.size,
                        spotifyConnected = spotifyConnected,
                        isMonitoring = isMonitoring,
                        pollingIntervalSeconds = pollingIntervalSeconds,
                        automationMessage = automationMessage,
                        onStartMonitoring = {
                            if (!spotifyConnected) {
                                automationMessage = "Connect Spotify in Settings before starting monitoring."
                            } else if (!isMonitoring) {
                                if (monitoringController != null) {
                                    runCatching { monitoringController.start() }
                                        .onSuccess {
                                            isMonitoring = true
                                            automationMessage = "Background monitoring started. You can stop it from the app."
                                        }
                                        .onFailure {
                                            automationMessage = it.message ?: "Could not start background monitoring."
                                        }
                                } else {
                                    isMonitoring = true
                                    automationMessage = "Connecting to Spotify playback…"
                                    monitoringJob = scope.launch {
                                        while (isActive) {
                                            automationMessage = try {
                                                automationEngine.pollOnce().statusMessage
                                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                "Connection issue · retrying in 5 seconds."
                                            }
                                            delay(pollingIntervalSeconds * 1_000L)
                                        }
                                    }
                                }
                            }
                        },
                        onStopMonitoring = {
                            monitoringController?.stop()
                            monitoringJob?.cancel()
                            monitoringJob = null
                            isMonitoring = false
                            automationMessage = "Monitoring is stopped."
                        }
                    )
                    AppTab.LINKS -> LinksManagerScreen(
                        links = links,
                        onSave = { link ->
                            scope.launch {
                                runCatching { repository.upsert(link); repository.getAll() }
                                    .onSuccess { links = it; storageMessage = null }
                                    .onFailure { storageMessage = "Could not save link: ${it.message ?: "unknown error"}" }
                            }
                        },
                        onDelete = { id ->
                            scope.launch {
                                runCatching { repository.delete(id); repository.getAll() }
                                    .onSuccess { links = it; storageMessage = null }
                                    .onFailure { storageMessage = "Could not delete link: ${it.message ?: "unknown error"}" }
                            }
                        },
                        onMove = { id, offset ->
                            scope.launch {
                                runCatching { repository.move(id, offset); repository.getAll() }
                                    .onSuccess { links = it; storageMessage = null }
                                    .onFailure { storageMessage = "Could not move link: ${it.message ?: "unknown error"}" }
                            }
                        },
                        onToggle = { link ->
                            scope.launch {
                                runCatching {
                                    repository.upsert(link.copy(enabled = !link.enabled, updatedAtEpochMillis = nowMillis()))
                                    repository.getAll()
                                }.onSuccess { links = it }
                                    .onFailure { storageMessage = "Could not update link: ${it.message ?: "unknown error"}" }
                            }
                        },
                        nowMillis = nowMillis,
                        spotifyConnected = spotifyConnected,
                        onSearchTracks = { query ->
                            val stored = spotifySettings.readTokens()
                                ?: error("Connect Spotify in Settings before searching.")
                            val valid = if (stored.isExpired(nowMillis())) {
                                SpotifyTokenClient.refresh(spotifyClientId, stored.refreshToken, nowMillis())
                                    .also { spotifySettings.saveTokens(it) }
                            } else stored
                            SpotifyCatalogClient.searchTracks(valid.accessToken, query)
                        }
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        theme = selectedTheme,
                        onThemeChange = { theme ->
                            selectedTheme = theme
                            scope.launch {
                                runCatching { spotifySettings.writeTheme(theme.name) }
                                    .onFailure { settingsMessage = "Could not save appearance preference." }
                            }
                        },
                        pollingIntervalSeconds = pollingIntervalSeconds,
                        onPollingIntervalChange = { seconds ->
                            pollingIntervalSeconds = seconds
                            scope.launch {
                                runCatching { spotifySettings.writePollingIntervalSeconds(seconds) }
                                    .onFailure { settingsMessage = "Could not save monitoring interval." }
                            }
                        },
                        bootStartAvailable = monitoringController?.supportsBootStart == true,
                        startAtBoot = startAtBoot,
                        onStartAtBootChange = { enabled ->
                            runCatching { monitoringController?.setStartAtBootEnabled(enabled) }
                                .onSuccess { startAtBoot = enabled }
                                .onFailure { settingsMessage = "Could not save the Android startup preference." }
                        },
                        backupAvailable = backupController != null,
                        startupAvailable = startupController?.isAvailable == true,
                        launchAtStartup = launchAtStartup,
                        onLaunchAtStartupChange = { enabled ->
                            val previous = launchAtStartup
                            launchAtStartup = enabled
                            runCatching { startupController?.setEnabled(enabled) }
                                .onFailure {
                                    launchAtStartup = previous
                                    settingsMessage = it.message ?: "Could not update Windows startup setting."
                                }
                                .onSuccess {
                                    settingsMessage = if (enabled) "Song Linker will launch when you sign in to Windows." else "Song Linker will no longer launch at sign-in."
                                }
                        },
                        onExportBackup = {
                            if (backupController == null) {
                                settingsMessage = "Backup file access is unavailable on this platform."
                            } else {
                                scope.launch {
                                    runCatching { SongLinkCodec.encode(repository.getAll()) }
                                        .onSuccess { encoded ->
                                            backupController.exportBackup(encoded) { result ->
                                                settingsMessage = result.fold(
                                                    onSuccess = { "Song links exported successfully." },
                                                    onFailure = { it.message ?: "Could not export backup." }
                                                )
                                            }
                                        }
                                        .onFailure { settingsMessage = it.message ?: "Could not prepare backup." }
                                }
                            }
                        },
                        onImportBackup = {
                            backupController?.importBackup { result ->
                                scope.launch {
                                    result.fold(
                                        onSuccess = { encoded ->
                                            runCatching {
                                                val restoredLinks = SongLinkCodec.decode(encoded)
                                                repository.replaceAll(restoredLinks)
                                                repository.getAll()
                                            }.onSuccess { restored ->
                                                links = restored
                                                storageMessage = null
                                                settingsMessage = "Backup restored. ${restored.size} song links imported."
                                            }.onFailure {
                                                settingsMessage = it.message ?: "Backup file is invalid."
                                            }
                                        },
                                        onFailure = { settingsMessage = it.message ?: "Could not import backup." }
                                    )
                                }
                            }
                        },
                        clientId = spotifyClientId,
                        message = settingsMessage,
                        connected = spotifyConnected,
                        onDisconnect = {
                            monitoringController?.stop()
                            monitoringJob?.cancel()
                            monitoringJob = null
                            isMonitoring = false
                            automationMessage = "Monitoring stopped because Spotify was disconnected."
                            scope.launch {
                                spotifySettings.clearTokens()
                                spotifyConnected = false
                                settingsMessage = "Spotify disconnected on this device."
                            }
                        },
                        onClientIdChange = { spotifyClientId = it },
                        onSaveClientId = {
                            scope.launch {
                                runCatching { spotifySettings.writeClientId(spotifyClientId.trim()) }
                                    .onSuccess { settingsMessage = "Client ID saved on this device." }
                                    .onFailure { settingsMessage = "Could not save Spotify settings." }
                            }
                        },
                        onConnectSpotify = {
                            scope.launch {
                                runCatching {
                                    val id = spotifyClientId.trim()
                                    require(id.isNotEmpty()) { "Enter your Spotify Client ID first." }
                                    spotifySettings.writeClientId(id)
                                    val pkce = SpotifyOAuth.createPkceChallenge()
                                    spotifySettings.savePendingAuthorization(pkce.state, pkce.verifier)
                                    authLauncher.openAuthorizationUrl(SpotifyOAuth.authorizationUrl(id, pkce))
                                }.onSuccess { settingsMessage = "Spotify sign-in opened in your browser. Complete approval there." }
                                    .onFailure { settingsMessage = it.message ?: "Could not start Spotify sign-in." }
                            }
                        }
                    )
                }
            }

            storageMessage?.let {
                Text(it, color = WarningInk, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp))
            }

            BottomNavigation(
                selected = selectedTab,
                onSelect = { selectedTab = it }
            )
        }
    }
    }
}

@Composable
private fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Ink,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            letterSpacing = letterSpacing,
            lineHeight = lineHeight,
            textAlign = textAlign ?: TextAlign.Start
        )
    )
}

@Composable
private fun Header() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "SONG LINKER",
                color = Sage,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Make the next song yours.",
                color = Ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            text = "♫",
            color = Sage,
            fontSize = 28.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun HomeScreen(
    savedLinkCount: Int,
    spotifyConnected: Boolean,
    isMonitoring: Boolean,
    pollingIntervalSeconds: Int,
    automationMessage: String,
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PremiumWarning()
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(Card, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Text("AUTOMATION", color = MutedInk, fontSize = 11.sp, letterSpacing = 1.5.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(if (spotifyConnected) "Spotify connected" else "Not connected", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                if (spotifyConnected) "Your Spotify account is connected. Start monitoring to check playback and add enabled follow-up tracks to your queue." else "Connect your Spotify account to prepare Song Linker. Add your Spotify Client ID in Settings to begin.",
                color = MutedInk,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                if (isMonitoring) "Monitoring is active · Checks every $pollingIntervalSeconds seconds" else if (spotifyConnected) "Account ready · Monitoring stopped" else "Set up Spotify in Settings",
                color = Sage,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(savedLinkCount.toString(), "Saved links", Modifier.weight(1f))
            StatCard(if (isMonitoring) "ON" else "OFF", "Monitoring", Modifier.weight(1f))
        }
        Text(
            if (isMonitoring) "Stop monitoring" else "Start monitoring",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth().background(if (isMonitoring) Color(0xFF8B6C63) else Sage, RoundedCornerShape(12.dp))
                .clickable(onClick = if (isMonitoring) onStopMonitoring else onStartMonitoring)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            textAlign = TextAlign.Center
        )
        Text(automationMessage, color = MutedInk, fontSize = 12.sp, lineHeight = 18.sp)
        Text(
            "Your music, connected by you.",
            color = MutedInk,
            fontSize = 13.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PremiumWarning() {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(WarningBackground, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text("!", color = WarningInk, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                "Spotify Premium required",
                color = WarningInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Song Linker automatic queueing only works with Spotify Premium accounts. Free accounts cannot use Spotify's queue-add feature.",
                color = WarningInk,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.background(Card, RoundedCornerShape(18.dp)).padding(18.dp)
    ) {
        Text(value, color = Sage, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(5.dp))
        Text(label, color = MutedInk, fontSize = 12.sp)
    }
}

@Composable
private fun SettingsScreen(
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    pollingIntervalSeconds: Int,
    onPollingIntervalChange: (Int) -> Unit,
    bootStartAvailable: Boolean,
    startAtBoot: Boolean,
    onStartAtBootChange: (Boolean) -> Unit,
    backupAvailable: Boolean,
    startupAvailable: Boolean,
    launchAtStartup: Boolean,
    onLaunchAtStartupChange: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    clientId: String,
    message: String?,
    connected: Boolean,
    onDisconnect: () -> Unit,
    onClientIdChange: (String) -> Unit,
    onSaveClientId: () -> Unit,
    onConnectSpotify: () -> Unit
) {
    var confirmRestore by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        PremiumWarning()
        ThemeSelector(theme, onThemeChange)
        PollingIntervalSelector(pollingIntervalSeconds, onPollingIntervalChange)
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(Card, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("Spotify Developer Client ID", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("Create your own app in the Spotify Developer Dashboard. Enter its Client ID here. Never enter a Client Secret.", color = MutedInk, fontSize = 13.sp, lineHeight = 19.sp)
            BasicTextField(
                value = clientId,
                onValueChange = onClientIdChange,
                singleLine = true,
                textStyle = TextStyle(color = Ink, fontSize = 14.sp),
                modifier = Modifier.fillMaxWidth()
                    .background(Canvas, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 13.dp),
                decorationBox = { inner ->
                    if (clientId.isEmpty()) Text("Paste Client ID", color = MutedInk, fontSize = 14.sp)
                    inner()
                }
            )
            Text(
                "Save Client ID",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.background(Sage, RoundedCornerShape(10.dp))
                    .clickable(onClick = onSaveClientId)
                    .padding(horizontal = 16.dp, vertical = 11.dp)
            )
            message?.let { Text(it, color = Sage, fontSize = 12.sp) }
            Text(if (connected) "Spotify connected · Disconnect" else "Connect Spotify", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.background(Color(0xFF477A5D), RoundedCornerShape(10.dp)).clickable(onClick = if (connected) onDisconnect else onConnectSpotify).padding(horizontal = 16.dp, vertical = 11.dp))
            Text("Spotify sign-in uses PKCE. Tokens are stored using Android Keystore on Android and Windows DPAPI on desktop.", color = MutedInk, fontSize = 12.sp)
        }
        SettingsRow("Monitoring", "Current interval: $pollingIntervalSeconds seconds.")
        if (bootStartAvailable) {
            Column(
                modifier = Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Android startup", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Optionally start monitoring after the device reboots when Spotify is connected. Android may restrict background operation. Stopping monitoring does not disable this preference.", color = MutedInk, fontSize = 13.sp, lineHeight = 19.sp)
                Text(
                    if (startAtBoot) "Start monitoring at boot · Enabled" else "Start monitoring at boot · Disabled",
                    color = if (startAtBoot) Sage else Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(10.dp))
                        .clickable { onStartAtBootChange(!startAtBoot) }.padding(12.dp)
                )
            }
        }
        if (startupAvailable) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Card, RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Windows startup", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Optionally open Song Linker automatically when you sign in to Windows. Monitoring itself remains stopped until you start it.", color = MutedInk, fontSize = 13.sp, lineHeight = 19.sp)
                Text(
                    if (launchAtStartup) "✓ Launch at sign-in · Enabled" else "Launch at sign-in · Disabled",
                    color = if (launchAtStartup) Sage else Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth()
                        .background(Canvas, RoundedCornerShape(10.dp))
                        .clickable { onLaunchAtStartupChange(!launchAtStartup) }
                        .padding(12.dp)
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(Card, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Backup & restore", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("Export your saved two-song links to a portable .songlink file, or restore them on another device. Spotify credentials are never included.", color = MutedInk, fontSize = 13.sp, lineHeight = 19.sp)
            Text(
                "Export backup",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
                    .background(if (backupAvailable) Sage else MutedInk, RoundedCornerShape(10.dp))
                    .clickable(enabled = backupAvailable, onClick = onExportBackup)
                    .padding(12.dp),
                textAlign = TextAlign.Center
            )
            Text(
                "Import backup",
                color = Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
                    .background(Canvas, RoundedCornerShape(10.dp))
                    .clickable(enabled = backupAvailable) { confirmRestore = true }
                    .padding(12.dp),
                textAlign = TextAlign.Center
            )
            if (confirmRestore) {
                Text("Restoring replaces all song links currently saved on this device. Continue only if you have exported a backup of the current set if you need it.", color = WarningInk, fontSize = 12.sp, lineHeight = 17.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cancel", color = MutedInk, modifier = Modifier.weight(1f).clickable { confirmRestore = false }.padding(10.dp), textAlign = TextAlign.Center)
                    Text("Choose backup…", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).background(Sage, RoundedCornerShape(8.dp)).clickable { confirmRestore = false; onImportBackup() }.padding(10.dp), textAlign = TextAlign.Center)
                }
            }
            if (!backupAvailable) Text("File backup is not available on this platform.", color = MutedInk, fontSize = 11.sp)
        }
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(Card, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("About Song Linker", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("Version 0.1.0 · Android and Windows", color = MutedInk, fontSize = 13.sp)
            Text(
                "Spotify Developer Dashboard ↗",
                color = Sage,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { uriHandler.openUri("https://developer.spotify.com/dashboard") }
                    .padding(vertical = 4.dp)
            )
            Text(
                "Project repository ↗",
                color = Sage,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { uriHandler.openUri("https://github.com/Ded4mInside/Spotify-song-link") }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ThemeSelector(selected: AppTheme, onSelect: (AppTheme) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(Card, RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Appearance", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text("Choose how Song Linker looks.", color = MutedInk, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTheme.entries.forEach { option ->
                val active = selected == option
                Text(
                    text = (if (active) "✓ " else "") + option.label,
                    color = if (active) Color.White else Ink,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                        .background(if (active) Sage else Canvas, RoundedCornerShape(10.dp))
                        .clickable { onSelect(option) }
                        .padding(horizontal = 10.dp, vertical = 11.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun PollingIntervalSelector(selectedSeconds: Int, onSelect: (Int) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(Card, RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Monitoring interval", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text("How often Song Linker checks Spotify playback. Longer intervals make fewer API requests.", color = MutedInk, fontSize = 13.sp, lineHeight = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30).forEach { seconds ->
                val active = selectedSeconds == seconds
                Text(
                    text = seconds.toString() + "s",
                    color = if (active) Color.White else Ink,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                        .background(if (active) Sage else Canvas, RoundedCornerShape(10.dp))
                        .clickable { onSelect(seconds) }
                        .padding(vertical = 11.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(Card, RoundedCornerShape(16.dp))
            .padding(18.dp)
    ) {
        Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(subtitle, color = MutedInk, fontSize = 13.sp)
    }
}

@Composable
private fun BottomNavigation(selected: AppTab, onSelect: (AppTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Card)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        AppTab.entries.forEach { tab ->
            val active = selected == tab
            Column(
                modifier = Modifier.weight(1f).clickable { onSelect(tab) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = when (tab) {
                        AppTab.HOME -> "⌂"
                        AppTab.LINKS -> "♫"
                        AppTab.SETTINGS -> "⚙"
                    },
                    color = if (active) Sage else MutedInk,
                    fontSize = 20.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    color = if (active) Sage else MutedInk,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
