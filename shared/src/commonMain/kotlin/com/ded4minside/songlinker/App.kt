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
import com.ded4minside.songlinker.domain.SongLinkValidationError
import com.ded4minside.songlinker.domain.SongLinkValidator
import com.ded4minside.songlinker.domain.SpotifyTrack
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
fun App(repository: SongLinkRepository, nowMillis: () -> Long) {
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var links by remember { mutableStateOf<List<SongLink>>(emptyList()) }
    var storageMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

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
                    AppTab.HOME -> HomeScreen(links.size)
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
                        nowMillis = nowMillis
                    )
                    AppTab.SETTINGS -> SettingsScreen()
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
private fun HomeScreen(savedLinkCount: Int) {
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
            Text("Not connected", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Connect your Spotify account to prepare Song Linker. Spotify integration is the next development step.",
                color = MutedInk,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Spotify connection coming next",
                color = Sage,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(savedLinkCount.toString(), "Saved links", Modifier.weight(1f))
            StatCard("OFF", "Monitoring", Modifier.weight(1f))
        }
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
private fun LinksManagerScreen(
    links: List<SongLink>,
    onSave: (SongLink) -> Unit,
    onDelete: (String) -> Unit,
    onToggle: (SongLink) -> Unit,
    nowMillis: () -> Long
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var formOpen by remember { mutableStateOf(false) }
    var primaryName by remember { mutableStateOf("") }
    var primaryArtist by remember { mutableStateOf("") }
    var primaryUri by remember { mutableStateOf("") }
    var followUpName by remember { mutableStateOf("") }
    var followUpArtist by remember { mutableStateOf("") }
    var followUpUri by remember { mutableStateOf("") }
    var validationMessage by remember { mutableStateOf<String?>(null) }

    fun clearForm() {
        editingId = null
        primaryName = ""
        primaryArtist = ""
        primaryUri = ""
        followUpName = ""
        followUpArtist = ""
        followUpUri = ""
        validationMessage = null
        formOpen = false
    }

    fun edit(link: SongLink) {
        editingId = link.id
        primaryName = link.primaryTrack.name
        primaryArtist = link.primaryTrack.artists.joinToString(", ")
        primaryUri = link.primaryTrack.uri
        followUpName = link.followUpTrack.name
        followUpArtist = link.followUpTrack.artists.joinToString(", ")
        followUpUri = link.followUpTrack.uri
        validationMessage = null
        formOpen = true
    }

    fun makeTrack(uri: String, name: String, artist: String): SpotifyTrack? {
        val id = uri.removePrefix("spotify:track:")
        if (!uri.startsWith("spotify:track:") || id.isBlank() ||
            name.isBlank() || artist.isBlank()
        ) return null
        return SpotifyTrack(
            id = id,
            uri = uri,
            name = name.trim(),
            artists = artist.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Your links", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${links.size} saved song pair${if (links.size == 1) "" else "s"}",
                    color = MutedInk,
                    fontSize = 13.sp
                )
            }
            Text(
                if (formOpen) "CLOSE" else "+ NEW LINK",
                modifier = Modifier.clickable {
                    if (formOpen) clearForm() else {
                        editingId = null
                        formOpen = true
                    }
                }.background(Sage, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (formOpen) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Card, RoundedCornerShape(20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(if (editingId == null) "Create a song link" else "Edit song link", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("PRIMARY SONG", color = Sage, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                SongLinkInput("Song title", primaryName) { primaryName = it }
                SongLinkInput("Artist (separate multiple artists with commas)", primaryArtist) { primaryArtist = it }
                SongLinkInput("Spotify track URI (spotify:track:…)", primaryUri) { primaryUri = it }
                Spacer(Modifier.height(3.dp))
                Text("FOLLOW-UP SONG", color = Sage, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                SongLinkInput("Song title", followUpName) { followUpName = it }
                SongLinkInput("Artist (separate multiple artists with commas)", followUpArtist) { followUpArtist = it }
                SongLinkInput("Spotify track URI (spotify:track:…)", followUpUri) { followUpUri = it }
                validationMessage?.let {
                    Text(it, color = WarningInk, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Text(
                    "Track search will be added with Spotify sign-in. For now, enter the exact Spotify track URIs.",
                    color = MutedInk,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "CANCEL",
                        modifier = Modifier.clickable { clearForm() }
                            .background(WarningBackground, RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        color = WarningInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (editingId == null) "SAVE LINK" else "SAVE CHANGES",
                        modifier = Modifier.clickable {
                            val primary = makeTrack(primaryUri.trim(), primaryName, primaryArtist)
                            val followUp = makeTrack(followUpUri.trim(), followUpName, followUpArtist)
                            if (primary == null || followUp == null) {
                                validationMessage = "Enter a title, artist and valid Spotify track URI for both songs."
                            } else {
                                val existing = links.firstOrNull { it.id == editingId }
                                val now = nowMillis().coerceAtLeast(0L)
                                val link = SongLink(
                                    id = existing?.id ?: "link-$now",
                                    primaryTrack = primary,
                                    followUpTrack = followUp,
                                    enabled = existing?.enabled ?: true,
                                    createdAtEpochMillis = existing?.createdAtEpochMillis ?: now,
                                    updatedAtEpochMillis = now
                                )
                                val result = SongLinkValidator.validate(link)
                                if (!result.isValid) {
                                    validationMessage = if (SongLinkValidationError.SAME_TRACK_PAIR in result.errors) {
                                        "Choose two different songs for a link."
                                    } else {
                                        "The song details are incomplete or invalid. Check both Spotify track URIs."
                                    }
                                } else {
                                    onSave(link)
                                    clearForm()
                                }
                            }
                        }.background(Sage, RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (links.isEmpty() && !formOpen) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f)
                    .background(Card, RoundedCornerShape(22.dp)).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("♫", color = Sage, fontSize = 34.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No links yet", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Create your first two-song link. Each link has one primary song and one follow-up.",
                        color = MutedInk,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                links.forEach { link ->
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .background(Card, RoundedCornerShape(18.dp)).padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(link.primaryTrack.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(link.primaryTrack.artists.joinToString(", "), color = MutedInk, fontSize = 12.sp)
                            }
                            Text("→", color = Sage, fontSize = 20.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(link.followUpTrack.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(link.followUpTrack.artists.joinToString(", "), color = MutedInk, fontSize = 12.sp)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (link.enabled) "ENABLED" else "DISABLED",
                                color = if (link.enabled) Sage else MutedInk,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onToggle(link) }
                            )
                            Text("EDIT", color = MutedInk, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { edit(link) })
                            Text("DELETE", color = WarningInk, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onDelete(link.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongLinkInput(
    hint: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = Ink, fontSize = 13.sp),
        modifier = Modifier.fillMaxWidth()
            .background(Canvas, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 13.dp)
    )
    if (value.isEmpty()) {
        Text(hint, color = MutedInk, fontSize = 11.sp)
    }
}

@Composable
private fun SettingsScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        SettingsRow("Appearance", "Light, dark and system themes")
        SettingsRow("Spotify account", "Not connected")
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
