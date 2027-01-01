# Simulador de economía — hipótesis, resultados (T7) y ajustes (T12)

> **2027-01-01:** a petición del autor, los seis productores rinden ahora 18 veces más
> (`Economy.PRODUCCION`). Las cifras de producción y retorno de este informe son anteriores a ese cambio.

Herramienta: `src/main/java/com/ejemplo/rtscolony/EconomySim.java` (Java puro; usa solo `Economy`,
`BuildingType` y `UnitKind.upkeep`). Pruebas: `src/test/java/com/ejemplo/rtscolony/EconomySimTest.java`.
La primera parte recoge las mediciones de T7; la sección final **Aplicación de T12** documenta los cambios
de balance derivados de ellas. Todo resultado sigue siendo una hipótesis de simulación
pendiente de probar en partida.

## Cómo ejecutarlo

```powershell
.\gradlew.bat compileJava
java "-Dfile.encoding=UTF-8" -cp build/classes/java/main com.ejemplo.rtscolony.EconomySim
.\gradlew.bat test --tests "com.ejemplo.rtscolony.EconomySimTest"
```

## Supuestos del modelo

- Un día = 20 ciclos de 30 s (600 s reales = 10 min), como `DayCycle` + `Economy.CYCLE_SECONDS`.
- Inicio: 400 madera, 600 piedra, 100 comida, 0 oro, Ayuntamiento nivel 1 y guardia inicial
  (3 arqueros + 1 alguacil): 4 plazas ocupadas, 8 oro/día de mantenimiento.
- Población civil: crece hasta `vivienda - plazas de la guardia`, a 6 civiles por ciclo (1 cada 5 s).
- Se usan `Economy.cycle`, `Economy.apply` y `Economy.settle` sin modificarlos. Se ignoran obra, calles,
  electricidad, apagones, almacén lleno, ataques, terreno variable y requisitos de investigación.
- Los precios de referencia en oro son una **hipótesis** para comparar recursos que el juego no convierte:
  madera 1, piedra 1, comida 1, oro 1, hierro 2, carbón 1, cobre 2, diamante 10.
- Productores con terreno estándar moderado: 60 árboles, 80 rocas, 300 fértiles, 120 agua, 12 de cada mena
  común, 8 oro y 5 diamante; todos los puestos cubiertos.

## H1 — Retorno de la inversión de productores (¿3–15 días?)

**Hipótesis del diseño:** ningún productor debería recuperar su inversión en menos de ~3 días ni tardar
más de ~15 días. **Resultado: no se cumple.** Todos recuperan en menos de medio día con el terreno estándar.

| Productor | Puestos | Coste | Mantenimiento oro/día | Producción diaria | Valor neto/día | Días de retorno |
|---|---:|---|---:|---|---:|---:|
| Leñador | 4 | 40 Madera | 20 | +1200 Madera | 1180.0 | 0.03 |
| Cantera | 4 | 50 Madera + 10 Piedra | 20 | +240 Piedra | 220.0 | 0.27 |
| Mina | 6 | 80 Madera + 40 Piedra | 40 | +40 Oro, +80 Hierro, +80 Carbón, +80 Cobre, +20 Diamante | 600.0 | 0.20 |
| Granja | 8 | 60 Madera + 20 Piedra | 35 | +200 Comida | 165.0 | 0.48 |
| Cazador | 2 | 30 Madera | 15 | +200 Comida | 185.0 | 0.16 |
| Pescador | 3 | 40 Madera + 10 Piedra | 20 | +120 Comida | 100.0 | 0.50 |

Causa: los costes de construcción son de decenas de recursos y cada ciclo de 30 s produce 1–200 unidades
(20 ciclos al día). El Leñador capa a 200 madera/ciclo; incluso sin capar, 60 madera/ciclo son 1200/día.

## H2 — Mantenimiento inicial (¿la colonia inicial se sostiene?)

