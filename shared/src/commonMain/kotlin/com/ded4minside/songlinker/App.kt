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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ded4minside.songlinker.domain.SongLink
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

private val Sage = Color(0xFF718879)
private val Ink = Color(0xFF26312D)
private val MutedInk = Color(0xFF758078)
private val Canvas = Color(0xFFF6F5F0)
private val Card = Color(0xFFFFFFFF)
private val WarningBackground = Color(0xFFF3EBDD)
private val WarningInk = Color(0xFF735A37)

@Composable
fun App(repository: SongLinkRepository, spotifySettings: SpotifyClientSettingsStorage, authLauncher: SpotifyAuthorizationLauncher, callbackUri: String? = null, nowMillis: () -> Long, monitoringController: MonitoringController? = null) {
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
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

    LaunchedEffect(spotifySettings) {
        runCatching {
            spotifyClientId = spotifySettings.readClientId().orEmpty()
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

    Box(modifier = Modifier.fillMaxSize().background(Canvas)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Header()

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    AppTab.HOME -> HomeScreen(
                        savedLinkCount = links.size,
                        spotifyConnected = spotifyConnected,
                        isMonitoring = isMonitoring,
                        automationMessage = automationMessage,
                        onStartMonitoring = {
                            if (!spotifyConnected) {
                                automationMessage = "Connect Spotify in Settings before starting monitoring."
                            } else if (!isMonitoring) {
                                if (monitoringController != null) {
                                    runCatching { monitoringController.start() }
                                        .onSuccess {
                                            isMonitoring = true
                                            automationMessage = "Background monitoring started. Use the persistent notification to stop it."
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
                                            delay(5_000L)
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
    automationMessage: String,
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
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
                if (isMonitoring) "Monitoring is active · Checks every 5 seconds" else if (spotifyConnected) "Account ready · Monitoring stopped" else "Set up Spotify in Settings",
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
    clientId: String,
    message: String?,
    connected: Boolean,
    onDisconnect: () -> Unit,
    onClientIdChange: (String) -> Unit,
    onSaveClientId: () -> Unit,
    onConnectSpotify: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        SettingsRow("Appearance", "Light, dark and system themes")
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
        SettingsRow("Monitoring", "Not running")
        SettingsRow("About", "Song Linker · Version 0.1.0")
        PremiumWarning()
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
