# Tests

There is no unit-test framework: the editor is checked with small programs.

## Probes (`probes/editor/*.java`, package `editor`)
Command-line checks that call the editor classes directly. Build the jar first, then compile and run a probe against it:

```
./build.sh
javac -cp dist/PES.Editor.<ver>.AIo.jar -d /tmp/probes tests/probes/editor/C.java
java  -cp dist/PES.Editor.<ver>.AIo.jar:/tmp/probes editor.C <option file>
```

Run them from a folder holding a `PES6_patches.properties` that points the option file at a **copy** of a game folder (`<option file path>|game=<game folder>`), because several probes write to PES6.exe, `map.txt` and `kitserver/dat`.

| Probe | Checks |
|---|---|
| `A` | AFS entry -> `Adx.decode`; compare with `ffmpeg -i e.adx -f s16le` (it must be identical) |
| `C` | chant table read, `TeamSwap` moves chants, `Chants.freeRef`, `install`, `restore` |
| `M`, `M2` | `LeagueMove` across League A/B pages; chants follow every club |
| `B` | `CallnameSounds.bring` (same number / free number) |
| `K2`, `HK` | `KitserverInstall` with the built-in files; `hook` gives the same bytes as kitserver's `setup.exe` |
| `V`, `F` | face/hair `.bin` mesh sanity and a render of face + hair (`HeadRender`) |
| `T`, `R` | face types of players with GDB faces; byte diff of one player record between two option files |

## GUI harnesses (`gui/*.java`, default package)
They start the editor under `xvfb-run`, open an option file through the file chooser, then click by reflection and save screenshots.
`G6` has the helpers (field access, find button or chooser, wait for dialog, screenshot).

```
javac -cp dist/PES.Editor.<ver>.AIo.jar -d /tmp/gui tests/gui/*.java
xvfb-run -a -s "-screen 0 1600x1000x24" java -cp dist/PES.Editor.<ver>.AIo.jar:/tmp/gui G22 <option file> 98
```

| Harness | Covers |
|---|---|
| `G20` | Team tab, Squad window, Kits window |
| `G21` | League pages in the Team tab (page 1 / page 2) |
| `G22`, `G24`, `G26` | Chants tab: per-song Play / Export / Import / Delete |
| `G25`, `G26` | Callnames tab: sorting, Share callname, Bring sounds, Export/Import callname |
| `G27` | Tools menu and Install core modules |
| `G42` | Sort a league A-Z (needs a writable copy of the game folder: PES6.exe, uni and anthems map.txt; and `gui/editor/Probe42.java`); every club keeps its kits, chant and squad; refuses when the game emblems cannot be read (args: option file, game folder, group key) |
| `G43` | Fixes > League mode: sizes: reads `kitserver\leagues_size.dat` (when `leagues_size.dll` is in `kload.cfg`), compares with PES6.exe and fixes it, with backup (args: option file, game folder, screenshot prefix) |
| `G44` | Fixes > Check everything: report (Master League selector pages in PES6.exe, players in ids 4784-4999, League mode sizes), fix all, check again (args: option file, game folder, screenshot prefix) |
| `editor/ProbeGT` | Logo change (GameTexts.replace): the `.afs` must stay byte-identical and the changed containers must appear as afs2fs files; without afs2fs it must refuse (args: s_text.afs of a writable game copy, its kitserver\dat folder) |
| `G40` | Clean look on a whole squad with Ctrl+A (needs a writable GDB copy and `gui/editor/Probe40.java`); height/weight/skin unchanged, map lines commented out (args: option file, game folder, team list index) |
| `G41` | Kits window > Export kit(s): all kits as .zip, one kit as a folder (args: option file, club index, output folder) |
| `G39` | Team tab > Load emblem with a white-background PNG: asks, removes the background, emblem corner transparent and white inside kept (args: option file, png, club index) |
| `G37` | League/Cup Teams box for all 29 slots (args: option file, Den game folder) |
| `G34` | Squad and tactics: role list with categories and tooltips; Edit player name, shirt, number (refuses a repeated number) (args: option file, club index) |
| `G33` | National regions: move Gales to Africa and back, refuse a middle team, extra slot to the European Cup and back; the exe ends identical (args: option file, writable copy of a Den game folder) |
| `G30` | Folders of this patch: Test shows Correct / Error (args: option file, prefix, game folder 1, game folder 2) |
| `G31` | Team tab league titles with n/20 |
| `G29` | Tab names and menus (File, Tools) after the clean-up |
| `G28` | League tab: Leagues/Cups lists, rename, back to the game's name, logos (args: option file, prefix, game folder) |

Some harnesses still have the maintainer's scratch paths (`/tmp/ex/e.adx` is any ADX file, `/tmp/other/dat/s_sound.afs` is another patch's commentary archive). Change them before running.

Game files are **not** in this repository. Use your own copies of a PES 6 install and patch, never the originals.
