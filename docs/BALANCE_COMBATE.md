# Simulador de combate — hipótesis y resultados (T8)

Herramienta: `src/main/java/com/ejemplo/rtscolony/CombatSim.java` (Java puro; usa `UnitKind`, la tabla de
`Infected.java` y los datos de armas TACZ 1.2.0; no carga Minecraft). Pruebas:
`src/test/java/com/ejemplo/rtscolony/CombatSimTest.java` (12 pruebas). Este documento **mide; no cambia el
balance del juego**. Todo resultado es una hipótesis de simulación pendiente de probar en partida.

## Cómo ejecutarlo

```powershell
.\gradlew.bat compileJava
java "-Dfile.encoding=UTF-8" -cp build/classes/java/main com.ejemplo.rtscolony.CombatSim
.\gradlew.bat test --tests "com.ejemplo.rtscolony.CombatSimTest"
```

## Supuestos del modelo (resumen)

- Modelo 1D determinista: los defensores están en x = 0 con formación fija (los de delante reciben los
  mordiscos según `UnitKind.role()`) y la oleada avanza en columna desde 40 bloques (30 en el duelo).
- Ticks de 0,05 s. Los zombis atacan cada 20 ticks (1 s) a 2 bloques; su vida, daño, velocidad y armadura
  salen de `Infected.Kind` (carne fresca, infectado, gordo, ejecutivo, arpía). La armadura aplica la fórmula
  de Minecraft 1.21 con la perforación de TACZ.
- Armas TACZ: daño de bala, rpm, cargador, recarga completa y perforación leídos del jar 1.2.0
  (`ak47` 9 daño/600 rpm, `m4a1` 7/800, `m249` 7,5/750, `glock_17` 6/400, `m870` 36/180, `ai_awp` 50/171,
  `m320` 10 + 50 en radio 6). Los disparos automáticos no esperan el cooldown de la unidad; las semi sí.
  Se ignora la caída por distancia y la munición de reserva.
- Área/cono/línea tienen topes de objetivos por ataque (`CAP_*` en `CombatSim`) para que una horda apilada
  en 1D no reciba golpes infinitos desde un solo disparo. No se modelan quemadura, ralentización, empuje,
  estados, línea de visión, obstáculos, retirada, edificios, guarnición ni munición de reserva.
- El Médico y el Ingeniero curan/reparan de verdad; el Tambor da +3 de daño a los ataques no-GUN (su
  velocidad no se simula). Las unidades retiradas (ballestero, cazadora, berserker, alabardero) se listan
  en las tablas, pero no entran en la detección de dominancia.
- Precio de referencia: madera 1, piedra 1, comida 1 (igual que `EconomySim`). «Daño por recurso» divide el
  daño efectivo (sin sobrepasar la vida del blanco) entre el coste inicial; no cuenta mantenimiento ni tiempo
  de entrenamiento. El DPS sostenido de las armas incluye la recarga del cargador.

## Resumen de hallazgos (hipótesis a revisar, no equilibrio declarado)

1. **La primera oleada es sobrevivible con la guardia inicial en el modelo.** Con 12 infectados (8 carne
   fresca + 4 infectados) la guardia 3 arqueros + Alguacil gana 4/4 en 17 s y la variante sin TACZ (3 arqueros
   + Milicia) gana 4/4 en 28 s. La oleada de ruido (32) o el nido (60) sí la borran, como se espera.
   Pendiente de confirmar en partida: la IA real, la distancia de encuentro y el ruido pueden cambiar el
   resultado.
2. **Hay dominancia clara de las armas TACZ baratas y del daño en área sin munición.** El Fusilero rinde
   49,09 DPS sostenidos por 60 de coste (0,818 DPS/coste, el mayor de todas las tropas) y 5 fusileros con
   300 de presupuesto limpian las oleadas temprana, de ruido y nido. La heurística de `CombatSim` marca como
   «dominantes» a Fusilero, Escopetero, Granadero, Lanzallamas, Alguacil, Asalto, Ametrallador y Cañón Gauss
   (ganan las tres oleadas a igual presupuesto; ver tabla final). El Alguacil cuesta 45 y da 12,29 DPS
   (0,273/coste), más que muchas unidades avanzadas.
3. **Las tropas de área baratas aprovechan el modelo 1D y el tope de 5–12 blancos.** El Lanzallamas (130 de
   coste) y el Granadero (95) dominan hordas densas por daño a varios blancos; el Mortero y el Cohetero
   tienen buen daño/coste solo si la oleada se agrupa, y en solitario rinden poco (0,024 y 0,012 DPS/coste).
   El Cañón Gauss rinde en línea (hasta 8 blancos) pero su coste (365) es alto frente a sus 7,5 DPS de un
   solo objetivo.
