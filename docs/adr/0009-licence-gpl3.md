# ADR 0009: GPL-3.0 with a contributor agreement

- Status: replaced by ADR 0071 on 5 Dec 2026, then by ADR 0094 on 19 Dec 2026, which brings back the GPL-3.0 without the contributor agreement. It was accepted on 19 Nov 2026 and replaced the licence part of decision D5.
- Rules: H3, K14, B2.

## Context

The app is open core: a free public core and a closed premium module that only the Play Store build includes. The core was under MPL-2.0, which lets anyone join the core with closed code. The aim is a licence under which nobody else can do that, while the premium features are still sold by subscription.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| The public core is under the GNU General Public License, version 3 only | Stay with MPL-2.0; GPL-3.0 "or any later version" | Under GPL-3.0 everyone who ships the core must publish all of what they ship. A fork cannot add closed features. "Version 3 only" keeps the terms fixed; I can still move to a later version, because I can relicense |
| I ship the Play build with the closed premium module under my own terms (dual licensing) | Publish the premium code under GPL too; a separate closed add-on app; a paid server | I am not bound by the licence I give to others for my own work. The modules, the two builds and the premium boundary stay as they are. Open premium code can be built with the payment check removed. An add-on app can hold only two or three of the ten features. A server goes against decisions D15 and D16 |
| Every outside contributor agrees to `docs/CLA.md` before the first merge | A signed-off-by line in each commit; a sentence in the README | I may ship a contribution in the closed build only with the right to relicense it. A signed-off-by line does not give that right. A sentence in a README is no act of agreeing |
| For now the agreement is the tick line in the pull request form. A CLA bot with a required check is set up before outside contributions are invited | Set the bot up today | The bot is a GitHub app that I install. Until then I am the only author |
| GPL and AGPL code of other people stays forbidden (rule H3) | Allow GPL libraries, as GPL-3.0 itself would | The Play build mixes in closed code. I can relicense only code I hold the rights to |
| The file header is three lines: the copyright line, the licence in words and the SPDX id `GPL-3.0-only` | The long notice of the GPL appendix | Short, and tools read the SPDX id. The header has no year, so a file made next year passes the same check |

## Result

- `LICENSE` is the official GPL-3.0 text from gnu.org. Every source file starts with the new header and `checkLicenceHeaders` looks for it.
- The allowed licences of shipped libraries are unchanged: Apache-2.0, MIT, BSD and MPL-2.0. All of them may be joined with GPL-3.0 code and with the closed build.
- The closed Google libraries (Play Billing, Cast, Crashlytics) stay in the premium module only. The `core` build has none of them, so anyone can build and share it under GPL-3.0 as it is.
- The name "Tarangini" and the logo are not covered by the licence. A fork needs another name.

## Open points

- The agreement text, the dual licensing setup and the trademark note are written by the maintainer, with no review by a lawyer, and none is planned. The agreement is final as version 1.0 (20 Nov 2026). It has the usual parts of such agreements: a licence and no transfer of copyright, the right to license under other terms, a patent licence, and what the contributor confirms. This closes check C9.
- One merged contribution with no agreement makes the Play build a breach of that contributor's licence. The branch rule that requires the CLA check is the guard, once the bot is there.
- My code that was public under MPL-2.0 before this change (19 Nov 2026, for a few hours) stays usable under MPL-2.0 by anyone who took a copy then.
