# Privacy and support

## Local data

Song Linker stores links, appearance and monitoring preferences on the device. Spotify access and refresh tokens use Android Keystore-backed storage or Windows DPAPI. Disconnect Spotify in Settings to remove the local tokens.

A .songlink backup contains the saved links and track metadata. It excludes Spotify credentials. Treat exported files as personal data and share them only with people you trust. Import replaces the current link collection after validation.

## Network requests

Connecting opens Spotify's authorization page in the system browser. The app contacts Spotify to exchange and refresh tokens, search the catalog, read playback and queue state, and add follow-up tracks when monitoring is enabled. Track artwork is loaded from Spotify's image CDN and cached only in memory for the current session. Spotify processes these requests under its own policies. The project has no permanent cloud backend.

## Troubleshooting

- **Cannot connect** — Check the Client ID and the registered redirect URI `songlinker://spotify/callback`. Confirm the account is authorized for the app in the Spotify Developer Dashboard.
- **Queue access denied** — Automatic queueing requires Spotify Premium. Check the app's Spotify access tier and endpoint permissions as well.
- **No active device** — Start Spotify playback on an available device and check the Home status.
- **Monitoring stopped** — Check Android notification and battery restrictions or the Windows tray. Restart monitoring from Home if the operating system stopped it.
- **Rate limit** — The app waits before retrying. A longer monitoring interval reduces request frequency.

Report reproducible problems in the [project issue tracker](https://github.com/Ded4mInside/Spotify-song-link/issues). Include the app version, platform, steps and visible error message. Remove tokens, authorization codes, Client Secrets and personal account details before posting.