**Hipótesis:** el mantenimiento inicial no debe quebrar una colonia sensata. **Resultado: parcialmente
refutada.** La guardia ocupa las 4 plazas del Ayuntamiento, así que sin vivienda extra hay 0 civiles,
0 impuestos y 8 oro/día de mantenimiento:

- Solo Ayuntamiento: ingreso 0, gasto 8 oro/día, **3/3 días sin pagar** (producción a la mitad). El oro
  nunca baja de 0, pero la colonia queda en "broke" permanente.
- Ayuntamiento + 1 tienda (20 madera + 5 comida): 2 residentes en el Ayuntamiento pagan 30 oro/día;
  gasto 8; **0 días sin pagar**, oro final 66 tras 3 días (+22/día).

Lectura: la primera decisión rentable es vivienda, no un productor. Un productor sin civiles no produce y,
como `Economy.cycle` solo cobra mantenimiento a edificios con obreros, también cuesta 0 oro/día mientras
esté vacío (otra palanca a revisar).

## H3 — Estrategia dominante

**Hipótesis:** cada edificio debe tener un coste de oportunidad claro y ninguna estrategia debe dominar.
**Resultado: hay dominancia clara de la vivienda de alta densidad (Apartamentos) y del Banco/Mercado
encadenados.**

### Viviendas, Banco y Mercado (valores por edificio lleno, nivel 1 salvo indicación)

| Edificio | Nivel | Coste | Ingreso oro/día | Mantenimiento | Valor neto/día | Días de retorno |
|---|---:|---|---:|---:|---:|---:|
| Tienda | 1 | 20 Madera + 5 Comida | 30 | 0 | 30.0 | 0.83 |
| Tienda | 2 | 40 Madera + 10 Comida | 90 | 0 | 90.0 | 0.56 |
| Tienda | 3 | 80 Madera + 20 Comida | 180 | 0 | 180.0 | 0.56 |
| Casa | 1 | 40 Madera + 20 Piedra + 20 Comida | 120 | 0 | 120.0 | 0.67 |
| Casa | 2 | 80 Madera + 40 Piedra + 40 Comida | 360 | 0 | 360.0 | 0.44 |
| Casa | 3 | 160 Madera + 80 Piedra + 80 Comida | 720 | 0 | 720.0 | 0.44 |
| Apartamentos | 1 | 90 Madera + 70 Piedra + 50 Comida | 400 | 0 | 400.0 | 0.53 |
| Apartamentos | 2 | 180 Madera + 140 Piedra + 100 Comida | 1200 | 0 | 1200.0 | 0.35 |
| Apartamentos | 3 | 360 Madera + 280 Piedra + 200 Comida | 2400 | 0 | 2400.0 | 0.35 |
| Banco | 1 | 80 Madera + 120 Piedra + 100 Oro | 150 | 20 | 130.0 | 2.31 |
| Banco | 2 | 160 Madera + 240 Piedra + 100 Oro | 300 | 40 | 260.0 | 1.92 |
| Banco | 3 | 320 Madera + 480 Piedra + 100 Oro | 450 | 60 | 390.0 | 2.31 |
| Mercado (base 700 oro/día) | 1 | 50 Madera + 30 Piedra | 175 | 30 | 145.0 | 0.55 |
| Mercado (base 700 oro/día) | 2 | 100 Madera + 60 Piedra | 175 | 60 | 115.0 | 1.39 |

- Las viviendas no pagan mantenimiento y los Apartamentos rinden 40 oro por residente frente a 30 de Casa
  o 15 de Tienda. Mejorar una vivienda a nivel 2 cuesta el doble que construirla y multiplica por 3 sus
  impuestos (p. ej. Apartamentos: 400 → 1200 oro/día), así que ampliar nivel domina a repetir nivel 1.
- El Mercado nivel 1 solo gana oro si la base de impuestos supera 120 oro/día (`25 % > 30` de
  mantenimiento). El nivel 2 **no aumenta el bono** (el contador de `Economy.cycle` cuenta mercados, no
  niveles), pero duplica el mantenimiento: mejora estrictamente dominada.
