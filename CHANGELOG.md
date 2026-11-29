# Changelog

## 0.0.1 AIo (2026-11-29)
First published version. Based on PES Editor 6.1.1. The whole user interface is in English.

- In-game emblems in the Team tab (read from the game's AFS).
- Per-patch folders (game, emblems, GDB, text AFS) with auto search; two windows at once.
- Team tab first and ordered like the game menu, with league titles; the Emblem, Logo and Stadium tabs were removed.
- Editable league names and logos (option file, `uni\map.txt`, `s_text.afs`/`e_text.afs`).
- Real names of the "Classic" national teams.
- Swap the slots of two clubs (drag one onto the other): registration, kits, tactics, squad, emblem and the kitserver `map.txt` files.
- Export/import teams between patches (`.pes6team`), with faces/hair (plus their HD PNG), boots, skins and kits.
- Squad and tactics window with a player card:
  - 3D face and hair (the `.bin` mesh) that you can rotate.
  - Face/hair import: BIN (required) / HD PNG / BIN + PNG.
  - Boots shown as a boot, a chooser with every boot in the patch, and import from another patch.
  - Delete, export and import a player (`.pes6player`).
- Kits button: mini-kits drawn like the kitserver does, choose a folder, import/replace/disable kits.
- Two-page groups are shown as in the game's team selector: Europe page 1 / page 2 and League A / League B are separate groups (20 teams per page); League B can be emptied and refilled.
- Chants tab: each team's chant (PES6.exe table) with its five songs; per song Play / Import / Delete; copy from another team, import/save ADX, remove imported sounds. Chants now follow clubs in swaps, league moves and team export/import.
- Callnames tab: players sorted alphabetically with their ID; callnames by name, number or copied from another player; right click > Share callname (to a player ID); listen; replace a recording with an ADX; "Bring sounds..." copies recordings that are empty in this patch from another patch. Team and player packages carry callname sounds.
- Fix: warnings of club swaps were not shown in the league-move report.
- Change how many teams each league has: Team-Position table in PES6.exe (three copies validated, automatic backup); drag a club onto a league title.
