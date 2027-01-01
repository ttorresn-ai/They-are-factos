# Rendimiento de RtsScreen y MapView (T22)

Fecha: 2026-12-30. Alcance: `client/RtsScreen.java`, `client/MapView.java`, `client/UiButton.java` y lógica
pura nueva (`MapRelief.java`, `MapRepaint.java`, `RtsDraw.java`). **No** se cambiaron controles, colores,
textos, atajos ni la distribución de la interfaz; las fórmulas de relieve, proyección y posiciones son las
mismas que antes (comprobadas con pruebas puras). No se ejecutó el cliente Minecraft.

## Cuellos de botella encontrados y cambios

| Punto caliente | Coste anterior | Cambio aplicado | Comprobación |
|---|---|---|---|
| `MapView.pixel` y `MapView.draw` | Cada 50 ms repintaba los 256×256 píxeles y consultaba el mapa de chunks (con boxeo de `Long`) 4 veces por píxel para el relieve, aunque la vista no cambiara | `MapRepaint` decide el repintado: solo si cambió centro/escala/tamaño, si `scan` detectó un chunk distinto o si pasó el enfriamiento de 50 ms (panning y acercamiento siguen respondiendo). `TileMap` con tablas primitivas evita el boxeo; `bx`/`bz` se precalculan una vez por pintura; `scan` compara el chunk con el anterior y no invalida si no cambió | `MapViewOptimTest` (5 pruebas): relieve, sombreado, color ABGR, redondeo de paso y `MapRepaint` con vista quieta, cambio pendiente, suciedad e invalidación |
| `RtsScreen.project` / `markerHalf` | Por cada punto de horda, entidad, tropa, ruina o rally creaba varios `Vec3` y un `int[]`; la base de cámara se recalculaba cientos de veces por cuadro | Base de cámara cacheada por posición/giro/FOV/tamaño (`ensureProjection`); proyección y profundidad con primitivas; los bucles calientes escriben en un `int[]` reutilizable (`projectInto`). `RtsDraw` concentra la matemática pura | `RtsDrawTest`: proyección, detrás de cámara, perspectiva, posición de mapa, marcador, reloj y rosa de los vientos |
| Iconos del HUD, mapa, ruinas, rueda y cola | `new ItemStack(...)` por icono y por cuadro (recursos, edificios, ruinas, unidades, rueda) | Pilas de `ItemStack` cacheadas por tipo/recurso/índice; mismas texturas y posiciones | Revisión de código; mismos iconos |
| Textos del HUD y botones | Cada cuadro se creaban listas, `new int[]`, `String.format` y `Component` nuevos para el HUD, la cola de investigación, postura/formación, puerta, demolición, reparación, carga y «Más» | El HUD recalcula textos y anchos solo si cambian sus valores; recursos y reloj (`RtsDraw.clock`) se cachean; `UiButton.setText` solo crea `Component` si el texto cambió; notas de reclutamiento y mensajes de investigación se cachean por estado; `drawHud` reutiliza arrays de layout en vez de listas | Revisión de código; mismos textos y distribución |
| Radar | Cada cuadro volvía a calcular título, detalle y `font.split` por contacto y reservaba filas/listas nuevas | Títulos y líneas partidas se cachean por estado y contacto (`IdentityHashMap`, se limpia al llegar un estado nuevo); cabecera cacheada; filas reutilizables; textos de hora sin `String.format` | Revisión de código; mismos textos y filas de clic |
| Bucles de dibujo y selección | `troops.retainAll` con stream y lista por cuadro; `selection`, `buildingAt`, `recruits`, `taken`, `trainingAt`, `powered`, `wildSelection`/`wildCorner`, postura y buceo usaban streams; `drawTroops` reservaba `int[]` para las esquinas | Bucles directos y `Set` reutilizable; listas de botones reutilizables; discurso cacheado por texto/ancho; sin streams en el dibujo por cuadro | Compilación y pruebas; mismo resultado |
| `drawSpeech` | Volvía a envolver el texto y medir líneas en cada cuadro durante la frase | Caché por texto y columnas; solo recalcula si cambia la frase o el ancho | Revisión de código |

## Pruebas