- El Banco es el ingreso con retorno más lento (1,9–2,3 días), pero sigue por debajo del umbral de 3 días.

### Políticas de construcción (5 días, sin obra ni requisitos de energía)

| Política | Población | Impuestos totales | Gastos totales | Días sin pagar | Oro final | Oro por día |
|---|---:|---:|---:|---:|---:|---|
| Solo ayuntamiento | 0 | 0 | 40 | 5 | 0 | 0 / 0 / 0 / 0 / 0 |
| 10 tiendas | 20 | 1500 | 40 | 0 | 1460 | 292 / 584 / 876 / 1168 / 1460 |
| 5 casas | 20 | 2700 | 40 | 0 | 2660 | 532 / 1064 / 1596 / 2128 / 2660 |
| 2 apartamentos | 20 | 3500 | 40 | 0 | 3460 | 692 / 1384 / 2076 / 2768 / 3460 |
| 2 apartamentos + banco | 20 | 4100 | 120 | 0 | 3880 | 692 / 1414 / 2236 / 3058 / 3880 |
| 2 apartamentos + banco + mercado | 20 | 4800 | 240 | 0 | 4460 | 692 / 1559 / 2526 / 3493 / 4460 |
| 2 casas + productores | 8 | 900 | 240 | 0 | 660 | 132 / 264 / 396 / 528 / 660 |

Con los mismos 400 de madera y 600 de piedra iniciales, dos Apartamentos ya generan más oro que cinco
Casas o diez Tiendas, y añadir Banco + Mercado casi duplica el resultado de los productores en oro (aunque
los productores sí acumulan materiales). El Banco y el Mercado consumen 4 obreros cada uno, pero los
Apartamentos no necesitan obreros: los 20 civiles caben de sobra.

## Limitaciones y pendiente de prueba humana

- No modela obra, calles, electricidad, apagones, almacén lleno ni hordas; en partida real estos costes
  pueden frenar el rush de Apartamentos y el funcionamiento de Banco/Mercado.
- Los precios de referencia y el terreno estándar son hipótesis: cambian las cifras absolutas, no la
  conclusión cualitativa de que los costes actuales son muy bajos frente a la producción por ciclo.
- No hay consumo diario de comida en `Economy`; la comida solo se gasta al construir o reclutar.
- **No se cambió el balance en T7.** Los ajustes derivados de este informe se aplicaron en T12 (abajo).

## Aplicación de T12 — cambios y resultado antes/después

Se aplicaron solo cambios derivados de H1 y H3, sin tocar las fórmulas del simulador para favorecer el
resultado (solo se actualizó para reflejar las reglas nuevas y siga coincidiendo con `Economy.cycle`):

- **Rendimientos base por ciclo de los 6 productores** (`Economy.baseOutput`): con costes de decenas de
  recursos y 20 ciclos/día, los rendimientos anteriores (hasta 200/ciclo) daban retornos de 0,03–0,5 días.
  Ahora un Leñador rinde 2 madera/ciclo con 60 árboles (1 por cada 30 árboles), Cantera 1 piedra por cada
  40 rocas, Granja 1 + 1 por cada 150 fértiles, Cazador 1 por cada 60 árboles, Pescador 1 por cada 60 agua
  y Mina 1 hierro/carbón/cobre por cada 12 de mena (oro desde 16 y diamante desde 10; las vetas más ricas
  rinden más, con tope 30). Se mantiene la dependencia del terreno.
- **Tres constantes de edificio/mantenimiento**: Leñador 40→70 madera, Pescador 40→70 madera y Mina
  40→60 oro/día de mantenimiento. Cantera, Granja y Cazador caben en 3–15 días sin cambiar su coste.
- **Escala de niveles de producción** (`Economy.cycle`): el multiplicador pasa de 100/150/200 % a
  100/200/300 %, para que una mina o un cazador de rendimiento 1 por ciclo no pierda producción al subir
  de nivel por el redondeo entero. El coste de mejora sigue creciendo más rápido (x1/x2/x4), así que el
  nivel 3 rinde algo menos por recurso invertido que el nivel 1.
