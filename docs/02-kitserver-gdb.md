# Kitserver 6 y la carpeta GDB

Fuente del kitserver: https://github.com/kitserver/kitserver6 (`src/kserv_std.cpp`, `gdb.cpp`, `fserv.cpp`, `bootserv.cpp`; `docs/manual.html`). Los parches usan Kitserver 6.x con estos módulos: kserv (kits), fserv (caras y pelo), bserv/bootserv (botines), skins, gloves, stadium, anthemserver, afs2fs, lodmixer.

Ubicación: `<juego>\Kitserver\GDB\` o `<juego>\kitserver\GDB\`. **Las mayúsculas varían entre parches.**

## map.txt (todas las categorías)
- Formato: `id,"ruta\relativa"`. Comentarios con `#`.
- `skins\map.txt` admite un tercer campo: `id, "skin.png", "guantes.png"`.
- Codificación: normalmente windows-1252; algunos van en UTF-8 con BOM. Hay que conservarla al reescribir.
- Para quitar una asignación, comentar la línea y dejar `map.txt.bak-<fecha>`.

## faces / hair (fserv)
- `faces\map.txt` / `hair\map.txt`: `idJugador,"Carpeta\Nombre.bin"`.
- **El `.bin` es obligatorio** (modelo 3D + textura base). fserv busca `<mismo nombre>.png` al lado y lo usa como textura HD. Si el `.bin` trae una textura genérica y falta el `.png`, la cara se ve mal. Un `.png` solo no sirve.
- Se asigna por id de jugador, sin importar el faceType del OF.
- **Formato del `.bin`**:
  - Cabecera `0x00010600`; datos en zlib desde el offset 32 (tamaño comprimido en +4, descomprimido en +8).
  - Ya descomprimido: `u32 n` (2 o 3 entradas), `u32 8`, `u32 offset[n]`.
  - Entrada 0 = modelo: magic `0x20040520`; `u32[4]` = bloque de vértices, `u32[5]` = bloque de índices.
  - Vértices: en +8 `u16 cantidad`, en +10 `u16 stride` (32); datos desde +16: `x, y, z, nx*8, ny*8, nz*8, u, v` (floats).
    - Ejes: +x es hacia adelante, y apunta hacia abajo, z es lateral.
    - Caras: 204–829 vértices (algunas incluyen el cuello). Pelos: 198–475.
  - Índices: `u16 cantidad` seguido de un triangle strip con degenerados.
  - Algunos pelos traen vértices basura (|coordenada| > 120).
  - Textura: magic `94 72 85 29`, en +16 pix/pal/w/h, 8 bpp, CLUT PS2, alfa*2. En el pelo las UV van de 0 a 2.
  - Renderizador: `src/editor/HeadRender.java`.

## boots (bootserv)
- `boots\map.txt`: `idJugador,"Marca\Modelo\Nombre.png"`. Texturas PNG de 170×256.
- bootserv pega la textura sobre `Kitserver\bcanvas.png` (512×256) y la aplica al modelo 3D del botín, que está dentro de `dat\0_text.afs` (~500 MB, no extraído).
- **Layout de la textura**, en forma de "C" (coordenadas 0..1):

  | Parte | Dónde |
  |---|---|
  | Un costado | brazo superior, y 0–0,27 |
  | Costado exterior (logo bien orientado; punta a la izquierda, talón en x≈0,80) | brazo inferior, y 0,43–0,665 |
  | Empeine y cordones | interior de la C |
  | Suela vista desde abajo (punta a la izquierda) | y 0,70–1,0, x 0–0,78 |
  | Color de los tapones | (0,82; 0,82) |

- Vista aproximada: `src/editor/BootRender.java`.

## uni (kits — kserv)
- `uni\map.txt`: `idEquipo,"Liga\Carpeta"`. Los encabezados `# 7 PREMIER LEAGUE` sirven para agrupar.
- Subcarpetas: **cualquier carpeta que empiece con `p` es un kit de jugador y con `g` uno de arquero**, en orden alfabético:
  - `pa` local, `pb` visita, `pc`, `pd`… extras.
  - `pa-1`, `pa-2`… variantes.
  - `ga`, `gb`… arqueros.
  - Para desactivar uno, renombrarlo a `_off_pa`.
- Archivos de un kit:
  - `all.png` (1024×1024 o 512×256; coordenadas normalizadas), o por partes `shirt|shorts|socks.png`. kserv prueba `<parte>.png`, luego `all.png`, luego los `.bmp`.
  - `font.png`, `num_back.png`, `num_shorts.png`.
  - `patch.png` (overlay), `mask.png`, `all-gloves.png`.
- **config.txt**: `description`, `model`, `collar`, `name.location`, `name.shape`, `numbers`, `shorts.num-pal.<kit>`, `shirt.number.location`, `shorts.number.location`, `logo.location`, `radar.color`, `shorts.color`, `overlay`, `mask`, `shirt.folder`, `shorts.folder`, `socks.folder` (estos tres toman la parte desde otra carpeta del mismo equipo).
- **Máscaras** (`uni\masks\`; `templates.txt` asigna una por modelo): rojo = camiseta, azul = short, amarillo = medias.
- Para importar un kit suelto a otro equipo, copiar dentro las texturas que referencia `*.folder` y comentar esas líneas.

### Mini-kits (pantalla de elección de uniformes)
kserv dibuja polígonos con UV normalizadas (u/512, v/256). El tipo de mini-kit depende del modelo, según `kserv.cfg`:

| Lista de `kserv.cfg` | Modelos | Tipo |
|---|---|---|
| `mini-kits.narrow-backs` | [8] | 1 |
| `mini-kits.wide-backs` | [0..4, 9..15, 17, 24, 26, 37..39, 44, 51, 55, 57, 59, 60, 62, 64, 77, 78, 80, 86..88, 93, 94, 100..107, 114] | 0 |
| `mini-kits.squashed-with-logo` | [18..21, 49, 54, 61, 68..70, 74, 91, 115..118, 124..129, 132, 134, 137..140, 146..148] | 2 |
| (ninguna) | el resto, p. ej. 33 | 3 |

Tablas completas en `src/editor/KitRender.java`.

## Otros map.txt por equipo
- `anthems-server`, `stadiums` / `stadium`, `Teams Logo` (en el PECH son fotos de equipo, no escudos).
- Al intercambiar el cupo de dos equipos hay que intercambiar sus líneas en todos ellos.

## afs2fs
- `Kitserver\afs2fs.cfg` (`afs.root = ...`): archivos sueltos que reemplazan entradas de los AFS.
