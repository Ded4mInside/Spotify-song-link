# Agent instructions

## Product purpose
Build Song Linker, a polished, local-first Spotify playback automation app for Android first and Windows second. The display name is provisional and must remain easy to change.

## Non-negotiable product rules
- Each saved link is exactly two tracks: one primary/trigger track and one follow-up track.
- Users may create any number of independent links.
- There is no parent chain object, multi-track rule, branching, or merging.
- Sequential behaviour is created when one link's follow-up track is the primary track of another independent link.
- Support light, dark, and system theme modes. Visual style is premium, minimalist, pastel, calm, and accessible; avoid neon, glow, and cyberpunk styling.
- Android is the primary platform; Windows desktop is the secondary platform.
- Store rules locally. Do not introduce a permanent cloud backend unless explicitly approved.
- The app must be usable without editing source code, JSON, or configuration files.

## Engineering expectations
- Prefer Kotlin Multiplatform and Compose Multiplatform for shared UI/domain logic, with platform-specific Android and Windows integrations where required. Validate current Gradle, Kotlin, Compose and packaging compatibility before pinning versions.
- Keep platform-specific lifecycle and secure-storage code behind clear interfaces.
- Use Spotify Authorization Code with PKCE for native clients. Never embed or request a Spotify Client Secret in a mobile/desktop build.
- Request only the Spotify scopes required by implemented features.
- Treat Spotify API access, developer-mode eligibility, endpoint availability, Premium requirements, and platform policy as release gates. Do not bypass restrictions or claim an endpoint is available without checking current official documentation.
- Use the Spotify catalog search results selected by the user; persist the actual returned track ID/URI. Never guess regional track identifiers.
- Treat queue writes as asynchronous external side effects. Handle rate limits, authorization failures, unavailable devices, duplicate triggers, conflicting links, and uncertain request outcomes safely.
- Do not promise uninterrupted background operation. Respect Android foreground-service, reboot, battery and notification requirements and Windows lifecycle rules.
- Store tokens only in platform-protected secure storage. Never log tokens, authorization codes, PKCE verifiers, or secrets.
- No credentials, local cache files, signing keys, or personal data in Git.
- Write tests for rule matching, deduplication, conflict handling, token refresh, and platform-independent automation logic.
- Do not create mock-only screens and describe them as completed functionality.
- Keep documentation aligned with the actual code and clearly mark unimplemented features.

## Workflow
1. Inspect the repository and existing code before editing.
2. Work on a feature branch; do not push directly to `main`.
3. Make small, coherent commits.
4. Run available formatting, tests and builds. Report exact commands and results; never claim tests passed if they were not run.
5. Update documentation when behaviour, setup, architecture, or limitations change.
6. Before adding dependencies or changing architecture, explain why and verify compatibility.
7. Never overwrite user work or discard uncommitted changes without explicit permission.

## Initial milestone
Create a compiling cross-platform application skeleton and design system, then implement Spotify authorization and catalog selection, then the local rule store and automation engine. Keep milestones small and verifiable.
