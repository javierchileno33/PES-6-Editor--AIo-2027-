# Chants y callnames en PES 6

## Referencias de sonido
PES6.exe y el option file apuntan a sonidos con un número `(archivo << 16) | entrada`:

| archivo | AFS |
|---|---|
| 0 | `dat/0_sound.afs` |
| 1 | `dat/0_text.afs` |
| 2 | archivo de sonido del idioma (`s_sound.afs`, `e_sound.afs`...) |
| 3 | archivo de textos del idioma (`s_text.afs`, `e_text.afs`...) |

Ejemplo: 480 = `0_sound.afs` #480; 136352 = 2 << 16 | 5280 = `s_sound.afs` #5280.

## AFS
- `AFS\0`, u32 cantidad, luego (u32 offset, u32 tamaño) por entrada.
- Después, (offset, tamaño) de la tabla de nombres: 48 bytes por entrada, los primeros 32 son el nombre (`unknow_05280.adx`).
- afs2fs (`kitserver/afs2fs.cfg`, `afs.root = "dat"`) sirve `kitserver/dat/<archivo.afs>/<nombre>` en lugar de la entrada. El editor nunca reescribe los AFS: pone archivos ahí.
- Las entradas "vacías" pesan 72 bytes (ADX sin audio).

## ADX
- CRI ADX tipo 3: cabecera big-endian (0x8000, offset de copyright, tipo 3, bloque 18, 4 bits, canales, Hz, muestras, corte de paso alto).
- Bloques de 18 bytes por canal: escala u16 BE + 32 nibbles.
- Predicción con coeficientes del corte (como ffmpeg). El decodificador `Adx.java` da exactamente lo mismo que ffmpeg (probado con The Den).

## Chants (cánticos de la hinchada)
- Tabla en PES6.exe, offset de archivo **0x7AEE20**: 274 u32. Los primeros 204 son por id de equipo (selecciones 0–63, clubes 64–203).
- Cada chant son **5 entradas seguidas** (5 canciones), así que los valores van de 5 en 5.
- Muchos equipos comparten uno genérico. En The Den, `0_sound` #480–#500 los usan decenas de equipos.
- The Den tiene chants propios en `s_sound.afs` #5280–#5329, seguidos de entradas vacías: espacio libre para más chants.
- El PECH los tiene en `s_sound.afs` #5279–#5968.
- Al intercambiar o mover clubes (`TeamSwap`, `LeagueMove`) se intercambian también sus valores en la tabla.
- `.pes6team` lleva `chant/1..5.adx`. Al importar el equipo:
  - Si el chant del cupo es solo de ese equipo, se reemplaza.
  - Si es compartido, se pregunta: usar un número libre (primero chants viejos sin equipo dentro del rango usado y después 5 entradas vacías justo después), reemplazar el compartido o no traerlo.

## Callnames
- En el registro de jugador (124 bytes), **offset 48, u16**: entrada del archivo de comentarios (archivo 2). **0xCDCD (52685) = sin callname.**
- En The Den, muchas grabaciones de `s_sound.afs` #8156–#11953 son entradas vacías de 72 bytes, así que esos callnames no suenan.
- La lista con nombres del Edit Mode está en `0_text.afs` entre #485 y #492 (una por idioma; The Den: #491). Es un bloque comprimido:
  - Cabecera de 32 bytes `0x00010600`, tamaño comprimido y tamaño real, y después zlib.
  - Registros de 48 bytes desde el offset 8: nombre UTF-8 de 40 bytes y la grabación.
  - El editor detecta en qué campo está la grabación.
- **Sin verificar con datos reales** (el `0_text.afs` de The Den pesa 500 MB): si la lista no se lee, el botón "Save lists for help..." guarda las 8 entradas para analizarlas.
- En The Den, de las 3798 grabaciones del rango (#8156–#11953) solo 1064 tienen audio. Las demás son entradas vacías de 72 bytes: el juego las "dice" en silencio.
- Los jugadores importados de otro parche traen el número de su callname, pero no el audio. `CallnameSounds`:
  - Si en este parche la entrada está vacía, pone el audio ahí (archivo afs2fs).
  - Si ahí hay otra voz, lo pone en una entrada vacía del rango que ningún jugador use y le cambia el número al jugador.
  - `.pes6team` lleva `callname/<k>.adx`; `.pes6player` lleva `callname.adx`.
  - El botón "Bring sounds..." lo hace con todos los jugadores, tomando las grabaciones del `?_sound.afs` de otro parche.
- La pestaña Callnames (una sola tabla: ID, jugador, equipo, callname):
  - Escuchar, exportar el callname como ADX, importar un ADX como callname del jugador, compartir el callname con otro jugador (clic derecho, por ID), borrar el callname y traer sonidos de otro parche.
  - Al importar: si la grabación del jugador es solo suya y está vacía o ya era importada, se reemplaza ahí; si no, va a un número libre del rango y se le cambia el número al jugador.
  - La lista de nombres del Edit Mode no se muestra aparte. Solo se usa para poner el nombre junto al número cuando se puede leer, y todavía no se le agregan nombres.
