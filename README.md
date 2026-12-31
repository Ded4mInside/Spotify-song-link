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

**Initial application skeleton committed; first CI builds are pending.** The repository now contains a shared Compose UI shell, Android and Windows entry points, Gradle configuration, and GitHub Actions build workflows. Spotify authentication, local song-link storage, song search, and automation are not implemented yet.

See:
- [Product specification](docs/PRODUCT_SPEC.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Development plan](docs/DEVELOPMENT_PLAN.md)
- [Spotify API constraints](docs/SPOTIFY_API_NOTES.md)
- [Platform validation](docs/PLATFORM_VALIDATION.md)
- [Contributor guide](CONTRIBUTING.md)
- [Agent instructions](AGENTS.md)

## Spotify account and access requirements

- **Every user who wants automatic queueing must have Spotify Premium.**
- Under Spotify's current Personal API tier, the app owner must have Premium and can authorize only up to five additional users. This tier is intended for personal, non-commercial projects.
- A public app intended for general users requires Spotify Business access, business verification, and Spotify approval. Approval is not guaranteed.

The app must display the Premium warning during onboarding and in relevant connection/automation states. Read [the Spotify API notes](docs/SPOTIFY_API_NOTES.md) before implementation or distribution.

## Development

The repository is configured for Gradle builds and GitHub Actions cloud builds, so Android Studio does not need to be installed on the project owner's computer.

CI commands:
- Android debug APK: `gradle :androidApp:assembleDebug`
- Windows MSI (on a Windows runner): `gradle :desktopApp:packageMsi`

The GitHub Actions workflow installs Gradle 9.6.1 and JDK 17. The first CI run is still required to verify the build configuration.

## Security

Never commit Spotify access tokens, refresh tokens, Client Secrets, signing keys, or personal account data. Use PKCE and platform-protected credential storage.

## Licence

No open-source licence has been selected yet. Until one is added, all rights are reserved by default; do not assume the code is available for reuse or redistribution.
