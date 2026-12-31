# Song Linker

A cross-platform Spotify song-linking automation application for **Android (primary)** and **Windows (secondary)**.

> Working name: Song Linker. Final product branding can be chosen later.

Song Linker lets you create independent two-song links. When a selected primary song is detected during Spotify playback, the app attempts to add its paired follow-up song to the playback queue.

> **Important: Song Linker automation only works with Spotify Premium accounts.** Spotify requires Premium for the API operation that adds a track to the playback queue. Without Premium, automatic queueing will not work.

## How links work

Each link contains exactly two tracks:

`Primary song → Follow-up song`

You can create as many independent links as you need. For example:

- Parabol → Parabola
- Parabola → Schism
- Schism → Lateralus

These are three separate links. The apparent sequence emerges because one link's follow-up is another link's primary; there is no multi-song chain object.

## Product direction

- Premium, minimalist interface with warm pastel colours.
- Light, dark, and system themes.
- Android-first experience; Windows desktop companion.
- Local storage for links and settings; no permanent cloud backend planned.
- Spotify Authorization Code with PKCE; no Client Secret embedded in the app.
- Secure platform-specific token storage.
- Android monitoring service with a low-distraction notification, subject to OS limits.
- Windows background worker and system-tray controls.
- Automated CI builds for Android and Windows.

## Project status

**Foundation in progress.** The repository currently contains product, architecture, Spotify API validation, and contributor documentation. Application source code and installable builds have **not** been created yet.

See:
- [Product specification](docs/PRODUCT_SPEC.md)
- [Architecture proposal](docs/ARCHITECTURE.md)
- [Development plan](docs/DEVELOPMENT_PLAN.md)
- [Spotify API constraints](docs/SPOTIFY_API_NOTES.md)
- [Contributor guide](CONTRIBUTING.md)
- [Agent instructions](AGENTS.md)

## Spotify account and access requirements

- **Every user who wants automatic queueing must have Spotify Premium.**
- Under Spotify's current Personal API tier, the app owner must have Premium and can authorize only up to five additional users. This tier is intended for personal, non-commercial projects.
- A public app intended for general users requires Spotify Business access, business verification, and Spotify approval. Approval is not guaranteed.

The app must display the Premium warning during onboarding and in relevant connection/automation states. Read [the Spotify API notes](docs/SPOTIFY_API_NOTES.md) before implementation or distribution.

## Development

The intended workflow is to build with Gradle and use GitHub Actions for cloud CI, so Android Studio does not need to be installed on the project owner's computer. Exact build commands will be added once the Gradle project is established.

## Security

Never commit Spotify access tokens, refresh tokens, Client Secrets, signing keys, or personal account data. Use PKCE and platform-protected credential storage.

## Licence

No open-source licence has been selected yet. Until one is added, all rights are reserved by default; do not assume the code is available for reuse or redistribution.
