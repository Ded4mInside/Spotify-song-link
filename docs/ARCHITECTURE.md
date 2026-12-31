# Song Linker — technical architecture

**Status:** Proposed architecture; validate dependency versions and platform support before implementation.

## 1. Architectural direction

Preferred direction: Kotlin Multiplatform with Compose Multiplatform for shared UI and domain logic, plus platform-specific Android and Windows integrations.

This is a proposal, not a claim that the repository already contains a working build. Before creating the full Gradle project, verify current supported Kotlin/Gradle/Compose versions, Windows packaging options, Android SDK requirements and CI runner compatibility.

### Shared code candidates
- Domain models and validation.
- Independent two-track link repository interfaces.
- Rule matching, conflict resolution and deduplication.
- Spotify API request/response models and API client abstractions where platform-compatible.
- Shared view models/state and most UI.
- Preferences and backup serialization.

### Platform-specific code
- OAuth redirect/deep-link integration and secure token storage.
- Android foreground service, notification channel, reboot handling and lifecycle.
- Windows system tray, startup registration, background worker and protected credential storage.
- Platform packaging and installer configuration.

## 2. Logical layers

1. **Presentation:** Compose screens, navigation, design system, accessibility.
2. **Application/domain:** use cases, monitoring state machine, link matching and conflict policy.
3. **Data:** local database, repositories, preferences and backup/restore.
4. **Spotify integration:** OAuth PKCE, Web API client, playback polling, catalog search and queue insertion.
5. **Platform runtime:** Android service and Windows tray/worker.

Keep Spotify network calls out of composables. Use repository/use-case boundaries so automation can be tested without a real Spotify account.

## 3. Core data model

A saved link is one independent record:

- id: stable local identifier
- primaryTrackId: Spotify track ID
- primaryTrackUri: Spotify track URI
- primaryTitle, primaryArtists, primaryAlbumArt (cached display metadata only)
- followUpTrackId: Spotify track ID
- followUpTrackUri: Spotify track URI
- followUpTitle, followUpArtists, followUpAlbumArt
- enabled: boolean
- createdAt / updatedAt

Do not add parentId, childLinks, trackSequence, branches or a multi-track array to this model.

Track metadata is for display; Spotify IDs/URIs are the canonical selected catalog references. Search results must be selected by the user. Do not infer an ID from a title or reuse a URI from a different market without validating the returned catalog result.

## 4. Automation engine

Model monitoring as an explicit state machine, for example:
- STOPPED
- STARTING
- RUNNING
- PAUSED_NO_DEVICE
- PAUSED_AUTH_REQUIRED
- DEGRADED_NETWORK
- STOPPING
- ERROR

A monitoring cycle should:
1. Obtain current playback state through a permitted endpoint.
2. Ignore null, paused, non-track, or otherwise unsupported states according to product policy.
3. Detect a new playback occurrence, not merely a repeated poll of the same track.
4. Find enabled links whose primaryTrackId matches the current track.
5. Apply a documented deterministic conflict policy if multiple links match.
6. Inspect queue state only if the user's app access permits it.
7. Prevent duplicate queue writes using an idempotency/deduplication record keyed to the playback occurrence and link.
8. Request queue insertion.
9. Record the result and surface actionable status.
10. Respect rate limits and backoff.

Important: Spotify's Add Item to Playback Queue endpoint documents a Spotify Premium requirement and says ordering is not guaranteed when used with other Player API endpoints. Treat queue insertion as a remote side effect, not a transaction. Do not claim exactly-once delivery. Handle uncertain network outcomes conservatively to avoid duplicate additions.

## 5. Spotify authentication and API constraints

### OAuth
Use Authorization Code with PKCE for native Android and desktop clients. Do not ship a Client Secret in either app. Validate the OAuth state parameter, use secure random PKCE verifiers, use S256, validate the redirect URI, and protect refresh tokens using platform-protected storage.

