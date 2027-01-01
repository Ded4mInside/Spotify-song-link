# Backup and restore

Song Linker backups are portable UTF-8 `.songlink` files containing the versioned `SONG-LINKER-1` song-link document.

## Included data

- Each link's stable ID and enabled state.
- Primary and follow-up Spotify track IDs, URIs, titles, artist names, and optional album artwork URL.
- Link creation and update timestamps.

## Excluded data

Backups never include Spotify Client IDs, access tokens, refresh tokens, PKCE verifiers, account identifiers, or other authentication settings. A restored backup therefore does not connect Spotify on the destination device; connect Spotify separately there.

## Export

Open **Settings → Backup & restore → Export backup**. Android opens the system document picker; Windows opens a Save dialog. Save the `.songlink` file somewhere accessible to the destination device.

## Restore

Open **Settings → Backup & restore → Import backup** and confirm the replacement warning before choosing a file.

The importer parses and validates the complete document, rejects unsupported versions, malformed records, invalid track pairs, and duplicate link IDs, and only then replaces the saved link collection. The encoded repository writes the new document as one atomic storage replacement where the platform supports it. If validation fails, the existing saved links remain unchanged.

Restore replaces the destination device's current song links. Export those links first if you may need them later.

## Compatibility

The file is versioned. Future incompatible formats must use a new header/version and retain an explicit migration path rather than silently interpreting an unknown document.
