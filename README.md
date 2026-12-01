# PES Editor AIo

**AIo = All in One**, with the **AI** highlighted: this version was built together with an AI (Claude, by Anthropic).

Option file editor for **Pro Evolution Soccer 6** (PC), based on **PES Editor 6.1.1** (Compulsion and contributors, GPL v3). This version adds everything that was missing to work with modern kitserver patches (The Den Patch, PECH Patch and others) from a single program.

> *Resumen en español:* editor del option file de PES 6 basado en PES Editor 6.1.1. Agrega escudos in-game, carpetas por parche, ventana de plantilla con cara/pelo en 3D, selectores de botines y kits con vista previa como en el juego, importación de caras/botines/kits entre parches, exportar/importar equipos y jugadores, y cambiar cuántos equipos tiene cada liga (tabla Team-Position de PES6.exe). La documentación técnica en `docs/` está en español.

## Download and use
1. You need **Java 8 or newer** (JRE).
2. Download the newest `PES.Editor.<version>.AIo.jar` from **Releases** (each new jar adds 0.0.1 to the version: 0.0.1, 0.0.2, 0.0.3 ...).
3. Double-click the jar (or run `java -jar PES.Editor.<version>.AIo.jar`) and open your `KONAMI-WIN32PES6OPT`.
4. The first time, use **Tools > Folders of this patch** > **Auto search** so the editor finds the game folder, the kitserver GDB and the AFS files.

Back up your option file and your game folder before experimenting. The editor makes timestamped backups (`.bak-<date>`) of everything it touches outside the option file, but an extra backup of your own never hurts.

## What it adds (on top of everything in PES Editor 6.1.1)

