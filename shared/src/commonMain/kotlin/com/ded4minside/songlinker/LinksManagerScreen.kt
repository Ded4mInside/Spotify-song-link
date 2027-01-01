package com.ded4minside.songlinker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.domain.SongLinkValidator
import com.ded4minside.songlinker.domain.SpotifyTrack
import kotlinx.coroutines.launch

private val LinkInk: Color @Composable get() = Ink
private val LinkMuted: Color @Composable get() = MutedInk
private val LinkSage: Color @Composable get() = Sage
private val LinkCard: Color @Composable get() = Card

@Composable
internal fun LinksManagerScreen(
    links: List<SongLink>,
    onSave: (SongLink) -> Unit,
    onDelete: (String) -> Unit,
    onToggle: (SongLink) -> Unit,
    onMove: (String, Int) -> Unit,
    nowMillis: () -> Long,
    spotifyConnected: Boolean,
    onSearchTracks: suspend (String) -> List<SpotifyTrack>
) {
    val scrollState = rememberScrollState()
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var primaryUri by remember { mutableStateOf("") }
    var primaryName by remember { mutableStateOf("") }
    var primaryArtist by remember { mutableStateOf("") }
    var followUri by remember { mutableStateOf("") }
    var followName by remember { mutableStateOf("") }
    var followArtist by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editorOpen, editingId) {
        if (editorOpen) scrollState.animateScrollTo(0)
    }

    fun clearEditor() {
        editingId = null
        primaryUri = ""
        primaryName = ""
        primaryArtist = ""
        followUri = ""
        followName = ""
        followArtist = ""
        error = null
    }

    fun edit(link: SongLink) {
        editingId = link.id
        primaryUri = link.primaryTrack.uri
        primaryName = link.primaryTrack.name
        primaryArtist = link.primaryTrack.artists.joinToString(", ")
        followUri = link.followUpTrack.uri
        followName = link.followUpTrack.name
        followArtist = link.followUpTrack.artists.joinToString(", ")
        error = null
        editorOpen = true
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                LabelText("Your links", 25, LinkInk, FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                LabelText("Each rule connects one primary song to one follow-up.", 13, LinkMuted)
            }
            ActionChip(if (editorOpen) "Close" else "+ Create") {
                if (editorOpen) {
                    editorOpen = false
                    clearEditor()
                } else {
                    clearEditor()
                    editorOpen = true
                }
            }
        }

        if (editorOpen) {
            Column(
                modifier = Modifier.fillMaxWidth().background(LinkCard, RoundedCornerShape(20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                LabelText(if (editingId == null) "New song link" else "Edit song link", 17, LinkInk, FontWeight.SemiBold)
                LabelText("PRIMARY SONG", 10, LinkSage, FontWeight.Bold)
                SpotifyTrackSearchField("Search primary song", spotifyConnected, onSearchTracks) { track ->
                    primaryName = track.name
                    primaryArtist = track.artists.joinToString(", ")
                    primaryUri = track.uri
                }
                EntryField(primaryName, { primaryName = it }, "Song title")
                EntryField(primaryArtist, { primaryArtist = it }, "Artist name")
                EntryField(primaryUri, { primaryUri = it }, "Spotify track URI or link")
                LabelText("FOLLOW-UP SONG", 10, LinkSage, FontWeight.Bold)
                SpotifyTrackSearchField("Search follow-up song", spotifyConnected, onSearchTracks) { track ->
                    followName = track.name
                    followArtist = track.artists.joinToString(", ")
                    followUri = track.uri
                }
                EntryField(followName, { followName = it }, "Song title")
                EntryField(followArtist, { followArtist = it }, "Artist name")
                EntryField(followUri, { followUri = it }, "Spotify track URI or link")
                LabelText("You can also enter track details manually using a Spotify track URI or link.", 11, LinkMuted)
                error?.let { LabelText(it, 12, WarningInk) }
                ActionChip(if (editingId == null) "Save link" else "Save changes") {
                    val primaryId = spotifyTrackId(primaryUri)
                    val followId = spotifyTrackId(followUri)
                    if (primaryId == null || followId == null) {
                        error = "Enter valid Spotify track URIs or track links for both songs."
                    } else if (primaryName.isBlank() || primaryArtist.isBlank() ||
                        followName.isBlank() || followArtist.isBlank()
                    ) {
                        error = "Add the title and artist for both songs."
                    } else {
                        val existing = links.firstOrNull { it.id == editingId }
                        val now = nowMillis()
                        var newId = editingId ?: "link-$now"
                        var suffix = 1
                        while (existing == null && links.any { it.id == newId }) {
                            newId = "link-$now-$suffix"
                            suffix++
                        }
                        val link = SongLink(
                            id = newId,
                            primaryTrack = SpotifyTrack(primaryId, "spotify:track:$primaryId", primaryName.trim(), primaryArtist.split(",").map { it.trim() }.filter { it.isNotEmpty() }),
                            followUpTrack = SpotifyTrack(followId, "spotify:track:$followId", followName.trim(), followArtist.split(",").map { it.trim() }.filter { it.isNotEmpty() }),
                            enabled = existing?.enabled ?: true,
                            createdAtEpochMillis = existing?.createdAtEpochMillis ?: now,
                            updatedAtEpochMillis = now
                        )
                        val validation = SongLinkValidator.validate(link)
                        if (!validation.isValid) {
                            error = if (primaryId == followId) "Choose two different songs." else "Please check the song details."
                        } else {
                            onSave(link)
                            editorOpen = false
                            clearEditor()
                        }
                    }
                }
            }
        }

        if (links.isEmpty() && !editorOpen) {
            Column(
                modifier = Modifier.fillMaxWidth().height(220.dp).background(LinkCard, RoundedCornerShape(22.dp)).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LabelText("♫", 34, LinkSage)
                LabelText("No links yet", 18, LinkInk, FontWeight.SemiBold)
                LabelText("Create your first two-song link to get started.", 13, LinkMuted)
                Spacer(Modifier.height(8.dp))
                ActionChip("Create your first link") {
                    clearEditor()
                    editorOpen = true
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                links.forEachIndexed { index, link ->
                    Column(
                        modifier = Modifier.fillMaxWidth().background(LinkCard, RoundedCornerShape(18.dp)).padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                LabelText(link.primaryTrack.name, 15, LinkInk, FontWeight.SemiBold)
                                LabelText(link.primaryTrack.artists.joinToString(", "), 12, LinkMuted)
                            }
                            LabelText("→", 18, LinkSage, FontWeight.SemiBold)
                            Column(modifier = Modifier.weight(1f)) {
                                LabelText(link.followUpTrack.name, 15, LinkInk, FontWeight.SemiBold)
                                LabelText(link.followUpTrack.artists.joinToString(", "), 12, LinkMuted)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionChip(if (link.enabled) "Enabled" else "Disabled") { onToggle(link) }
                            ActionChip("Edit") { edit(link) }
                            if (pendingDeleteId != link.id) {
                                ActionChip("Delete") { pendingDeleteId = link.id }
                            }
                        }
                        if (pendingDeleteId == link.id) {
                            LabelText("Delete this link?", 13, LinkMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActionChip("Confirm delete") {
                                    pendingDeleteId = null
                                    onDelete(link.id)
                                }
                                ActionChip("Cancel") { pendingDeleteId = null }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (index > 0) ActionChip("Move up") { onMove(link.id, -1) }
                            if (index < links.lastIndex) ActionChip("Move down") { onMove(link.id, 1) }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun SpotifyTrackSearchField(
    placeholder: String,
    connected: Boolean,
    onSearchTracks: suspend (String) -> List<SpotifyTrack>,
    onSelect: (SpotifyTrack) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SpotifyTrack>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EntryField(query, { query = it }, placeholder, modifier = Modifier.weight(1f))
            ActionChip(if (searching) "Searching…" else "Search") {
                if (connected && !searching && query.isNotBlank()) {
                    searching = true
                    results = emptyList()
                    message = null
                    scope.launch {
                        runCatching { onSearchTracks(query) }
                            .onSuccess {
                                results = it.take(8)
                                if (results.isEmpty()) message = "No matching tracks found."
                            }
                            .onFailure { message = it.message ?: "Spotify search failed." }
                        searching = false
                    }
                } else if (!connected) {
                    message = "Connect Spotify in Settings to search."
                } else if (query.isBlank()) {
                    message = "Enter a song or artist name."
                }
            }
        }
        message?.let { LabelText(it, 11, LinkMuted) }
        results.forEach { track ->
            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(Canvas, RoundedCornerShape(9.dp))
                    .clickable {
                        onSelect(track)
                        results = emptyList()
                        message = "Selected: ${track.name}"
                    }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    LabelText(track.name, 12, LinkInk, FontWeight.SemiBold)
                    LabelText(track.artists.joinToString(", "), 11, LinkMuted)
                }
                LabelText("Select", 11, LinkSage, FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun EntryField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(color = LinkInk, fontSize = 13.sp),
        modifier = modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 12.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) LabelText(placeholder, 13, LinkMuted)
            inner()
        }
    )
}

@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .background(Canvas, RoundedCornerShape(12.dp))
            .semantics { role = Role.Button }
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        LabelText(label, 12, LinkSage, FontWeight.SemiBold)
    }
}

@Composable
private fun LabelText(
    value: String,
    size: Int,
    color: Color,
    weight: FontWeight = FontWeight.Normal
) {
    androidx.compose.foundation.text.BasicText(
        text = value,
        style = androidx.compose.ui.text.TextStyle(color = color, fontSize = size.sp, fontWeight = weight)
    )
}

private fun spotifyTrackId(input: String): String? {
    val value = input.trim()
    val id = when {
        value.startsWith("spotify:track:") -> value.removePrefix("spotify:track:")
        value.startsWith("https://open.spotify.com/track/") ||
            value.startsWith("http://open.spotify.com/track/") ->
            value.substringAfter("/track/").substringBefore('?').substringBefore('/')
        else -> return null
    }
    return id.takeIf { it.length == 22 && it.all { char -> char.isLetterOrDigit() } }
}
