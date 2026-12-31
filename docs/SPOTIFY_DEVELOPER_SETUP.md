# Spotify Developer setup for Song Linker

Every Song Linker user must configure a Spotify Developer app and provide its Client ID. This keeps the OAuth client registration under the user's own Spotify Developer account rather than making everyone share one app registration.

## Before you start

- Have a Spotify account with an active **Premium** subscription. Premium is required for Song Linker's automatic queue-add operation.
- Use the Spotify account you intend to connect to Song Linker when signing in to the Developer Dashboard.
- Spotify API access is separately governed by the access tier assigned to your Developer app. Creating an app is not a guarantee that every endpoint or audience is approved.

## Create your personal Developer app

1. Open the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard).
2. Sign in with your Spotify account.
3. Choose the option to create a new app.
4. Give it a recognizable name, such as **Song Linker – Personal**, and a short description.
5. Accept the current Spotify Developer Terms and create the app.
6. Open the app's settings and copy the **Client ID**.
7. In Song Linker, paste that Client ID into the Spotify setup field.

Use the Client ID only. Do not paste the Client Secret into Song Linker, a support message, a screenshot, or source control. Song Linker is a native Android/Windows application and must use Authorization Code with PKCE; a Client Secret cannot be kept confidential inside a distributed app.

## Redirect URI

Spotify requires an exact redirect URI to be registered in the Developer Dashboard. Song Linker must display the exact URI for the installed app build; add that exact value under the app's Redirect URIs and save the dashboard settings.

The current Android callback URI is `songlinker://spotify/callback`. Add that exact value under your Spotify app's Redirect URIs and save the dashboard settings. The Android app has a registered deep-link intent filter for this callback. Windows callback registration and end-to-end callback handling are still in progress; this URI should not yet be treated as a completed sign-in flow.

## Connect your Spotify account

After the Client ID and redirect URI are configured in the finished app:

1. Select **Connect Spotify**.
2. Song Linker opens Spotify authorization in your system browser.
3. Review the requested permissions and approve access.
4. Spotify redirects back to Song Linker.
5. Song Linker exchanges the authorization code using PKCE and stores tokens in platform-protected storage.

You should never need to manually copy an access token, refresh token, authorization code, or Client Secret.

## Important Spotify limitations

- **Spotify Premium is required for every listener** who wants Song Linker to add songs to the playback queue.
- Spotify's Personal API tier is intended for personal, non-commercial use. The app owner must have Premium and may authorize only up to five additional users under the current tier rules.
- Personal-tier access does not mean unrestricted public distribution. A service intended for a general audience may need Spotify Business access, business verification, and Spotify approval.
- Each user creating their own Developer app does not bypass Spotify endpoint restrictions, access tiers, rate limits, or the Developer Terms.
- Spotify may change its dashboard workflow and API eligibility rules. Check the current official documentation before setup and release.

Official references:
- [Spotify Developer Dashboard](https://developer.spotify.com/dashboard)
- [Spotify access tiers](https://developer.spotify.com/documentation/web-api/concepts/access-tiers)
- [Spotify user management](https://developer.spotify.com/documentation/web-api/concepts/user-management)
- [Authorization Code with PKCE](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Add an item to the playback queue](https://developer.spotify.com/documentation/web-api/reference/add-to-queue)
