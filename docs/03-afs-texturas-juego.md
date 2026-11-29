# Texturas dentro de los AFS del juego

## Formato AFS
- Contenedor: `AFS\0`, número de entradas, tabla (offset, size) por entrada, alineado a 2048. Algunos AFS tienen una tabla de nombres al final.
- Para escribir: reemplazar en el mismo lugar si cabe; si no, anexar al final alineado a 2048 y actualizar la tabla. Hacer respaldo `.bak-<fecha>` una sola vez.
- Si hay **afs2fs** (ver doc 02), escribir el archivo suelto en la carpeta de afs2fs en vez del AFS.

## Escudos in-game (emblemas de equipos)
- Están en un AFS de imágenes del juego (en The Den, alrededor de la entrada 536 de un AFS en `dat`; varía según el parche). `GameEmblems(File afs, int entry)` busca cerca de la entrada 536 y, si no, recorre todo el AFS. Se configuran por parche en Tools > Carpetas de este parche.
- El editor los usa para mostrar el escudo real que ve el juego, en vez del "default" del OF.

## Logos de ligas y botones del menú de equipos — `dat\s_text.afs` (o `e_text.afs` según idioma)
- Contenedores tipo `0x200` con texturas con nombre; cada sub-textura va envuelta como `0x10300` + zlib.
- Texturas de 8 bpp con **swizzle PS2 (PSMT8)**, paleta con CLUT PS2 intercambiada (bloques 8-16) y alfa/2 (0x80 = opaco).
- **Entrada 8**: logos de competiciones `emb_<eng|fra|ger|ita|net|spa|int>_leag_4040` y `..._8080`.
- **Entrada 158** (también 15 y otras): botones del menú de selección de equipos `mn_ts_*`: `w_euro, e_euro, africa, america, asia, eng_l, fra_l, ger_l, ita_l, net_l, spa_l, etc01_l, etc02_l, etc03_l`.
- Para saber si una textura está swizzleada, se compara la "rugosidad" de la imagen decodificada con y sin unswizzle.
- Para volver a codificar: cuantizar a 255 colores (median cut), aplicar swizzle si la original lo tenía, intercambiar la CLUT y poner alfa/2. Está en `src/editor/GameTexts.java` (probado ida y vuelta sobre una copia de s_text.afs).

## Nombres de ligas
- Están en el OF (nombre de liga) y como encabezado de sección en `uni\map.txt` (`# 7 PREMIER LEAGUE`, conservando el número). El editor cambia ambos (`LeagueGroups.rename`).
