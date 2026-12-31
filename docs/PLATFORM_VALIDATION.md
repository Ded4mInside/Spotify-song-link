# Platform and API Validation

**Validation snapshot:** 31 December 2026  
**Status:** Toolchain selected; first CI build still required.

## Kotlin and Compose

The project uses Kotlin Multiplatform with Compose Multiplatform shared UI.

- Compose Multiplatform 1.13.0 documentation lists Android and Windows 10 (x86-64 and arm64) as supported platforms.
- Kotlin 2.5.0 is selected with Compose Multiplatform 1.13.0.
- Android Gradle Plugin 9.1.1 and Gradle 9.6.1 are pinned for the initial build.
- JDK 17 is used for Android and Windows packaging.
- Android compile/target SDK: 37; minimum SDK: 26.
- Windows package target: MSI.

The official Kotlin compatibility guide lists Kotlin Multiplatform 2.5.0 as compatible with Gradle 8.14–9.8.1 and Android Gradle Plugin 8.8.2–9.4.1. The selected Gradle and AGP versions fall within those ranges. Compose Multiplatform 1.13.0 lists Android and Windows support.

Official references:
- [Compose Multiplatform compatibility and supported platforms](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)
- [Kotlin Multiplatform compatibility guide](https://kotlinlang.org/docs/multiplatform-compatibility-guide.html)
- [Kotlin Multiplatform app template](https://github.com/Kotlin/KMP-App-Template)

## Spotify account requirements

The queue-add endpoint explicitly requires Spotify Premium for the user whose playback queue is being modified. This is the basis for the mandatory user-facing warning.

Spotify's current access-tier documentation distinguishes:
- Personal tier: personal, non-commercial use; app owner must have Premium; up to five additional authorized users.
- Business tier: intended for products offered to general users; requires a registered business, business verification, and Spotify approval.

This creates two separate checks:
1. The individual listener must have Spotify Premium for automatic queue insertion.
2. The developer's app registration must have access to the required endpoints and the intended audience.

The project must not be advertised as a general-public Spotify integration until the required Business tier access has been granted. Public source code and public APK distribution do not bypass Spotify's access-tier restrictions.

Official references:
- [Add item to playback queue](https://developer.spotify.com/documentation/web-api/reference/add-to-queue)
- [Spotify access tiers](https://developer.spotify.com/documentation/web-api/concepts/access-tiers)
- [Spotify user management](https://developer.spotify.com/documentation/web-api/concepts/user-management)
- [Spotify developer access update](https://developer.spotify.com/blog/2026-02-06-update-on-developer-access-and-platform-security)

## Build verification still required

The Gradle project and GitHub Actions workflows have been added, but the initial CI build has not yet been observed. Do not call the build setup verified until:
- Android debug APK build succeeds on the CI runner.
- Windows MSI packaging succeeds on a Windows runner.
- Any compiler, SDK, or packaging errors are fixed and the workflows pass.
