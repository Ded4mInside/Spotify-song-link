package com.ded4minside.songlinker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.border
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
    val warningInk: Color,
    val primary: Color,
    val onPrimary: Color,
    val subtle: Color,
    val outline: Color,
    val hero: Color,
    val heroInk: Color
)

private val LightPalette = AppPalette(
    sage = Color(0xFF496B55),
    ink = Color(0xFF202D25),
    mutedInk = Color(0xFF59665D),
    canvas = Color(0xFFF5F4EF),
    card = Color(0xFFFFFEFA),
    warningBackground = Color(0xFFF4E9D4),
    warningInk = Color(0xFF684B20),
    primary = Color(0xFF345640),
    onPrimary = Color(0xFFFFFFFF),
    subtle = Color(0xFFE8EDE5),
    outline = Color(0xFFD9DED4),
    hero = Color(0xFFDDE9D9),
    heroInk = Color(0xFF243E2B)
)

private val DarkPalette = AppPalette(
    sage = Color(0xFFABC9AD),
    ink = Color(0xFFE7EEE5),
    mutedInk = Color(0xFFB1BDB1),
    canvas = Color(0xFF161C18),
    card = Color(0xFF222B24),
    warningBackground = Color(0xFF3C3325),
    warningInk = Color(0xFFF0D6A4),
    primary = Color(0xFFB2D1B1),
    onPrimary = Color(0xFF173222),
    subtle = Color(0xFF303E32),
    outline = Color(0xFF3E4B40),
    hero = Color(0xFF2C4030),
    heroInk = Color(0xFFE0EDE0)
)

private val LocalPalette = staticCompositionLocalOf { LightPalette }
internal val Sage: Color @Composable get() = LocalPalette.current.sage
internal val Ink: Color @Composable get() = LocalPalette.current.ink
internal val MutedInk: Color @Composable get() = LocalPalette.current.mutedInk
internal val Canvas: Color @Composable get() = LocalPalette.current.canvas
internal val Card: Color @Composable get() = LocalPalette.current.card
private val WarningBackground: Color @Composable get() = LocalPalette.current.warningBackground
internal val WarningInk: Color @Composable get() = LocalPalette.current.warningInk
internal val PrimaryFill: Color @Composable get() = LocalPalette.current.primary
internal val OnPrimary: Color @Composable get() = LocalPalette.current.onPrimary
internal val Subtle: Color @Composable get() = LocalPalette.current.subtle
internal val Outline: Color @Composable get() = LocalPalette.current.outline
internal val HeroSurface: Color @Composable get() = LocalPalette.current.hero
internal val HeroInk: Color @Composable get() = LocalPalette.current.heroInk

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
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Canvas)) {
        val desktopLayout = maxWidth >= 800.dp
        Row(modifier = Modifier.fillMaxSize()) {
        if (desktopLayout) DesktopNavigation(selectedTab) { selectedTab = it }
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (!desktopLayout) Header()
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
              Box(modifier = Modifier.widthIn(max = 1100.dp).fillMaxSize()) {
                when (selectedTab) {
                    AppTab.HOME -> HomeScreen(
                        savedLinkCount = links.size,
                        spotifyConnected = spotifyConnected,
                        isMonitoring = isMonitoring,
                        pollingIntervalSeconds = pollingIntervalSeconds,
                        automationMessage = automationMessage,
                        onOpenSettings = { selectedTab = AppTab.SETTINGS },
                        onOpenLinks = { selectedTab = AppTab.LINKS },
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
            }

            storageMessage?.let {
                Text(it, color = WarningInk, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp))
            }

            if (!desktopLayout) BottomNavigation(selectedTab) { selectedTab = it }
        }
        }
    }
    }
}

@Composable
internal fun Text(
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

private fun AppTab.glyph(): UiGlyph = when (this) {
    AppTab.HOME -> UiGlyph.HOME
    AppTab.LINKS -> UiGlyph.LINKS
    AppTab.SETTINGS -> UiGlyph.SETTINGS
}

@Composable
private fun Header() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandMark()
        Column {
            Text("Song Linker", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Spotify automation", color = MutedInk, fontSize = 12.sp)
        }
    }
}

