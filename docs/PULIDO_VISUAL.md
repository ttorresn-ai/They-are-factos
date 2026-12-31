# Pulido visual de la Frontera (T10)

Fecha: 2026-12-30. Alcance: estética de las estructuras generadas con `tools/` e iconos del mapa/vista RTS.
**No** se tocaron reglas de juego, economía, combate ni guardados. Las capturas en cliente Minecraft y la
sensación final de iluminación/siluetas quedan **pendientes de prueba humana** (T11).

## Hallazgos y cambios

| Hallazgo | Riesgo visual | Cambio aplicado | Verificación |
|---|---|---|---|
| Las ventanas de `shell()` usaban `light_blue_stained_glass_pane` y las lámparas interiores `sea_lantern` (frías, ajenas a la paleta) | La ciudad parecía de otro juego y no coincidía con las farolas ámbar | Constantes `AMBER_PANE`, `AMBER_GLASS` y `AMBER_LIGHT` en `tools/estructuras.py`; ventanas ámbar (`orange_stained_glass_pane`) y luces interiores `shroomlight` en todos los edificios; en `guerra.py` y `produccion.py` también | NBT regenerados contienen `orange_stained_glass` / `shroomlight`; `RecursosVisualesTest` |
| El laboratorio usaba morado y el radar una seta roja (`redstone_block`); el rojo debe reservarse a amenaza/infección y el cian a tecnología propia | Ruptura de la paleta de la Frontera | Laboratorio en cian/hormigón con cúpula celeste; radar con acento cian; `redstone_lamp` de silos/cuarteles de guerra encendida | Revisión de generadores y vistas previas |
| Varios edificios de servicio compartían la misma silueta cúbica | Cuesta reconocerlos a distancia en la vista RTS | Remates propios: campanario en Escuela, cruz roja en azotea de Hospital (nivel 1-2) y helipuerto (nivel 3), baliza azul en Comisaría, mástil con bandera en Cuartel, torre de mangueras a rayas en Bomberos, tanque de agua en Apartamentos, respiraderos en Depósito | Vistas isométricas `niveles.png`, `nuevos.png`, `militares.png` generadas por los scripts |
| `infectar()` cambiaba bloques al azar (confeti de musgo/sculk por todas las alturas) y no gastaba la cubierta | Ruinas poco creíbles y siluetas intactas | Humedad concentrada en zócalos (y<=2), grietas/óxido dispersos, luces ámbar convertidas a `verdant_froglight`, cubierta alta con losas caídas/agrietadas y reconexión de rejas | `infectados.png`; NBT `_inf` regenerados |
| Los iconos del mapa eran pequeños (7-10 px), compartían iconos entre edificios (p. ej. helipuerto/aeropuerto/pista, muro/puerta, nidos/silo/dirigible/aguja sin icono propio) y las etiquetas de ruinas podían tener poco contraste | Mala lectura a zoom lejano y ambigüedad entre edificios | `MapaIconos` (lógica pura): categoría por color de marco (ámbar cívico, hueso vivienda, oliva producción, latón defensa, cian energía, hormigón logística), placa oscura, escala mínima 10 px, marcos/etiquetas de ruina con contraste; `RtsScreen` usa iconos distintos para los tipos duplicados y fondo oscuro en etiquetas | `MapaIconosTest` (4 pruebas) |
| Recursos regenerados con `tools/` podían quedar desincronizados o perder alias | Plantillas ausentes en partida | Se regeneraron los 437 NBT de los scripts y se conservaron los 24 alias sin generador (`forja_*`, `lab_tesla_*`, `perrera_*`, `taller_*`), 461 en total. Se verificaron 72 texturas PNG (potencias de 2) y los JSON de recursos | `RecursosVisualesTest`; validación Python de gzip/PNG/JSON |

## Notas de generación

- Los generadores se ejecutan en este orden sobre `src/main/resources/data/rtscolony/structure`:
  `cuadricula.py` (borra la carpeta antes), `produccion.py`, `avanzado.py`, `guerra.py`, `mando.py`.
- `forja_*`, `lab_tesla_*`, `perrera_*` y `taller_*` no tienen generador en `tools/`; se respaldaron y
  restauraron tras regenerar para no romper sus plantillas.
- Los colores de las vistas previas (`COLORS` en `estructuras.py`) incluyen ya los bloques ámbar, óxido y ruina.

## Lo que queda pendiente de prueba humana (capturas en juego)

- Capturas de día, noche y lluvia de una colonia con ventanas/lámparas ámbar: intensidad real, contraste con
  bloques de Create/Refurbished y si el ámbar cansa o tapa la lectura de amenazas rojas.
- Capturas de las siluetas nuevas (Escuela, Hospital, Comisaría, Cuartel, Bomberos, Apartamentos) en vista RTS
  lejana y en primera persona.
- Capturas de edificios `_inf` y ruinas de CityWorld para comprobar que la humedad/óxido/luces verdes se leen
  como deterioro coherente y no como ruido.
- Legibilidad real de los iconos del mapa a todas las escalas, con muchos edificios y sobre terreno claro/oscuro;
  y de las etiquetas de ruinas al pasar el cursor.
- Confirmar que los bloques nuevos (`orange_stained_glass_pane`, `shroomlight`, `exposed_copper`,
  `mossy_stone_bricks`, `cracked_stone_bricks`) cargan con las dependencias opcionales reales.

## Pruebas y verificación

- `.\gradlew.bat build --console=plain` → **BUILD SUCCESSFUL**, **70 pruebas JUnit**, 0 fallidas.
  Nuevas: `MapaIconosTest` (4) y `RecursosVisualesTest` (1, todas las plantillas de `BuildingType`).
- Validación de recursos: 461 NBT gzip válidos, 72 PNG válidas (potencias de 2), `sounds.json` y lang JSON válidos.
- Sin claves ni archivos de configuración con secretos tocados.
