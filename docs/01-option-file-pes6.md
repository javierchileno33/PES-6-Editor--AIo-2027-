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
