# CLAUDE.md

Read **AGENTS.md** first: layout, build, rules, open items and how to work with the maintainer.

**Fork first.** Do not push, tag, release or rewrite history in `javierchileno33/PES-6-Editor--AIo-2027-`. Work in your own fork and send a pull request if you want a change to come back (`CONTRIBUTING.md`). Only sessions run by the maintainer himself work on this repository directly.

Short version:
- **Always start from the latest GitHub version** (`git fetch && git pull --rebase`, also after a pause): other agents push to `main` in parallel. See "Several agents at once" in AGENTS.md.
- Build: `./build.sh` → `dist/PES.Editor.<VERSION>.AIo.jar`. Compile errors: `javac --release 8 -encoding UTF-8 -nowarn -d /tmp/chk src/editor/*.java`.
- Every new jar: bump `VERSION` by 0.0.1 and add a `CHANGELOG.md` section. Pushing it to `main` publishes the release by itself (`.github/workflows/release.yml`).
- Knowledge base (Spanish): `docs/00-indice.md`.
- Back up before writing game files; never rewrite AFS archives (use afs2fs files); touch PES6.exe only at known, checked offsets.
- Answer the maintainer in Spanish; code, UI and commits in English. No computer use on his desktop.