- `MapViewOptimTest` (5 pruebas) y `RtsDrawTest` (4 pruebas): 9 nuevas, 126 en total, todas en verde con
  `.\gradlew.bat test`.
- La integración con Minecraft (render real, texturas, clics y minimapa) se verificó por compilación y
  revisión; no se ejecutó el juego.

## Pendiente de medición en partida (T11 / humano)

- Medir FPS y asignaciones por cuadro (GC) en la vista RTS con muchos edificios, tropas, ruinas y puntos de
  horda visibles, y en el mapa alejando/acercando y desplazándose.
- Confirmar que el mapa sigue repintándose al cambiar chunks y al volver de la vista 3D, que no hay parpadeo
  al mover la cámara ni diferencias en el relieve, y que las curvas de nivel y colores se ven igual.
- Revisar en cliente que no falta ningún texto, icono ni cambio de estado en el HUD, botones, radar, rueda,
  fichas y subtítulos (incluido el cambio de almacén lleno, apagón, día/noche y "Elegidas").

---

# Rendimiento de Colony y sincronización de red (T21)

Fecha: 2026-12-30. Alcance: `Colony.java`, `Network.java`, `TroopNet.java` y la lógica pura nueva
(`SyncGate.java`). **No** se cambió el formato de guardado, el protocolo de paquetes ni el comportamiento
visible de la simulación. Los paquetes siguen siendo los mismos tipos y campos; solo se dejan de enviar
cuando su contenido no cambió o cuando no hay jugadores conectados.

## Cuellos de botella encontrados y cambios

| Punto caliente | Coste anterior | Cambio aplicado | Comprobación |
|---|---|---|---|
| `Colony.housing/demand/generation/storage` | Cada llamada recorría toda la lista de edificios con streams; se repetían varias veces por segundo (población, apagón, paquete `Power` y `Sync`) | `ensureStats()` calcula una vez los cuatro agregados y los cachea; `setDirty()` (que ya se invoca al mutar edificios) invalida la caché. `rescued` y `coalPower` se siguen sumando en vivo | Revisión de código; mismos agregados y mismas condiciones (`usable()`, Ayuntamiento no infectado) |
| `Colony.grid()` | Reconstruía nodos, cobertura y cables cada segundo en el tick y también al colocar piezas | Caché de `Grid` invalidada por `setDirty()`; las celdas de cobertura del paquete se precalculan una vez por rejilla en lugar de crear un `int[]` por celda y segundo | Revisión de código; mismos nodos, cables y celdas |
| Paquete `Network.Power` | Recorría toda la cobertura con stream cada segundo aunque la red no cambiara | Reutiliza la lista de celdas de la caché de `Grid` y `SyncGate` lo reenvía solo si cambió (energía, demanda, generación o cobertura) | `SyncGateTest` (igualdad lógica); `Power.equals` compara celdas por contenido |
| `Network.Buildings` | Cada segundo llamaba a `template(level, ...).getSize().getY()` por edificio y serializaba/enviaba la lista completa | Altura de plantilla cacheada por edificio mientras no cambie su nombre de plantilla; `SyncGate` omite el paquete si la lista `Info` es idéntica; `Info.write` evita el `int[]` temporal por edificio | `SyncGateTest`; mismo orden y campos del códec |
| `Network.Roads` y `Network.Tunnels` | Reconstruían listas y enviaban cada segundo; `Roads` usaba un stream sobre `roads.keySet()` | `Roads` se construye solo cuando cambia `roadsVersion` (marcado en altas/bajas de calles) y se reutiliza; ambos usan `SyncGate` con igualdad profunda de celdas (`SyncGate.sameCells`) | `SyncGateTest.sameCellsComparesContentNotReferences` |
| `Network.Cargo` | Reconstruía y enviaba cada segundo aunque no cambiara; `setCargo` no tenía dimensión para consultar jugadores | `Cargo` compara depósitos por contenido y usa `SyncGate`; `setCargo(level, ...)` sigue respondiendo al instante | `SyncGateTest`; mismo formato por depósito |
| `Network.Sync` y `TroopNet.Progress` | Se enviaban cada segundo aunque los valores fueran idénticos | `SyncGate` los omite si no cambian; al entrar o salir un jugador `SyncGate.Audience` invalida las cachés para reenviar el estado completo | `SyncGateTest.audienceDetectsJoinAndLeave` |
| `Colony.economyTick` | Construía y enviaba el paquete `Econ` (con textos `StringBuilder` por edificio) y listas intermedias de módulos con streams aunque no hubiera jugadores | Sin jugadores no se construyen `yields` ni se envía `Econ`; los módulos a medir se recorren con un `LinkedHashSet` sin streams; la economía sigue calculándose igual | Revisión de código; mismas claves y mismo orden de módulos |
| Resto del tick de `Colony` | `creativeTick` usaba stream cada tick; varios bloques de `timer % 20` calculaban jugadores y paquetes aunque no hubiera nadie | Un solo `onlineIds(level)` por segundo reutilizado en todos los envíos; los paquetes de `Buildings`, `Roads`, `Tunnels`, `Cargo`, `Power` y `Econ` no se construyen sin jugadores; `creativeTick` usa un bucle con salida temprana | Revisión de código; cuando no hay jugadores la simulación y el guardado siguen igual |
| `TroopNet.sync` | Por cada jugador recorría `level.getAllEntities()` completo cada segundo y reenviaba siempre sus tropas | Un solo recorrido de entidades agrupa por dueño; `SyncGate.PerPlayer` guarda el último paquete `Troops` por jugador y solo lo reenvía si cambia (posiciones, vida, postura, etc.); `retain` olvida a los desconectados para reenviar al volver | `SyncGateTest.perPlayerOnlySendsChangesAndForgetsDepartedPlayers` |