@Composable
private fun DesktopNavigation(selected: AppTab, onSelect: (AppTab) -> Unit) {
    Column(
        modifier = Modifier.width(226.dp).fillMaxHeight().background(Card).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandMark()
            Column {
                Text("Song Linker", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Spotify automation", color = MutedInk, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("WORKSPACE", color = MutedInk, fontSize = 11.sp, letterSpacing = 1.4.sp,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp, bottom = 5.dp))
        AppTab.entries.forEach { tab ->
            val active = selected == tab
            val color = if (active) HeroInk else MutedInk
            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(if (active) HeroSurface else Card, androidx.compose.foundation.shape.RoundedCornerShape(13.dp))
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) })
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SongIcon(tab.glyph(), color)
                Text(tab.label, color = color, fontSize = 15.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Song Linker  ·  0.1.0", color = MutedInk, fontSize = 12.sp,
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp))
    }
}

@Composable
private fun HomeScreen(
    savedLinkCount: Int,
    spotifyConnected: Boolean,
    isMonitoring: Boolean,
    pollingIntervalSeconds: Int,
    automationMessage: String,
    onOpenSettings: () -> Unit,
    onOpenLinks: () -> Unit,
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PageHeading("Home", "Monitor playback and manage your song links.")
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth()
                .background(HeroSurface, androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
                .padding(22.dp)
        ) {
            val wide = maxWidth >= 540.dp
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("PLAYBACK AUTOMATION", color = HeroInk, fontSize = 11.sp,
                            letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (isMonitoring) "Monitoring is active" else if (spotifyConnected) "Ready to monitor" else "Connect Spotify",
                            color = HeroInk, fontSize = if (wide) 32.sp else 25.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isMonitoring) "Checking playback every " + pollingIntervalSeconds + " seconds."
                            else if (spotifyConnected) "Start monitoring to queue follow-up tracks."
                            else "Set up your Spotify connection in Settings.",
                            color = HeroInk, fontSize = 15.sp, lineHeight = 21.sp
                        )
                    }
                    RecordArtwork(Modifier.size(if (wide) 210.dp else 96.dp, if (wide) 140.dp else 78.dp))
                }
                ActionButton(
                    label = if (!spotifyConnected) "Open Settings" else if (isMonitoring) "Stop monitoring" else "Start monitoring",
                    glyph = if (!spotifyConnected) UiGlyph.SETTINGS else if (isMonitoring) UiGlyph.STOP else UiGlyph.PLAY,
                    onClick = if (!spotifyConnected) onOpenSettings else if (isMonitoring) onStopMonitoring else onStartMonitoring
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SurfaceCard(Modifier.weight(1f)) {
                SongIcon(UiGlyph.LINKS, Sage)
                Text(savedLinkCount.toString(), color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Saved links", color = MutedInk, fontSize = 13.sp)
            }
            SurfaceCard(Modifier.weight(1f)) {
                SongIcon(UiGlyph.ACTIVITY, Sage)
                Text(if (isMonitoring) "Active" else "Stopped", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Monitoring", color = MutedInk, fontSize = 13.sp)
            }
        }
        SurfaceCard(Modifier.fillMaxWidth()) {
            Text("Monitoring status", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(automationMessage, color = MutedInk, fontSize = 14.sp, lineHeight = 21.sp)
        }
        ActionButton("Manage song links", onOpenLinks, Modifier.fillMaxWidth(), UiGlyph.LINKS, secondary = true)
        PremiumWarning()
    }
}

@Composable
private fun PremiumWarning() {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(WarningBackground, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text("!", color = WarningInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Spotify Premium required", color = WarningInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Song Linker automatic queueing only works with Spotify Premium accounts.",
                color = WarningInk, fontSize = 13.sp, lineHeight = 19.sp)
        }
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
    val accountSection: @Composable () -> Unit = {
        SurfaceCard(Modifier.fillMaxWidth()) {
            SongIcon(UiGlyph.DISC, Sage, Modifier.size(26.dp))
            Text("Spotify account", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(if (connected) "Connected" else "Not connected", color = Sage, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold)
            Text("Create a Spotify Developer app and enter its Client ID. Register the callback URI shown in the setup guide. Never enter a Client Secret.",
                color = MutedInk, fontSize = 14.sp, lineHeight = 21.sp)
            Text("Client ID", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            BasicTextField(
                value = clientId,
                onValueChange = onClientIdChange,
                singleLine = true,
                textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Sage),
                modifier = Modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(12.dp))
                    .border(1.dp, Outline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                decorationBox = { inner ->
                    if (clientId.isEmpty()) Text("Paste Client ID", color = MutedInk, fontSize = 15.sp)
                    inner()
                }
            )
            ActionButton("Save Client ID", onSaveClientId, Modifier.fillMaxWidth(), secondary = true)
            ActionButton(if (connected) "Disconnect Spotify" else "Connect Spotify",
                if (connected) onDisconnect else onConnectSpotify, Modifier.fillMaxWidth())
            message?.let { Text(it, color = Sage, fontSize = 14.sp, lineHeight = 20.sp) }
            Text("Sign-in uses PKCE. Tokens are stored in platform-protected storage.",
                color = MutedInk, fontSize = 12.sp, lineHeight = 18.sp)
        }
        PremiumWarning()
    }
    val preferencesSection: @Composable () -> Unit = {
        SurfaceCard(Modifier.fillMaxWidth()) {
            Text("Appearance", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Choose a theme for this device.", color = MutedInk, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTheme.entries.forEach { option ->
                    ChoiceOption(option.label, theme == option, { onThemeChange(option) }, Modifier.weight(1f))
                }
            }
        }
        SurfaceCard(Modifier.fillMaxWidth()) {
            Text("Monitoring", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Check Spotify playback every", color = MutedInk, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { seconds ->
                    ChoiceOption(seconds.toString() + "s", pollingIntervalSeconds == seconds,
                        { onPollingIntervalChange(seconds) }, Modifier.weight(1f))
                }
            }
            Text("Longer intervals make fewer API requests.", color = MutedInk, fontSize = 12.sp)
            if (bootStartAvailable) {
                SettingToggle("Start monitoring at boot",
                    "Start after Android reboots when Spotify is connected. Stopping a session keeps this preference.",
                    startAtBoot, onStartAtBootChange)
            }
            if (startupAvailable) {
                SettingToggle("Launch at Windows sign-in",
                    "Open Song Linker when you sign in. Monitoring starts when you choose it.",
                    launchAtStartup, onLaunchAtStartupChange)
            }
        }
        SurfaceCard(Modifier.fillMaxWidth()) {
            Text("Backup & restore", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Export your links to a .songlink file. Spotify credentials are never included.",
                color = MutedInk, fontSize = 14.sp, lineHeight = 21.sp)
            ActionButton("Export backup", onExportBackup, Modifier.fillMaxWidth(), enabled = backupAvailable)
            ActionButton("Import backup", { confirmRestore = true }, Modifier.fillMaxWidth(),
                secondary = true, enabled = backupAvailable)
            if (confirmRestore) {
                Text("Import replaces all links currently saved on this device.", color = WarningInk, fontSize = 14.sp)
                ActionButton("Choose backup", { confirmRestore = false; onImportBackup() }, Modifier.fillMaxWidth())
                ActionButton("Cancel", { confirmRestore = false }, Modifier.fillMaxWidth(), secondary = true)
            }
        }
        SurfaceCard(Modifier.fillMaxWidth()) {
            Text("About Song Linker", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Version 0.1.0 · Android and Windows", color = MutedInk, fontSize = 14.sp)
            ActionButton("Spotify Developer Dashboard", { uriHandler.openUri("https://developer.spotify.com/dashboard") },
                Modifier.fillMaxWidth(), secondary = true)
            ActionButton("Project repository", { uriHandler.openUri("https://github.com/Ded4mInside/Spotify-song-link") },
                Modifier.fillMaxWidth(), secondary = true)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val split = maxWidth >= 760.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            PageHeading("Settings", "Manage your account, preferences and local data.")
            if (split) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { accountSection() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { preferencesSection() }
                }
            } else {
                accountSection()
                preferencesSection()
            }
        }
    }
}

@Composable
private fun ChoiceOption(label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(48.dp)
            .background(if (active) HeroSurface else Canvas, RoundedCornerShape(12.dp))
            .border(1.dp, if (active) Sage else Outline, RoundedCornerShape(12.dp))
            .selectable(selected = active, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) HeroInk else Ink, fontSize = 14.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun SettingToggle(label: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(12.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = MutedInk, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Box(
            Modifier.width(40.dp).height(24.dp)
                .background(if (checked) PrimaryFill else Outline, RoundedCornerShape(20.dp)).padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(Modifier.size(18.dp).background(if (checked) OnPrimary else Card,
                androidx.compose.foundation.shape.CircleShape))
        }
    }
}

@Composable
private fun BottomNavigation(selected: AppTab, onSelect: (AppTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Card)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppTab.entries.forEach { tab ->
            val active = selected == tab
            val color = if (active) HeroInk else MutedInk
            Column(
                modifier = Modifier.weight(1f)
                    .background(if (active) HeroSurface else Card, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) })
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SongIcon(tab.glyph(), color)
                Text(tab.label, color = color, fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}
