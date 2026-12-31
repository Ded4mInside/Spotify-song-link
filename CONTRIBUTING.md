# Contributing to Song Linker

Thanks for helping improve Song Linker.

## Before making changes

1. Read [AGENTS.md](AGENTS.md), [the product specification](docs/PRODUCT_SPEC.md), and [the architecture](docs/ARCHITECTURE.md).
2. Check [the development plan](docs/DEVELOPMENT_PLAN.md) for the current phase.
3. Keep Spotify API and platform-policy assumptions aligned with [the API notes](docs/SPOTIFY_API_NOTES.md).

## Core product rules

- A song link always contains exactly one primary track and one follow-up track.
- Links are independent. A follow-up may also be the primary track of another independent link.
- Do not introduce multi-track chains, branching, or hidden automatic rule merging.
- Android is the primary client; Windows is the secondary client.
- User-created links and settings remain local unless the product owner explicitly approves a change.
- Do not log or commit credentials, tokens, or personal playback data.

## Engineering expectations

- Prefer small changes with clear commit messages.
- Add or update tests for behavioural changes.
- Keep platform-specific code behind clear interfaces where practical.
- Handle permissions, unavailable devices, API errors, rate limits, and lifecycle restrictions explicitly.
- Do not claim a feature works until it has been built and tested.
- Do not add a dependency without explaining why it is needed.
- Do not silently change the app's data model or rule semantics.

## Pull requests

Include:
- What changed and why.
- Platforms affected.
- Tests and build commands run, with actual results.
- Known limitations or follow-up work.
- Screenshots for material UI changes.

## Security

Report suspected vulnerabilities privately to the repository owner rather than publishing exploit details in an issue. Never include real Spotify tokens, Client IDs belonging to another person, signing keys, or personal account data in issues or commits.