4. **Candidatas a inútiles o demasiado costosas:** el Antidisturbios (60 de coste, 40 de vida, 3,2 DPS;
   pierde 0/3 a igual presupuesto y su daño/coste en duelo es 0,28 veces la mediana) y el Químico (160 de
   coste, 1,78 DPS; 0/3). El Coloso (580 de coste, 6 plazas, 7 DPS en área) solo aguanta la oleada temprana
   con un ejemplar a ese presupuesto y queda muy por debajo en daño/coste (0,21 en duelo, 0,31 en el nido).
   Ojo: el modelo no cuenta que el Coloso es un tanque de 150 de vida con empuje ni que el Químico aplica
   podredumbre; están marcados para revisar, no para borrar.
5. **Apoyo:** Médico, Ingeniero y Tambor no tienen daño directo y no se pueden juzgar con el duelo. En la
   composición «Línea cuerpo a cuerpo» contra el nido (60) el Médico curó 81 puntos y la línea ganó con
   11/19 supervivientes; el Tambor reparte bono en cuanto hay enemigos a 12 bloques. Su utilidad marginal
   depende de que la línea aguante; con fusileros que matan antes de que lleguen no curan nada.
6. **Defensas automáticas de `Defenses.java`:** por DPS sostenido y coste, el Nido de ametralladoras (240 de
   coste, 12 DPS sin munición) y la Ballesta (140, 10 DPS) son las respuestas baratas a carne; el Silo
   (750, 45 de daño cada 45 s) y los Dirigibles (700, 75 por salida cada 30 s) son golpes de área caros en
   munición; la Aguja Tesla (900, 8 DPS por objetivo, hasta 40 en cadena) depende de que los zombies se
   agrupen en 14 bloques. Son datos copiados; no se han simulado con `ServerLevel`.

## Limitaciones y pendiente de prueba humana

- El modelo 1D no reproduce el laberinto de murallas, la retirada de las unidades de rango, el
  agrupamiento real (los enemigos se apilan en un punto al llegar), la línea de visión ni la IA de TACZ
  (dispersión, recarga cancelada, cerrojo, sobrecalentamiento). Los topes de área son una aproximación
  conservadora, no una medida de cuántos zombis caben en un cono real.
- El daño por recurso no incluye mantenimiento diario, tiempo de entrenamiento, requisitos de investigación
  ni el coste de los edificios que desbloquean cada tropa. Un Fusilero barato exige Fusilería y TACZ; un
  Alguacil exige Pólvora y también TACZ.
- Los precios de madera/piedra/comida a 1 son una hipótesis para comparar. No se simulan los mutantes
  opcionales de `mutantszombies` ni Hordes Overhaul.
- **No se ha cambiado ninguna constante de balance en T8.** Las cifras son la línea base para T13 y para
  la prueba humana en cliente (T11).

---

# Informe del simulador de combate (RTS Colony)

Generado por `CombatSim` (Java puro). Usa `UnitKind`, la tabla de `Infected` y los datos
de armas TACZ 1.2.0; es un modelo 1D determinista, no una partida real.

## Fichas de unidad (sostenido con recarga; da├▒o por coste = DPS / coste)

