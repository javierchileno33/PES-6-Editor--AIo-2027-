# PES Editor 7.0.0 AIo

**AIo = All in One**, con la **AI** destacada: esta versión se hizo en conjunto con una IA (Claude, de Anthropic).

Editor de option file para **Pro Evolution Soccer 6** (PC), basado en **PES Editor 6.1.1** (Compulsion y colaboradores, GPL v3). Esta versión agrega todo lo que hacía falta para trabajar con parches modernos del kitserver (The Den Patch, PECH Patch y otros) desde un solo programa.

> *English summary:* PES 6 option-file editor based on PES Editor 6.1.1 (GPL v3). Adds in-game emblems, per-patch folders, a squad window with 3D face/hair preview, boots and kits pickers with in-game previews, face/boots/kit import between patches, team and player export/import, and changing how many teams each league has (PES6.exe Team-Position table). Built with the help of an AI (Claude by Anthropic). UI and docs are in Spanish.

## Descargar y usar
1. Necesitas **Java 8 o superior** (JRE).
2. Descarga `PES.Editor.7.0.0.AIo.jar` desde **Releases**.
3. Doble clic en el jar (o `java -jar PES.Editor.7.0.0.AIo.jar`) y abre tu `KONAMI-WIN32PES6OPT`.
4. La primera vez, **Tools > Carpetas de este parche** > **Búsqueda automática**, para que encuentre la carpeta del juego, el GDB del kitserver y los AFS.

Haz respaldo de tu option file y de tu carpeta del juego antes de experimentar. El editor hace respaldos (`.bak-<fecha>`) de todo lo que toca fuera del option file, pero un respaldo propio nunca sobra.

## Qué trae (además de todo lo de PES Editor 6.1.1)

### Pestaña Team
- Es la primera pestaña, ordenada como el menú de selección de equipos del juego: selecciones por región y luego ligas de clubes, con títulos por liga.
- **Escudos reales del juego** (se leen del AFS), no el "default".
- **Nombre y logos de cada liga editables**: logo de la competición y botones del menú, que se escriben en `s_text.afs` / `e_text.afs`.
- Los "Classic" muestran el nombre real de la selección que usa el parche.
- **Clic derecho en un equipo**:
  - Plantilla y táctica.
  - Mover a otra liga (intercambiar cupo).
  - **Pasar a otra liga cambiando los cupos de las ligas**.
  - Exportar equipo / Importar equipo aquí.
- **Arrastrar un club sobre otro** intercambia sus cupos. **Arrastrar un club sobre el título de una liga** lo pasa a esa liga: esa liga queda con un equipo más y la de origen con uno menos (se modifica la tabla de PES6.exe, con respaldo).
- **Botón Kits...** (debajo del estadio):
  - Lista de todos los kits del kitserver del equipo (`pa`, `pb`, extras, variantes, arqueros), con el **mini-kit dibujado igual que en la pantalla de elección de uniformes**.
  - Elegir otra carpeta de kits del parche.
  - Importar kits sueltos o un equipo entero desde otro parche, reemplazar, desactivar o activar.

### Ventana Plantilla y táctica
- Formación y estrategia (el editor original) más una **ficha del jugador**.
- **Cara y pelo en 3D**: se dibuja el modelo del `.bin` con su textura HD; arrastra con el mouse para girar.
- **Doble clic en la cara o el pelo** abre tres opciones:
  - **Importar BIN (obligatorio)**: es el modelo 3D más la textura base.
  - **Importar PNG** (opcional, HD).
  - **Importar BIN + PNG**.
  También se puede soltar el archivo encima. Se copian a `GDB\faces|hair\Importados\<Equipo>\` y se asignan en `map.txt`.
- **Botines**:
  - Vista lateral del botín con su suela (no la textura plana).
  - Doble clic: selector con miniaturas de **todos** los botines del parche, filtro por marca y búsqueda.
  - Importar botines de otro parche, archivos sueltos o carpetas enteras.
- Botones:
  - **Editar jugador**.
  - **Borrar jugador**: con confirmación. Lo saca de todos sus equipos; si era titular entra el mejor suplente.
  - **Exportar jugador** e **Importar jugador** (`.pes6player`, con cara, pelo, botines y skin).

### Varios parches a la vez
- Cada option file recuerda sus carpetas (juego, escudos, GDB, textos) en `PES6_patches.properties`.
- Se pueden abrir dos ventanas (File > Nueva ventana).
- Equipos exportados (`.pes6team`) se importan en otro parche con plantel, táctica, escudo, uniformes, caras y botines.

## Compilar desde el código
Necesitas un **JDK 8+**.
```
./build.sh        (Linux / macOS)
build.bat         (Windows)
```
Sale `dist/PES.Editor.7.0.0.AIo.jar`. El código está en `src/editor/` (paquete `editor`, Java 8, Swing); imágenes y ayuda en `resources/`.

## Documentación técnica (para tomar la posta)
En `docs/` está todo lo aprendido mientras se hizo:

| Documento | Contenido |
|---|---|
| `docs/01-option-file-pes6.md` | Formato del option file: jugadores (todas las stats con offset, shift y máscara), plantillas, dorsales, clubes, kits, formaciones, escudos. |
| `docs/02-kitserver-gdb.md` | Kitserver 6 y GDB: `map.txt`, caras y pelo (formato de malla del `.bin`), botines (layout de la textura), kits (`config.txt`, máscaras, mini-kits). |
| `docs/03-afs-texturas-juego.md` | Texturas dentro de los AFS: escudos, logos de ligas, botones del menú (swizzle PS2). |
| `docs/04-arquitectura-del-editor.md` | Clases nuevas, formatos `.pes6team` y `.pes6player`, cómo probar. |
| `docs/05-descargador-plantillas-plan.md` | Plan para un "descargador de equipos" desde internet (FotMob): endpoints, campos y cómo mapearlos a PES 6. **Pendiente**, buena próxima tarea. |
| `docs/06-lecciones-y-trampas.md` | Errores cometidos y trampas a evitar. |
| `docs/07-cupos-por-liga-pes6exe.md` | La tabla de equipos por liga dentro de PES6.exe (offsets, validación, cómo se mueve un club de liga). |

## Créditos
- **PES Editor 6** © 2006-7 Compulsion; 2011-12 juce (CSV); 2019 PeterC10; 2017-19 lazanet (PSD). Licencia GPL v3.
- **7.0.0 AIo** (2026): javierchileno33 con **Claude** (Anthropic), que escribió el código nuevo y la documentación.
- Coordenadas de los mini-kits tomadas del código de **Kitserver 6** (Juce, Robbie): https://github.com/kitserver/kitserver6
- La idea de la tabla de cupos por liga en PES6.exe viene del **PES6 Team-Position Editor** de Rechi (2019).
- Gracias a las comunidades de PES 6 y a los creadores de The Den Patch y PECH Patch.

Este proyecto no incluye archivos del juego ni de los parches. PES / Pro Evolution Soccer es marca de Konami; este es un proyecto de fans sin relación con Konami.

## Licencia
GPL v3 (ver `LICENSE`), igual que PES Editor 6.