## Pruebas

- `SyncGateTest` (7 pruebas nuevas, 117 en total): envío inicial y solo cambios, `invalidate`, valor `null`,
  igualdad lógica de listas, detección de altas/bajas de `Audience`, caché por jugador con limpieza de
  desconectados y comparación/hash profunda de celdas.
- El resto de cambios es integración con Minecraft (paquetes y tick) y se verificó por compilación y
  revisión; no se ejecutó el juego ni se midió red real.

## Pendiente de medición en partida (T11 / humano)

- Medir tiempo de `Colony.tick`, asignaciones por segundo (GC) y tráfico de red en un mundo con muchos
  edificios, depósitos y tropas; confirmar que el cliente recibe el estado completo al entrar, al reconectar
  y tras un `/reload`.
- Verificar que `setDirty()` cubre cualquier mutación futura de edificios que afecte a vivienda, demanda,
  generación o almacén; si se añade una mutación sin `setDirty`, la caché de agregados quedaría obsoleta.
- Confirmar que la caché de altura de plantilla por edificio no oculta cambios si se recargan recursos
  (plantillas del mod) sin reiniciar el mundo.
- Comprobar que los paquetes dejan de llegar cuando el estado no cambia y que no hay parpadeos en la
  interfaz RTS (edificios, calles, energía, economía, tropas) en cliente Minecraft.

---

# Rendimiento de FronteraDots (T20)

Fecha: 2026-12-30. Alcance: `FronteraDots.java` y extracción de lógica pura nueva (`DotsIndex.java`,
`DotsRules.java`). **No** se cambiaron reglas de juego, constantes (`MAX_DOTS`, `PER_SECOND`, `MAX_SENT`,
`LOAD_CHUNKS`, `ACTIVE`, `SHOW`/`HIDE`, `SENSE`, `SPEED`, `CITY_CLEAR`, `POPULATION`) ni el formato de guardado.
Todo el comportamiento observable se mantiene: mismos resultados de movimiento, combate, visibilidad y guardado.

## Cuellos de botella encontrados