### Team tab
- It is the first tab, ordered like the game's team selection menu: national teams by region, then club leagues, with a title row per league.
- **Real in-game emblems** (read from the game's AFS), not the default ones.
- **Editable league names and logos**: competition logo and menu buttons, written to `s_text.afs` / `e_text.afs`.
- "Classic" teams show the real name of the national team the patch uses.
- **Right click on a team**:
  - Squad and tactics.
  - Swap slot with another club.
  - **Move to another league (changing league sizes)**.
  - Export team / Import team here.
- **Drag a club above or below another club** (horizontal line) to move its position (shifting intermediate clubs by one slot so the game shows that exact order; dragging between clubs of another league moves it into that league at that exact position). **Drag onto a club** to swap their slots. **Drag onto a league title** to move it into that league (the PES6.exe table is changed, with a backup).
- **Kits... button** (below the stadium):
  - Lists every kitserver kit of the team (`pa`, `pb`, extra kits, variants, goalkeepers), with the **mini-kit drawn the same way as on the game's strip selection screen**.
  - Choose another kit folder of the patch.
  - Import single kits or a whole team from another patch; replace, disable or enable kits.

### Squad and tactics window
- Formation and strategy (from the original editor) plus a **player card**.
- **3D face and hair**: the `.bin` model is drawn with its HD texture; drag with the mouse to rotate.
- **Double-click the face or the hair** to open the **GDB face/hair browser**:
  - Scans every `.bin` in `GDB\faces` / `GDB\hair` and recommends the closest matches to the player's name at the top (with match %, folder filter, search, and live rotatable 3D preview with matching hair).
  - Assigns directly in `map.txt` (optionally with its matching hair/face) without duplicating files already in the GDB.
  - Includes **Import BIN / PNG from file...** for external files (or drop a file directly on the box).
- **Boots**:
  - Side view of the boot with its sole (not the flat texture).
  - Double-click: chooser with thumbnails of **all** the boots in the patch, brand filter and search.
  - Import boots from another patch, as single files or whole folders.
- Buttons:
  - **Edit player**.
  - **Delete player** (asks for confirmation). Removes the player from all his teams; if he was a starter, the best substitute takes his place.
  - **Export player** and **Import player** (`.pes6player`, with face, hair, boots and skin).

### Chants tab
- Every team with its chant (five crowd songs). Which chant a team uses is a table in PES6.exe; the sounds are in `0_sound.afs` or the language sound archive.
- Listen to each song; on the same line, export it (ADX), import another song in its place or delete it (silence it, or take an imported one away). Give a team the chant of another team, import a whole chant (1 to 5 ADX files) or save a chant as ADX.
- Imported sounds go in as afs2fs files (`kitserver\dat\<archive>\`), so the AFS archives are never rewritten; they can be taken away again.
- Chants follow their club when clubs swap slots or move to another league, and travel inside exported teams (`.pes6team`).

### Callnames tab
- Every player with his callname (the recording the commentator says). Filter by team, search, "without callname only".
- Players sorted alphabetically (click a column to sort by ID, team or callname), with their ID.
- Play a player's callname, **export** it as an ADX file or **import** an ADX as his callname (afs2fs file; it goes to a free number when his recording is shared or is one of the patch's own).
- Right click a player > **Share callname**: paste the ID of another player and he gets the same callname.
- Callnames whose recording is empty in this patch show "(no sound here)". **Bring sounds...** copies those recordings from another patch's commentary archive (afs2fs files).
- Exported teams and players carry their callname sounds; on import they are put in where this patch has no sound at that number (or at a free number).

### Tools menu
- **Folders of this patch**: game folder, emblems, GDB and text archives of the open option file.
- **Install core modules (Kitserver 6)**: puts the base kitserver modules in a game folder (for example a clean PES 6). The editor carries Kitserver 6.8.2 itself (`resources/editor/kitserver`), so no other patch is needed; the files can also be taken from another patch. It also makes PES6.exe load kitserver (the same change as kitserver's `setup.exe`, with a backup).
- **Restart as administrator** (Windows): for game folders that need administrator rights.

### Several patches at once
- Each option file remembers its folders (game, emblems, GDB, texts) in `PES6_patches.properties`.
- Two windows can be open at the same time (File > New window).
- Exported teams (`.pes6team`) can be imported into another patch with squad, tactics, emblem, kits, faces and boots.

## Building from source
You need a **JDK 8+**.
```
./build.sh        (Linux / macOS)
build.bat         (Windows)
```
The version is in the file `VERSION`; the result is `dist/PES.Editor.<version>.AIo.jar`. To publish it: GitHub > **Actions** > **Release** > **Run workflow** builds the jar and creates the release for that version (`.github/workflows/release.yml`; pushing a tag equal to the version does the same). The code is in `src/editor/` (package `editor`, Java 8, Swing); images and help are in `resources/`.

## For whoever picks this up (people or AI agents)
**Fork the repository and work in your fork; do not push here.** Changes come back only as pull requests from forks, and the maintainer reviews them (`CONTRIBUTING.md`).

- **`AGENTS.md`**: layout, build, rules the code follows, open items, how to release. Claude Code reads `CLAUDE.md`, which points there.
- **`docs/`**: everything learned about the formats (Spanish; index in `docs/00-indice.md`).
- **`tests/`**: probes and GUI harnesses used to check each feature.

## Technical documentation
`docs/` holds everything learned while building it (written in Spanish):

| Document | Contents |
|---|---|
| `docs/01-option-file-pes6.md` | Option file format: players (every stat with offset, shift and mask), squads, shirt numbers, clubs, kits, formations, emblems. |
| `docs/02-kitserver-gdb.md` | Kitserver 6 and the GDB: `map.txt`, faces and hair (`.bin` mesh format), boots (texture layout), kits (`config.txt`, masks, mini-kits). |
| `docs/03-afs-texturas-juego.md` | Textures inside the AFS files: emblems, league logos, menu buttons (PS2 swizzle). |
| `docs/04-arquitectura-del-editor.md` | New classes, the `.pes6team` and `.pes6player` formats, how to test. |
| `docs/05-descargador-plantillas-plan.md` | Plan for a "squad downloader" from the internet (FotMob): endpoints, fields and how to map them to PES 6. **Not done yet**, a good next task. |
| `docs/06-lecciones-y-trampas.md` | Mistakes made and pitfalls to avoid. |
| `docs/07-cupos-por-liga-pes6exe.md` | The teams-per-league table inside PES6.exe (offsets, validation, how a club is moved to another league). |
| `docs/08-chants-y-callnames.md` | Sound references, AFS and afs2fs, ADX, the chant table in PES6.exe, player callnames and the Edit Mode callname list. |
| `docs/09-modulos-kitserver.md` | Kitserver modules used by The Den and PECH compared with clean PES 6, and what each patch changed in PES6.exe. |

## What i dream for
 A complete patch creator, that can create everything, in a future im aiming for menus, match comentators, stadiums, etc.


## Credits
- **PES Editor 6** © 2006-7 Compulsion; 2011-12 juce (CSV); 2019 PeterC10; 2017-19 lazanet (PSD). GPL v3 license.
- **PES Editor AIo** (2026): javierchileno33 with **Claude** (Anthropic), who wrote the new code and the documentation.
- **Kitserver 6.8.2** © 2003-2020 Juce, Robbie (https://github.com/kitserver/kitserver6): its unmodified binaries are included for "Install core modules", under its license (`resources/editor/kitserver/docs/license.txt`).
- Mini-kit coordinates taken from the **Kitserver 6** source code (Juce, Robbie): https://github.com/kitserver/kitserver6
- The idea of the teams-per-league table in PES6.exe comes from Rechi's **PES6 Team-Position Editor** (2019).
- Thanks to the PES 6 communities and to the makers of The Den Patch and PECH Patch.

This project includes no game or patch files. PES / Pro Evolution Soccer is a trademark of Konami; this is a fan project with no relation to Konami.

## License
GPL v3 (see `LICENSE`), same as PES Editor 6.
