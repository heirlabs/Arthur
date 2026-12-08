<p align="center">
  <a href="https://github.com/heirlabs/arthur"><img alt="HEIR" src="https://img.shields.io/badge/HEIR-Arthur-0B1F33?style=for-the-badge"></a>
  <a href="https://github.com/heirlabs/arthur/blob/develop/LICENSE"><img alt="License MIT" src="https://img.shields.io/github/license/heirlabs/arthur?style=for-the-badge&label=license"></a>
  <a href="https://github.com/heirlabs/arthur/actions/workflows/ci.yml"><img alt="Build" src="https://img.shields.io/github/actions/workflow/status/heirlabs/arthur/ci.yml?branch=develop&style=for-the-badge&label=build"></a>
  <a href="https://github.com/heirlabs/arthur/releases"><img alt="Latest release" src="https://img.shields.io/github/v/release/heirlabs/arthur?style=for-the-badge&display_name=tag&label=release"></a>
  <a href="https://github.com/heirlabs/arthur/stargazers"><img alt="GitHub stars" src="https://img.shields.io/github/stars/heirlabs/arthur?style=for-the-badge"></a>
  <a href="https://github.com/heirlabs/arthur/issues"><img alt="Open issues" src="https://img.shields.io/github/issues/heirlabs/arthur?style=for-the-badge"></a>
  <a href="https://github.com/heirlabs/arthur/pulls"><img alt="PRs welcome" src="https://img.shields.io/badge/PRs-welcome-brightgreen?style=for-the-badge"></a>
</p>

<h1 align="center">Arthur</h1>

<p align="center">
  <strong>The personal agent phone from HEIR.</strong>
</p>

<p align="center">
  Arthur is HEIR's SI (Super Intelligence): automated software, not a person.
</p>

<p align="center">
  <a href="#-about">About</a> ·
  <a href="#-what-is-arthur">What is Arthur</a> ·
  <a href="#-features">Features</a> ·
  <a href="#-quick-start">Quick Start</a> ·
  <a href="#-installation">Installation</a> ·
  <a href="#-architecture">Architecture</a> ·
  <a href="#-project-structure">Project Structure</a> ·
  <a href="#-usage">Usage</a> ·
  <a href="#-contributing">Contributing</a> ·
  <a href="#-roadmap">Roadmap</a> ·
  <a href="#-license">License</a> ·
  <a href="#-credits">Credits</a>
</p>

---

## 📖 About

