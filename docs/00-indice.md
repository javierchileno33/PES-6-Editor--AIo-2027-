# Índice y contexto

Base de conocimiento de PES Editor AIo: todo lo aprendido modeando PES 6 (noviembre de 2026), para que otra persona o un agente de IA pueda seguir el proyecto. La guía para agentes está en `AGENTS.md` (en inglés), en la raíz del repositorio.

| Doc | Qué tiene |
|---|---|
| `01-option-file-pes6.md` | Formato del option file (`KONAMI-WIN32PES6OPT`): jugadores, todas las stats con offset y máscara, plantillas, dorsales, clubes, kits, formaciones, escudos, ligas. |
| `02-kitserver-gdb.md` | Kitserver 6 y GDB: `map.txt`, caras y pelo (formato del `.bin`), botines, kits (`config.txt`, máscaras, mini-kits), estadios, himnos, afs2fs. |
| `03-afs-texturas-juego.md` | Texturas dentro de los AFS: escudos in-game, logos de ligas, botones del menú (swizzle de PS2). |
| `04-arquitectura-del-editor.md` | Clases, formatos `.pes6team` y `.pes6player`, reglas y cómo probar. |
| `05-descargador-plantillas-plan.md` | Plan del "descargador de equipos" (FotMob → `.pes6team`). Pendiente. |
| `06-lecciones-y-trampas.md` | Errores cometidos y trampas a evitar. |
| `07-cupos-por-liga-pes6exe.md` | Tabla de equipos por liga en PES6.exe, páginas del menú (Europa, League A/B), mover clubes de liga. |
| `08-chants-y-callnames.md` | Referencias de sonido, AFS, ADX, tabla de chants en PES6.exe, callnames de los jugadores. |
| `09-modulos-kitserver.md` | Módulos de kitserver de The Den y PECH frente a PES 6 limpio, cambios en PES6.exe y cómo se engancha kitserver (lo mismo que hace `setup.exe`). |

## Parches con los que se probó
- **The Den Patch 2026-27**:
  - Liga Profesional argentina en dos páginas (League A/B).
  - Comentarios en `s_sound.afs`.
  - Chants propios en `s_sound.afs` #5280–#5329.
  - Carpeta `Kitserver` con K mayúscula.
- **PECH PATCH 2026**:
  - Ligas de 16 equipos, más `leagues_size.dll`.
  - Más de 130 chants en `s_sound.afs`.
  - Carpeta `kitserver` en minúscula.
- **PES 6 limpio (v1.0)**:
  - Sin kitserver.
  - Sirve para probar Tools > Install core modules.

Los tres usan el mismo PES6.exe v1.0 (21.880.832 bytes); las diferencias entre ellos están en `09`.

## Pendientes
Están en la sección "Open items" de `AGENTS.md`:
- la cara de un jugador importado que se ve mal en el juego;
- la lista de nombres de callnames sin verificar;
- `leagues_size` para The Den;
- las páginas de Europa leídas del exe;
- el descargador de equipos.