Request only required scopes. The initial playback features are expected to need playback-state read access and playback-state modification access, but confirm the exact current scope requirements against each endpoint before implementation.

Official references:
- PKCE: https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow
- Authorization: https://developer.spotify.com/documentation/web-api/concepts/authorization
- Get queue: https://developer.spotify.com/documentation/web-api/reference/get-queue
- Add to queue: https://developer.spotify.com/documentation/web-api/reference/add-to-queue

### Product and developer-mode release gate
Spotify announced developer-mode restrictions in February 2026, including a Premium requirement for Development Mode, a limit of one Development Mode Client ID per developer, up to five authorized users per Client ID, and reduced endpoint access. Spotify's announcement later stated that some endpoint-access changes for existing integrations were postponed; do not assume every announced restriction has the same effective date. Verify the live dashboard and current official documentation before relying on any endpoint.

The queue-add endpoint documentation states that it requires Spotify Premium. Before committing to a public multi-user distribution plan, verify:
- Whether the selected app registration mode can be used by the intended audience.
- Whether playback-state and queue endpoints are available to that app.
- Whether the five-user Development Mode cap applies.
- Whether Spotify requires extended quota approval for the intended scale.
- Whether the intended use and any future monetization comply with Spotify platform terms.

The Spotify Web API documentation states that commercial streaming integrations are not permitted. Do not design or market this as a commercial Spotify streaming integration without current written policy confirmation/approval. A public source repository does not itself grant API access to the public.

If current Spotify rules prevent the intended audience from authorizing the app, stop and present the limitation and compliant alternatives. Do not evade developer-mode restrictions by sharing credentials, rotating Client IDs, or proxying requests through an unauthorized backend.

## 6. Local persistence

Use a local relational database such as SQLite through a multiplatform-compatible library, subject to current compatibility validation. Store links, preferences and minimal automation event history. Define migrations from the beginning.

Never store access or refresh tokens in the ordinary application database unless the sensitive fields are encrypted with a platform-backed key. Prefer dedicated secure-storage adapters.

## 7. Background execution

### Android
Use a foreground service for ongoing monitoring where allowed and required. Provide a low-noise persistent notification. Check current Android foreground-service type and permission requirements for the target SDK. Reboot auto-start and background launches are subject to OS restrictions; implement only permitted flows and explain when user action is required.

### Windows
Use a managed background worker while the desktop app/tray process is alive. Provide tray controls and optional startup registration. Handle suspend/resume, sign-out and shutdown.

Neither platform can guarantee continuous monitoring in every power, network, OS-policy or account state.

## 8. Testing strategy

Unit tests:
- Link validation and persistence mapping.
- Primary-track matching.
- Repeated polling deduplication.
- Re-trigger behaviour after a new playback occurrence.
- Multiple matching links and conflict policy.
- Cycles and sequential links.
- Token refresh/error mapping.
- Retry-After and rate-limit backoff.

Integration tests:
- Spotify API client with mocked HTTP responses.
- Local database migrations and repositories.
- OAuth callback/state validation.

Manual acceptance:
- Android real device: connect, search/select tracks, save links, start/stop, notification, background behaviour, reboot constraints.
- Windows: connect, search/select, tray lifecycle, startup and stop.
- Spotify account/device states: Premium eligibility, active device, queue insertion, unavailable track, expired authorization and network interruption.

Never run tests that make real queue changes against a user's Spotify account without explicit test consent.

## 9. CI and build delivery

Use GitHub Actions to:
- Run formatting/static checks and unit tests.
- Build Android debug APK.
- Build Windows desktop distribution on a Windows runner.
- Upload artifacts for testing.
- Add signed release packaging only after signing-key handling is designed securely.

Keep signing keys and credentials out of the repository. Use repository secrets only for CI values that genuinely need them; never use CI secrets as a workaround for embedding a Spotify Client Secret in the distributed client.
