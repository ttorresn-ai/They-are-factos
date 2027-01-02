# Cambios: producción x18

- Leñador, Cantera, Mina, Granja, Cazador y Pescador rinden 18 veces más (`Economy.PRODUCCION`).
- Pocos árboles o rocas ya producen (antes, con menos de 30 troncos o 40 rocas, no salía nada).
- La capacidad de almacén no cambió. **Pendiente de prueba en juego.**

# Cambios: conductor, conducción y barreras contra la horda

**Estado:** el mod completo no se ha compilado ni probado en el juego.

## 1. Unidad Conductor (Superb Warfare)

- Se entrena en el Garaje tras investigar Motores (20 madera, 10 piedra, 15 comida).
- Con **B** toma el volante de coches, carros y lanchas, y releva al soldado que lo ocupe.
- No suelta el volante para disparar y circula más rápido, con acelerón en rectas largas.
- Modelo y textura propios; comparte las voces de "soldado".

## 2. IA de conducción (cualquier soldado al volante)

- Rutas A* con el ancho del vehículo (`sbw/RoutePlanner.java`, nuevo).
- Frena antes de las curvas, maniobra marcha atrás en sitios estrechos y busca otra ruta si se atasca.
- Aviones y helicópteros no cambian.
- Prueba: simulador con física simplificada de ruedas y orugas; el piloto anterior llegaba en 5 de 14 casos
  y el nuevo en los 14 (aún hay roces). Las lanchas no se simularon.

## 3. Bosques y edificios como barrera (mundos Frontera)

- Causa del fallo: el borde de los bosques contaba como bosque claro, donde más zombis se generaban, y al
  chocar solo rebotaban.
- Ya no nacen zombis en bosques; los comunes que estaban dentro desaparecen. El bosque claro talado vuelve a
  ser terreno abierto.
- La horda rodea bosques, agua, acantilados y edificios (`FronteraRoute.java` y `FronteraPaths.java`, nuevos).
  Solo golpea para pasar si los edificios cierran todos los caminos.
- La densidad en terreno abierto sube de 0,35 a 0,55 para compensar.
- Prueba (generador de mapas, sin edificios): ninguno de 34.099 puntos de aparición en bosque; 468 de 469
  recorridos con camino llegaron sin pisar bosque ni agua.

## Pendiente de comprobar en el juego

- Que compile.
- Tanque y camioneta rodeando un edificio y cruzando un bosque.
- Una horda entrando por un hueco de la muralla, y si hay tirones con muchas a la vez.

## 4. Animaciones de la ciudad solo cuando se miran

- Solo en vista RTS (sin el mapa abierto) o en primera persona. En tercera persona, el mapa, el inventario o
  cualquier otro menú se pausan peatones, partículas, piezas móviles y sonidos de ambiente. Se mantienen las
  campanadas y los avisos.
- Lo que queda fuera de pantalla no se dibuja ni suelta partículas, pero sigue sonando
  (`client/CityView.java`, nuevo).
- Sin compilar ni medir en el juego.

## 5. Oleadas y horda 2D

- La horda lejana se dibuja con imágenes planas y hay oleadas que marchan al Ayuntamiento (`/oleada <cantidad>`).
- Solo los zombis de una oleada van siempre al Ayuntamiento; el resto vaga y persigue lo que tenga cerca.
- Los ataques de nidos, las hordas por ruido y las de Hordes Overhaul siguen atacando la ciudad.
- Sin probar en el juego.

## Combate visible y ataques propios (sin probar en juego ni compilar contra NeoForge)
- Los disparos contra zombis-punto ahora muestran encaramiento, animación, proyectil, impacto y muerte.
- Los puntos cercanos a soldados se convierten en entidad primero.
- Cada unidad tiene efecto propio (client/FirmaRender); Cohetero, Mortero y Caminante dañan al caer el proyectil (Proyectiles).
- Lancero atraviesa a un segundo enemigo, Antidisturbios empuja, Sabueso ralentiza. Dron y Torreta ya no lanzan flechas.

## Formaciones con recuadros de posición (sin probar en juego ni compilar contra NeoForge)
- Clic derecho y arrastrar: la línea marca el frente (orientación y ancho). Clic corto: orden normal.
- Recuadros en el suelo por rol, con marca de hacia dónde mira cada unidad (solo vista 3D, no en el mapa).
- Cada puesto usa la altura de su suelo, las unidades llegan al punto exacto, miran al frente y no rompen filas solas.

## Obediencia (sin probar en juego)
- La orden de mover tiene prioridad sobre la postura y el combate.

## Aparición de zombis (sin probar en juego)
- Punto a entidad 4 veces por segundo, hasta 80 por segundo (antes 40 en una sola pasada).
- No se convierte lo que el cliente no podría recibir: se ve como silueta en la cámara RTS.
- Altura para ver entidades en cámara RTS: 22 -> 48 bloques.

## Fortificar y disparar a través (sin probar en juego)
- Todas las tropas pueden entrar en torres y murallas (perros y máquinas incluidos). Las grandes llenan el tramo.
- Cuerpo a cuerpo atrincheradas arrojan proyectiles (alcance 6 + ventaja del edificio).
- Reglas en UnitKind (ranged, coverRange, garrisonCost): las unidades nuevas las heredan.

## Rutas de las unidades elegidas (sin probar en juego ni compilar contra NeoForge)
- Las unidades seleccionadas con orden dibujan su ruta: verde mover, rojo atacar, celeste patrulla, con una marca en cada destino (incluidas las órdenes encadenadas).
- Se ve en vista 3D y en el mapa; se actualiza cada segundo. Máximo 48 rutas a la vez.

## Optimizaciones (sin probar en juego, compilar ni medir)
- Marcadores de tropas, zombis-punto y rutas se dibujan en un solo lote.
- La red envía las rutas con float en vez de double (26 → 14 bytes por punto).
- Las unidades a distancia sin blanco buscan cada 5 ticks en vez de cada 2.
- Médico e Ingeniero sin heridos a su alcance vuelven a mirar a los 5 ticks, no en el siguiente.
