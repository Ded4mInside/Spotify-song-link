# Song Linker — Development Plan

## Delivery principles

- Build a real, testable application; do not substitute static mock screens for working features.
- Android is the primary experience. Windows is a supported companion desktop client.
- Keep each rule as one independent primary-song → follow-up-song pair.
- Keep user data and credentials local. No permanent cloud backend is planned.
- Prefer small, reviewable commits and automated CI builds.
- Never commit OAuth tokens, signing keys, passwords, or personal Spotify data.
- Automatic queueing requires Spotify Premium for each listener. Public availability additionally depends on Spotify Business-tier approval and endpoint access.

## Phase 0 — Product and platform validation

- [x] Establish product specification and repository guidance.
- [x] Establish initial architecture proposal.
- [x] Verify Spotify queue endpoint's Premium requirement.
- [x] Review Spotify Personal and Business access-tier requirements.
- [x] Select a compatible Kotlin Multiplatform / Compose Multiplatform toolchain.
- [ ] Confirm the project's actual Spotify dashboard tier and endpoint access.
- [ ] Confirm final application identifier and licence with the project owner.

**Exit criteria:** a documented, viable API and build approach before implementation depends on it. Public distribution remains blocked until Spotify access eligibility is resolved.

## Phase 1 — Application foundation

- [x] Create Gradle multi-platform project structure.
- [x] Add shared domain models, validation, matching policy, and repository interface.
- [x] Add shared tests for pair validation and deterministic matching.
- [ ] Add Compose design system, navigation, and theme support.
- [x] Add Android and Windows application entry points.
- [x] Add initial Home / Links / Settings navigation shell.
- [x] Add GitHub Actions Android and Windows build workflows.
- [x] Obtain successful CI builds for Android debug APK and Windows MSI (foundation revision).
- [x] Fix the Android SDK 37 toolchain configuration.
- [ ] Keep both platform builds and shared unit tests green as implementation advances.

**Exit criteria:** both clients launch and show the same functional navigation shell; CI produces test artifacts.

## Phase 2 — Local data and onboarding

- [x] Implement versioned song-link encoding and decoding with corruption checks.
- [x] Add a local repository with create, edit-by-stable-ID, enable/disable, delete, and validated bulk-restore operations.
- [x] Connect private app storage on Android and per-user application storage on Windows.
- [ ] Add user-facing backup export/import flows and settings persistence.
- [x] Implement create, edit, enable/disable, and delete operations in the Links screen.
- [ ] Implement drag/reorder operations.
- [x] Document per-user Spotify Developer app creation and Client ID setup.
- [ ] Implement in-app onboarding and Client ID configuration, including the Spotify Premium warning.
- [ ] Add secure credential-storage abstractions per platform.

**Exit criteria:** users can manage links locally without Spotify authentication.

## Phase 3 — Spotify integration

- [ ] Implement Authorization Code with PKCE.
- [ ] Implement token refresh and secure storage.
- [ ] Implement catalog search and explicit track selection.
- [ ] Persist the exact Spotify track URI selected by the user.
- [ ] Implement playback-state and queue API clients.
- [ ] Add clear handling for account eligibility, API access restrictions, and rate limits.

**Exit criteria:** an authenticated eligible test account can search tracks and read playback/queue state.

## Phase 4 — Automation engine

- [ ] Implement playback observation with configurable polling and backoff.
- [ ] Match the current track against enabled primary tracks.
- [ ] Queue the associated follow-up track.
- [ ] Prevent duplicate queue insertions across repeated polls and app restarts.
- [ ] Reconcile the queue where the API permits.
- [ ] Define and test deterministic behaviour when multiple rules match.
- [ ] Add structured diagnostics without logging tokens or sensitive data.

**Exit criteria:** automated integration tests and manual tests demonstrate correct queue behaviour.

## Phase 5 — Platform lifecycle

- [ ] Android foreground monitoring service with a low-distraction notification.
- [ ] Android boot-start option where permitted by OS policy and user settings.
- [ ] Windows background worker and system-tray controls.
- [ ] Windows startup option and close-to-tray behaviour.
- [ ] Graceful pause/resume across network and Spotify availability changes.

**Exit criteria:** monitoring lifecycle is understandable, controllable, and resilient within OS limits.

## Phase 6 — Release quality

- [ ] Accessibility and responsive-layout review.
- [ ] Light, dark, and system theme review.
- [ ] Error-state and troubleshooting review.
- [ ] Android APK build and installation testing on a physical device.
- [ ] Windows installer build and clean-machine testing.
- [ ] GitHub Actions release workflow.
- [ ] README setup guide, screenshots, privacy notes, and support instructions.
- [ ] Licence selection and release checklist approved by the project owner.
- [ ] Spotify Business access and required endpoint approval for general-public distribution, if the project is to be offered publicly.

## Definition of done

A feature is done only when it is implemented, tested at the appropriate level, documented where necessary, and its limitations are visible to the user. CI status and build artifacts must be reported accurately; never describe an unbuilt artifact as released.
