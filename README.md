# Song Linker

## Download Song Linker

Choose the installer for your device. These are **preview builds** for testing.

| Platform | Download | For |
| --- | --- | --- |
| **Android** | [Download Android APK](https://github.com/Ded4mInside/Spotify-song-link/releases/download/v0.1.0-preview.1/Song-Linker-Android-preview.apk) | Android phones and tablets |
| **Windows** | [Download Windows MSI](https://github.com/Ded4mInside/Spotify-song-link/releases/download/v0.1.0-preview.1/Song-Linker-Windows-preview.msi) | Windows PCs |

[View preview release and checksums](https://github.com/Ded4mInside/Spotify-song-link/releases/tag/v0.1.0-preview.1)

The Android APK is a debug build. The Windows MSI is unsigned. Real Spotify account and installed-device testing are still pending. Download only the installer for your platform, and verify its checksum against the release if needed. GitHub's source archives are not installers.

**Spotify Premium is required for automatic queueing.** You also need an eligible Spotify Developer app. See the setup guide below.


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
- Local storage for links and settings; portable `.songlink` backup/restore; no permanent cloud backend planned.
- Spotify Authorization Code with PKCE; no Client Secret embedded in the app.
- Secure platform-specific token storage.
- Android monitoring service with a low-distraction notification, subject to OS limits.
- Windows background worker and system-tray controls, with optional per-user launch-at-sign-in.
- Automated CI builds for Android and Windows.

## Project status

**Foundation implementation is in progress.** The repository contains Android and Windows entry points, local link persistence, the independent two-track link model, validation, deterministic queue planning, PKCE authorization, callback state validation, token exchange and refresh, and platform-protected token storage. Spotify catalog search/track selection, playback and queue API clients, a conservative queue automation engine, and Home-screen Start/Stop controls are implemented. Android now has a user-started foreground monitoring service with a persistent Stop notification; Windows now has a tray icon that hides/reopens the window and keeps its monitoring worker alive while the window is hidden. Light, dark, and system appearance preferences plus a configurable, locally saved 5/10/15/30-second monitoring interval are available in Settings. Song-link backup and restore are now available through Android's document picker and the Windows file chooser; restore validates the complete file before replacing local links. Real-account end-to-end behaviour and physical-device acceptance still need verification. Android OS policy/battery limits and Spotify API access-tier restrictions apply.

See:
- [Product specification](docs/PRODUCT_SPEC.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Development plan](docs/DEVELOPMENT_PLAN.md)
- [Spotify Developer setup guide](docs/SPOTIFY_DEVELOPER_SETUP.md)
- [Spotify API constraints](docs/SPOTIFY_API_NOTES.md)
- [Playback automation behaviour](docs/PLAYBACK_AUTOMATION.md)
- [Backup and restore](docs/BACKUP_RESTORE.md)
- [Platform validation](docs/PLATFORM_VALIDATION.md)
- [Release checklist](docs/RELEASE_CHECKLIST.md)
- [Privacy and support](docs/PRIVACY_SUPPORT.md)
- [Contributor guide](CONTRIBUTING.md)
- [Agent instructions](AGENTS.md)

## Spotify setup for every user

Each person using Song Linker must create and own a Spotify Developer app and enter that app's **Client ID** in Song Linker before connecting their Spotify account:

1. Sign in at [Spotify for Developers](https://developer.spotify.com/dashboard) with the Spotify account you intend to use.
2. Create a new app for personal use in the Developer Dashboard.
3. Open the app's settings and copy its **Client ID**.
4. Paste the Client ID into Song Linker's Spotify setup screen.
5. Complete Spotify sign-in in the browser when Song Linker opens the authorization flow.

Song Linker uses Authorization Code with PKCE. **Only the Client ID is entered into the app. Never enter or share the app's Client Secret**; native apps must not embed it. Register `songlinker://spotify/callback` as the redirect URI in your Spotify Developer Dashboard before OAuth can work.

> **Spotify Premium required:** every listener needs Spotify Premium for automatic queueing. Creating a Developer app does not remove this requirement.

A Personal API app is subject to Spotify's current Personal-tier restrictions: the app owner must have Premium and can authorize only up to five additional users. Each user's own app does not automatically grant a developer broader endpoint access or exempt the product from Spotify's policies. A product intended for general public use may require Spotify Business access, business verification, and approval. See [the setup guide](docs/SPOTIFY_DEVELOPER_SETUP.md) and [Spotify API notes](docs/SPOTIFY_API_NOTES.md).

## Development

The repository is configured for Gradle builds and GitHub Actions cloud builds, so Android Studio does not need to be installed on the project owner's computer.

CI commands:
- Android debug APK: `gradle :androidApp:assembleDebug`
- Windows MSI (on a Windows runner): `gradle :desktopApp:packageMsi`

The GitHub Actions workflow installs Gradle 9.6.1 and JDK 17. GitHub Actions builds the Android debug APK and Windows MSI. Check the Actions page for the latest build status.

## Security

Never commit Spotify access tokens, refresh tokens, Client Secrets, signing keys, or personal account data. Use PKCE and platform-protected credential storage.

## Licence

No open-source licence has been selected yet. Until one is added, all rights are reserved by default; do not assume the code is available for reuse or redistribution.
