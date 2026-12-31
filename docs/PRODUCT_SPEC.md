# Song Linker — Product specification

**Status:** Initial product baseline  
**Working name:** Song Linker (temporary; final brand name TBD)  
**Platforms:** Android primary, Windows secondary  
**Product model:** Local-first, no permanent cloud backend planned

## 1. Product summary

Song Linker lets a listener define automatic two-track links. When a selected primary track becomes the currently playing track, the app adds the selected follow-up track to the Spotify playback queue, subject to Spotify API permissions, account eligibility, active-device state, and platform policy.

**Mandatory account warning: Song Linker automatic queueing only works with Spotify Premium accounts.** Spotify's Add Item to Playback Queue endpoint explicitly requires Premium. This warning must be visible before the user connects Spotify, in the account/connection area, and whenever automation is blocked by account eligibility. Do not imply that a Free account can use automatic queueing.

The app should make this automation accessible to non-programmers. Users should not need Python, a terminal, source-code edits, or manual JSON configuration.

## 2. Core concept: independent two-track links

A link contains exactly:
- **Primary track:** the track whose playback triggers the rule.
- **Follow-up track:** the track to add to the playback queue.

Users may create unlimited independent links. Links are not nested and do not contain more than two tracks.

Example:
- Parabol → Parabola
- Parabola → Schism
- Schism → Lateralus

These are three independent links. The apparent sequence occurs because the follow-up track in one link is also the primary track in another.

Each link should support create, edit, enable/disable, delete, and (if useful for presentation) reorder. Reordering must not imply nested or multi-track semantics.

## 3. Primary user journeys

### First launch
1. Welcome screen explains what the app does and its Spotify/API limitations.
2. Display a clear warning: **"Only works with Spotify Premium accounts. Spotify Premium is required for automatic queueing."**
3. Explain any current Spotify API access-tier and authorized-user restrictions that apply to this app registration.
4. User enters their Spotify Client ID, if required by the approved distribution/authentication model.
5. User connects Spotify through the system browser using OAuth Authorization Code with PKCE.
6. App validates access and explains missing permissions or account eligibility clearly.
7. User reaches the dashboard.

### Create a link
1. Open the link editor.
2. Search Spotify for the primary track.
3. Select the exact catalog result, showing title, artist, album art and relevant metadata.
4. Search for and select the follow-up track.
5. Review the pair and save.
6. The app stores the selected Spotify track identifiers/URIs, not a guessed title-based identifier.

### Run automation
1. User starts monitoring.
2. App observes playback state using permitted Spotify endpoints.
3. When a primary track is detected, the engine finds the matching enabled link.
4. Engine checks recent trigger state and queue state where permitted, then safely requests queue insertion.
5. UI reports success, skipped duplicate, or actionable failure.
6. Monitoring continues while platform lifecycle rules permit.

## 4. Main screens

Use a simple navigation model with three primary destinations:
- **Home:** Spotify connection, monitoring status, active-link count, start/stop control, recent activity and clear setup/error states.
- **Links:** list of independent two-track links, create/edit/enable/disable/delete.
- **Settings:** theme, Spotify connection, monitoring preferences, startup, notification, backup/restore and about.

Do not create separate "Chains" and "Rules" destinations for the same data. Use "Links" consistently to reinforce that every item is one independent two-track pair.

## 5. Design direction

- Premium, minimalist, calm and polished.
- Pastel accents: warm ivory, sage, powder blue and muted lavender in light theme; soft charcoal with muted sage/blue/lavender accents in dark theme.
- Spotify green is reserved primarily for Spotify identity and connection status.
- Restrained rounded cards, subtle elevation, clear typography, generous spacing and accessible contrast.
- No neon typography, glow effects, cyberpunk styling or excessive gradients.
- Support light, dark and follow-system appearance.
- Motion should be subtle, purposeful and respect reduced-motion/accessibility preferences.

## 6. Android requirements

- Foreground service for active monitoring when required by Android; show a quiet, minimized persistent notification with clear status and a stop action.
- Offer automatic start after reboot only where current Android versions and OS rules permit it.
- Explain battery-optimization and background restrictions without misleading users.
- Handle service recreation, permission changes, connectivity loss and process death gracefully.
- Do not promise guaranteed 24/7 execution; document OS and Spotify limitations.

## 7. Windows requirements

- Desktop UI with the same product model and visual language.
- Background monitoring worker and system-tray presence.
- Optional launch-at-login.
- Closing/minimizing the window should have a clearly communicated effect; preferred behaviour is minimize to tray while monitoring continues.
- Provide explicit Stop/Quit controls.

## 8. Settings

- Spotify connection and disconnect/re-authenticate.
- Theme: system, light, dark.
- Monitoring interval, with safe defaults and respect for Spotify rate limits.
- Duplicate prevention and conflict policy.
- Startup behaviour.
- Notification preference, within OS requirements.
- Local backup and restore.
- About, privacy, licence and project links.

## 9. Reliability and edge cases

Provide understandable handling for:
- Expired/revoked authorization and refresh failures.
- Missing scopes or unavailable Spotify endpoints.
- No active Spotify playback device.
- Spotify Premium/account eligibility requirements; clearly state that automatic queueing is unavailable without Premium.
- Track not available in the user's catalog/market.
- Queue insertion failure or uncertain outcome.
- HTTP 429 rate limiting and Retry-After.
- Internet loss and recovery.
- Duplicate trigger observations and repeated polling.
- Two or more enabled links with the same primary track.
- Cycles in user-created links.
- Android service termination or Windows worker shutdown.

Conflict handling must be deterministic and documented. Never enqueue the same follow-up repeatedly just because the polling loop observes the same playing track. A later genuine playback of the primary track should be eligible to trigger again according to the configured policy.

## 10. Privacy and storage

- Store links and preferences locally.
- Store OAuth tokens using Android Keystore-backed storage and an appropriate Windows protected-storage mechanism.
- Do not log credentials or sensitive playback data.
- Provide disconnect behaviour that clears locally stored tokens.
- Backups must clearly warn users that exported data may contain personal rule data; never export OAuth tokens by default.

## 11. Distribution and acceptance

- Public source repository with setup, privacy, limitations, contribution and licence documentation.
- CI builds for Android APK and Windows desktop package when the project is ready.
- Release notes and checksums for published builds.
- No release claim until real-device testing has covered Spotify authentication, catalog selection, queue insertion, background operation and recovery.
- Confirm the Spotify API access tier permits the intended audience before describing the app as publicly available.

## 12. Explicit non-goals

- No multi-song rule object or nested chain builder.
- No branch/merge graph editor.
- No permanent hosted backend in the initial product.
- No requirement for Android Studio on the user's development machine.
- No fabricated Spotify playback state or fake queue success.
