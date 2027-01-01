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
