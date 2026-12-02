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
- **Modo Liga y tamaño de liga (revisado 2026-12-01, crash del PECH)**: el modo Liga (código en VA `0x9E1F00`–`0x9E2200`, un caso por par 8–12) llena un arreglo de 20 cupos con `0xFFFF` y copia ahí el rango de la tabla A. Después juega una cantidad fija: 20 (Eredivisie 18) o `leaguesSize.<Liga>.numTeams` de `leagues_size.dat`. Si la liga tiene menos clubes que ese número, entra el "equipo" 0xFFFF y **el juego se cae**. Si tiene más, los últimos quedan fuera. Más de 20 desborda el arreglo (el editor no lo permite).
  - `LeagueSizes`: al mover clubes se actualiza `leagues_size.dat` (par, máx. 20); sin el módulo, aviso en rojo. Fixes > "League mode: sizes (leagues_size.dat)..." lo revisa y arregla (antes en Tools).
  - Nombres en `leagues_size.dat`: PremierLeague = par 8, Ligue1 = 9, SerieA = 10, Eredivisie = 11, Liga = 12 (nombres originales de Konami, no los del parche).
- **Falta probar en el juego**: Liga Master con ligas de otro tamaño, y menús con más de 20 equipos por página.

## Selecciones (revisado 2026-11-29)
- Las regiones usan la misma tabla A: par 0 Europa A, 1 Europa B, 2 África, 3 América, 4 Asia (ids 0–56). El código en `0x70A1A6` (i=1..9) repite esos límites; el valor 0 (primer equipo de Europa A) no está en el código.
- **Cupos 57–63 ("extra")**: hay dos listas distintas en PES6.exe.
  1. **Selector de equipos** (función en `0x793810` VA): rango principal de la **tabla B** + un rango extra por grupo escrito como inmediatos en el código (`mov [esp+0x24+8*g], id` desde VA `0x79386B`). The Den: África 57–58 (Sudáfrica, Marruecos) y Asia 59 (Arabia Saudita). Limpio: Europa B 57–61 y América 62–63 (clásicos).
  2. **Copas regionales** (función en `0x9E2600` VA, `switch` por región): rango principal de la **tabla A** (pares 0–4) y extra **solo para Europa página 2 (par 21) y América (par 23)**. África y Asia no leen extra: los pares 22 y 24 que pone The Den no los usa ninguna copa.
  - En las dos listas cada extra pasa por `0x9CC4B0(id)`: devuelve 1 solo si el id está en 57–63 y su bit `id+143` está activo en los datos del bloque 0 (desbloqueo de la tienda). Sin verificar qué bytes del OF son.
- **Comprobado en el juego con The Den (2026-11-29)**: Copa América trae Bolivia y Venezuela (62–63, extra de América) y Canadá (42, rango principal). Copa Africana trae Argelia (37) pero **no Marruecos** (58, extra de África: la copa no lo lee).
- Nombres reales de The Den por cupo: 37 Argelia, 42 Canadá, 57 Sudáfrica, 58 Marruecos, 59 Arabia Saudita, 60 Curazao, 61 Panamá, 62 Bolivia, 63 Venezuela.
- Mover una selección de región: solo cambiando límites (la selección conserva su cupo). Cambiar de cupo una selección no es seguro: nombre, bandera y nacionalidad de los jugadores van ligados al cupo.

## Selecciones en el editor (0.0.11)
- `ExeLeagues` lee también los valores 0–9 (regiones), los extras de la tabla A (pares 21–24) y los 4 extras del selector en `0x392C6B`. Valida tabla A = tabla B = código (valores 1–9) y que las regiones sean consecutivas.
- `LeagueGroups` toma las regiones de selecciones del exe.
- `NationalRegions`: solo el primer o último equipo de una región pasa a la vecina (se corre el límite; máximo 20 por página; una región no puede quedar vacía). Las extras 57–63 se asignan a la Eurocopa (par 21) o a la Copa América (par 23) como rango consecutivo, sin solaparse.
- Probado con `tests/gui/G33.java` sobre una copia del exe de The Den: ida y vuelta deja el exe idéntico.

