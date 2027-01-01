# Release checklist

Song Linker is currently a development build. A successful CI build does not establish Spotify approval, Google Play approval, or installed-device acceptance.

## Build release candidates

The manually dispatched **Song Linker release candidate** GitHub Actions workflow builds a signed Android APK and a Windows MSI. Each artifact includes SHA-256 checksums. The workflow does not publish a release.

Configure these repository Actions secrets before running the Android job.

- `SONG_LINKER_KEYSTORE_BASE64` contains the base64-encoded release keystore.
- `SONG_LINKER_STORE_PASSWORD` contains the keystore password.
- `SONG_LINKER_KEY_ALIAS` contains the signing key alias.
- `SONG_LINKER_KEY_PASSWORD` contains the key password.

Keep the keystore and passwords private and backed up securely. Never commit them. The Windows MSI is currently unsigned. Arrange Windows code signing separately before public distribution if required.

For local signing, provide `SONG_LINKER_KEYSTORE` as the keystore path and the other three values as environment variables, then run `gradle :shared:jvmTest :androidApp:assembleRelease`. Windows packaging requires a Windows host and JDK 17. Run `gradle :desktopApp:packageMsi`.

## Acceptance before publishing

- [ ] Confirm the application ID, product name, version and licence with the owner.
- [ ] Verify the latest CI run and record the candidate commit and checksums.
- [ ] Install the signed APK on a physical Android device. Verify notification permission, foreground monitoring, stop, process recreation, battery restrictions and opt-in reboot behavior.
- [ ] Install the MSI on a clean Windows machine. Verify tray actions, startup preference, URI callback routing and uninstall.
- [ ] With an explicitly authorized Spotify Premium test account, verify PKCE sign-in, refresh, catalog search, active-device detection, queue insertion and duplicate protection.
- [ ] Verify backup and restore on both platforms, including invalid backup handling.
- [ ] Review accessibility, small screens, dark mode and error messages on both platforms.
- [ ] Confirm Spotify app access and intended audience in the Developer Dashboard. Obtain Business access where required for public distribution.
- [ ] Review Android special-use foreground-service declarations and any Google Play requirements.
- [ ] Prepare release notes and publish only after owner approval.

## References

- [Spotify access tiers](https://developer.spotify.com/documentation/web-api/concepts/access-tiers)
- [Android foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Android background start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