| Unidad | Rol | Coste | Mant. | Plazas | Vida | DPS 1 objetivo | Golpe/├írea | DPS/coste | Arma |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| Milicia | cuerpo a cuerpo | 20 | 2 | 1 | 20 | 4.00 | 4 | 0.200 | cuerpo a cuerpo |
| Lancero | cuerpo a cuerpo | 35 | 2 | 1 | 24 | 5.00 | 6 | 0.143 | cuerpo a cuerpo |
| Arquero | distancia | 35 | 2 | 1 | 16 | 3.33 | 5 | 0.095 | arco/ballesta |
| Ballestero (retirada) | distancia | 50 | 2 | 1 | 20 | 4.00 | 9 | 0.080 | arco/ballesta |
| Antidisturbios | tanque | 60 | 2 | 1 | 40 | 3.20 | 4 | 0.053 | cuerpo a cuerpo |
| Fusilero | l├¡nea de fuego | 60 | 2 | 1 | 22 | 49.09 | 9 | 0.818 | tacz:ak47, 30 balas, 600 rpm |
| Escopetero | l├¡nea de fuego | 50 | 2 | 1 | 28 | 25.35 | 36 | 0.507 | tacz:m870, 5 balas, 180 rpm |
| Francotirador | apoyo | 105 | 4 | 1 | 18 | 27.03 | 50 | 0.257 | tacz:ai_awp, 5 balas, 171 rpm |
| Granadero | distancia | 95 | 4 | 1 | 22 | 20.00 | 60 | 0.211 | tacz:m320 (explosivo r6), 1 balas, 150 rpm |
| Lanzallamas | cuerpo a cuerpo | 130 | 5 | 1 | 34 | 12.00 | 3 | 0.092 | cono |
| M├®dico | apoyo | 75 | 2 | 1 | 20 | 0.00 | 4 | 0.000 | cura 4 |
| Electro | l├¡nea de fuego | 245 | 11 | 2 | 26 | 4.67 | 7 | 0.019 | cadena hasta 5 |
| Coloso | tanque | 580 | 25 | 6 | 150 | 7.00 | 14 | 0.012 | ├írea radio 3.5 |
| Explorador | distancia | 35 | 2 | 1 | 14 | 3.64 | 4 | 0.104 | arco/ballesta |
| Cazadora (retirada) | distancia | 75 | 3 | 1 | 18 | 7.14 | 5 | 0.095 | arco/ballesta |
| Berserker (retirada) | cuerpo a cuerpo | 65 | 2 | 1 | 34 | 11.43 | 8 | 0.176 | cuerpo a cuerpo |
| Alabardero (retirada) | cuerpo a cuerpo | 95 | 4 | 1 | 30 | 4.67 | 7 | 0.049 | ├írea radio 3.5 |
| Tambor | apoyo | 60 | 2 | 1 | 20 | 0.00 | 0 | 0.000 | +3 da├▒o / velocidad |
| Cohetero | apoyo | 170 | 7 | 2 | 22 | 4.00 | 18 | 0.024 | ├írea radio 3,5 |
| Mortero | apoyo | 230 | 10 | 2 | 22 | 2.67 | 16 | 0.012 | ├írea radio 5 |
| Criog├®nico | cuerpo a cuerpo | 160 | 7 | 1 | 30 | 5.00 | 2 | 0.031 | cono + ralentiza |
| Qu├¡mico | l├¡nea de fuego | 160 | 7 | 1 | 28 | 1.78 | 4 | 0.011 | ├írea radio 3 + podredumbre |
| Ca├▒├│n Gauss | distancia | 365 | 17 | 2 | 24 | 7.50 | 30 | 0.021 | l├¡nea perforante |
| Sabueso | cuerpo a cuerpo | 35 | 2 | 1 | 16 | 7.14 | 5 | 0.204 | cuerpo a cuerpo |
| Perro bomba | cuerpo a cuerpo | 80 | 3 | 1 | 14 | 0.00 | 40 | 0.000 | ├írea radio 4,5, un uso |
| Ingeniero | apoyo | 110 | 4 | 1 | 24 | 0.00 | 8 | 0.000 | repara 8 |
| Dron | distancia | 140 | 7 | 1 | 14 | 4.44 | 4 | 0.032 | arco/ballesta |
| Torreta | l├¡nea de fuego | 220 | 11 | 2 | 60 | 11.43 | 4 | 0.052 | arco/ballesta |
| Caminante | cuerpo a cuerpo | 410 | 20 | 4 | 100 | 4.00 | 14 | 0.010 | ├írea radio 3,5 |
| Alguacil | l├¡nea de fuego | 45 | 2 | 1 | 22 | 12.29 | 6 | 0.273 | tacz:glock_17, 17 balas, 400 rpm |
| Asalto | l├¡nea de fuego | 105 | 4 | 1 | 28 | 48.00 | 7 | 0.457 | tacz:m4a1, 30 balas, 800 rpm |
| Ametrallador | distancia | 180 | 8 | 2 | 34 | 41.61 | 8 | 0.231 | tacz:m249, 75 balas, 750 rpm |

## Duelo de referencia (1 unidad contra 6 infectados a 30 bloques)

