# Playback automation

## Current implementation

The shared automation engine uses the Spotify Web API through platform-specific HTTP clients. Playback JSON is parsed by direct object scope so nested album and artist IDs cannot be mistaken for the current track or queued track IDs; shared tests cover this Spotify response shape.

1. Read the currently playing item from `GET /v1/me/player/currently-playing`.
2. Read upcoming queue items from `GET /v1/me/player/queue`.
3. Match the current track against enabled two-track links.
4. Ignore follow-up tracks already present in the first three upcoming queue positions.
5. Add missing follow-ups with `POST /v1/me/player/queue?uri=...`.
6. Re-read playback and queue on the next polling cycle.

The Home screen starts or stops monitoring after an explicit user action. Android can also start monitoring after reboot if the user has opted in under Settings and a Spotify connection is stored. Stopping the current session does not change that preference. The interval is configurable in Settings (5, 10, 15, or 30 seconds) and stored locally. The Android service and Windows tray worker read the saved interval on each cycle. Disconnecting Spotify stops monitoring.

## Duplicate protection and limits

- Follow-up candidates are deterministic and deduplicated by track ID.
- The app records a 30-second local cooldown before attempting a queue write and persists it in platform-local settings. This prevents immediate retries if the network times out after Spotify may already have accepted the command, including across an app restart. Expired attempt records are pruned automatically.
- The next poll checks Spotify's actual queue again. If a user clears a follow-up manually, the app can add it again after the cooldown, provided the follow-up is no longer in the first three queue positions.
- Spotify does not provide an exactly-once queue insertion guarantee. If a request times out after Spotify accepted it, the app cannot know with certainty whether the item was added. The persisted cooldown reduces accidental repeats but cannot eliminate every ambiguous network outcome; it may conservatively delay a retry for up to 30 seconds even if Spotify did not accept the original request.
- HTTP 429 responses honour Spotify's `Retry-After` header before another API poll.
- HTTP 403 responses are surfaced as playback access / Premium eligibility errors. Queue insertion requires Spotify Premium.
- No playback command is issued to start, pause, skip, or transfer audio.

## Platform monitoring

- **Android:** Start monitoring launches a user-initiated foreground service with a low-importance, ongoing notification and a Stop action. The service owns its own polling coroutine, so it can continue when the activity is closed. It reloads local links on each poll to see edits. It uses START_NOT_STICKY after process termination. An optional boot receiver starts it after a reboot when the user has opted in and the OS permits the start. Android 14+ declares the specialUse foreground-service type and a subtype describing this user-visible playback-monitoring function. Distribution through Google Play may require review of the declared special-use purpose.
- **Windows:** Closing the app window hides it in the system tray rather than exiting when a tray is available. The tray menu can reopen the app, start/stop monitoring, or exit. If Windows does not support a tray, closing the window exits cleanly. The monitoring worker runs independently of the Compose window and is stopped when the process exits. Monitoring can also be stopped from the Home screen.
- **Both platforms:** Monitoring is user-started by default. Android offers an explicit boot-start preference. Battery management, OS process management, connectivity, Spotify device state, and Spotify API limits can still interrupt monitoring. This is not a guarantee of uninterrupted 24/7 operation.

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

## Diagnostics

The engine keeps a bounded in-memory history of event categories and timestamps for the monitoring session. Events contain no tokens, account identifiers, track IDs, or request bodies. The Home screen displays the latest user-facing status on both platforms.
