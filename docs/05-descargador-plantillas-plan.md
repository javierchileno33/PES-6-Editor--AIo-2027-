# Descargador de equipos (BETA) — plan y datos técnicos (PENDIENTE)

Idea: una herramienta que baje las plantillas reales desde internet y genere paquetes `.pes6team`, para importarlos con clic derecho > "Importar equipo aquí...". Es la misma idea que el "FL World Updater" para PES 2021, un fork en Rust (`javierchileno33/fldailyedit-modular`, crate `fl-sources`). Es una buena próxima tarea para quien tome la posta.

## Fuente: FotMob
- Equipo: `GET https://www.fotmob.com/api/data/teams?id={teamId}`
- Ligas: `https://www.fotmob.com/api/data/leagues`
- Índice de equipos: sitemap `https://www.fotmob.com/sitemap/en/teams.xml`, que lleva a sub-sitemaps `.../sitemap/en/teams/\d+.xml` con entradas `<loc>https://www.fotmob.com/teams/{id}/overview/{slug}</loc>`.
- Cabeceras:
  - `User-Agent: Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36`
  - `Accept: application/json, text/plain, */*`
  - `Referer: https://www.fotmob.com/`
- Reintentar ante 408, 425, 429, 500, 502, 503 y 504, con espera creciente. Usar caché condicional (ETag/Last-Modified).
- Respetar los términos de uso del sitio y no hacer muchas peticiones.

## Campos JSON del equipo
- Nombre: `details.name` (o `name`). Liga principal: `details.primaryLeagueId`.
- Plantilla: `squad.squad[]` son secciones con `title` (o `name`) y `members[]`.
  - Saltar las secciones coach/coaches/manager/managers/staff.
  - Saltar los miembros con `role.key` o `role.fallback` = coach/manager.
- Cada miembro trae:
  - `name` e `id`.
  - `shirtNumber`: de 1 a 99; puede venir vacío o como string.
  - `countryName` y `age`.
  - Posición: `positionIdsDesc` ("CB,RB" o un array; tomar el primero), o si no `role.fallback` (Keeper/Defender/Midfielder/Attacker).
- Formación: `overview.lastLineupStats.formation`. Capitán: `overview.lastLineupStats.starters|subs[].isCaptain`.
- Fichajes: `transfers.data["Players in"|"Players out"]`.
- Logo del equipo: `https://images.fotmob.com/image_resources/logo/teamlogo/{teamId}.png` (hay que verificarlo).

## Cómo pasarlo a PES 6 (ver docs 01 y 04)
- **Nombre**: registro en UTF-16LE (16 caracteres). La camiseta lleva el apellido en mayúsculas ASCII.
- **Dorsal**: va en `numbers.bin` como número-1.
- **Posición** (`regPos` más posiciones jugables):

  | FotMob | PES 6 |
  |---|---|
  | GK | GK |
  | CB | CBT |
  | RB/LB | SB |
  | DM | DMF |
  | CM | CMF |
  | RM/LM | SMF |
  | AM | AMF |
  | RW/LW | WF |
  | ST/CF | CF |

- **Nacionalidad**: índice en `Stats.nation`, mapeando los nombres en inglés.
- **Edad**: se guarda como edad-15.
- **Altura y pie**: vienen en `/api/data/playerData?id=`.
- **Habilidades**: FotMob no las trae. Hay que estimarlas por posición y valor, o conservar las del jugador si ya está en el OF con el mismo nombre. Avisar que son estimadas.
- **Escudo**: el logo PNG va como `emblem.png`.
- **Caras y botines**: no vienen; se agregan después con el editor.

## Diseño propuesto
1. Ventana "Descargador de equipos (BETA)".
2. Buscar un equipo por nombre o elegir una liga.
3. Mostrar la plantilla en una tabla editable.
4. Guardar un `.pes6team`. Para eso `TeamTransfer.apply` debe aceptar paquetes sin `of/club.bin` (y poner nombre y abreviatura).
5. Opción "actualizar plantilla existente": emparejar por nombre para conservar stats y caras.