| Punto caliente | Coste anterior | Cambio aplicado | Comprobación |
|---|---|---|---|
| `move`: cada punto recorría toda la lista de objetivos (tropas + ciudad) buscando el más cercano | O(puntos × objetivos) por tick, con cientos de puntos y decenas de objetivos | `DotsIndex` (rejilla espacial reutilizable sin boxeo, con tablas primitivas) construida una vez por tick y consultada por punto; en empate gana el índice menor, igual que el recorrido lineal | `FronteraDotsTest.spatialIndexMatchesLinearSearch` (400 puntos × 120 consultas × 4 radios contra búsqueda lineal), empate y radio estricto |
| `stat(...)`: consultaba el registro de entidades y `DefaultAttributes` por cada punto en `populate`, `move` y `fight`; `look(...)` repetía dos consultas por punto enviado | Miles de búsquedas de registro por tick | Cachés por tick (`statHealth`, `statDamage`, `statSpeed`, `lookCache`) que se limpian al inicio de cada `tick` (siguen viendo cambios de recarga entre ticks) | Mismos valores y umbrales (`DotsRules.lookSize` probado) |
| `send`: reconstruía la lista visible y el paquete de puntos una vez por jugador | Trabajo multiplicado por número de jugadores | La visibilidad se calcula una sola vez por tick (es idéntica para todos) y se reenvía el mismo paquete; si no hay jugadores ni siquiera se recorre `sources` | Revisión de código; sin cambio de protocolo (`Dots`) |
| `fight`: segundo `level.getAllEntities()` completo por tick solo para recolectar soldados | Dos recorridos de todas las entidades del nivel por tick | Los soldados vivos se recogen en el recorrido que `tick` ya hace y se pasan a `fight` | Mismo orden de entidades y misma condición `isAlive()` |
| `around(...)` y derivados (`any`, `assault`, mordisco de `fight`, `call`, `ruinDots`, `cluster`, `nearest`): creaban listas y a menudo las recorrían enteras aunque solo hicieran falta un booleano, un conteo o los 3 primeros atacantes | Listas y `ArrayList` temporales por llamada y por punto | `addAround` para lo que necesita colección; `any`, `countAround`, `ruinDots`, `nearest`, `cluster`, `call` y el mordisco recorren las celdas directamente; el mordisco corta a los 3 atacantes sin reservar lista. `send` añade directo al conjunto visible | Mismo orden de celdas (dx, dz) y comparación estricta `< radio²` |
| `materialize`: recorría todas las celdas aunque no hubiera ojos (`eyes` vacío) | Recorrido inútil de celdas por tick | Retorno temprano si `eyes.isEmpty()` (antes `near` siempre daba falso) | Revisión de código |
| `save`: `types.contains` / `types.indexOf` por cada punto | O(puntos × tipos) al guardar | Mapa `typeIds` con el mismo orden de primera aparición y los mismos índices en `types` | Formato de guardado intacto |
| `retireNests` y `clearSafeZone`: streams y listas intermedias | Asignaciones al limpiar/retirar nidos | Bucles directos con la misma semántica | Revisión de código |
| Presupuesto de aparición (`PER_SECOND`) y límites (`MAX_DOTS`, `MAX_SENT`) | Reglas dispersas en el código | `DotsRules.spawnBudget`, `remainingCapacity`, `canAdd`, `lookSize` puros; `materialize` y `populate` los usan | `FronteraDotsTest`: 6 pruebas nuevas, incluida la secuencia determinista 40/40/20/0 con `room = 100` |

## Pruebas

- `FronteraDotsTest` (6 pruebas): índice espacial contra búsqueda lineal (incluye negativos, cruces de celda,
  crecimiento de capacidad y radio exacto), empate por índice menor, limpieza/reutilización, presupuesto por
  segundo y cupo de horda, secuencia determinista de spawn por ticks y límites de capacidad/tamaño de icono.
- Las pruebas son purezas de `DotsIndex` y `DotsRules` (sin Minecraft); el resto se verificó por revisión y
  compilación. No se ejecutó el juego.

## Pendiente de medición en partida (T11 / humano)

- Medir con perfilador o `/tick` en un mundo Frontera con muchos puntos (hasta 20 000) y hordas de ~600 zombis:
  tiempo de `FronteraDots.tick`, asignaciones por tick (GC) y latencia de red con varios jugadores.
- Confirmar que la caché por tick no oculta cambios de atributos si un datapack recarga en mitad del tick
  (se limpia cada tick, por lo que solo afectaría dentro del mismo tick).
- Sensación de juego y comportamiento de los puntos: no debe cambiar nada perceptible; validar visualmente en
  cliente Minecraft.
