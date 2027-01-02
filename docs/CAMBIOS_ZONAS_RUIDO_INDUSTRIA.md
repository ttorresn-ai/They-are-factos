# Zonas infestadas, ruido e industria (sin compilar contra Minecraft)

## Hecho
- Zombis solo en zonas infestadas (`worldgen/FronteraZonas`), y al vagar no se alejan de ellas.
  En partidas guardadas se quitan los puntos comunes desperdigados; las entidades ya cargadas quedan.
- Ruido: no genera zombis. Los que están a `ruidoRadio` (160) van al punto del ruido y se quedan allí.
  Pausa entre llamadas: 60 s.
- Yacimientos de petróleo, azufre, chatarra y uranio (este a más de 800 bloques) en chunks nuevos.
- Bloque Extractor encima del yacimiento; un embudo de Create saca la materia. Hace ruido.
- Recetas de Create en `data/rtscolony/recipe/industria/`. Los productos entran por el Muelle conectado.
- Consumo (solo con Create y mundo Frontera; `industria = false` en rtscolony-frontera.toml lo apaga):
  paneles para nivel 3, circuitos para investigaciones de laboratorio 2+, celdas para las de nivel 3,
  piezas para vehículos, munición para reclutar armas avanzadas y para torres/silos/dirigibles.
- Comando `/industria`: almacén y yacimiento más cercano de cada tipo.

## Falta
- Compilar (`gradlew build`) y corregir lo que salga.
- Probar en juego: recetas, embudo con el Extractor y el Muelle, zonas y ruido.
- Ver en la interfaz el almacén industrial y los costes (hoy solo `/industria` y mensajes).
- Yacimientos visibles en el mapa RTS y en el radar.
- Las cadenas solo funcionan con sus chunks cargados; un yacimiento lejano necesita carga forzada.
- Equilibrio de cantidades (sin probar).
- Las oleadas por tiempo y Hordes Overhaul siguen generando zombis como antes.
- Actualizar ayuda/tutorial y añadir pruebas JUnit de las zonas.

## Pack inicial y tienda (sin compilar ni probar)
- `PackInicial`: una vez por jugador en Frontera (`packInicial = false` lo apaga). Armadura y espada de hierro,
  comida, carbón, AK-47 y Glock 17 con munición (TACZ), y piezas de Create para una primera línea.
- Tienda: añadidas las máquinas y transportes de Create (`/rtscolony tienda objeto <nombre>`).

## Portal al Nether (sin compilar ni probar)
- Edificio `NETHER_PORTAL` en el menú Industria (150 madera, 250 piedra, 6 empleos). Usa la plantilla de la mina.
- Cada 30 s gasta 3 comida por nivel y trae cuarzo, piedra luminosa, varas de blaze, etc. `/nether` junto al Portal lo entrega.

## Portal: aspecto propio y salida automática (sin compilar ni probar)
- Plantillas `portal_N` / `portal_N_inf` (`tools/portal.py`); ya no usa la mina.
- Bloque `salida_nether` en el borde del módulo: un embudo de Create saca el botín.
- Con Create, las expediciones traen harina de ceniza, escoria, scorchia, cuarzo rosa y pasteles de blaze.
- El Portal también trae a veces un quemador de blaze (`create:blaze_burner`).