| Unidad | Resultado | Tiempo (s) | Vida media (s) | Bajas | Da├▒o | Da├▒o/coste |
|---|---|---:|---:|---:|---:|---:|
| Milicia | pierde | 20.0 | 20.0 | 0/6 | 8 | 0.39 |
| Lancero | pierde | 20.1 | 20.1 | 0/6 | 18 | 0.51 |
| Arquero | pierde | 20.6 | 20.6 | 2/6 | 45 | 1.28 |
| Ballestero | pierde | 21.6 | 21.6 | 3/6 | 69 | 1.38 |
| Antidisturbios | pierde | 21.1 | 21.1 | 0/6 | 12 | 0.20 |
| Fusilero | gana | 1.8 | 1.8 | 6/6 | 120 | 2.00 |
| Escopetero | gana | 15.2 | 15.2 | 6/6 | 120 | 2.40 |
| Francotirador | gana | 9.3 | 9.3 | 6/6 | 120 | 1.14 |
| Granadero | gana | 0.1 | 0.1 | 6/6 | 120 | 1.26 |
| Lanzallamas | gana | 18.7 | 18.7 | 6/6 | 120 | 0.92 |
| M├®dico | pierde | 20.0 | 20.0 | 0/6 | 0 | 0.00 |
| Electro | gana | 18.3 | 18.3 | 6/6 | 120 | 0.49 |
| Coloso | gana | 21.8 | 21.8 | 6/6 | 120 | 0.21 |
| Explorador | pierde | 20.3 | 20.3 | 2/6 | 44 | 1.26 |
| Cazadora | gana | 21.7 | 21.7 | 6/6 | 120 | 1.60 |
| Berserker | pierde | 21.1 | 21.1 | 1/6 | 36 | 0.55 |
| Alabardero | pierde | 20.6 | 20.6 | 0/6 | 48 | 0.51 |
| Tambor | pierde | 20.0 | 20.0 | 0/6 | 0 | 0.00 |
| Cohetero | gana | 4.6 | 4.6 | 6/6 | 120 | 0.71 |
| Mortero | gana | 6.1 | 6.1 | 6/6 | 120 | 0.52 |
| Criog├®nico | gana | 23.8 | 23.8 | 6/6 | 120 | 0.75 |
| Qu├¡mico | pierde | 26.1 | 26.1 | 5/6 | 112 | 0.70 |
| Ca├▒├│n Gauss | gana | 0.1 | 0.1 | 6/6 | 120 | 0.33 |
| Sabueso | pierde | 19.8 | 19.8 | 0/6 | 10 | 0.28 |
| Perro bomba | gana | 18.8 | 18.8 | 6/6 | 120 | 1.50 |
| Ingeniero | pierde | 20.1 | 20.1 | 0/6 | 0 | 0.00 |
| Dron | pierde | 20.8 | 20.8 | 3/6 | 76 | 0.54 |
| Torreta | gana | 15.0 | 15.0 | 6/6 | 120 | 0.55 |
| Caminante | gana | 3.6 | 3.6 | 6/6 | 120 | 0.29 |
| Alguacil | gana | 14.8 | 14.8 | 6/6 | 120 | 2.67 |
| Asalto | gana | 1.4 | 1.4 | 6/6 | 120 | 1.14 |
| Ametrallador | gana | 1.5 | 1.5 | 6/6 | 120 | 0.67 |

## Oleadas representativas

| Oleada | Composici├│n | Total | Vida total |
|---|---|---:|---:|
| Temprana (12) | 8├ù Carne fresca, 4├ù Infectado | 12 | 192 |
| Ruido (32) | 20├ù Carne fresca, 8├ù Infectado, 3├ù Gordo, 1├ù Ejecutivo | 32 | 690 |
| Nido (60) | 30├ù Carne fresca, 15├ù Infectado, 8├ù Gordo, 5├ù Ejecutivo, 2├ù Arp├¡a | 60 | 1528 |
| Blindados (18) | 12├ù Ejecutivo, 6├ù Gordo | 18 | 900 |
| Enjambre (60) | 50├ù Carne fresca, 10├ù Arp├¡a | 60 | 940 |

## Composiciones contra oleadas (V = victoria, D = derrota; sobrevivientes y segundos)

