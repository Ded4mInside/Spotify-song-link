# Song Linker — Development Plan

## Delivery principles

- Build a real, testable application; do not substitute static mock screens for working features.
- Android is the primary experience. Windows is a supported companion desktop client.
- Keep each rule as one independent primary-song → follow-up-song pair.
- Keep user data and credentials local. No permanent application backend is planned.
- Prefer small, reviewable commits and automated CI builds.
- Never commit OAuth tokens, signing keys, passwords, or personal Spotify data.

## Phase 0 — Product and platform validation

- [x] Establish product specification and repository guidance.
- [x] Establish initial architecture proposal.
- [ ] Validate Spotify developer dashboard requirements and app access limits for the intended distribution model.
- [ ] Validate required Spotify Web API endpoints and account eligibility.
- [ ] Validate Kotlin Multiplatform / Compose Multiplatform plugin versions and Windows packaging.
- [ ] Confirm application identifier and final licence with the project owner.

**Exit criteria:** a documented, viable API and build approach before implementation depends on it.

## Phase 1 — Application foundation

- [ ] Create Gradle multi-platform project structure.
- [ ] Add shared domain models and repository interfaces.
- [ ] Add Compose design system, navigation, and theme support.
- [ ] Add Android and Windows application entry points.
- [ ] Add unit-test and CI workflows.
- [ ] Produce a first successful Android debug APK and Windows development build.

**Exit criteria:** both clients launch and show the same functional navigation shell.

## Phase 2 — Local data and onboarding

- [ ] Implement local persistence for song links and settings.
- [ ] Implement create, edit, enable/disable, reorder, and delete operations.
- [ ] Implement backup and restore with schema versioning.
- [ ] Implement onboarding and Spotify Client ID configuration.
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

## Definition of done

A feature is done only when it is implemented, tested at the appropriate level, documented where necessary, and its limitations are visible to the user. CI status and build artifacts must be reported accurately; never describe an unbuilt artifact as released.
