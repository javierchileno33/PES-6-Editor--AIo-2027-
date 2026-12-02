# AGENTS.md — guide for AI agents (Claude Code, Codex, etc.) and new maintainers

PES Editor AIo is an option-file editor for **Pro Evolution Soccer 6 (PC)**, based on PES Editor 6.1.1 (GPL v3). It works with kitserver patches such as The Den Patch and PECH Patch. It was written by an AI (Claude) together with the maintainer (javierchileno33).

- The UI and this file are in English.
- The deep technical knowledge is in `docs/` (in Spanish; `docs/00-indice.md` is the index).
- Read this file first, then the doc for the area you touch.

> **Fork first.** This repository is the maintainer's.
> - Do **not** push, force-push, tag, release or rewrite history here.
> - Fork it, work in your fork, and send changes back only as a pull request from the fork (see `CONTRIBUTING.md`).
> - The exception is an agent working **for the maintainer, at his request**, in his own sessions.

## Repository layout
| Path | What |
|---|---|
| `src/editor/*.java` | All code, one package `editor`, Java 8, Swing. The original 6.1.1 classes plus the new ones (see `docs/04-arquitectura-del-editor.md`). |
| `resources/editor/` | Data and help of the original editor, plus `kitserver/`: Kitserver 6.8.2 binaries (unmodified, BSD-like license in `kitserver/docs/license.txt`) used by Tools > Install core modules. |
| `VERSION` | The version. **Every new jar given to the user adds 0.0.1** (0.0.6 -> 0.0.7). Also add a `CHANGELOG.md` section. |
| `build.sh` / `build.bat` | Build `dist/PES.Editor.<VERSION>.AIo.jar` (JDK 8+; `javac --release 8`). The editor reads its version from `editor/version.txt`, which the build writes. |
| `.github/workflows/release.yml` | Builds the jar and publishes the GitHub release for `VERSION` ("Run workflow" in the Actions tab, or a pushed tag equal to the version). |
| `docs/` | Knowledge base (formats, offsets, lessons, plans). |
| `tests/` | Probes and GUI harnesses (no test framework; see `tests/README.md`). |

## Build, run, check
```
./build.sh                                   # dist/PES.Editor.<ver>.AIo.jar
java -jar dist/PES.Editor.<ver>.AIo.jar      # opens a file chooser for KONAMI-WIN32PES6OPT
javac --release 8 -encoding UTF-8 -nowarn -d /tmp/chk src/editor/*.java   # shows compile errors (build.sh hides the first attempt's output)
```
- GUI checks run headless with `xvfb-run` and the harnesses in `tests/gui` (screenshots).
- The main window is not resizable and is about **806 x 659**; tab panels use about **780 x 560**. Check that a new panel does not make the window wider.

## Rules the code follows (keep them)
- **Back up before writing anything outside the option file**: `map.txt.bak-<stamp>`, `PES6.exe.bak-<stamp>`, `<file>.bak-<stamp>`. Use one stamp per user action (`ExeLeagues.stamp()`).
- **Never rewrite the game's AFS archives.** Replacements go in as afs2fs files (`kitserver/<afs.root>/<archive>.afs/<entry name>`; see `AfsArchive.install`). Taking one away renames it `.off-<stamp>`.
- **Change PES6.exe only at known offsets, after checking the bytes there** (league table, chant table, kitserver hook). If the exe is not the known v1.0 layout, refuse and explain (`ExeLeagues`, `ChantTable`, `KitserverInstall.cannotHook`).
- In `map.txt`, comment out the old line instead of deleting it, keep the file's encoding and BOM (`GdbAssets.writeLike`), and insert the new line right after the old one.
- Folder names differ in case between patches (`Kitserver` vs `kitserver`): resolve with `GdbAssets.child` / `childFile`.
- Changes to the option file are kept in memory until File > Save. GDB, AFS overrides and PES6.exe are written at once. Say so in the UI.
- Java 8 only (no `var`, no newer APIs). Swing.
- **No `\u` in comments** (paths like `GDB\uni` break the compiler); use `/` in comments.
- UI strings are in English, short and plain.
- Player IDs vs team indexes:
  - Team-tab index: clubs 0..139, national teams 140..203.
  - kitserver/exe team id: national teams 0..63, clubs 64..203 (`PatchConfig.kitId`).