| Composici├│n | Coste | Mant. | Temprana (12) | Ruido (32) | Nido (60) | Blindados (18) | Enjambre (60) |
|---|---:|---:|---|---|---|---|---|
| Guardia inicial TACZ | 150 | 8 | V 4/4 17s | V 4/4 43s | D 0/4 24s | D 0/4 26s | D 0/4 23s |
| Guardia sin TACZ | 125 | 8 | V 4/4 28s | D 0/4 21s | D 0/4 21s | D 0/4 25s | D 0/4 21s |
| Milicia + arqueros | 375 | 30 | V 15/15 19s | V 14/15 43s | D 0/15 44s | D 0/15 39s | D 0/15 28s |
| Fusiles + apoyo | 495 | 16 | V 8/8 0s | V 8/8 4s | V 8/8 11s | V 8/8 2s | V 8/8 8s |
| Asalto + ametrallador | 570 | 22 | V 5/5 2s | V 5/5 11s | V 5/5 18s | V 5/5 6s | V 5/5 12s |
| Escopetas + fusiles | 515 | 18 | V 9/9 1s | V 9/9 7s | V 9/9 18s | V 9/9 8s | V 9/9 11s |
| Tesla + Gauss + mortero | 1755 | 78 | V 7/7 0s | V 7/7 6s | V 7/7 16s | V 7/7 6s | V 7/7 8s |
| Coloso + cohetes + mortero | 1260 | 53 | V 5/5 2s | V 5/5 19s | V 5/5 35s | V 5/5 18s | V 5/5 14s |
| L├¡nea cuerpo a cuerpo | 635 | 38 | V 19/19 28s | V 19/19 44s | V 11/19 56s | V 12/19 43s | V 17/19 30s |
| Qu├¡micos + lanzallamas | 1235 | 50 | V 9/9 21s | V 9/9 39s | V 9/9 47s | V 9/9 35s | V 9/9 27s |
| Sniper + granaderos | 700 | 26 | V 8/8 5s | V 8/8 14s | V 8/8 24s | V 8/8 12s | V 8/8 12s |
| Drones + torretas | 1520 | 74 | V 8/8 11s | V 8/8 24s | V 8/8 39s | V 8/8 27s | V 8/8 22s |

## Detalle por composici├│n (da├▒o por recurso y vida media)

| Composici├│n | Oleada | Resultado | Tiempo (s) | Bajas enemigas | Da├▒o | Curaci├│n | Da├▒o/coste | Vida media (s) |
|---|---|---|---:|---:|---:|---:|---:|---:|
| Guardia inicial TACZ | Nido (60) | derrota | 23.6 | 21/60 | 299 | 0 | 1.99 | 22.6 |
| Guardia sin TACZ | Nido (60) | derrota | 21.2 | 10/60 | 145 | 0 | 1.16 | 20.5 |
| Milicia + arqueros | Nido (60) | derrota | 43.7 | 46/60 | 768 | 0 | 2.05 | 36.9 |
| Fusiles + apoyo | Nido (60) | victoria | 11.2 | 60/60 | 1528 | 0 | 3.09 | 11.2 |
| Asalto + ametrallador | Nido (60) | victoria | 18.1 | 60/60 | 1528 | 0 | 2.68 | 18.1 |
| Escopetas + fusiles | Nido (60) | victoria | 17.8 | 60/60 | 1528 | 0 | 2.97 | 17.8 |
| Tesla + Gauss + mortero | Nido (60) | victoria | 16.1 | 60/60 | 1528 | 0 | 0.87 | 16.1 |
| Coloso + cohetes + mortero | Nido (60) | victoria | 35.1 | 60/60 | 1528 | 0 | 1.21 | 35.1 |
| L├¡nea cuerpo a cuerpo | Nido (60) | victoria | 55.9 | 60/60 | 1528 | 81 | 2.41 | 52.6 |
| Qu├¡micos + lanzallamas | Nido (60) | victoria | 47.0 | 60/60 | 1528 | 0 | 1.24 | 47.0 |
| Sniper + granaderos | Nido (60) | victoria | 24.3 | 60/60 | 1528 | 0 | 2.18 | 24.3 |
| Drones + torretas | Nido (60) | victoria | 38.6 | 60/60 | 1528 | 0 | 1.01 | 38.6 |

## Comparaci├│n a igual presupuesto (300 de valor)

