# Spotify API — Validation Notes

This document records constraints that affect the product design. Re-check the official Spotify documentation and Developer Dashboard before each release because API policies and access requirements can change.

## Intended API operations

| Need | Endpoint / flow | Scope or requirement |
|---|---|---|
| Sign in without embedding a client secret | Authorization Code with PKCE | Client ID; registered redirect URI |
| Read current playback | `GET /v1/me/player/currently-playing` or playback state | `user-read-currently-playing` or `user-read-playback-state` |
| Read queue | `GET /v1/me/player/queue` | `user-read-playback-state` |
| Add follow-up to queue | `POST /v1/me/player/queue` | `user-modify-playback-state`; Spotify Premium is required by the endpoint documentation |
| Search for tracks | Spotify catalog search endpoint | Verify current availability and scopes in official docs |

## Authentication

Mobile and desktop applications cannot safely keep a Spotify Client Secret. Use Authorization Code with PKCE (S256), validate the OAuth `state` value, use an exactly registered redirect URI, and store refresh tokens in platform-protected storage.

Never place a Client Secret, access token, refresh token, or signing credential in source control or a distributable binary.

## Queue and playback constraints

- Spotify documents the Add Item to Playback Queue endpoint as Premium-only.
- The queue endpoint's documentation warns that execution order is not guaranteed when used alongside other Player API endpoints.
- A successful queue request is an acknowledgement, not proof that the desired track will remain in the queue. Reconciliation must account for races and API limitations.
- The app must not promise reliable automation for accounts or playback situations where Spotify denies the required endpoint.
- Respect HTTP 401, 403, 429, network failures, and any Retry-After guidance. Use bounded backoff; do not aggressively poll.
- Spotify's market behaviour should be authoritative. Search results must be selected by the user and the exact returned track URI stored; do not fabricate IDs or assume a US catalogue.

## Distribution and policy gate

Spotify's current documentation includes platform policy restrictions and access requirements. Before public release, verify:
- Whether the intended app distribution model is eligible for the required Web API access.
- Whether Spotify's current Development Mode user/app limits or review requirements apply.
- Whether the intended personal/non-commercial use is permitted under current Spotify Developer Terms and Platform Rules.
- Whether the app's use of playback metadata, queue management, branding, and screenshots complies with current Spotify brand and content rules.

If public distribution is not permitted under the access tier available to this project, stop and present the limitation and viable compliant options. Do not attempt to bypass Spotify access controls or user limits.

## Official references

- [Authorization and choosing an OAuth flow](https://developer.spotify.com/documentation/web-api/concepts/authorization)
- [Authorization Code with PKCE](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Get the user's queue](https://developer.spotify.com/documentation/web-api/reference/get-queue)
- [Add an item to the playback queue](https://developer.spotify.com/documentation/web-api/reference/add-to-queue)
- [Get currently playing track](https://developer.spotify.com/documentation/web-api/reference/get-the-users-currently-playing-track)
- [Web API scopes](https://developer.spotify.com/documentation/web-api/concepts/scopes)

*These notes are a planning snapshot, not a guarantee of future API access or approval.*
