# ADR 0071: Closed source

- Status: replaced by ADR 0094 on 19 Dec 2026. It was accepted on 5 Dec 2026. Replaces ADR 0009 (GPL-3.0 with a contributor agreement) and decision D31 (open core).
- Decision D108.
- Rules: H2, H3, K14, B2, B4, B7.

## Context

The repo was public under GPL-3.0 with a contributor agreement, and the premium module lived in a second, private repo. That setup needed two repos, a checkout of the private one into `premium/` for the `play` build, and an agreement for every outside contributor. The app has one author and no outside contributions are planned. I now keep the whole app closed, in one private repo.

## Decisions

| Decision | Options looked at | Why |
|---|---|---|
| The repo is private. `LICENSE` is an all rights reserved notice. Every source file starts with the header "Copyright (C) Silicon Circuits. All rights reserved. This file is part of Tarangini, closed source software. See the LICENSE file." | Stay public under GPL-3.0; public with a source available licence | I do not want others to build or ship the code. One owner and one repo is simple |
| The premium module moves into this repo as `premium/`. It stays its own module and the `play` flavour. The `core` and `play` flavours always exist. `core` is the app without the paid features, and `play` is `core` plus `premium`, the Play Store build | Merge the premium code into the core modules; keep a second repo | Paid features stay behind the same hooks (`docs/PREMIUM-HOOKS.md`), so the code stays easy to follow and the tests of the `core` build stay as they are |
| `checkPremiumBoundary` and the module rules stay. Code in `app`, `core` and `feature` must not import premium code, and only the `play` configurations of `app` depend on `:premium` | Drop the check, because it is one repo now | The `core` build must still have no paid features and no closed Google library. This is the way to prove it |
| The contributor agreement is removed (`docs/CLA.md` is deleted). No outside contributions are accepted | Keep the agreement | The agreement existed only so that I could relicense outside code. There is none now |
| Libraries of others keep their own licences. The "Open source licences" screen in Settings and the licence texts stay, because those licences ask for a notice | Drop the screen | Apache-2.0, MIT, BSD and MPL-2.0 all need the notice to ship with the app |
| The licensee allow list stays: Apache-2.0, MIT, BSD, MPL-2.0. GPL and AGPL libraries stay refused (rule H3) | Allow GPL libraries | A GPL or AGPL library would force me to publish the app source, and the app ships closed |
| CI runs on the self hosted Mac runner (`runs-on: [self-hosted, macOS, ARM64]`). The end to end job uses an arm64 emulator image, and a workflow step downloads the SDK command line tools from Google with a fixed checksum, because the org allows only GitHub and Gradle actions | Hosted Linux runner; a Linux self hosted runner | A private repo gets only a few free hosted minutes a month, and the emulator job uses many. The Mac is available, and an arm64 image runs fast on it |

## Consequences

- Docs, rule texts and code comments no longer say "public repo", "GPL" or "open core". The words "core" and "premium" still name the two builds and the boundary between them.
- The header check (rule K14) looks for the closed source header.
- The name "Tarangini" and the logo are mine under the same all rights reserved notice.
- Code that was public before 5 Dec 2026 under MPL-2.0 or GPL-3.0 stays usable under those licences by anyone who took a copy then.
- The repo moves from my own account to the silicon-circuits organisation, whose Mac runner serves its repos. The old private premium repo there is renamed and archived first, so the name is free.
- Security reports go to me in private (`SECURITY.md`). There is no public issue tracker for them.
