<!--
SPDX-FileCopyrightText: 2026 4rtofl

SPDX-License-Identifier: MPL-2.0
-->

<p align="center">
  <a href="https://gasho.app">
    <img src="./assets/readme/logo.svg" width="76" height="76" alt="Gasho logo" />
  </a>
</p>

<h1 align="center">Gasho Mobile</h1>

<p align="center">
  <strong>An iOS and Android app for following and prompting your AI coding agents.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/status-in%20development-fe9a00" alt="Status: In development" />
  <img src="https://img.shields.io/badge/license-MPL--2.0-08C" alt="License: MPL-2.0" />
  <img src="https://img.shields.io/badge/iOS%20%7C%20Android-4493F8" alt="Platforms: iOS, Android" />
  <a href="https://github.com/4rtofl/Gasho.Mobile"><img src="https://img.shields.io/github/stars/4rtofl/Gasho.Mobile?style=flat&label=%E2%98%85&color=08C" alt="GitHub stars" /></a>
</p>

<p align="center">
  <sub><a href="./README.md">日本語</a> · <strong>English</strong></sub>
</p>

<p align="center">
  <a href="https://gasho.app"><strong>Website</strong></a> ·
  <a href="https://gasho.app/download/">Download for desktop</a> ·
  <a href="https://gasho.app/docs/">Docs (ja)</a> ·
  <a href="https://github.com/4rtofl/Gasho.Epic/issues">Issues</a>
</p>

**Gasho Mobile** is the mobile app for [Gasho](https://gasho.app), which runs AI coding agents such as Claude Code and Codex in parallel. It is built with Kotlin Multiplatform and Compose Multiplatform, so iOS and Android share the same UI code.

> [!NOTE]
> This app is **in development and has not been released**. It is not available on the App Store, TestFlight, or Google Play. To use Gasho today, get the [desktop app](https://gasho.app/download/).

## How it works

Agents run on a Mac or Linux machine with `gasho-daemon` installed, not on your phone. The app connects to your own Gasho server (`gasho-hub`) to receive conversations and status and to send prompts.

```mermaid
flowchart LR
  mobile["Gasho Mobile<br/>iOS / Android (in development)"] <--> hub["Gasho server<br/>gasho-hub"]
  desktop["Desktop app<br/>Gasho Canary"] <--> hub
  hub <--> daemon["gasho-daemon<br/>Mac / Linux machine"]
  daemon <--> agents["AI agents<br/>Claude Code, Codex, etc."]
```

## What the app does

The code in development includes these screens and actions:

- **Check your sessions on Home.** See sessions waiting for a reply, notifications, connected machines, and token usage together.
- **Read conversations and send prompts.** Attach photos and files, and respond to permission requests, questions, and plan approvals.
- **Start new sessions.** Register or clone repositories and switch worktrees from the app.
- **View files and the branch graph.** You can also edit and save files in place.
- **Use it on tablet-width screens.** On wide screens, the sidebar stays visible.

Push notifications are not supported yet. Screens added by plugins do not run inside the app and open in a browser instead.

## Use Gasho today

The **Gasho Canary** desktop app is available for macOS, Windows, and Linux.

1. Get the app from the [download page](https://gasho.app/download/).
2. Follow [Getting Started](https://gasho.app/docs/) (ja) to set up the Gasho server and `gasho-daemon`.

You can also try the workflow in the [browser demo](https://gasho.app/start/) before installing.

To run a development build of the mobile app, see [docs/development.md](./docs/development.md) (ja).

## Documentation

Guides to using Gasho are on the official website:

- [Getting Started](https://gasho.app/docs/) (ja): Install to first prompt
- [How It Works](https://gasho.app/how-it-works/) (ja): Data flow, privacy, and self-hosted setup
- [FAQ](https://gasho.app/faq/) (ja)

## Development & Contributing

Gasho is split across several repositories. Issues and the rules shared by all of them are managed in [4rtofl/Gasho.Epic](https://github.com/4rtofl/Gasho.Epic). The documents below are in Japanese.

- Contribution guidelines, CI & getting an APK: [CONTRIBUTING.md](./CONTRIBUTING.md)
- Requirements and commands to run and test: [docs/development.md](./docs/development.md)
- Modules and architecture: [docs/architecture.md](./docs/architecture.md)
- Screens and build order: [docs/screens.md](./docs/screens.md)
- Decisions and their reasons: [docs/decisions.md](./docs/decisions.md)

## License

Licensed under the [Mozilla Public License 2.0 (MPL-2.0)](./LICENSE). Copyright notices for bundled fonts, icons, sounds, and other third-party files are in [REUSE.toml](./REUSE.toml), and the license texts are in [LICENSES/](./LICENSES/).