| Unidad | N┬║ | Oleada temprana | Oleada de ruido | Nido | Da├▒o/coste (nido) |
|---|---:|---|---|---|---:|
| Milicia | 15 | V 14/15 | V 7/15 | D 0/15 | 1.69 |
| Lancero | 8 | V 8/8 | D 0/8 | D 0/8 | 0.60 |
| Arquero | 8 | V 8/8 | V 8/8 | D 0/8 | 2.55 |
| Antidisturbios | 5 | D 0/5 | D 0/5 | D 0/5 | 0.20 |
| Fusilero | 5 | V 5/5 | V 5/5 | V 5/5 | 5.09 |
| Escopetero | 6 | V 6/6 | V 6/6 | V 6/6 | 5.09 |
| Francotirador | 2 | V 2/2 | V 2/2 | D 0/2 | 1.93 |
| Granadero | 3 | V 3/3 | V 3/3 | V 3/3 | 5.36 |
| Lanzallamas | 2 | V 2/2 | V 2/2 | V 2/2 | 5.88 |
| M├®dico | 4 | D 0/4 | D 0/4 | D 0/4 | 0.00 |
| Electro | 1 | V 1/1 | D 0/1 | D 0/1 | 1.00 |
| Coloso | 1 | V 1/1 | D 0/1 | D 0/1 | 0.31 |
| Explorador | 8 | V 8/8 | V 8/8 | D 0/8 | 2.04 |
| Tambor | 5 | D 0/5 | D 0/5 | D 0/5 | 0.00 |
| Cohetero | 1 | V 1/1 | D 0/1 | D 0/1 | 3.43 |
| Mortero | 1 | V 1/1 | D 0/1 | D 0/1 | 3.21 |
| Criog├®nico | 1 | D 0/1 | D 0/1 | D 0/1 | 0.55 |
| Qu├¡mico | 1 | D 0/1 | D 0/1 | D 0/1 | 0.56 |
| Ca├▒├│n Gauss | 1 | V 1/1 | V 1/1 | V 1/1 | 4.19 |
| Sabueso | 8 | V 7/8 | D 0/8 | D 0/8 | 0.75 |
| Perro bomba | 3 | V 0/3 | D 0/3 | D 0/3 | 1.23 |
| Ingeniero | 2 | D 0/2 | D 0/2 | D 0/2 | 0.00 |
| Dron | 2 | V 2/2 | D 0/2 | D 0/2 | 0.40 |
| Torreta | 1 | V 1/1 | D 0/1 | D 0/1 | 0.67 |
| Caminante | 1 | V 1/1 | D 0/1 | D 0/1 | 1.70 |
| Alguacil | 6 | V 6/6 | V 6/6 | V 6/6 | 5.66 |
| Asalto | 2 | V 2/2 | V 2/2 | V 2/2 | 7.28 |
| Ametrallador | 1 | V 1/1 | V 1/1 | V 1/1 | 8.49 |

## Detecci├│n de unidades dominantes o dudosas (duelo + igual presupuesto)

