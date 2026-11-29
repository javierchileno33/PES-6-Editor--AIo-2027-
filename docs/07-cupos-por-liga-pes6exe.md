# Cupos por liga en PES6.exe (tabla Team-Position)

La cantidad de equipos de cada liga del menú de selección **se define en una tabla dentro de PES6.exe**. Es lo que edita "PES6 Team-Position Editor" de Rechi (2019). Ese programa muestra los nombres originales (Premier, Ligue 1, Eredivisie, League A/B/C...), lo que confunde con parches que renombran las ligas. Además, en las instrucciones escribe solo 2 de los 4 bytes, así que -1 queda mal.

## Dónde está (PES6.exe de 21.880.832 bytes)
Son pares (primer equipo, último equipo) con ids de equipo: selecciones 0–63, clubes 64–203; `0xFFFFFFFF` = liga desactivada. Valor i = par i/2.

1. **Tabla A** en `0x95BEF0`, 57 u32:
   - Pares 0–4: selecciones (Europa A, Europa B, África, América, Asia).
   - Pares 5–7: Secret A/B/C.
   - **Pares 8–15: clubes** (Premier League, Ligue 1, Serie A, Eredivisie, Primera División, League A, League B, League C).
   - Par 16: ML saves (286/286).
2. **Tabla B** en `0x7EE5B0`: los primeros 40 valores, idénticos.
3. **Código**: `c7 84 24 <disp32> <imm32>` = `mov dword [esp+0x118+4*i], imm32`, con instrucciones cada 11 bytes.
   - Selecciones, i=1..9: desde `0x70A1A6`.
   - **Clubes, i=16..31: desde `0x70A233`** (el imm32 está en esa dirección).
   - Validar que `disp == 0x118 + 4*i`.

Las tres copias tienen que coincidir. Al escribir, poner el u32 completo en las tres.

## Valores encontrados
| Liga (exe) | The Den 2026-27 | The Den "Crear Liga Master" | PECH 2026 |
|---|---|---|---|
| Premier League | 64–83 (Premier League) | igual | 64–79 |
| Ligue 1 | 84–103 (LaLiga) | igual | 80–95 |
| Serie A | 104–123 | igual | 104–123 |
| Eredivisie | 124–141 (Combinado del Mundo, 18) | igual | 124–141 |
| Primera División | 142–161 (Brasileirão) | igual | 142–161 |
| League A | 162–181 (Liga Profesional pág. 1) | 162–180 | 162–173 |
| League B | 182–191 (Liga Profesional pág. 2) | 181–185 | 174–185 |
| League C | 192–203 (Combinado Sudamericano) | 186–203 | 186–195 |

El PECH deja cupos sin liga (96–103 y 196–203), que no aparecen en el menú.

## En el editor
- `ExeLeagues`: lee, valida y escribe la tabla, con respaldo `PES6.exe.bak-<fecha>`.
- `LeagueGroups.all(of)`:
  - Los grupos de la pestaña Team salen del exe.
  - Cada página del menú es un grupo propio, igual que en el selector del juego: Europa (nacionales 0–19 / 20–31, botones `mn_ts_w_euro` / `mn_ts_e_euro`) y League A / League B (pares 5 y 6, botones `mn_ts_etc01_l` / `mn_ts_etc02_l`). Capacidad 20 por página.
  - Si las dos páginas tienen el mismo título en `map.txt` (The Den: "12-13 LIGA PROFESIONAL"), se muestran como "... - page 1" y "... - page 2". Al renombrar la página 2 se le crea su propio título en `map.txt`.
  - League B se puede vaciar (queda en −1/−1 en el exe) y su título sigue en la lista para volver a llenarla.
  - Los cupos sin liga se muestran como grupo "oculto".
- `LeagueMove`: pasar un club a otra liga = esa liga +1 y la de origen −1.
  - Como las ligas son rangos seguidos, se corren los límites y se hace un intercambio (`TeamSwap`) por cada límite cruzado. Cada liga intermedia conserva sus equipos.
  - Después se mueven los títulos de `uni\map.txt`.
  - Los escudos del juego (ligados al cupo) se pasan antes al OF.
- Probado ida y vuelta: el exe queda idéntico al original.
- En la interfaz: arrastrar un club sobre el **título** de una liga, o clic derecho > "Move to another league (changing league sizes)...".
- **Falta probar en el juego**: modo Liga / Liga Master con ligas de otro tamaño, y menús con más de 20 equipos por página.

## Selecciones (revisado 2026-11-29)
- Las regiones usan la misma tabla A: par 0 Europa A, 1 Europa B, 2 África, 3 América, 4 Asia (ids 0–56). El código en `0x70A1A6` (i=1..9) repite esos límites; el valor 0 (primer equipo de Europa A) no está en el código.
- **Pares 21–24 = rango extra de cada región** (solo en la tabla A, no en la B ni en el código):

  | Par | Región | The Den | PECH | Limpio |
  |---|---|---|---|---|
  | 21 | Europa | −1 | 57 | 57–61 (clásicos europeos) |
  | 22 | África | 57–58 (Argelia, Marruecos) | 58 | −1 |
  | 23 | América | 60–63 (Jamaica, Canadá, Bolivia, Venezuela) | 60–63 | 62–63 (clásicos Argentina/Brasil) |
  | 24 | Asia | 59 (Omán) | 59 | −1 |

- Por eso los parches reparten los cupos 57–63 entre regiones sin tocar los rangos principales.
- Mover una selección de región: solo cambiando límites (la selección conserva su cupo). Cambiar de cupo una selección no es seguro: nombre, bandera y nacionalidad de los jugadores van ligados al cupo.
- **Falta comprobar en el juego** si las copas regionales (Copa Africana, Copa América, Copa Asiática, Eurocopa) toman los equipos de estos rangos, incluido el extra.