## Where things are (quick map)
| Area | Classes | Doc |
|---|---|---|
| Option file layout | `OptionFile`, `Player`, `Stats`, `Clubs`, `Squads`, `Kits`, `Formations` | 01 |
| Kitserver GDB (faces, hair, boots, kits, map.txt) | `GdbAssets`, `FaceImport`, `BootsChooser`, `KitRender`, `KitsDialog`, `HeadRender`, `BootRender` | 02 |
| Game textures in AFS (emblems, league logos) | `GameEmblems`, `GameTexts`, `LeagueEditPanel` | 03 |
| Team/player packages | `TeamTransfer` (`.pes6team`), `PlayerTransfer` (`.pes6player`) | 04 |
| Leagues and slots in PES6.exe | `ExeLeagues`, `SelectorPages`, `LeagueGroups`, `LeagueMove`, `TeamSwap`, `TeamPanel` | 07 |
| Fixes menu (known game bugs) | `Fixes`, `MasterLeagueFix`, `SelectorPages`, `LeagueSizes` | 06, 07 |
| Sounds: AFS, ADX, chants, callnames | `AfsArchive`, `Adx`, `GameSounds`, `ChantTable`, `Chants`, `ChantsPanel`, `CallnameList`, `CallnameSounds`, `CallnamesPanel` | 08 |
| Kitserver install and exe hook | `KitserverInstall`, `AdminRestart` | 09 |
| Per-patch folders | `PatchConfig` (`PES6_patches.properties` in the working folder) | 04 |

## Open items (good next tasks)
1. **One imported face looks wrong in game** (Palestino's goalkeeper, imported from PECH into The Den and into a clean PES 6). Its files and player record are byte-identical to PECH's, the mesh is sane and it renders fine in `HeadRender`. Waiting for a screenshot from the maintainer.
2. **Edit Mode callname name lists** (`0_text.afs` #485–#492): the format is detected, not verified on real data (the archive is 500 MB). If they do not read, the user can save them with the old "Save lists" code path (see git history) or extract entries 485–492. The Callnames tab works by number either way.
3. **League mode with other league sizes**: done in 0.0.31 (`LeagueSizes`): moves keep `leagues_size.dat` in step and warn without the module. Still to do: offer to install `leagues_size` in patches that lack it (The Den).
4. **Europe pages** (national teams 0–19 / 20–31) are fixed in `LeagueGroups`; read them from the exe table (values 0..3) like the club pairs.
5. **"Descargador de equipos"**: download real squads (FotMob) into `.pes6team`. The plan is in `docs/05-descargador-plantillas-plan.md`.
6. **Master League checks in game**: confirm that `SelectorPages` (0xA847C8) is the Master League team selection, and that moving players out of ids 4784-4999 keeps their stats (both need a new Master League).
7. Not tested on Windows by the AI: Tools > Restart as administrator; Chants: editing one song of a chant shared by several teams.

## Several agents at once (maintainer's sessions)
The maintainer works with more than one agent in parallel (chat sessions, other tools), all pushing to `main`. So:
1. **Start from the latest GitHub version.** Before reading or changing code, and again when a chat is resumed after a pause: `git fetch && git pull --rebase` (a fresh session: clone it). Answer and build on that version, never on an old local copy. Read the new `CHANGELOG.md` sections: another agent may already have done part of the request.
2. **Version:** take `VERSION` *after* pulling and add 0.0.1. If someone pushed meanwhile, rebase again and renumber: your `VERSION` = theirs + 0.0.1, your `CHANGELOG.md` section on top (the file merges with `merge=union`, see `.gitattributes`; check the result).
3. **Push right after each delivery** (small commits), so the other agents see it. `git pull --rebase` just before `git push`.
4. Build the jar you deliver from that pushed commit.
5. On the maintainer's PC, GitHub (Desktop or git) only needs *Fetch / Pull origin* to get these changes; agents here push from their own clone.

## Working with the maintainer
(This applies only to sessions the maintainer runs himself. Everyone else: fork, see `CONTRIBUTING.md`.)
- He writes in Spanish. Answer in Spanish; code, UI and commits in English.
- He does not want the agent to drive his desktop (no computer use); give him step-by-step instructions. Reading and writing files in folders he shares is fine.
- Test before delivering ("sin errores"); deliver the jar and bump `VERSION` each time.
- Releases are automatic: pushing to `main` a commit whose `VERSION` has no release yet makes the Release workflow build the jar and publish it (other pushes do nothing). To publish again, the agent can start the workflow itself: `gh api -X POST repos/javierchileno33/PES-6-Editor--AIo-2027-/actions/workflows/release.yml/dispatches -f ref=main` (or **Actions > Release > Run workflow**).

## Legal
- No game files (PES6.exe, AFS, option files, patch content) go in this repository.
- Kitserver binaries are included unmodified with their license. `refksrv.dll` (referee kits) is a third-party module with unknown license: not included.
- Do not decompile or copy other closed tools (for example PES Editor Deluxe). File formats are learned from the data itself and documented in `docs/`.
