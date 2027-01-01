package com.ded4minside.songlinker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.domain.SongLinkValidator
import com.ded4minside.songlinker.domain.SpotifyTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SongLink?>(null) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }

    fun closeEditor() {
        editorOpen = false
        editing = null
    }
    fun openEditor(link: SongLink?) {
        editing = link
        pendingDelete = null
        editorOpen = true
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        val split = maxWidth >= 720.dp
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (!editorOpen || split) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        PageHeading("Links", "Manage independent two-song links.")
                    }
                    if (!editorOpen) {
                        ActionButton("New link", { openEditor(null) }, glyph = UiGlyph.PLUS)
                    }
                }
            }
            if (editorOpen && !split) {
                ActionButton("Back to links", { closeEditor() }, glyph = UiGlyph.BACK, secondary = true)
            }
            if (split && editorOpen) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    LinkList(
                        links, onEdit = { openEditor(it) }, onToggle, onMove,
                        pendingDelete, onRequestDelete = { pendingDelete = it },
                        onDelete = { pendingDelete = null; onDelete(it) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    key(editing?.id ?: "new") {
                        LinkEditor(
                            editing, links, spotifyConnected, onSearchTracks, nowMillis,
                            onSave = { onSave(it); closeEditor() },
                            onCancel = { closeEditor() },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            } else if (editorOpen) {
                key(editing?.id ?: "new") {
                    LinkEditor(
                        editing, links, spotifyConnected, onSearchTracks, nowMillis,
                        onSave = { onSave(it); closeEditor() },
                        onCancel = { closeEditor() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                LinkList(
                    links, onEdit = { openEditor(it) }, onToggle, onMove,
                    pendingDelete, onRequestDelete = { pendingDelete = it },
                    onDelete = { pendingDelete = null; onDelete(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun LinkList(
    links: List<SongLink>,
    onEdit: (SongLink) -> Unit,
    onToggle: (SongLink) -> Unit,
    onMove: (String, Int) -> Unit,
    pendingDelete: String?,
    onRequestDelete: (String?) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (links.isEmpty()) {
        Column(modifier, verticalArrangement = Arrangement.Top) {
            SurfaceCard(Modifier.fillMaxWidth()) {
                Box(Modifier.size(52.dp).background(HeroSurface, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                    SongIcon(UiGlyph.LINKS, HeroInk, Modifier.size(28.dp))
                }
                Text("No links yet", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Create a link to pair a primary song with the song you want queued next.",
                    color = MutedInk, fontSize = 15.sp, lineHeight = 21.sp)
            }
        }
        return
    }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(links, key = { _, link -> link.id }) { index, link ->
            SurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("LINK " + (index + 1), color = Sage, fontSize = 11.sp,
                        letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Row(
                        modifier = Modifier.toggleable(
                            value = link.enabled, role = Role.Switch, onValueChange = { onToggle(link) }
                        ).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (link.enabled) "Enabled" else "Disabled", color = MutedInk, fontSize = 13.sp)
                        Box(
                            Modifier.width(38.dp).height(22.dp)
                                .background(if (link.enabled) PrimaryFill else Outline, CircleShape)
                                .padding(3.dp),
                            contentAlignment = if (link.enabled) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Box(Modifier.size(16.dp).background(if (link.enabled) OnPrimary else Card, CircleShape))
                        }
                    }
                }
                TrackLine("Primary", link.primaryTrack)
                Text("↓", color = Sage, fontSize = 17.sp, modifier = Modifier.padding(start = 12.dp))
                TrackLine("Follow-up", link.followUpTrack)
                Spacer(Modifier.height(2.dp))
                if (pendingDelete == link.id) {
                    Text("Delete this link?", color = WarningInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton("Confirm delete", { onDelete(link.id) }, secondary = true)
                        ActionButton("Cancel", { onRequestDelete(null) }, secondary = true)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton("Edit", { onEdit(link) }, secondary = true)
                        ActionButton("Delete", { onRequestDelete(link.id) }, secondary = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (index > 0) ActionButton("Move up", { onMove(link.id, -1) }, secondary = true)
                        if (index < links.lastIndex) ActionButton("Move down", { onMove(link.id, 1) }, secondary = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackLine(label: String, track: SpotifyTrack) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        TrackArtwork(track.albumArtUrl, Modifier.size(48.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = Sage, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(track.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(track.artists.joinToString(", "), color = MutedInk, fontSize = 13.sp)
            SpotifyTrackLink(track.uri)
        }
    }
}

@Composable
private fun SpotifyTrackLink(uri: String) {
    val id = spotifyTrackId(uri) ?: return
    val handler = LocalUriHandler.current
    Text(
        "Open in Spotify ↗",
        color = Sage,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable(role = Role.Button) {
            handler.openUri("https://open.spotify.com/track/" + id)
        }.padding(vertical = 5.dp)
    )
}

private data class TrackDraft(
    val name: String = "",
    val artist: String = "",
    val uri: String = "",
    val artwork: String? = null
) {
    companion object {
        fun from(track: SpotifyTrack?) = if (track == null) TrackDraft() else
            TrackDraft(track.name, track.artists.joinToString(", "), track.uri, track.albumArtUrl)
    }

    fun toTrack(): SpotifyTrack? {
        val id = spotifyTrackId(uri) ?: return null
        val artists = artist.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (name.isBlank() || artists.isEmpty()) return null
        return SpotifyTrack(id, "spotify:track:" + id, name.trim(), artists, artwork)
    }
}

@Composable
private fun LinkEditor(
    existing: SongLink?,
    links: List<SongLink>,
    connected: Boolean,
    onSearchTracks: suspend (String) -> List<SpotifyTrack>,
    nowMillis: () -> Long,
    onSave: (SongLink) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var primary by remember { mutableStateOf(TrackDraft.from(existing?.primaryTrack)) }
    var follow by remember { mutableStateOf(TrackDraft.from(existing?.followUpTrack)) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SurfaceCard(Modifier.fillMaxWidth()) {
            Text(if (existing == null) "New link" else "Edit link", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Choose the two tracks for this link.", color = MutedInk, fontSize = 14.sp)
            TrackPicker("Primary song", primary, connected, onSearchTracks) { primary = it; error = null }
            TrackPicker("Follow-up song", follow, connected, onSearchTracks) { follow = it; error = null }
            error?.let { Text(it, color = WarningInk, fontSize = 14.sp, lineHeight = 20.sp) }
            ActionButton(if (existing == null) "Save link" else "Save changes", {
                val first = primary.toTrack()
                val second = follow.toTrack()
                if (first == null || second == null) {
                    error = "Choose both songs or enter valid track details."
                } else if (first.id == second.id) {
                    error = "Choose two different songs."
                } else {
                    val now = nowMillis()
                    var id = existing?.id ?: "link-" + now
                    var suffix = 1
                    while (existing == null && links.any { it.id == id }) {
                        id = "link-" + now + "-" + suffix
                        suffix++
                    }
                    val link = SongLink(id, first, second, existing?.enabled ?: true,
                        existing?.createdAtEpochMillis ?: now, now)
                    if (SongLinkValidator.validate(link).isValid) onSave(link)
                    else error = "Check the track details before saving."
                }
            }, Modifier.fillMaxWidth(), glyph = UiGlyph.CHECK)
            ActionButton("Cancel", onCancel, Modifier.fillMaxWidth(), secondary = true)
        }
    }
}

@Composable
private fun TrackPicker(
    label: String,
    draft: TrackDraft,
    connected: Boolean,
    onSearchTracks: suspend (String) -> List<SpotifyTrack>,
    onChange: (TrackDraft) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SpotifyTrack>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var manual by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(label, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (draft.uri.isNotBlank()) {
            Box(Modifier.fillMaxWidth().background(Subtle, RoundedCornerShape(12.dp)).padding(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text((draft.name.ifBlank { "Track selected" }) + if (draft.artist.isBlank()) "" else " · " + draft.artist,
                        color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    SpotifyTrackLink(draft.uri)
                }
            }
        }
        if (connected) {
            EntryField(query, { query = it; results = emptyList(); message = null }, "Search song or artist")
            ActionButton(if (searching) "Searching…" else "Search Spotify", {
                val term = query.trim()
                if (term.isEmpty()) {
                    message = "Enter a song or artist name."
                } else if (!searching) {
                    searching = true
                    results = emptyList()
                    message = null
                    scope.launch {
                        try {
                            val found = onSearchTracks(term).take(8)
                            if (query.trim() == term) {
                                results = found
                                if (found.isEmpty()) message = "No matching tracks found."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            message = error.message ?: "Spotify search failed."
                        } finally {
                            searching = false
                        }
                    }
                }
            }, glyph = UiGlyph.SEARCH, secondary = true, enabled = !searching)
        } else {
            Text("Connect Spotify in Settings to search the catalog.", color = MutedInk, fontSize = 13.sp)
        }
        message?.let { Text(it, color = MutedInk, fontSize = 13.sp) }
        results.forEach { track ->
            Column(
                Modifier.fillMaxWidth().background(Card, RoundedCornerShape(12.dp))
                    .border(1.dp, Outline, RoundedCornerShape(12.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) {
                        onChange(TrackDraft.from(track))
                        results = emptyList()
                        query = ""
                        message = null
                        manual = false
                    }.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(track.albumArtUrl, Modifier.size(44.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(track.artists.joinToString(", "), color = MutedInk, fontSize = 12.sp)
                    }
                    Text("Select", color = Sage, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                SpotifyTrackLink(track.uri)
            }
        }
        ActionButton(if (manual) "Hide manual entry" else "Enter details manually",
            { manual = !manual }, secondary = true)
        if (manual) {
            EntryField(draft.name, { onChange(draft.copy(name = it)) }, "Song title")
            EntryField(draft.artist, { onChange(draft.copy(artist = it)) }, "Artist name")
            EntryField(draft.uri, { onChange(draft.copy(uri = it, artwork = null)) }, "Spotify track link or URI")
        }
    }
}

@Composable
private fun EntryField(value: String, onChange: (String) -> Unit, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = MutedInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp),
            cursorBrush = SolidColor(Sage),
            modifier = Modifier.fillMaxWidth().background(Card, RoundedCornerShape(11.dp))
                .border(1.dp, Outline, RoundedCornerShape(11.dp)).padding(horizontal = 12.dp, vertical = 13.dp),
            decorationBox = { inner -> Box { inner() } }
        )
    }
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