- **Impuestos de vivienda** (`Economy.tax`): el nivel suma plazas (más residentes) pero ya no multiplica
  la tasa por habitante. Antes Casa nivel 2 pagaba 3x lo de nivel 1 costando 2x; ahora paga 2x (360→240
  con 8 residentes de Casa en el ejemplo de la tabla). Ya no domina mejorar a construir otra.
- **Mercado** (`Economy.cycle`): el bono se suma por nivel de mercado (+25 % por nivel, tope +100 %), no
  contando mercados. El nivel 2 da +50 % y el nivel 3 +75 %; el retorno de nivel 2 iguala al de nivel 1 y
  el nivel 3 es algo peor (0,55 / 0,55 / 0,74 días con 700 oro base), así que subir ya no es estrictamente
  dominado pero tampoco gratis. Texto de ayuda de `RtsScreen` actualizado.

### H1 después (nivel 1, terreno estándar, antes → después)

| Productor | Coste nuevo | Mantenimiento oro/día | Producción diaria nueva | Valor neto/día | Días de retorno (antes → después) |
|---|---|---:|---|---:|---|
| Leñador | 70 Madera | 20 | +40 Madera | 20.0 | 0,03 → **3,50** |
| Cantera | 50 Madera + 10 Piedra | 20 | +40 Piedra | 20.0 | 0,27 → **3,00** |
| Mina | 80 Madera + 40 Piedra | 60 | +20 Hierro, +20 Carbón, +20 Cobre | 40.0 | 0,20 → **3,00** |
| Granja | 60 Madera + 20 Piedra | 35 | +60 Comida | 25.0 | 0,48 → **3,20** |
| Cazador | 30 Madera | 15 | +20 Comida | 5.0 | 0,16 → **6,00** |
| Pescador | 70 Madera + 10 Piedra | 20 | +40 Comida | 20.0 | 0,50 → **4,00** |

Los niveles 2 y 3 también quedan entre 3 y 15 días en el simulador (prueba
`allProducersPayBackBetweenThreeAndFifteenDays` recorre los 6 productores y los 3 niveles). La estructura
de precios de referencia y el terreno estándar no se tocaron.

### H2 y H3 después

- **H2 (colonia inicial):** sin cambios en impuestos de nivel 1 ni en la guardia (8 oro/día). Sigue siendo
  necesario algo de vivienda: solo Ayuntamiento queda en "broke"; Ayuntamiento + 1 tienda da 0 días sin
  pagar y 66 oro al final de 3 días (prueba `oneTentCoversTheInitialUpkeep`). Añadir un Leñador ya cuesta
  70 madera de las 400 iniciales, así que la decisión vivienda vs. productor sigue existiendo.
- **H3 (dominancia):** las viviendas siguen siendo el ingreso más rápido en oro (Tienda 0,83; Casa 0,67;
  Apartamentos 0,53 días), porque la comida/madera/piedra se valoran a precio de referencia y el terreno
  de los productores es una hipótesis; lo que se elimina es la dominancia de *mejorar* (nivel 2 paga lo
  mismo que duplicar nivel 1 y nivel 3 es peor) y el nivel 2 de Mercado deja de ser estrictamente peor.
  Sigue pendiente revisar el precio de la vivienda o añadir consumo de comida en una tarea con prueba
  humana; no se tocó aquí para no acumular cambios sin validar en cliente.
- **Pruebas:** se actualizaron `EconomySimTest` (retornos, mercado por nivel, nuevo test de los 6
  productores × 3 niveles) y `EconomyTest` (rendimiento del Leñador, día arruinado, impuestos de vivienda
  por nivel, bono del Mercado por nivel y mina nivel 2). Build verde con 74 pruebas JUnit.
- **Pendiente de prueba humana:** sensación real de ritmo (¿1 madera cada 15 s con leñador es demasiado
  lenta?), si la colonia inicial llega cómoda al primer productor, y equilibrio final de vivienda vs.
  Banco/Mercado con hordas, obras y almacén lleno.
