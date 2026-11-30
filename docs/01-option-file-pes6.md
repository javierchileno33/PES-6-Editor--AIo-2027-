# Option file de PES 6 (KONAMI-WIN32PES6OPT)

Una vez descomprimido y desencriptado, el option file pesa **1.191.936 bytes** (`of.data`). La clase `OptionFile` se encarga de desencriptar y de los checksums al abrir y guardar.

## Jugadores
- Registro de **124 bytes**.
- Jugadores normales: `37116 + id*124`, ids 1..4999 (`Player.total = 5000`).
- Jugadores editados (creados): ids 32768..32951, en `14288 + (id-32768)*124`.
- Rangos de ids: `firstClassic 1312`, `firstClub 1473`, `firstPESUnited 3954`, `firstML 4414`, `firstShop 4437`, `firstYoung 4597`, `firstOld 4774`, **`firstUnused 4784`** (desde aquí, libres para jugadores nuevos).
- Dentro del registro:
  - Bytes 0..31: nombre (UTF-16LE).
  - Bytes 32..47: nombre de camiseta (ASCII; 0 = vacío).
  - Stats desde el byte 48.
- **Stat** = `(type, offSet, shift, mask)`.
  - Lectura: `a = base + 48 + offSet; val16 = data[a]<<8 | data[a-1]; val = (val16 >>> shift) & mask`.
  - Tipos: 0 directo; 1 altura (`+148` cm); 2 edad (`+15`); 3 nacionalidad (`Stats.nation`); 4 pie (0 D / 1 I); 5 `+1` (escala 1..8).

| Stat | type | off | shift | mask |
|---|---|---|---|---|
| callName | 0 | 1 | 0 | 0xFFFF |
| nameEdited / shirtEdited / callEdited | 0 | 3 | 0/1/2 | 1 |
| foot | 4 | 5 | 0 | 1 |
| freekick (estilo) | 5 | 5 | 1 | 0xF |
| pkStyle | 5 | 5 | 5 | 7 |
| dribSty / dkSty | 5 | 6 | 0/2 | 3 |
| regPos (posición registrada) | 0 | 6 | 4 | 0xF |
| attack, defence, balance, stamina, speed, accel, response, agility, dribAcc, dribSpe, sPassAcc, sPassSpe, lPassAcc, lPassSpe, shotAcc, shotPow, shotTec, fk, curling, heading, jump, (28 team), (29 tech), aggress, mental, gkAbil | 0 | 7..32 | 0 | 0x7F |
| posiciones jugables: GK 7/7, CWP 7/15, CBT 9/7, SB 9/15, DM 11/7, WB 11/15, CM 13/7, SM 13/15, AM 15/7, WG 15/15, SS 17/7, CF 17/15 | 0 | off/shift | | 1 |
| consistency | 5 | 33 | 0 | 7 |
| wff (frecuencia pie malo) | 5 | 33 | 3 | 7 |
| injury | 6 | 33 | 6 | 3 |
| condition | 5 | 33 | 8 | 7 |
| wfa (precisión pie malo) | 5 | 33 | 11 | 7 |
| favSide | 0 | 33 | 14 | 3 |
| abilityEdited | 0 | 40 | 4 | 1 |
| height | 1 | 41 | 0 | 0x3F |
| skin | 0 | 41 | 6 | 3 |
| weight | 0 | 41 | 8 | 0x7F |
| hair | 0 | 45 | 0 | 0x7FF |
| face | 0 | 53 | 5 | 0x1FF |
| faceType | 0 | 55 | 0 | 3 |
| nationality | 3 | 65 | 0 | 0x7F |
| age | 2 | 65 | 9 | 0x1F |

Las habilidades especiales (1 bit) están en `Stats.abilitySpecial`. Posiciones (regPos): `GK, ?, CWP, CB, SB, DMF, WB, CMF, SMF, AMF, WF, SS, CF`.

## Plantillas y dorsales
- Squads 0..63 son selecciones, 64..72 equipos extra, 73..212 clubes (club c es el squad `c+73`).
- `Squads.slot23 = 664372`: selecciones y extras, 23 plazas × 2 bytes (id de jugador LE).
- `Squads.slot32 = 667730`: clubes, 32 plazas × 2 bytes.
- `num23 = 657956` / `num32 = 659635`: dorsales (número-1; 0xFF = sin número).
- Funciones útiles:
  - `Squads.fixForm`: reordena según la formación.
  - `Squads.tidy`: compacta los suplentes.
  - `Squads.tidy11`: pone al mejor suplente en un hueco de titular.

## Clubes
- `Clubs.startAdr = 751472`, `size = 88`, `total = 140`.
- Contiene nombre, abreviatura, colores, bandera, emblema (+60/+64) y estadio (+81).
- **Byte +54 = dato del cupo: hay que conservarlo** al mover o importar.
- `Clubs.firstDefEmblem = 115`, `firstFlag = 292`. Un escudo con número < firstFlag es el del juego, ligado al cupo.

## Kits del OF
- Selecciones: `763804`, 352 bytes cada una.
- Clubes: `786332`, 544 bytes cada uno.

## Formaciones
- `677202`, 364 bytes por equipo.
- Índice: clubes `club+64`, selecciones `n`.

## Escudos del OF
- 64×64 con ≤128 colores (`Emblems.set128`, `getFree128`).

## Índices
- En la pestaña Team: clubes 0..139, selecciones 140..203.
- **Id de equipo del juego / kitserver**: club → `club+64`; selección → `n`.