Arthur is the open-source phone software published by [HEIR](https://github.com/heirlabs) from this repository, [heirlabs/arthur](https://github.com/heirlabs/arthur).

It is a phone interface — Home, the built-in apps, and **Ask Arthur** — on a resident agent that runs on the device. The stories and rules live in [`spec/`](spec/index.md). The interface is React. The shell around the generated core is VibeLang on Effect. The on-device agent is [elizaOS](https://github.com/elizaOS/eliza), pinned, not forked.

Arthur is HEIR's SI (Super Intelligence): automated software, not a person.

This tree began as a public MIT copy of the upstream phone project. HEIR's Terms of Service and Privacy Policy in this repository are **placeholders pending legal review**. They are not legal text. Deploy and release workflows that used to target the upstream infrastructure are **inert** (`workflow_dispatch` only) until HEIR has its own hosting, signing, and release accounts.

## 🔎 What is Arthur

Arthur is the name of the assistant on the phone.

| | |
|---|---|
| Project | Arthur |
| Publisher | HEIR, through [heirlabs/arthur](https://github.com/heirlabs/arthur) |
| What you talk to | Arthur, from **Ask Arthur** |
| What Arthur is | HEIR's SI (Super Intelligence): automated software, not a person |
| Where the rules live | [`spec/`](spec/index.md), one story and rule tree |
| Where the agent comes from | elizaOS `develop`, commit `32593d70b1b8142ee46112cc9b09f704f566e36a` |

Arthur does not present itself as a person. Replies, notices, and the voice introduction are software. The disclosure line above is the one to use wherever Arthur is introduced.

## ✨ Features

What this repository actually contains:

- **Ask Arthur.** A conversation on the phone. Type or talk. Arthur asks before it does anything that matters.
- **Home and the built-in apps.** Notes, calendar, reminders, clock, files, maps, browser, messages, photos, camera, and settings, drawn from one design system.
- **An on-device agent pack.** [`apps/agent`](apps/agent) loads the pinned elizaOS runtime. The character in the pack is Arthur.
- **Approvals.** A proposal is shown before a change is carried out. What the owner confirms is what they were shown.
- **A proved core.** Stories and rules in `spec/` are modeled in Quint. The generated core is what the shell and the page run.
- **Phone shells.** Android (launcher and standalone), a thin iOS WebView shell, and a macOS companion live under [`apps/app`](apps/app).
- **A public site.** [`apps/site`](apps/site) is the walkthrough page. Its Terms and Privacy routes render the pending-review placeholders.
- **Tooling in the tree.** [`vibestack/`](vibestack/README.md) is the check, generate, and proof toolchain this project is built with.

Hosted sign-in, inference, and speech in the committed config point at **placeholders** under `placeholder.heir.es`. Those names are not live HEIR services.

## 🚀 Quick Start

Requirements: **Node.js 26 or newer**, **pnpm 10.24.0**, and `openssl` on `PATH`. `pnpm check` also wants Dafny 4.11.

```sh
git clone https://github.com/heirlabs/arthur.git
cd Arthur
pnpm install
pnpm eliza    # once per pinned commit: clone, install, and build eliza
pnpm dev      # Studio, plus the app over the pinned agent
```

The page alone, with no agent and no cloud:

```sh
HEIR_FAKES=1 pnpm --filter @repo/app dev
```

The environment variable is still named `HEIR_FAKES`. Renaming internal identifiers is a later change. The command above is the one that works today.

## 📦 Installation

From a clean checkout:

```sh
corepack enable
corepack prepare pnpm@10.24.0 --activate
node --version    # v26 or newer
pnpm install
pnpm eliza
pnpm --filter @repo/app exec playwright install chromium
```

`pnpm eliza` builds the commit named in [`eliza.lock.json`](eliza.lock.json) outside the repository and links it as `.eliza`. Every worktree can share that build. Typecheck, test, build, and dev say so when it is missing.

`playwright install chromium` fetches the browser that the installed Playwright drives. The browser journeys and the hot-update journey launch it, and they fail without it. Run it again after a Playwright upgrade, because each Playwright release pins its own browser build.

`pnpm check` first builds the packages its types and tests stages read from their `dist/` (`@repo/agent`, `@repo/deployment`, `@repo/design-system`, `@repo/eliza-harness` and `@repo/cloud`), the same tasks CI runs before the app tests. Turbo caches them, so a second run costs nothing when they are up to date.

| Command | What it does |
|---|---|
| `pnpm dev` | Studio and the app, with the pinned agent started for that run |
| `pnpm check` | Builds its prerequisites, then models, proofs, types, tests, traces, and each page explored |
| `pnpm --filter @repo/app exec vitest run test/calendar` | One area's journeys |
| `pnpm cli qa run` | The QA matrix over the agent and a fake phone |

Do not point a new deploy, a release job, or a signing ceremony at the upstream projects. Those workflows in [`.github/workflows`](.github/workflows) that used to do that are inert.

## 🏗️ Architecture

```mermaid
flowchart TB
  person[Person]
  site[Public site<br/>apps/site]
  phone[Phone UI<br/>apps/app]
  arthur[Arthur<br/>Ask Arthur]
  agent[On-device agent pack<br/>apps/agent]
  eliza[elizaOS pin<br/>32593d70]
  spec[Stories and rules<br/>spec]
  ui[Shared UI and tokens<br/>packages/ui]
  cloud[Cloud workers<br/>apps/cloud]

  person --> site
  person --> phone
  phone --> arthur
  arthur --> agent
  agent --> eliza
  spec --> phone
  ui --> phone
  phone -.->|placeholder hosts only| cloud
```

The solid edges are in this repository. The dashed edge is configuration: the committed cloud hosts are placeholders, and the workflows that deployed or released against the upstream accounts do not run on push.

Arthur is HEIR's SI (Super Intelligence): automated software, not a person.

## 🗂️ Project Structure

```text
heirlabs/arthur
├── apps/
│   ├── app/          Phone UI, Android host, iOS shell, macOS companion
│   ├── agent/        On-device agent pack and Arthur's character
│   ├── cloud/        Cloud worker sources. Deploy workflow is inert
│   └── site/         Public page, including Terms and Privacy placeholders
├── packages/
│   ├── ui/           Shared React components
│   ├── design-system/  Tokens for the phone and the site
│   ├── cli/          Project commands, pnpm cli
│   ├── deployment/   Deployment descriptors and the legal placeholder JSON
│   ├── eliza-harness/  Checkout and build of the pinned elizaOS commit
│   └── launcher-records/
├── spec/             Stories, rules, and Quint. The lock file is tool-owned
├── vibestack/        Check, generate, and proof toolchain
├── eliza.lock.json   elizaOS develop @ 32593d70b1b8142ee46112cc9b09f704f566e36a
├── LICENSE           MIT. lalalune and HEIR PTE. LTD. (heirlabs)
└── README.md
```

Application ids are `es.heir.phone` for the launcher, with `.sense`, `.browser`, `.permission.AGENT_IPC`, and the iOS extension `es.heir.phone.extension`.

## ▶️ Usage

Talk to Arthur from **Ask Arthur** on the phone, or run the page locally and exercise one area:

```sh
# the whole check: models, proofs, types, tests, traces, explore
pnpm check

# one journey file, by the area in its name
pnpm --filter @repo/app exec vitest run test/reminders

# the same journeys in a browser project
pnpm --filter @repo/app exec vitest run --project browser test/reminders
```

A journey cites the story it serves, for example `spec/app/ask/`. When a story's heading changes, the citation and the spec change together. `spec/lock.json` is regenerated by the tools. Do not hand-edit it.

Cloud and release entry points:

| Surface | Today |
|---|---|
| Terms and Privacy | Placeholder pages. Pending legal review. Not legal text |
| Cloud hosts in config | `placeholder.heir.es` and `staging.placeholder.heir.es`. Not live services |
| Deploy, site publish, Pixel, and release workflows | `workflow_dispatch` only, and they do not call the upstream projects |
| Update-channel strings checked against `spec/release` | Still the addresses the spec names, so the release checks agree with the spec |

## 🤝 Contributing

Pull requests land on `develop`. Do not force-push. Do not push to `develop` or `main` directly.

1. Branch from `develop`.
2. Keep the disclosure where Arthur is introduced: **Arthur is HEIR's SI (Super Intelligence): automated software, not a person.**
3. Describe Arthur only as HEIR's SI (Super Intelligence): automated software, not a person. Capitalize **Super Intelligence**. Do not give Arthur any other category name.
4. Do not invent figures, metrics, benchmarks, or statistics.
5. Do not remove the MIT notices. `LICENSE` keeps both `Copyright (c) 2026 lalalune` and `Copyright (c) 2026 HEIR PTE. LTD. (heirlabs)`. elizaOS notices stay where the code carries them.
6. Do not add secrets, signing keys, or live credentials. Test fixtures use obvious placeholders such as `test-dummy-value`.
7. Do not retarget a workflow at the upstream GCP projects, Cloudflare account, or release hosts. Those jobs stay inert until HEIR has its own accounts.

```sh
pnpm check
```

Open the pull request against `develop` and say what a person can now see or run.

## 🗺️ Roadmap

This is the state of the tree, not a schedule and not a score.

- [x] Public MIT tree at [heirlabs/arthur](https://github.com/heirlabs/arthur)
- [x] Assistant name Arthur, phone brand HEIR, on the surfaces this change rewrote
- [x] Terms and Privacy replaced with pending-review placeholders
- [x] Upstream deploy and release workflows made inert
- [ ] HEIR's own Terms and Privacy, after legal review
- [ ] HEIR's own hosting, signing, and release accounts, each turned on only when they exist
- [ ] Application ids and package namespaces moved off the upstream ids
- [ ] Update channel retargeted in `spec/release` together with its lock, when HEIR has a channel of its own

## 📄 License

[MIT](LICENSE).

`LICENSE` carries both copyright lines:

```text
Copyright (c) 2026 lalalune
Copyright (c) 2026 HEIR PTE. LTD. (heirlabs)
```

The same pair is in `vibestack/LICENSE` and `vibestack/studio/LICENSE`. See [Credits](#-credits).

## 🙏 Credits

lalalune is the original author of this work. The phone stack uses [elizaOS](https://github.com/elizaOS/eliza), pinned in [`eliza.lock.json`](eliza.lock.json) at commit `32593d70b1b8142ee46112cc9b09f704f566e36a` on branch `develop` of `https://github.com/elizaOS/eliza.git`. heirlabs publishes this fork under the MIT license.

| Who | What | Terms |
|---|---|---|
| **lalalune** | Original author of the phone software. `LICENSE` carries `Copyright (c) 2026 lalalune` | MIT |
| **elizaOS** | The on-device agent, the device package, and the hosted-service clients. Pin: [`32593d70b1b8142ee46112cc9b09f704f566e36a`](https://github.com/elizaOS/eliza/commit/32593d70b1b8142ee46112cc9b09f704f566e36a) on `develop`. Copyright in that project: Shaw Walters and elizaOS Contributors | MIT |
| **HEIR PTE. LTD. (heirlabs)** | This distribution. `LICENSE` also carries `Copyright (c) 2026 HEIR PTE. LTD. (heirlabs)`. HEIR re-licenses the tree it publishes, through [heirlabs/arthur](https://github.com/heirlabs/arthur), under MIT, and keeps the lalalune notice | MIT |

Third-party notices that ship with the phone stay in the licences page and in `apps/app/public/licenses/`. A notice that names an upstream licensee is a record of that licence, not a HEIR claim to it.

---

<p align="center">
  <strong>Arthur</strong><br>
  Arthur is HEIR's SI (Super Intelligence): automated software, not a person.
</p>

<p align="center">
  <a href="https://github.com/heirlabs/arthur">heirlabs/arthur</a>
  ·
  <a href="https://github.com/heirlabs/arthur/blob/develop/LICENSE">MIT</a>
  ·
  <a href="https://github.com/elizaOS/eliza">elizaOS</a>
</p>