## Qué equipos juega cada liga y copa (PES6.exe + juego con The Den, 2026-11-29)
- Función VA `0x9E25B0`: arma la lista de equipos elegibles según el modo (`[0x3BE12C9] == 2` → copa).
  - **Modo Liga** (tabla de saltos en `0x9E2EE4`): opciones 0–4 = Serie A, Eredivisie, Primera, Ligue 1, Premier (pares 10, 11, 12, 9, 8; nombres del OF #4, #5, #6, #2, #1). Opción 5 = **International League** (OF #0): sub-menú (VA `0x9E2A99`) selecciones / clubes / ambos, que llama al selector completo `0xB0AD80(lista, selecciones, extras, clubes)`. Es una liga a elección del jugador: **hasta 20 equipos** (comprobado en el juego). El grupo League A no tiene nada que ver con la liga #0.
  - **Modo Copa** (tabla en `0x9E2EC8`): 0 = todos (#28 Product Placement Cup; The Den: Champions), 1 = solo selecciones (#18 International Cup; The Den: Mundial), 2–5 = Europa, África, América, Asia (listas fijas por región), 6 = Konami Cup (#23) con sub-menú selecciones / clubes / ambos.
- `0xB0AD80` (selector de equipos): páginas de selecciones (tabla B + extras del código en `0x392C6B`) si el 2.º argumento es 1; páginas de clubes si el 4.º es 1. Las 5 primeras páginas de clubes muestran el nombre de las ligas #1, #2, #4, #5, #6 del OF; League A/B/C muestran textos fijos (`0x660095`, `0x660096`, `0x6600AC`).
- Copa Africana: la juegan las 8 selecciones de la región África (comprobado).

## Segunda tabla de páginas del selector: la de la Liga Master (2026-12-02)
- **Bug** (visto en el PECH): en la Liga Master, al elegir equipo, la página de una liga que cambió de tamaño "se corta a mitad de la lista y sigue con equipos invisibles" (Edited 1–8, cupos ocultos) o con equipos de la liga siguiente.
- Causa: PES6.exe tiene **otra tabla de páginas** del selector, aparte de la tabla Team-Position (tablas A, B y código), que ni el programa de Rechi ni el editor tocaban. Conserva los rangos originales de PES 6.
  - Archivo `0xA847C8` (VA `0xE847C8`), 12 páginas de 20 bytes: u32 grupo (0–4 regiones de selecciones; 8 Premier, 9 Ligue 1, 11 Serie A, 12 Eredivisie, 13 Primera, 14 League A, 15 League B), u32 título (texto `0x66xxxx`: 0x7D–0x81 regiones, 0x69/0x6A/0x6C/0x6D/0x6E ligas #1, #2, #4, #5, #6, 0x95/0x96 League A/B), u32 ícono (20120–20132), u16 primer id, u16 último id, u16 extra primero, u16 extra último (0xFFFF = sin extra).
  - Valores originales: Europa 0–19 / 20–31 (+57–61), África 32–39, América 40–51 (+62–63), Asia 52–56, Premier 64–83, Ligue 1 84–103, Serie A 104–123, Eredivisie 124–141, Primera 142–161, League A 162–180, League B 181–185. **No hay página de League C** (los equipos de League C no se pueden elegir aquí).
  - La lee la función VA `0xAAC1E0` (llamada desde `0xAAE267`): por cada página recorre primero..último y luego el extra, deja solo los equipos desbloqueados (`0xA5B740` → `0xA55DF0`, bit por equipo) y corta en 20. Un primer > último deja la página vacía (no usar 0xFFFF/0xFFFF: el contador u16 da la vuelta).
  - Los rangos de League A 162–180 y B 181–185 son los mismos que pone The Den en "PES6 Crear Liga Master.exe": The Den igualaba la tabla A a esta, en vez de al revés.
  - PECH 2026: Primera División chilena en el cupo Premier (64–79), **Primera B en el cupo Ligue 1 (80–95)**, Segunda División en Serie A (104–117), Edited 1–8 en 96–103. La página "Ligue 1" mostraba 84–103: desde Santiago Wanderers hasta Unión Española y luego Edited 1–8; Cobreloa, Temuco, Iquique y Antofagasta salían al final de la página de Primera.
- Arreglo (editor 0.0.37, `SelectorPages`): escribir en esta tabla los rangos de la tabla A (regiones 0–4 y clubes, pares 8–14). `ExeLeagues.write` y `writeNational` la sincronizan solas; **Fixes > Master League: team selector pages** arregla exes ya modificados. Solo se tocan los u16 primero/último, después de validar grupo y título de las 12 páginas.
- Falta confirmar en el juego que es la pantalla de la Liga Master (la función no tiene nombres; el síntoma y la falta de League C calzan). Hay que empezar una Liga Master nueva para verlo.
