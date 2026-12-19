# ADR 0094: Open source under the GPL-3.0, everything free

- Status: accepted, 19 Dec 2026. Replaces ADR 0071 (closed source) and the open core parts of ADR 0009 (GPL-3.0 with a contributor agreement). Replaces decisions D5, D7, D14, D16 and D108.
- Decision D153.
- Rules: H2, H3, H10, H11, K14, B4, B7.

## Context

The repo was private and closed source, with a free `core` build and a `play` build that added the `premium` module. The plan was to sell the premium features by subscription. Nothing is sold, and I want others to be able to read, build and improve the app. The premium module held only the S3 source, and it was locked in a release build, so a person who installed a release could not use it.

## Decisions

| Decision | Options looked at | Why |
|---|---|---|
| All code is under the GPL-3.0-only. `LICENSE` is the GPL-3.0 text, and every source file starts with the GPL-3.0 header from before ADR 0071. `checkLicenceHeaders` checks it | MPL-2.0; Apache-2.0; GPL-3.0 or later | The GPL keeps every copy and every changed version free. "Only" keeps the terms fixed, the same choice as in ADR 0009 |
| Everything is free. There is no premium tier, no subscription and no lock. `PremiumGate` is removed | Keep a gate for later | A lock in a GPL app can be removed by anyone, and a lock helps nobody when nothing is sold |
| One build. The `core` and `play` flavours are removed. Tasks are `assembleDebug`, `assembleRelease` and `:app:licenseeAndroidRelease` | Keep two flavours | There is one set of code, so a second flavour only doubles the build |
| The premium module becomes `:source:s3` (package `com.siliconcircuits.tarangini.source.s3`). A storage source module may use only `core:domain` and `core:ui`, and only `app` may use it. `checkPremiumBoundary` is removed | Move the S3 code into `core:data` | A storage source stays behind the hooks (`docs/HOOKS.md`), so a new kind of storage is one more module and nothing else changes |
| The saved S3 file `s3_connection.properties`, its keys, the Keystore alias `tarangini_s3` and the application id stay as they are | Rename them with the package | An installed app keeps its connection and its library after the update |
| The hooks `CrashReporter`, `EqualizerBands` and `CrossfadeLength` move to `core.domain.hook` and are bound once in `HookModule` of the app | Remove them | They keep the rules for crash reports and the seams for a ten band equalizer and crossfade in one place |
| No closed source library ships in the app: no Play Billing, Cast, Firebase or Play services | Allow them in a separate build | A GPL app cannot ship closed code, and the app must build from this repo alone |
| The licensee allow list stays: Apache-2.0, MIT, BSD and MPL-2.0. Each can be combined with the GPL-3.0 | Add LGPL and GPL-3.0 | No library needs them now. A new licence is a choice to make in its own issue |
| The contributor agreement stays removed. A contribution is under the GPL-3.0-only, the licence of the repo | Bring the agreement back | It existed so that I could relicense outside code for the closed build. There is no closed build now |
| The name "Tarangini" and the logo are not covered by the GPL. A fork uses its own name and icon (`TRADEMARKS.md`) | Say nothing | People must be able to tell this app from a changed copy |
| CI and releases run on GitHub hosted runners (`ubuntu-24.04`). The token is read only by default. Actions are pinned by commit hash, and only GitHub's own actions and `gradle/actions` are used. No workflow uses `pull_request_target` or a secret. Only a push to `main` writes the Gradle cache | Keep the self hosted Mac runner | A public repo gets hosted minutes for free. A pull request from a fork must never run on my own machine or reach a secret |
| A tag `v<version>` builds the unsigned release APK and attaches it, with its R8 mapping file and a checksum, to a GitHub release. Only the job that makes the release can write | Sign in CI with a key in the secrets | No secret is kept in GitHub. A person signs the APK with their own key |

## Consequences

- ADRs written before this one may still name `premium`, the `core` and `play` builds or `PremiumGate`. Read them with this ADR: the S3 code is in `source/s3`, there is one build, and there is no gate.
- The app links to the source code again, in the text of the open source licences screen.
- The Play listing draft no longer speaks of a subscription.
- The git history holds the closed source period. Code from that time is published under the GPL-3.0 with this change.