## Grupos de clubes (valores originales de PES 6)
| Clubes | Liga en PES6.exe |
|---|---|
| 0–19 | Premier League |
| 20–39 | Ligue 1 |
| 40–59 | Serie A |
| 60–77 | Eredivisie |
| 78–97 | Primera División |
| 98–127 | League A + League B (2 páginas de menú) |
| 128–139 | League C |

Selecciones: Europa 0–31, África 32–39, América 40–51, Asia 52–56, clásicos/otras 57–63.

**Los cupos por liga se pueden cambiar** en una tabla de PES6.exe (doc 07). Cada parche puede usar otros rangos.

## Nombres de ligas y copas (verificado en juego, 2026-11-29)

- 29 casillas de **84 bytes** desde `Leagues.nameAdr - 21` (= 11838): **nombre corto** (20 bytes + 0), **nombre largo** (61 bytes + 0, en `nameAdr + n*84`) y un **flag** (byte 83 del registro).
- Misma estructura que la tabla por defecto de PES6.exe en 0x88E1B0 (corto y largo, "International League", "League -England-", …).
- **El juego muestra el nombre largo solo si el flag = 1.** Con flag = 0 usa su propio texto, el del parche. Por eso un OF limpio trae los nombres escritos pero con flag 0, y The Den tiene "Liga Española" en la #6 mientras en el juego sale Brasileirão.
- Prueba hecha con un OF que decía "#n corto" / "#n LARGO" en cada casilla: en los menús de Liga y Copa se vio siempre el **largo**. No se sabe aún dónde se usa el corto; el editor escribe los dos.
- Casillas en The Den:
  - Ligas: #0 Torneo Clausura (Argentina), #1 Premier, #2 LaLiga, #4 Serie A, #5 Fantasy League, #6 Brasileirão. La #3 (Alemania) y su copa #14 no las muestra ningún menú: PES 6 no tiene liga alemana (la tabla de cupos de PES6.exe no tiene grupo para ella). The Den igual dejó el logo de la Fantasy League en `emb_ger_leag`.
  - Menú Copa: #18 Mundial Qatar, #19 Eurocopa, #20 Copa Africana, #21 Copa América, #22 Copa Asiática, #23 Mundial (konami_cup), #28 Champions (reebok_cup). "Copa de la Liga" viene del módulo `copaliga.dll` y no usa el OF.
  - #11–#17 son las copas de las ligas #0–#6 (modo Liga): #11 Copa Argentina, #13 Copa del Rey.
  - #24/#25 Liga Master D2/D1; #26/#27 copas europeas de la Liga Master (sin verificar).
- Los logos `emb_*` en s_text.afs coinciden con esa numeración.
- `Leagues.importData` copiaba desde `nameAdr` y se llevaba 21 bytes de después del bloque; ahora copia los registros completos desde 11838.

## Nombres que muestra el juego (auditoría 2026-11-29)
- Función VA `0x861640(casilla, 1)`: registro = base + casilla × 0x54; si el byte `+0x53` (flag) es 0 devuelve el texto del juego cuyo id está en la tabla de VA `0xC96DEC` (8 bytes por casilla, archivo `0x896DEC`); si es 1, el nombre largo (`+0x15`).
- Ids por casilla: #0 `0x660000`, #1–#6 `0x660069`–`0x66006E`, #7–#10 `0x660065`–`0x660068`, #11 `0x660094`, #12–#14 `0x660086`–`0x660088`, #15 `0x660083`, #16 `0x660085`, #17 `0x660084`, #18–#21 `0x660001`–`0x660004`, #22 `0x660034`, #23 `0x660007`, #24 `0x66008E`, #25 `0x66008D`, #26 `0x660045`, #27 `0x660046`, #28 `0x660006`.
- Tabla de textos 0x66 = entrada 2 de s_text.afs en The Den (bloque comprimido 0x00010600; formato en `GameStrings.java`). The Den: #0 "Torneo Mercado Libre Apertura", #5 "Combinado del Mundo", #11 "Copa Confederaciones", #18 "FIFA World Cup Qatar 2022", #26 "UEFA Europa League", #27/#28 "UEFA Champions League". Títulos fijos del selector: League A/B `0x660095`/`0x660096`, League C `0x6600AC`; ligas de la Liga Master `0x660097` (D1) y `0x660098` (D2).
- Códigos de competición (función VA `0x6C6A1A`, tabla `0x6C6D08`): 0 Mundial, 1 Euro, 2 África, 3 América, 4 Asia, 5–8 Konami Cup, 9–10 variantes de Mundial/Euro, 11–14 International League, 15–17 Serie A, 18–19 Premier, 20–21 Primera, 22–23 Alemania (ningún menú la ofrece), 24–25 Ligue 1, 26–27 Eredivisie, 58 Product Placement Cup. En modo Liga (VA `0x74E67F`) esos códigos dan la copa de la liga: #11 International, #15 Italia, #12 Inglaterra, #17 España, #14 Alemania, #13 Francia, #16 Holanda.
- Otra lista (VA `0xA03E00`, récords/historial): 0 → #28, 1–6 → #18–#23, 7–12 → ligas #0, #1, #2, #4, #5, #6, 13/15 → ligas de la Liga Master (textos fijos), 14 → #24, 16 → #25, 17–18 → #26, #27.
- Ligas A–D (#7–#10): las usa la Liga Master (VA `0x73AB70` y `0xB33120`, según un byte del equipo, 0–3 → A–D). Sus logos: `emb_ml_wefa_a..d`.