| Unidad | Veredicto | Gana 3 oleadas | Da├▒o/coste en duelo | DPS/coste te├│rico | vs mediana | Detalle |
|---|---|---:|---:|---:|---:|---|
| Milicia | normal | 2/3 | 0.39 | 0.200 | 0.56 | duelo: 0.39 da├▒o/recurso (mediana 0.70, x0.56); gana 2/3 a igual presupuesto; da├▒o/coste en nido 1.69 |
| Lancero | normal | 1/3 | 0.51 | 0.143 | 0.72 | duelo: 0.51 da├▒o/recurso (mediana 0.70, x0.72); gana 1/3 a igual presupuesto; da├▒o/coste en nido 0.60 |
| Arquero | normal | 2/3 | 1.28 | 0.095 | 1.84 | duelo: 1.28 da├▒o/recurso (mediana 0.70, x1.84); gana 2/3 a igual presupuesto; da├▒o/coste en nido 2.55 |
| Antidisturbios | in├║til/dudosa | 0/3 | 0.20 | 0.053 | 0.28 | duelo: 0.20 da├▒o/recurso (mediana 0.70, x0.28); gana 0/3 a igual presupuesto; da├▒o/coste en nido 0.20 |
| Fusilero | dominante | 3/3 | 2.00 | 0.818 | 2.86 | duelo: 2.00 da├▒o/recurso (mediana 0.70, x2.86); gana 3/3 a igual presupuesto; da├▒o/coste en nido 5.09 |
| Escopetero | dominante | 3/3 | 2.40 | 0.507 | 3.43 | duelo: 2.40 da├▒o/recurso (mediana 0.70, x3.43); gana 3/3 a igual presupuesto; da├▒o/coste en nido 5.09 |
| Francotirador | normal | 2/3 | 1.14 | 0.257 | 1.64 | duelo: 1.14 da├▒o/recurso (mediana 0.70, x1.64); gana 2/3 a igual presupuesto; da├▒o/coste en nido 1.93 |
| Granadero | dominante | 3/3 | 1.26 | 0.211 | 1.81 | duelo: 1.26 da├▒o/recurso (mediana 0.70, x1.81); gana 3/3 a igual presupuesto; da├▒o/coste en nido 5.36 |
| Lanzallamas | dominante | 3/3 | 0.92 | 0.092 | 1.32 | duelo: 0.92 da├▒o/recurso (mediana 0.70, x1.32); gana 3/3 a igual presupuesto; da├▒o/coste en nido 5.88 |
| M├®dico | apoyo | 0/3 | 0.00 | 0.000 | 0.00 | sin da├▒o directo; se valora en composici├│n (cura 4) |
| Electro | normal | 1/3 | 0.49 | 0.019 | 0.70 | duelo: 0.49 da├▒o/recurso (mediana 0.70, x0.70); gana 1/3 a igual presupuesto; da├▒o/coste en nido 1.00 |
| Coloso | normal | 1/3 | 0.21 | 0.012 | 0.30 | duelo: 0.21 da├▒o/recurso (mediana 0.70, x0.30); gana 1/3 a igual presupuesto; da├▒o/coste en nido 0.31 |
| Explorador | normal | 2/3 | 1.26 | 0.104 | 1.80 | duelo: 1.26 da├▒o/recurso (mediana 0.70, x1.80); gana 2/3 a igual presupuesto; da├▒o/coste en nido 2.04 |
| Tambor | apoyo | 0/3 | 0.00 | 0.000 | 0.00 | sin da├▒o directo; se valora en composici├│n (+3 da├▒o / velocidad) |
| Cohetero | normal | 1/3 | 0.71 | 0.024 | 1.01 | duelo: 0.71 da├▒o/recurso (mediana 0.70, x1.01); gana 1/3 a igual presupuesto; da├▒o/coste en nido 3.43 |
| Mortero | normal | 1/3 | 0.52 | 0.012 | 0.75 | duelo: 0.52 da├▒o/recurso (mediana 0.70, x0.75); gana 1/3 a igual presupuesto; da├▒o/coste en nido 3.21 |
| Criog├®nico | normal | 0/3 | 0.75 | 0.031 | 1.07 | duelo: 0.75 da├▒o/recurso (mediana 0.70, x1.07); gana 0/3 a igual presupuesto; da├▒o/coste en nido 0.55 |
| Qu├¡mico | in├║til/dudosa | 0/3 | 0.70 | 0.011 | 1.00 | duelo: 0.70 da├▒o/recurso (mediana 0.70, x1.00); gana 0/3 a igual presupuesto; da├▒o/coste en nido 0.56 |
| Ca├▒├│n Gauss | dominante | 3/3 | 0.33 | 0.021 | 0.47 | duelo: 0.33 da├▒o/recurso (mediana 0.70, x0.47); gana 3/3 a igual presupuesto; da├▒o/coste en nido 4.19 |
| Sabueso | normal | 1/3 | 0.28 | 0.204 | 0.40 | duelo: 0.28 da├▒o/recurso (mediana 0.70, x0.40); gana 1/3 a igual presupuesto; da├▒o/coste en nido 0.75 |
| Perro bomba | normal | 1/3 | 1.50 | 0.000 | 2.15 | duelo: 1.50 da├▒o/recurso (mediana 0.70, x2.15); gana 1/3 a igual presupuesto; da├▒o/coste en nido 1.23 |
| Ingeniero | apoyo | 0/3 | 0.00 | 0.000 | 0.00 | sin da├▒o directo; se valora en composici├│n (repara 8) |
| Dron | normal | 1/3 | 0.54 | 0.032 | 0.77 | duelo: 0.54 da├▒o/recurso (mediana 0.70, x0.77); gana 1/3 a igual presupuesto; da├▒o/coste en nido 0.40 |
| Torreta | normal | 1/3 | 0.55 | 0.052 | 0.78 | duelo: 0.55 da├▒o/recurso (mediana 0.70, x0.78); gana 1/3 a igual presupuesto; da├▒o/coste en nido 0.67 |
| Caminante | normal | 1/3 | 0.29 | 0.010 | 0.42 | duelo: 0.29 da├▒o/recurso (mediana 0.70, x0.42); gana 1/3 a igual presupuesto; da├▒o/coste en nido 1.70 |
| Alguacil | dominante | 3/3 | 2.67 | 0.273 | 3.82 | duelo: 2.67 da├▒o/recurso (mediana 0.70, x3.82); gana 3/3 a igual presupuesto; da├▒o/coste en nido 5.66 |
| Asalto | dominante | 3/3 | 1.14 | 0.457 | 1.64 | duelo: 1.14 da├▒o/recurso (mediana 0.70, x1.64); gana 3/3 a igual presupuesto; da├▒o/coste en nido 7.28 |
| Ametrallador | dominante | 3/3 | 0.67 | 0.231 | 0.95 | duelo: 0.67 da├▒o/recurso (mediana 0.70, x0.95); gana 3/3 a igual presupuesto; da├▒o/coste en nido 8.49 |

## Armas autom├íticas de Defenses.java (referencia)

