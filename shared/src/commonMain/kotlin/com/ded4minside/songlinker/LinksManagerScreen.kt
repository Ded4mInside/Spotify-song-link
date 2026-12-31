package com.ded4minside.songlinker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.domain.SongLinkValidator
import com.ded4minside.songlinker.domain.SpotifyTrack

private val LinkInk = Color(0xFF26312D)
private val LinkMuted = Color(0xFF758078)
private val LinkSage = Color(0xFF718879)
private val LinkCard = Color(0xFFFFFFFF)

@Composable
internal fun LinksManagerScreen(
    links: List<SongLink>,
    onSave: (SongLink) -> Unit,
    onDelete: (String) -> Unit,
    onToggle: (SongLink) -> Unit,
    nowMillis: () -> Long
) {
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var primaryUri by remember { mutableStateOf("") }
    var primaryName by remember { mutableStateOf("") }
    var primaryArtist by remember { mutableStateOf("") }
    var followUri by remember { mutableStateOf("") }
    var followName by remember { mutableStateOf("") }
    var followArtist by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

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
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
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
                EntryField(primaryName, { primaryName = it }, "Song title")
                EntryField(primaryArtist, { primaryArtist = it }, "Artist name")
                EntryField(primaryUri, { primaryUri = it }, "Spotify track URI or link")
                LabelText("FOLLOW-UP SONG", 10, LinkSage, FontWeight.Bold)
                EntryField(followName, { followName = it }, "Song title")
                EntryField(followArtist, { followArtist = it }, "Artist name")
                EntryField(followUri, { followUri = it }, "Spotify track URI or link")
                LabelText("Paste a Spotify track URI (spotify:track:…) or open.spotify.com track link. Track search will be added with Spotify sign-in.", 11, LinkMuted)
                error?.let { LabelText(it, 12, Color(0xFF9A443B)) }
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
                modifier = Modifier.fillMaxWidth().weight(1f).background(LinkCard, RoundedCornerShape(22.dp)).padding(24.dp),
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
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                links.forEach { link ->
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
                            ActionChip("Delete") { onDelete(link.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(color = LinkInk, fontSize = 13.sp),
        modifier = Modifier.fillMaxWidth().background(Color(0xFFF4F5F1), RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 12.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) LabelText(placeholder, 13, LinkMuted)
            inner()
        }
    )
}

@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.background(Color(0xFFE9EFEA), RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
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
