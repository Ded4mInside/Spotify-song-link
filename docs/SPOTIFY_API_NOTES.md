# Spotify API — Validation Notes

This document records constraints that affect the product design. Re-check the official Spotify documentation and Developer Dashboard before each release because API policies and access requirements can change.

## Mandatory user-facing requirement

**Song Linker automatic queueing only works with Spotify Premium accounts.** Spotify's Add Item to Playback Queue endpoint explicitly says it only works for users who have Spotify Premium. The application must display this warning before Spotify sign-in and in relevant account/automation states.

Suggested exact UI copy:

> **Spotify Premium required**
> Automatic song queueing in Song Linker only works with Spotify Premium accounts. Spotify does not allow this queue operation for Free accounts.

This requirement is separate from the Spotify API access tier for the developer's app registration. A user's Premium subscription does not by itself grant the app broader API access.

## Current Spotify access tiers

Spotify's current access-tier documentation distinguishes Personal and Business access:

- **Personal tier:** for personal, non-commercial projects. The app owner needs Spotify Premium. The app can be used by the owner and up to five other Spotify users added through User Management.
- **Business tier:** intended for products offered to users generally. Spotify requires a registered business, business verification, and approval of the integration. Approval is not guaranteed.

The Spotify February 2026 developer-access announcement also introduced one Development Mode Client ID per developer, the Premium requirement, up to five authorized users, and reduced endpoint access. The December 2026 access-tier documentation describes the current Personal and Business tiers. Verify the dashboard's current tier and endpoint support rather than relying on old Development Mode assumptions.

**Product implication:** a public GitHub repository or downloadable APK does not make a Personal-tier integration publicly usable. Before promising general public distribution, the project must qualify for and obtain Business access, or be explicitly limited to the app owner and allowed test users under the Personal tier.

## Intended API operations

| Need | Endpoint / flow | Scope or requirement |
|---|---|---|
| Sign in without embedding a client secret | Authorization Code with PKCE | Client ID; registered redirect URI |
| Read current playback | `GET /v1/me/player/currently-playing` or playback state | `user-read-currently-playing` or `user-read-playback-state` |
| Read queue | `GET /v1/me/player/queue` | `user-read-playback-state` |
| Add follow-up to queue | `POST /v1/me/player/queue` | `user-modify-playback-state`; **user must have Spotify Premium** |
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

Before public release, verify:
- Whether the intended app distribution model is eligible for the required Web API access.
- Whether the app has Personal or Business access and which endpoints are available to that tier.
- Whether Business access and business verification have been approved for general public use.
- Whether the intended use and any future monetization comply with current Spotify Developer Terms and Platform Rules.
- Whether the app's use of playback metadata, queue management, branding, and screenshots complies with current Spotify brand and content rules.

Spotify's current documentation says streaming applications may not be commercial. Do not design or market this as a commercial Spotify streaming integration without current policy confirmation/approval.

If Spotify's rules prevent the intended audience from authorizing the app, stop and present the limitation and compliant alternatives. Do not attempt to bypass Spotify access controls, user limits, or tier restrictions.

## Official references

- [Spotify access tiers](https://developer.spotify.com/documentation/web-api/concepts/access-tiers)
- [Spotify user management](https://developer.spotify.com/documentation/web-api/concepts/user-management)
- [Spotify February 2026 developer access update](https://developer.spotify.com/blog/2026-02-06-update-on-developer-access-and-platform-security)
- [Authorization and choosing an OAuth flow](https://developer.spotify.com/documentation/web-api/concepts/authorization)
- [Authorization Code with PKCE](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Get the user's queue](https://developer.spotify.com/documentation/web-api/reference/get-queue)
- [Add an item to the playback queue](https://developer.spotify.com/documentation/web-api/reference/add-to-queue)
- [Get currently playing track](https://developer.spotify.com/documentation/web-api/reference/get-the-users-currently-playing-track)
- [Web API scopes](https://developer.spotify.com/documentation/web-api/concepts/scopes)

*These notes are a planning snapshot, not a guarantee of future API access or approval.*