| Emplazamiento | Coste | Plazas | Alcance | DPS 1 objetivo | Nota |
|---|---:|---:|---:|---:|---|
| Ballesta (nivel 1) | 140 | 3 | 32 | 10.00 | FronteraDots.fight: 10 da├▒o/s por nivel; no gasta munici├│n |
| Nido de ametralladoras (nivel 1) | 240 | 3 | 40 | 12.00 | 10 ticks por r├ífaga de 6 (radio 1,8), sin munici├│n |
| Vag├│n ametrallador (nivel 1) | 120 | 0 | 40 | 12.00 | Igual que el nido; requiere tren |
| Silo de misiles (nivel 1) | 750 | 0 | 48 | 1.00 | 45 de da├▒o en radio 9 cada 45 s (nivel 3: cada 25 s), 10 hierro + 10 carb├│n por misil |
| Dirigibles (nivel 1) | 700 | 0 | 32 | 2.50 | 3 bombas de 25 en radio 5 cada 30 s (potencial 75 por salida), 4 hierro + 8 carb├│n |
| Aguja Tesla (nivel 1) | 900 | 0 | 48 | 8.00 | 16 de da├▒o por objetivo cada 2 s; hasta 5 saltos (potencial 40/s), radio 40+8┬Ànivel |

---

# Ajustes de balance aplicados en T13 (2026-12-30)

Se parte del informe de T8 anterior (línea base, sin cambios de balance). Se modificaron **3 valores** en
`UnitKind.java`; `CombatSim.java` no se tocó. Pruebas nuevas/actualizadas en `CombatSimTest` (14 pruebas en esa
clase; 76 en total). Todo sigue siendo una hipótesis de simulación pendiente de prueba humana en cliente.

| Unidad | Valor cambiado | Antes (T8) | Después (T13) |
|---|---|---|---|
| Alguacil | Coste: comida 10 → 45 (coste total 45 → 80; madera 20 y piedra 15 no cambian) | Coste 45, mantenimiento 2, 0,273 DPS/coste; 6 unidades con 300; ganaba 3/3 (temprana, ruido y nido); veredicto **dominante**; daño/coste en duelo 2,67 | Coste 80, mantenimiento 2 (sin cambio), 0,154 DPS/coste; 3 unidades con 300; gana 2/3 (pierde el nido); veredicto **normal**; daño/coste en duelo 1,50 |
| Antidisturbios | Vida 40 → 60 | 40 de vida; 0/3 a igual presupuesto (0/5 en la oleada temprana); veredicto **inútil/dudosa**; daño/coste en duelo 0,20 | 60 de vida; 1/3 a igual presupuesto (gana la temprana con 3/5 supervivientes; pierde ruido y nido); veredicto **normal**; daño/coste en duelo 0,20 y DPS/coste 0,053 |
| Químico | Daño 4 → 12 (cooldown 45 ticks sin cambio) | 4 de daño, 1,78 DPS, 0,011 DPS/coste; 0/3 a igual presupuesto; veredicto **inútil/dudosa** | 12 de daño, 5,33 DPS, 0,033 DPS/coste; gana el duelo 6/6 en 14,9 s; 1/3 a igual presupuesto; veredicto **normal**; daño/coste en nido 1,25 |

## Efecto en el informe de dominancia

- Desaparecen los dos veredictos **inútil/dudosa** activos (Antidisturbios y Químico); no queda ninguno entre las
  unidades no retiradas.
- El Alguacil deja de ser **dominante**; la guardia inicial TACZ pasa de 150 a 185 de valor de recursos, pero
  mantiene 8 de mantenimiento diario y sigue ganando la oleada temprana 4/4 en 17 s (es gratis al fundar y sus
  estadísticas de combate no cambian).
- Quedan **7 unidades marcadas como dominantes** por la heurística de `CombatSim` (Fusilero 0,818 DPS/coste,
  Escopetero 0,507, Granadero, Lanzallamas, Asalto 0,457, Ametrallador y Cañón Gauss). No se corrigieron por el
  tope de 3 valores de esta tarea: su dominancia viene de las armas TACZ automáticas, del daño en área sin
  munición y de los topes de área del modelo 1D, no de un coste tan bajo como el del Alguacil. Antes de más
  recortes hay que probarlos en partida: el modelo no mide retroceso/dispersión, recarga interrumpida, línea de
  visión, munición de reserva ni retirada. Tampoco modela la podredumbre del Químico, así que su mejora en
  partida puede ser mayor que la simulada.

## Pendiente de prueba humana

- Sensación real del Alguacil a 80 de recursos (¿sigue valiendo la pena frente a Escopetero/Fusilero?).
- Antidisturbios con 60 de vida y escudo en mano: aguante real en primera línea.
- Químico con 12 de daño y podredumbre: daño en área real y utilidad contra grupos.
- Equilibrio global de las 7 unidades aún marcadas como dominantes y de las composiciones con TACZ.
