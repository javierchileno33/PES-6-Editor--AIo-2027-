# Módulos de kitserver en The Den y PECH (comparados con PES 6 limpio)

PES 6 limpio (v1.0) no trae kitserver: solo `PES6.exe`, `settings.exe` y en `dat/` los archivos `0_sound`, `0_text`, `s_sound` y `s_text`.

Los dos parches usan **Kitserver 6.8.2**. `kload.cfg` carga los módulos de la lista `DLL.n`.

## Módulos base de Kitserver 6 (los dos parches)
| DLL | Para qué |
|---|---|
| zlib1, libpng13 | librerías para PNG |
| afs2fs | sirve archivos sueltos en lugar de entradas de los AFS |
| kserv | uniformes (`GDB/uni`) |
| bserv | balones (`GDB/balls`) |
| fserv | caras y pelo HD (`GDB/faces`, `GDB/hair`) |
| bootserv | botines (`GDB/boots`) |
| gloves | guantes de arquero |
| skins | pieles y tatuajes por jugador (`GDB/skins`) |
| stadium | estadios |
| lodmixer | resolución, aspecto, LOD, público, clima |
| dxtools | opciones de DirectX y ventana |
| speeder | velocidad del juego |
| clock, psc | módulos del paquete base; el manual no los describe |
| refksrv | uniformes de árbitro (`GDB/referee kits`) |

## Módulos de la comunidad
| DLL | The Den | PECH | Para qué |
|---|---|---|---|
| anthemserver | sí | sí | himnos (`GDB/anthems-server`) |
| atmosphere | sí | sí | ambiente del público (volumen de cánticos, bombos, cornetas, silbidos) |
| scoreboard | sí | sí | marcadores (`GDB/scoreboards`) |
| nameswide | sí | sí | nombres anchos |
| goalnetphysics | sí | sí | física de la red |
| ceremonyfix | sí | sí | arregla ceremonias |
| flags6 | sí | no | banderas y logos HD de equipos |
| konami48 | sí | no | sin documentación |
| copaliga | sí | no | copa/liga personalizada (`copaliga/`: logo, trofeo, textos) |
| leagues_size | no | sí | **cantidad de equipos por liga en el modo Liga** (`leagues_size.dat`, con `leagues_size_ui.exe`) |
| teams_logo | no | sí | logo grande del equipo en pantalla (`GDB/Teams Logo`) |
| adboardserver | no | sí | publicidad estática (`GDB/adboards-server`) |
| bannerserv | no | sí | lienzos (`GDB/banners`) |
| entrancesvr | no | sí | salida de los equipos (`GDB/entrance-server`) |
| goalsong | no | sí | canción de gol (`GDB/goalsong-server`) |
| Trophy | no | sí | trofeos (`GDB/trophy`) |
| memoryreducer | no | sí | evita cierres por memoria |
| gameplay | no | sí | ajustes de gameplay (`gameplay.txt`) |
| crowdanima | no | sí | animación del público |
| radarswitch | no | sí | prende y apaga el radar (F9) |
| cleanmenu | no | sí | menú limpio |
| Fog | no | sí | niebla |
| wavingflags | no | sí | banderas que flamean |

**En la carpeta pero no cargados:**
- PECH:
  - `roster`, `netsound`, `goalcheer` y `camerangle` están, pero no aparecen en la lista de `kload.cfg`.
  - `kload.cfg` pide `playerlight.dll` y `network.dll`. El primero existe con otro nombre (`playerlight____.dll`) y el segundo no está, así que no cargan.
- The Den: `camerazoomer` está pero no se carga.

## Cambios en PES6.exe respecto del limpio
- **Los dos:**
  - tabla de cupos por liga (ver 07);
  - tabla de chants (ver 08);
  - unos 11 KB de datos cerca de 0x7A3000;
  - el ícono.
- **PECH, además:** nombres de estadios (`(FAN) - ...`).

## Cómo se engancha kitserver en PES6.exe
`kitserver\setup.exe` (botón Install):
- Cambia el punto de entrada del exe (offset 0xA8: de 0x1A3CE a un código nuevo en el archivo 0x77C2E0).
- Ese código hace `LoadLibraryA("Kitserver\kload")` (texto en 0x7C3268, junto al punto de entrada original) y salta al punto de entrada original.
- El editor detecta si un exe ya está enganchado buscando "kitserver\kload". The Den y el PECH lo están; el limpio no.
- Lo que hace `setup.exe` exactamente (comparando el exe limpio antes y después de correrlo):
  - 0xA8: cambia el punto de entrada, de `CE A3 01 00` a `E0 CE 77 00`.
  - Cabecera de secciones: 0x188-0x189 pasa de `CE BE` a `00 BF`, y 0x1B0 de `2D` a `80`.
  - 0x77C2E0: escribe `68 68 32 BC 00 FF 15 28 D1 B7 00 E9 DE D4 89 FF` (push del texto, `call [LoadLibraryA]`, salto al punto de entrada original).
  - 0x7C3260: guarda el punto de entrada original. Los 4 bytes siguientes varían de un PC a otro y no se usan.
  - 0x7C3268: escribe `kitserver\kload` y un 0 al final.
- Desde la 0.0.6, el editor hace los mismos cambios (Install core modules, con respaldo). Antes revisa que el exe tenga esa forma; si no, pide correr `setup.exe`.

## Instalar los módulos base (Tools > Install core modules)
- Desde la 0.0.5 el jar trae Kitserver 6.8.2 (build oficial del 2021-04-23, sin modificar) en `resources/editor/kitserver/`. Se tomó del PECH, salvo `stadium.dll`, que se sacó de The Den porque el del PECH es una versión del 2023.
- Esa copia no incluye `refksrv`: es un módulo aparte, de otro autor y sin licencia conocida. Solo se instala si se copia desde un parche.
- Copia los módulos base desde otro parche o desde un Kitserver 6.8.x descomprimido: `kload.dll`, `setup.exe`, `keyconf.exe`, `lodcfg.exe`, los .cfg, los PNG y `docs/license.txt`.
  - La licencia de Kitserver (Juce, Robbie) permite redistribuir los binarios sin modificar si va su aviso.
- Escribe `kload.cfg` con los 16 módulos. Si ya existe, agrega los que falten, con respaldo.
- Escribe `afs2fs.cfg` (`afs.root = "dat"`) y crea `kitserver/dat` y las carpetas del GDB, cada una con un `map.txt` vacío.
- No toca PES6.exe. El último paso es correr `setup.exe` una vez.

## Ojo con el tamaño de las ligas
El PECH tiene ligas de 16 equipos en el exe y además `leagues_size.dll`, que ajusta el modo Liga a esa cantidad (`leaguesSize.<Liga>.numTeams`, `numLegs`). The Den no tiene ese módulo. Si en The Den cambias la cantidad de equipos de una liga, el modo Liga / Liga Master puede no funcionar bien. Para eso habría que agregar `leagues_size`.
