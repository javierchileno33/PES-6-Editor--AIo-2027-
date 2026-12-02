# Arquitectura de PES Editor AIo

> Nota: estos documentos están en español. La interfaz del editor está en inglés desde la 0.0.1 AIo (p. ej. "Folders of this patch", "Squad and tactics", carpeta `Imported`).

Java 8, Swing, paquete único `editor` (`src/editor/`). La base es PES Editor 6.1.1 (Compulsion y colaboradores, GPL v3). Todo lo nuevo está en estas clases.

## Clases nuevas
| Clase | Qué hace |
|---|---|
| `PatchConfig` | Carpetas de cada parche por option file (`PES6_patches.properties`: claves `<ruta OF>|game|emblems|entry|gdb|text`); búsqueda automática (`attach`/`candidates`/`score`); `kitId(listIndex)`. |
| `GdbAssets` | Lector del GDB del kitserver: `mapped/resolve/file`, caras/pelo/botines/skins, `decodeBin`, `companionPng`, `child`/`childFile` sin distinguir mayúsculas, `writeLike` (respeta codificación), `usage`, nombres de liga desde `uni\map.txt`. |
| `GameEmblems` | Escudos del juego desde el AFS. |
| `GameTexts` | Logos de ligas y botones del menú en `s_text/e_text.afs` (decodifica y vuelve a codificar texturas PS2 swizzleadas). |
| `LeagueGroups`, `LeagueEditPanel` | Grupos del menú de selección (rangos leídos de PES6.exe) y edición de nombre y logos. |
| `ExeLeagues`, `LeagueMove` | Tabla de cupos por liga de PES6.exe y pasar un club a otra liga (doc 07). |
| `SelectorPages` | Segunda tabla de páginas del selector (Liga Master) en PES6.exe; se sincroniza con la tabla A (doc 07). |
| `FreeAgentRestore` | Fixes > restaurar jugadores libres perdidos desde un option file anterior, solo en casillas vacías o repetidas. |
| `Fixes`, `MasterLeagueFix`, `LeagueSizes` | Menú **Fixes**: revisar todo, páginas del selector de la Liga Master, jugadores en ids 4784–4999, tamaños del modo Liga. |
| `TeamNames` | Nombres reales de las selecciones "Classic". |
| `TeamSwap` | Intercambiar el cupo de dos clubes (OF + `map.txt` por equipo). |
| `TeamTransfer` | Exportar/importar equipos (`.pes6team`), `editMap` (comenta las líneas viejas e inserta las nuevas con respaldo). |
| `TeamSquadDialog` | Ventana Plantilla y táctica con ficha del jugador. |
| `HeadRender` | Rasterizador por software de la malla de cara/pelo (z-buffer, textura, iluminación) y vista que se gira con el mouse. |
| `BootRender` | Vista lateral del botín a partir de la textura. |
| `BootsChooser` | Selector de botines (miniaturas, marca, búsqueda, importar). |
| `FaceImport` | Importar cara/pelo: BIN (obligatorio) / PNG / BIN+PNG. |
| `PlayerTransfer` | Borrar, exportar e importar un jugador (`.pes6player`). |
| `KitRender`, `KitsDialog` | Mini-kits como los del kitserver y ventana Kits. |
| `AfsArchive` | Lee un AFS entrada por entrada sin cargarlo entero; nombres de entrada; archivos afs2fs (`overrideFile`, `install`, `restore`). |
| `Adx` | Decodificador ADX (resultado idéntico al de ffmpeg), reproducción y ADX mudo (`silence`). |
| `GameSounds` | Archivos AFS por número (0 `0_sound`, 1 `0_text`, 2 sonido del idioma, 3 textos del idioma). |
| `ChantTable`, `Chants`, `ChantsPanel` | Tabla de chants de PES6.exe, sonidos de un chant, número libre, pestaña Chants. |
| `CallnameList`, `CallnameSounds`, `CallnamesPanel` | Callname del jugador (u16 en el offset 48), listas de nombres del Edit Mode, traer sonidos desde otro parche, pestaña Callnames. |
| `KitserverInstall` | Tools > Install core modules: copia Kitserver 6.8.2 (incluido en el jar) y engancha PES6.exe. |
| `AdminRestart` | Tools > Restart as administrator (Windows, UAC). |

Clases originales modificadas: `Editor` (multiventana, pestañas, menú Tools, versión), `TeamPanel` (pestaña Team), `SelectByTeam`, `GameEmblems`.

## Formato `.pes6team` (zip)
- `team.properties`:
  - `format`, `kind` (club/national), `name`, `abv`, `group`, `squadSize`, `players`.
  - `player.<k>.id|name|faces|hair|boots|skins|gloves`.
  - `kit.folder`, `kit.files`.
- `of/club.bin` (88 B), `of/kit.bin`, `of/formation.bin` (364 B), `of/slots.bin`, `of/numbers.bin`.
- `players/<k>.bin` (124 B).
- `emblem.png`.
- `gdb/<categoría>/<ruta>` (con el `.png` de caras y pelo) y `gdb/uni/**`.
- `chant/1..5.adx` y `chant.source`, `chant.parts` en `team.properties` (desde la 0.0.2).
- `callname/<k>.adx` y `player.<k>.callname` (desde la 0.0.3).

## Formato `.pes6player` (zip)
- `player.properties`: `name`, `shirt`, `id`, `number`, `team`, `nationality`, `faces|hair|boots|skins|gloves`.
- `player.bin` y `gdb/<cat>/<ruta>`.
- `callname.adx` y `callname` (desde la 0.0.3).
- Al importar:
  - Puede reemplazar a un jugador (mismo id, lugar y dorsal).
  - O entrar como jugador nuevo: primer id libre desde `firstUnused`, en un lugar libre de la plantilla.

## Reglas que sigue todo el código
- Respaldo antes de escribir fuera del option file (`map.txt.bak-<fecha>`, `PES6.exe.bak-<fecha>`, `_off_<kit>`, `.bak-<fecha>` de los AFS).
- Comentar en vez de borrar líneas de `map.txt`.
- Rutas sin distinguir mayúsculas.
- Los cambios en el OF se guardan con File > Save; los del GDB y PES6.exe se escriben al momento.

## Cómo probar
Se probó con copias de The Den Patch 2026-27, PECH Patch 2026 y un PES 6 limpio:
- Arneses Swing bajo `xvfb-run`: abren el editor, simulan clics por reflexión y sacan capturas.
- Pruebas de línea de comandos.

Están en `tests/` (ver `tests/README.md`). Usa siempre copias del juego y del option file.

## Ideas pendientes
- Las de "Open items" en `AGENTS.md`.
- Modelo 3D real del botín: extraerlo de `0_text.afs`.
