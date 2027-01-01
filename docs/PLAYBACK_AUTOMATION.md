# Playback automation

## Current implementation

The shared automation engine uses the Spotify Web API through platform-specific HTTP clients.

1. Read the currently playing item from `GET /v1/me/player/currently-playing`.
2. Read upcoming queue items from `GET /v1/me/player/queue`.
3. Match the current track against enabled two-track links.
4. Ignore follow-up tracks already present in the first three upcoming queue positions.
5. Add missing follow-ups with `POST /v1/me/player/queue?uri=...`.
6. Re-read playback and queue on the next polling cycle.

The Home screen currently starts or stops a five-second polling loop. Queue writes begin only after the user explicitly presses **Start monitoring**. Disconnecting Spotify stops that loop.

## Duplicate protection and limits

- Follow-up candidates are deterministic and deduplicated by track ID.
- After a successful queue request, the app applies a 30-second local cooldown for that playback occurrence. This covers short delays before Spotify's queue endpoint reflects the change.
- The next poll checks Spotify's actual queue again. If a user clears a follow-up manually, the app can add it again after the cooldown.
- Spotify does not provide an exactly-once queue insertion guarantee. If a request times out after Spotify accepted it, the app cannot know with certainty whether the item was added. The cooldown reduces accidental repeats but cannot eliminate every ambiguous network outcome.
- HTTP 429 responses honour Spotify's `Retry-After` header before another API poll.
- HTTP 403 responses are surfaced as playback access / Premium eligibility errors. Queue insertion requires Spotify Premium.
- No playback command is issued to start, pause, skip, or transfer audio.

## Runtime limitation

The current Start/Stop loop is an in-process worker. It is not yet a persistent Android foreground service or a Windows system-tray worker. Android may suspend or terminate an app in the background, and desktop monitoring ends when the process exits. Do not rely on the current build for uninterrupted background operation.

## Manual acceptance test still required

Use a Spotify Premium test account and a Developer app whose redirect URI and API access are configured:

1. Create one enabled link with a primary track that is not currently playing and a different follow-up track.
2. Connect Spotify and start playback on an active Spotify device.
3. Start Song Linker monitoring.
4. Play the primary track and confirm the follow-up appears in Spotify's queue.
5. Leave the primary track playing for several polling cycles and confirm the follow-up is not repeatedly added.
6. Clear the follow-up manually, wait longer than the 30-second cooldown, and confirm it is offered again while the primary remains current.
7. Pause playback and confirm no queue writes occur.
8. Stop monitoring and confirm subsequent playback changes do not cause Song Linker queue writes.

Never run queue-write tests against a user's personal Spotify account without their explicit consent.
