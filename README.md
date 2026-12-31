# RTS Colony (prototipo, NeoForge 1.21.1)

**Estado: compila y pasan 81 pruebas automáticas (v62); sigue sin probarse en un cliente Minecraft.**

## Compilar
- En PC: con JDK 21, `.\gradlew.bat build` (el wrapper usa Gradle 8.10.2). El jar queda en `build/libs/rtscolony-0.1.0.jar`.
- Probar en juego: copia los mods opcionales a `run/mods` y ejecuta `.\gradlew.bat runClient`.
- En GitHub: sube esta carpeta a un repositorio; la pestaña Actions genera el `.jar`.
- Automatización y presupuesto: `py -3 tools/autonomia.py estado`; ver `docs/AUTONOMO_ESTADO.md` y `AGENTS.md`.

## v53: DeepSeek + ElevenLabs, primera build verde y automatización
- **Primera compilación verde:** la v52 fallaba en `SoldierEntity` porque `TaczGun.ready` esperaba tres argumentos;
  se corrigió la llamada de la rama de pasajero de vehículo.
- **Pruebas:** 23 tests JUnit (economía, investigaciones, cuadrillas, planos, cliente de chat y voz ElevenLabs
  con servidor HTTP falso). `.\gradlew.bat build` los ejecuta.
- **DeepSeek en juego:** `rtscolony-ia.properties` acepta `url=https://api.deepseek.com` y `modelo=deepseek-chat`;
  errores 402/429 con mensajes claros. Los archivos antiguos de Groq/Gemini siguen valiendo.
- **ElevenLabs en juego:** `voz_proveedor=elevenlabs|gemini` (si falta se deduce de `voz_url`), `voz_modelo`
  (por defecto `eleven_flash_v2_5`), `voz_mapa` para elegir IDs de voz. DeepSeek no transcribe micrófono:
  el dictado usa `oido_url`/`oido_clave` (Whisper compatible).
- **Voces off-line:** `tools/voces_elevenlabs.py` con manifiesto, caché por hash y tope de caracteres; genera
  `.ogg` en `assets/rtscolony/sounds/voice/` y los registra en `sounds.json` como `aviso.*`.
- **Automatización:** `tools/autonomia.py` consulta saldos, invoca al agente, compila, cuenta tests, copia el jar
  a la carpeta de mods y registra la iteración. Cola en `docs/AUTONOMO_COLA.json`; diseño en `docs/DISENO_JUEGO.md`.
- **Pendiente:** probar en juego, simuladores de balance y pulido visual/audio.
- **Caché de voz (v54):** el audio de texto a voz se guarda en `config/rtscolony-voz-cache/` por
  proveedor+modelo+voz+texto (PCM 48 kHz); si la frase ya está en caché no se gasta crédito ni hace falta clave
  ni red. Si no hay clave, créditos o conexión, la respuesta queda como texto y se avisa, sin bloquear la charla.
- **Voces épicas off-line (v55):** `tools/voces_elevenlabs.py` genera los 4 avisos del manifiesto en
  `assets/rtscolony/sounds/voice/` (`aviso_horda_1`, `aviso_horda_2`, `aviso_victoria_1`, `aviso_derrota_1`) con
  caché por hash y los registra en `sounds.json` (`aviso.horda_1`, etc.). En juego `VozEpica`/`AvisosVoz` los
  reproducen sin gastar créditos ni red: horda detectada por Radar/Nidos/Ruido (como mucho uno por minuto), horda
  a menos de un minuto, horda exterminada (victoria) y Ayuntamiento infectado o destruido (derrota); cada uno
  muestra su frase como subtítulo. **Pendiente de prueba humana:** mezcla con música/sirenas, volumen y momento
  exacto de los avisos.
- **Simulador de economía (v56):** `EconomySim` usa solo `Economy.cycle/apply/settle` para medir retorno de
  productores, mantenimiento inicial y políticas de construcción (8 pruebas nuevas en `EconomySimTest`).
  Resultados e hipótesis en `docs/BALANCE_ECONOMIA.md`: los productores recuperan en menos de 1 día (muy por
  debajo del criterio de 3–15 días), sin vivienda extra la guardia deja la colonia en "broke" permanente
  (una tienda ya lo cubre) y Apartamentos + Banco + Mercado dominan el oro frente a Tiendas/Casas/productores.
  El Mercado nivel 2 es estrictamente peor que el nivel 1. **No se cambió el balance**; pendiente de decisión
  con prueba humana en cliente.
- **Simulador de combate (v57):** `CombatSim` (Java puro) simula composiciones contra oleadas representativas
  (temprana 12, ruido 32, nido 60, blindados 18, enjambre 60) con los datos de `UnitKind`, `Infected` y las
  armas TACZ 1.2.0 (daño, rpm, cargador, recarga y perforación reales); mide DPS sostenido, daño por recurso,
  vida media, curación y detecta unidades dominantes o dudosas (12 pruebas nuevas en `CombatSimTest`).
  Resultados e hipótesis en `docs/BALANCE_COMBATE.md`: la guardia inicial (3 arqueros + Alguacil) aguanta la
  oleada temprana en el modelo; Fusilero, Escopetero, Granadero, Lanzallamas, Alguacil, Asalto,
  Ametrallador y Cañón Gauss ganan las tres oleadas a igual presupuesto; Antidisturbios y Químico quedan
  como candidatos a revisar. **No se cambió el balance**; pendiente de T13 y de prueba humana en cliente.
- **Legibilidad de combate y avisos (v58):** auditoría en `docs/AUDITORIA_LEGIBILIDAD.md` (16 pruebas nuevas en
  `AvisosCombateTest`, `AvisosVozTest`, `RadioCombateTest` y `VozEpicaTest`). Los avisos de edificio ya no usan
  símbolos exóticos (`⚠`/`☣`), tienen fondos más opacos con contraste comprobado y la ayuda `[Espacio]` solo sale
  en la vista RTS (no en el mapa). Los subtítulos largos (avisos épicos y radio) se parten en varias líneas y se
  muestran también fuera de la vista RTS, sobre la barra rápida, con color por tipo (amenaza/victoria/derrota y radio
  en cian). Las partes de radio duran según su longitud y el francotirador ya no anuncia bajas que el impacto no
  garantiza. El aviso urgente `HORDA_2` (< 1 min) ya suena aunque `HORDA_1` haya sonado hace menos de un minuto, y
  los avisos se limpian al salir del mundo. **Pendiente de prueba humana:** legibilidad real sobre terreno claro,
  solapamientos a distintas escalas, mezcla de audio y la frase de `HORDA_1` ("sector norte") frente al rumbo real.

- **Pulido visual de la Frontera (v59):** cambios en `tools/estructuras.py`, `cuadricula.py`, `produccion.py`,
  `guerra.py` y `avanzado.py`, con los 437 NBT regenerados y los 24 alias sin generador conservados (461 plantillas
  válidas). Las ventanas pasan a ámbar (`orange_stained_glass_pane`) y las luces interiores a `shroomlight`, con
  acentos cian solo para laboratorio/radar/Tesla y rojo reservado a amenaza/infección. Siluetas nuevas: campanario
  de Escuela, cruz/helipuerto de Hospital, baliza de Comisaría, bandera de Cuartel, torre de mangueras de Bomberos,
  tanque de Apartamentos y respiraderos de Depósito. Las variantes `_inf` concentran humedad en zócalos, óxido,
  grietas, cubierta caída y luces `verdant_froglight`. En el mapa de la vista RTS, `MapaIconos` asigna marco de color
  por categoría, placa oscura, tamaño mínimo de 10 px, iconos distintos para tipos que compartían icono y etiquetas
  legibles para ruinas (4 pruebas en `MapaIconosTest` + 1 de plantillas en `RecursosVisualesTest`; 70 en total).
  Detalle en `docs/PULIDO_VISUAL.md`. **Pendiente de prueba humana:** capturas en juego de día/noche de ventanas
  ámbar, siluetas, ruinas e iconos a varias escalas.

- **Balance de economía aplicado (v60, T12):** a partir del informe de T7 (`docs/BALANCE_ECONOMIA.md`) se
  redujeron los rendimientos base por ciclo de los seis productores (Leñador 2 madera/ciclo con 60 árboles,
  Cantera 2 piedra, Granja 3 comida, Cazador 1, Pescador 2, Mina 1 de hierro/carbón/cobre; oro/diamante exigen
  vetas más ricas), Leñador y Pescador pasan a costar 70 madera y la Mina 60 oro/día de mantenimiento. Los
  niveles de producción rinden 100/200/300 % (antes 100/150/200 %) para que no pierdan rendimiento por el
  redondeo. El nivel de vivienda ya no multiplica la tasa por habitante (solo suma plazas) y el Mercado suma
  +25 % por nivel (tope +100 %), quitando la dominancia de las mejoras de nivel 2–3. Resultado simulado:
  todos los productores recuperan su inversión en 3–15 días (6 productores × 3 niveles) y la colonia inicial
  sigue sosteniéndose con una Tienda (0 días sin pagar; 66 oro en 3 días). 4 pruebas nuevas/actualizadas en
  `EconomySimTest` y `EconomyTest` (74 en total). **Pendiente de prueba humana:** ritmo de producción con
  leñador (1 madera cada 15 s), supervivencia inicial y peso de viviendas frente a Banco/Mercado con hordas y
  obras reales. El detalle antes/después está en `docs/BALANCE_ECONOMIA.md`.

- **Balance de combate aplicado (v61, T13):** a partir del informe de T8 (`docs/BALANCE_COMBATE.md`) se
  cambiaron solo 3 valores en `UnitKind.java`, sin tocar el simulador: el Alguacil pasa de 45 a 80 de coste
  (comida 10 → 45; su mantenimiento sigue en 2), el Antidisturbios de 40 a 60 de vida y el Químico de 4 a 12 de
  daño. Resultado simulado: el Alguacil deja de ser dominante (0,273 → 0,154 DPS/coste; gana 2/3 a igual
  presupuesto), el Antidisturbios y el Químico salen de «inútil/dudosa» (1/3 cada uno) y no queda ninguna unidad
  no retirada en ese veredicto; la guardia inicial TACZ cuesta 185 en vez de 150 pero mantiene 8 de
  mantenimiento y sigue ganando la oleada temprana 4/4. Quedan 7 unidades marcadas como dominantes por las armas
  TACZ automáticas y el área del modelo 1D, pendientes de prueba humana y de más ajustes. 2 pruebas nuevas y
  2 actualizadas en `CombatSimTest` (76 en total); detalle antes/después en `docs/BALANCE_COMBATE.md`.
  **Pendiente de prueba humana:** sensación del Alguacil a 80, aguante del Antidisturbios con escudo y daño real
  del Químico con podredumbre.

- **Escuela y Hospital con efecto real (v62, T14):** fórmulas puras en `Services.java` y 5 pruebas nuevas en
  `ServicesTest` (81 en total). La **Escuela** necesita 4 obreros y acelera la investigación un 20 % por nivel
  (máx. +60 % con nivel 3); el progreso se guarda en puntos de 1/100 s con migración automática del `studied`
  antiguo, así que las partidas viejas no pierden avance. El **Hospital** necesita 6 obreros y cada 5 s cura
  1 vida por nivel a las tropas vivas (no máquinas) a 24 bloques de su lote; además sigue curando civiles y
  entrenando médicos. El panel del edificio muestra el bono o la curación activa (y «Faltan obreros» si no
  los tiene); la ficha de construcción explica el efecto. **Pendiente de prueba humana:** ritmo real de
  investigación con Escuela, utilidad de la curación en combate y consumo de energía/obreros en partida.

## v52: ingeniería militar avanzada (sin compilar ni probar en juego)
| Investigación (requisito, nivel de lab) | Desbloquea | Efecto |
|---|---|---|
| Fortificaciones (Fusilería, 1) | Nido de ametralladoras | ráfaga cada 0,5 s, 40-56 bloques |
| Cohetería (Explosivos pesados, 2) | Silo de misiles | 48 a 325-475 bloques; 10 hierro y 10 carbón por misil |
| Trenes de guerra (Cohetería, 2) | Vagón ametrallador y lanzamisiles | disparan desde la vía |
| Dirigibles (Cohetería, 3) | Muelle de dirigibles | 3-5 bombas; 4 hierro y 8 carbón |
| Reactor de éter (Dirigibles, 3) | Aguja Tesla | rayos encadenados, 48-64 bloques |

Lógica en `Defenses.java`; plantillas en `tools/avanzado.py`.

## v51: aspecto y combate militar (sin compilar ni probar en juego)
- Uniformes nuevos (cascos, chalecos, radio, visión nocturna, ghillie, antidisturbios) desde `tools/modelos.py`.
- Las tropas con arma de fuego se agachan al apuntar quietas.
- Explosiones con bola de fuego, onda, humo y temblor; perdigones, estela de francotirador y casquillos.
- Partes por radio en texto durante el combate (sin audio grabado).

## v50: progresión militar, primera tanda (sin compilar ni probar en juego)
- Sin investigación: Milicia, Lancero, Arquero y Explorador.
- Laboratorio: Pólvora (Alguacil, Antidisturbios, Escopetero y Armería) -> Fusilería (Fusilero, Asalto) ->
  Armas de apoyo (Francotirador, Ametrallador) -> Granadas -> Explosivos pesados.
- Ya no se reclutan Berserker, Alabardero, Ballestero ni Cazadora; los que tengas siguen.
- El plano del Radar infestado entrega Pólvora. Quedan 4 casillas de investigación libres.

## v47: zona segura y guardia inicial (sin compilar ni probar en juego)
- En 120 bloques alrededor del Ayuntamiento no aparecen zombis de fuera. Los edificios infectados y los enfermos
  sí generan zombis. Para construir fuera de la zona no puede haber zombis a 24 bloques del lote. Al fundar, o al cargar una partida ya fundada, se limpia la zona. Las hordas llegan andando.
- Al fundar: 3 arqueros y 1 Alguacil (Milicia si no está TACZ), gratis; cuentan para plazas y mantenimiento.
- Menos ataques: horda por ruido como máximo cada 10 min; hordas lejanas a los 60 min y luego cada 45.
- Solo marchan a la ciudad solos los zombis a 24 bloques de un edificio (antes 96).

## v46: más mutantes (sin compilar ni probar en juego)
- Con Mutants and Zombies instalado, la probabilidad de mutante empieza en 20 % (antes 5 %) y llega al 60 %.
- Los zombis-punto ya guardados como zombi normal se vuelven a sortear una sola vez.
- En Frontera los mutantes solo salen por la colonia: la aparición natural del mod sigue desactivada.

## v45: edificio reparado que seguía recibiendo daño (sin compilar ni probar en juego)
- Los zombis-punto que entraban en un lote infectado quedaban dentro al repararlo y lo golpeaban sin parar. Ahora
  salen a la columna libre más cercana (`FronteraDots.expel`); también arregla partidas ya guardadas.

## v44: todos los zombis como puntos y puntos atacables (sin compilar ni probar en juego)
- También se vuelven puntos los zombis de ruinas, nidos, civiles transformados y mutantes; conservan nombre y
  atributos. Quedan como entidades los que lleva Hordes Overhaul (desde lejos se dibujan como punto rojo).
- Con tropas elegidas, clic (izq. o der.) sobre un punto para atacarlo: lo persiguen hasta matarlo, aunque pase a
  ser entidad. Las unidades lejanas marchan a donde estaba al dar la orden.
- Las tropas atrincheradas también disparan a los puntos.
- Código en `FronteraDots.java`, `SoldierEntity.orderHunt` y `RtsScreen.focusAt`.

## v41: iconos y relieve en el mapa (sin compilar ni probar en juego)
- Brújula en la vista 3D y en el mapa.
- Leñador: 4 veces más madera (1 por columna de tronco cada 30 s, máximo base 200).
- Más zombis en Frontera: zona segura de 150 a 90 bloques, más por chunk y nidos desde 200. Los chunks ya
  visitados se vuelven a llenar una vez.
- Icono sobre cada edificio con barra de vida (defensa + vida). Fondo verde = infectado.
  Murallas y puertas solo se marcan si están dañadas o infectadas.
- Relieve: sombreado de laderas, tono según la altura y curvas de nivel cada 8 bloques.
- Código en `RtsScreen.drawBuildingIcons` y `MapView.pixel`.

## v31: Radar (sin compilar ni probar en juego)
Pestaña **Defensa** -> **Radar**: 80 madera, 120 piedra, 20 hierro, 20 cobre; 4 obreros. No funciona con apagón.

| Nivel | Alcance (bloques) | Señales de civiles, de media cada |
|---|---|---|
| 1 | 400 | 8 min |
| 2 | 650 | 6 min |
| 3 | 900 | 4 min |

- **Civiles:** señales virtuales a 250 bloques o más del Ayuntamiento (la primera, al minuto). Envía una tropa o ve tú:
  a 24 bloques quedan rescatados y llegan solos tras un rato. La señal caduca a los 40 min.
- **Hordas:** muestra hasta 5, con rumbo, distancia y, si vienen a la ciudad, tiempo estimado. Avisa con cuerno.
  Ve las hordas virtuales de Hordes Overhaul y los grupos de 12 o más infectados en zonas cargadas.
- **Exploradores:** sin ellos no sabes cuántos son. Cada Explorador contratado investiga un contacto a la vez
  (según la distancia); uno a menos de 64 bloques lo identifica al instante. En las hordas virtuales la composición
  es la probable (~), porque el tipo se sortea al llegar.
- Los Exploradores (solo ellos) pueden viajar lejos por terreno aún sin generar.
- Clic en un contacto del panel abre el mapa sobre él.
- El radar también aparece como **ruina infestada** por el mundo; al purgarlo entrega el plano de Tiro con arco.
- Código en `Radar.java`, `RadarNet.java` y `compat/HordeRadar.java`.

## v32: asedio, ballesta y hordas lejanas (sin compilar ni probar)
- Ballesta: daño en área (radio 3 a 4 según nivel; 60 % a los de alrededor).
- Zombis: van al Ayuntamiento; golpean otro edificio solo si se interpone o quedan atascados (`Siege.java`).
- Frontera sale elegido al crear mundo (también en "Recrear" un mundo normal; cámbialo si no lo quieres).
  En servidor sigue haciendo falta `level-type=rtscolony\\:frontera`.
- Hordas lejanas (`Nests.java`): nacen al explorar, a 500+ bloques; una al azar ataca a los 40 min y luego
  cada 30 aprox. Se ven en el radar (nivel 2+ recomendado) y dan botín al exterminarlas.

## v30: tipo de mundo "Frontera" (sin compilar ni probar en juego)
Al crear el mundo elige **Tipo de mundo: Frontera (RTS Colony)**. En servidor: `level-type=rtscolony\:frontera`.
Solo sirve para mundos nuevos.

- Llanuras planas a la altura 63, separadas por acantilados, bosque cerrado y lagos con pasos de unos 20 a 35 bloques.
- Comarca inicial despejada en 0,0 con bosque, cantera, laguna, hierro y carbón.
- La espesura tiene demasiados troncos para "Limpiar terreno"; el bosque claro sí se limpia.
- Oro a partir de unos 500 bloques del origen y diamante a partir de 900.
- No genera aldeas, cuevas ni estructuras de Minecraft (tampoco fortalezas); no se combina con CityWorld.
- **Zombis:** no aparecen monstruos naturales. Cada chunk nuevo nace con zombis que no desaparecen ni arden al
  sol: ninguno a menos de 90 bloques de 0,0, más cuanto más lejos, nunca dentro del bosque, y con nidos grandes desde
  200. Con mutantszombies salen sus mutantes según el peligro. Los zombis muertos no vuelven.
- **Dormidos:** su IA está apagada salvo que haya un jugador, una unidad, un civil o un edificio a 2 chunks o
  menos. Si les disparan u oyen un disparo, despiertan 30 s aunque estén más lejos.
- **Ruido:** disparos fuertes (tus tropas y tú) y explosiones se acumulan por zona y se disipan solos. Arcos,
  ballestas y cuerpo a cuerpo no cuentan. A la mitad del umbral avisa; al llenarse, los dormidos a 192
  bloques y 25 a 75 refuerzos (más si repites) marchan hacia el ruido y hacia la ciudad. Luego esa zona
  descansa 2 minutos. Ajustes `ruidoUmbral` (1500) y `hordaRuidoMax` (200).
- `config/rtscolony-frontera.toml`: `densidadZombis` y `maxCargados` (600).
- Ajustes del mapa en `worldgen/FronteraField.java`; árboles y maleza en `worldgen/FronteraDecor.java`.

## Jugar (en un mundo Frontera o plano)
1. Pulsa **K** para la vista aérea.
2. Coloca el Ayuntamiento: fija el origen y la altura de la cuadrícula.
3. Elige Calle y arrastra. Las curvas y cruces se forman solas.
4. Coloca edificios en lotes que toquen una calle; la puerta mira hacia ella.
5. "Paso" sobre un tramo recto pone o quita el paso peatonal.
6. Con un Depósito terminado, "Depositar" convierte troncos, piedra, comida y oro del inventario.

Controles: WASD mueve, Q/E gira, rueda zoom, Esc sale.

## Límites actuales
Una colonia por mundo; solo Overworld. Los Civiles aún
llegan solos (falta el rescate). Escuela y Hospital ya tienen efecto (v62); falta probar su utilidad en partida.
No está automatizado con Create.

## Niveles, casas y decoración
"Mejorar", en el panel de un edificio terminado, lo sube hasta el nivel 3 (un piso más por nivel).
Cada casa nueva elige al azar uno de 4 estilos, que conserva al mejorar.

**Requiere Create, Create Deco, Refurbished Furniture y su librería Framework** (1.21.1). Para `gradle runClient`, copia sus `.jar` en `run/mods`.

## Estructuras
Módulo de 15x15. Se regeneran con `tools/cuadricula.py` (requiere Pillow) y después `produccion.py`,
`avanzado.py`, `guerra.py` y `mando.py`; `cuadricula.py` borra antes la carpeta de plantillas, así que hay que
conservar aparte los alias sin generador (`forja_*`, `lab_tesla_*`, `perrera_*`, `taller_*`). La paleta generada
usa ventanas y luces ámbar, con las variantes `_inf` en deterioro verde/óxido.

## Selección
Sin herramienta elegida (botón "Selec." o clic derecho), haz clic en un edificio para ver
su nivel, estado, defensa y vida, y para mejorarlo o repararlo desde el panel.

## Interfaz
Con tropas elegidas, R abre la rueda de órdenes (mantener, apuntar y soltar; o botón "Órdenes").
La formación por defecto, Táctica, ordena de delante a atrás: escudos, cuerpo a cuerpo, línea de fuego, distancia y apoyo.
Cada unidad lleva un recuadro: azul tanque, amarillo cuerpo a cuerpo, naranja línea de fuego, verde distancia, magenta apoyo.
La vista RTS y la pantalla de IA usan su propia escala (lienzo de al menos 640x360, sin pasar de la de Minecraft).
Se ajusta con los botones - y + de la barra o con esas teclas, y se guarda en `config/rtscolony-escala.txt`.
Los textos de las estructuras abandonadas salen solo al pasar el cursor. En el mapa, cada edificio lleva un marco
de color por categoría (o verde si está infectado) y las ruinas usan etiquetas sobre placa oscura para leerse
mejor.
Abajo hay pestañas (Ciudad, Servicios, Militar, Defensa, Energía, Guerra) con un botón de icono por edificio;
"Seleccionar" y "Depositar" quedan a los lados. Al pasar el cursor sale una ficha con los costos
(verde si alcanza, rojo si no) y el requisito. Candado = falta investigar. El Laboratorio muestra
la barra de progreso de la investigación en curso.

## IA: personalidades y planos (sin probar en juego)
1. Abre un mundo una vez: se crea `config/rtscolony-ia.properties` con la plantilla nueva (DeepSeek + ElevenLabs).
2. Para DeepSeek deja `url=https://api.deepseek.com` y `modelo=deepseek-chat`; pon la clave en `clave=`, en la
   variable `RTSCOLONY_IA_KEY` o en `DEEPSEEK_API_KEY`. No compartas el archivo.
3. Si ya tenías un archivo con Groq/Gemini, sigue funcionando tal cual; para pasarte a DeepSeek edita `url` y
   `modelo` a mano. Cualquier proveedor con formato OpenAI sirve cambiando `url` y `modelo`.

- **Civiles con personalidad propia:** cada uno nace con nombre, oficio (8, con modelo y ropa distintos),
  carácter, costumbre, historia y voz al azar. Míralo y pulsa **J** para escribirle.
- **Cargos:** con **J** puedes además nombrarlo Alcalde, Coronel, Ingeniero, Científico, Médico u Otro
  (máximo 6). Los aldeanos y tus tropas necesitan un cargo para hablar.
- Los modelos y texturas se regeneran con `tools/civiles.py` (requiere Pillow).

### Gestos (sin probar en juego)
Al contestar (escrito o por voz) los civiles gesticulan. La IA elige entre explicar, saludar, asentir, negar,
señalar, encogerse, pensar, celebrar, alarma y lamentar; con voz, el gesto dura lo que el audio. Los aldeanos
y las tropas no gesticulan. Poses en `Gesture.java`; vista previa con `tools/gestos.py`.

### Voz (sin probar en juego)
1. Instala **Simple Voice Chat** 2.6.0 o superior para 1.21.1 (en el servidor y en cada jugador) y configura
   tu micrófono con su tecla **V**. Con Hordes Overhaul esa tecla choca: cambia una de las dos en Controles.
2. Elige proveedor de voz en `config/rtscolony-ia.properties`:
   - **ElevenLabs:** `voz_proveedor=elevenlabs`, `voz_url=https://api.elevenlabs.io/v1`, `voz_modelo=eleven_flash_v2_5`
     (gasta menos créditos) o `eleven_multilingual_v2` (más calidad). Clave en `voz_clave=`, `RTSCOLONY_VOZ_KEY`
     o `ELEVENLABS_API_KEY`. Opcional: `voz_mapa=Charon=id,Orus=id,Kore=id,Aoede=id` para elegir voces de tu cuenta.
   - **Gemini (compatibilidad):** `voz_proveedor=gemini` (o déjalo vacío con `voz_url` de Google), `voz_url`,
     `voz_modelo` y `voz_clave=` como antes.
3. **Micrófono:** el dictado usa un proveedor Whisper compatible en `oido_url`/`oido_clave` (si están vacíos, usa
   la `url`/`clave` del chat, como antes). DeepSeek no transcribe audio: con DeepSeek como chat, deja el micrófono
   sin usar o configura un proveedor aparte; el chat escrito y la voz de respuesta funcionan igual.
4. Mira a un NPC a menos de 10 bloques y pulsa **H**. Habla; tras una pausa corta se envía y te contesta
   con voz desde su posición. **H** otra vez (o alejarte) termina.
- Tu micrófono solo se envía al proveedor de voz a texto mientras la conversación está abierta. El texto de las
  respuestas va a ElevenLabs (o Google) para generar la voz. Cada frase nueva hablada gasta créditos/saldo del
  jugador; el audio se guarda en `config/rtscolony-voz-cache/` por proveedor+modelo+voz+texto y las repeticiones
  salen de disco sin gastar créditos (incluso sin clave). Si no hay clave, créditos o red, la respuesta queda
  escrita y se avisa por chat; nunca se bloquea la conversación.
- **Voces off-line:** `py -3 tools/voces_elevenlabs.py --simular` muestra qué generaría; sin `--simular` y con
  `ELEVENLABS_API_KEY` crea los `.ogg` (requiere ffmpeg), con caché por hash y tope de 2 500 caracteres por ejecución.

### Obreros
Solo los civiles **libres** a menos de 45 bloques acuden a una obra (hasta 4 por lote 1x1, 6 en los grandes).
Los demás se quedan quietos; ya no pasean ni van a los edificios de producción. Se ajusta en `CrewPlan.java`.
Los vecinos de adorno de las calles no son civiles y siguen caminando.

- **Planos:** escribe "diseña una catedral gótica" o pulsa "Diseñar edificio"; elige lote 1x1 o 2x2.
  Luego **K** -> pestaña **Planos** -> clic en un lote junto a una calle. Se cobran madera y piedra según el tamaño.
- En multijugador la clave es la del servidor y todos comparten su límite gratuito.
- Otro proveedor con formato OpenAI: cambia `url` y `modelo`.

## Música (sin probar en juego)
Con la ciudad fundada suenan en orden aleatorio cuatro temas (`assets/rtscolony/sounds/music/`), con unos
segundos de silencio entre ellos, en lugar de la música de Minecraft. Volumen: Opciones → Música y sonidos →
Música. Para cambiar un tema, reemplaza su `.ogg` (Vorbis).

## Efectos de combate (sin probar en juego)
Golpes con destello y esporas, virote visible en la ballesta, fogonazo y trazadora en disparos de tus tropas,
escombros y onda al golpear edificios, ondas al infectarse o derrumbarse, temblor de cámara cercano y marca
en el suelo al dar órdenes. Sin sangre. Se apagan con la tecla "Encender/apagar efectos de combate"
(sin asignar por defecto; ponla en Controles). Ajustes en `client/CombatRender.java`.

## Hordas (Hordes Overhaul 1.34.0, sin probar en juego)
Pon en `mods` **hordes_overhaul** y **atlaslib** junto a RTS Colony (NeoForge 21.1.230 o superior).
- Las hordas toman la ciudad como colonia, marchan hacia ella y golpean sus edificios.
- El daño gasta defensa y vida; con defensa en cero el edificio se infecta. Se repara desde la vista RTS.
- Los bloques de los edificios no se rompen uno a uno.
- La tecla de vista RTS de Hordes Overhaul (V) abre la de la ciudad; su menú de muros por inventario no se usa.
- Hordes Overhaul es GPL-3.0: si publicas RTS Colony junto a él o enlazado a él, revisa esa licencia.

## Limpiar terreno y civiles obreros
- **K** -> Ciudad -> **Limpiar terreno**: clic en un módulo o arrastra un rectángulo (hasta 36). Antes de
  fundar la ciudad limpia un módulo por clic. Derriba todo lo que haya sobre el suelo, las construcciones **sin límite de altura**
  (edificios, carreteras elevadas), de arriba abajo en tramos de 5 capas con explosiones de adorno que
  no dañan lo de alrededor, y rellena los huecos a ras. Da madera (troncos, tablas), piedra (1 por cada 4),
  comida (hojas, cultivos) y el mineral de las menas que sobresalgan. No toca el suelo ni los lotes ocupados.
  Los cofres, barriles, muebles y máquinas (también los tuyos o de otros mods) se rompen y **sueltan su
  contenido al suelo**: vacíalos antes si te importa. **No se puede deshacer.**
- Rechaza el módulo si el terreno natural sube más de 6 bloques sobre el suelo (solo cuenta el macizo, de
  3x3 o más y continuo desde abajo), o si hay más de 14 columnas de tronco (bosque muy denso).
  Se ajusta en `ClearRules.java`.
- Pasto, flores, hojas y parecidos no cuentan como obstáculo, ni al limpiar ni al construir.
- Los civiles libres y cercanos acuden con herramientas a obras, mejoras, reparaciones, limpiezas, calles y
  postes (ver "Obreros"). Es solo apariencia. Aparecen cuando hay viviendas.

## Economía y producción (estilo They Are Billions; sin probar en juego)
Cada **30 s** se producen recursos; el oro de impuestos y gastos se cobra **una vez al día** de Minecraft. Los productores (pestaña **Producción**) explotan los módulos que los
rodean (1 módulo; 2 al nivel 3) y pueden ir sin calle. Un módulo solo lo explota un edificio de cada
tipo. Al colocarlos se ve el área (amarillo) y cuánto rendirían.

| Edificio | Produce | Depende de | Obreros |
|---|---|---|---|
| Leñador | madera: 1 por tronco cercano (máx. 200) | árboles cercanos; sin árboles, nada | 4 |
| Cantera | piedra (2 a 50) | roca y adoquín | 4 |
| Mina | hierro, carbón, cobre, oro, diamante | menas en superficie (afloramientos de Hordes Overhaul) | 6 |
| Granja (2x2) | comida (5 a 50) | tierra libre | 8 |
| Cazador | comida | bosque | 2 |
| Pescador | comida | agua | 3 |

- **Obreros:** salen de la población, que crece 1 cada 5 s hasta llenar las viviendas. Cobran primero los
  edificios más antiguos. Como mucho se ven 24 civiles; los libres van a las obras y el resto "trabaja".
- **Impuestos (al día):** por habitante: Ayuntamiento y Tienda 15, Casa 30, Apartamentos 40, por x1 / x1.5 / x2
  según el nivel. Mercado +25% (máx. 100%), Banco +150 por nivel.
- **Gastos (al día, por nivel):** todos los edificios salvo residencias y Ayuntamiento, de 2 (muralla) a 80
  (Hospital, Fundición); la lista está en `Economy.upkeep`. Calles y postes no gastan. Si no alcanza, el oro
  queda en 0 y la producción baja a la mitad hasta el siguiente cobro. El oro no tiene tope de almacén.
- **Mejoras:** nivel 2 = x1.5 (requiere Carpintería); nivel 3 = x2 y más alcance (requiere Cantería).
  Carpintería +20% madera y comida, Cantería +20% piedra, Fundición +30% minas.
- **Almacén:** 1000 por recurso, +1000 por nivel de Depósito.
- **Energía:** Molino (+30 FE/t por nivel) y Carbonera (+200 FE/t, quema carbón).
- **Defensa:** la Ballesta dispara sola a los enemigos cercanos.

Los números están en `Economy.java`. Las estructuras nuevas se regeneran con
`tools/produccion.py`; ejecútalo después de `cuadricula.py`, porque este borra la carpeta.

## Trenes (Create; sin probar)
Pestaña **Trenes**. **Vía**: arrastra; coloca rectas y cruces de Create sobre balasto con farolas. En las
esquinas deja el balasto libre: une los extremos con la vía de Create. **Estación**: andén techado sobre un
tramo recto; el bloque de estación de Create lo pones tú. **Túnel**: corre 8 bloques bajo la ciudad y pasa
bajo murallas y edificios. **Boca**: clic en el extremo de un túnel (o el lote que sigue) para
subir a la superficie con arco de entrada. **T.monte**: arrastra para perforar una montaña a ras de la
ciudad, con la vía incluida. Con las herramientas de túnel se activa la vista de rayos X.

**Depósitos remotos:** un Depósito sin calles hasta el Ayuntamiento (puede ir sin calle; necesita
electricidad) guarda lo que producen los edificios a 4 módulos o menos. El tren lleva su carga a un
depósito conectado. Las dos zonas deben estar cargadas.

**Muelle de carga** (`rtscolony:muelle`: barril rodeado de 4 lingotes de hierro, o pestaña creativa de
bloques funcionales). Sirve al depósito de su lote o, fuera de los lotes, al que esté a 15 bloques o menos,
así que se puede poner junto a la vía. Montaje con tolvas (chute), sin energía:

| | Cargar (depósito remoto) | Descargar (depósito conectado) |
|---|---|---|
| Arriba | Muelle | Interfaz de almacenamiento portátil |
| Medio | Tolva | Tolva |
| Abajo | Interfaz de almacenamiento portátil | Muelle |

La interfaz fija mira hacia la vía, a la altura de la interfaz del vagón y con 1 o 2 bloques de hueco. Al seleccionar un depósito remoto en la vista RTS eliges
qué recurso sale y cuánto (64, 256, 512, 1000 o sin límite); "Reiniciar" repite el envío.

## Ciudad abandonada (CityWorld 8.1.0, opcional; sin compilar ni probar en juego)
Con **cityworld** instalado, la vista RTS (3D y mapa) marca cada edificio con un recuadro y un icono según su
tipo. El estado solo se conoce cuando una tropa pasa a 32 bloques (o vas a pie): gris sin explorar o vacío,
celeste con sobrevivientes, rojo infestado.

- **Sobrevivientes:** acerca una tropa. Salen de 2 a 5 civiles que caminan al Ayuntamiento y pueden morir en el
  camino. Cada uno que llega suma 1 a la población y amplía el cupo en 1.
- **Infestado:** selecciona tropas y haz clic derecho sobre el edificio o su icono; muestra una barra de vida.
  Las tropas lo atacan con sus propias armas (hay un punto atacable en el borde de cada lado) y las que estén
  cerca también lo toman como enemigo. Al recibir daño suelta oleadas de zombis. Al caer se derrumba y da botín.
- **Distancia al Ayuntamiento:** el peligro sube de 0% (a 64 bloques o menos) a 100% (a 704). Al máximo el botín
  se triplica, hay 2.5 veces más sobrevivientes, las oleadas pasan de 2 a 6 zombis (de 16 a 40 vivos) y la
  probabilidad de mutante va del 20% al 60%.
- **mutantszombies** (opcional): Crawler y Mutant Zombie salen desde cerca; Spitter, Blister y Split Head
  desde 25% de peligro; Rotten Mutant desde 45%; Zombie Brute desde 65%. El Mutant Brute no sale.
- Un clic de orden sobre un edificio manda la tropa a la calle de al lado.
- No se puede usar "Limpiar terreno" sobre un edificio infestado o con sobrevivientes.
- Cada edificio es un chunk (16x16): los grandes, como un centro comercial, se marcan por partes.
- Se detectan hasta 8 chunks alrededor del jugador. Proporciones y vida en `Ruins.java`; botín en `RuinKind.java`.

## Demoler
**K** -> Ciudad -> **Demoler** (o el botón del panel de un edificio). Pide dos clics. El edificio cae por
tramos con explosiones que solo son de adorno: no dañan lo de alrededor. Sirve para edificios (también el
Ayuntamiento, que luego se puede volver a construir), murallas, puertas, postes, calles, estaciones y vías
de superficie. No para túneles, bocas ni túneles de montaña. Devuelve el **40%** de lo gastado en la obra y sus
mejoras (no en reparaciones), hasta donde quepa en el almacén. Lo guardado en el muelle de un depósito remoto
se pierde.

## Comida
Solo se gasta al reclutar unidades y al construir o mejorar viviendas (Tienda 5, Casa 20, Apartamentos 50; al mejorar, por el nivel actual). La
población no la consume, y las investigaciones no la piden.

## Duración del día
El mod acorta el día a **10 minutos** reales (normal: 20). Se cambia en `config/rtscolony-common.toml`,
`minutosPorDia` (2 a 20). Respeta `doDaylightCycle`. Las hordas de Hordes Overhaul van por día de juego, así
que con días más cortos llegan antes en tiempo real. No lo combines con otro mod que cambie la duración del día.

## Vida, defensa e infección
Cada edificio terminado tiene un **ancla** (entidad `rtscolony:ancla`) frente al lote, con
barra de defensa (azul) y vida (roja). El daño gasta primero la defensa; al llegar a cero el
edificio se infecta, cambia de aspecto y deja de funcionar. "Reparar" lo restaura.

### Conectar la horda
- Los zombis (y subclases) a 24 bloques atacan el ancla solos.
- Otros mobs: añade su id en `data/rtscolony/tags/entity_type/horda.json`.
- Por código: `Colony.get(overworld).damage(level, pos, cantidad)`, `isInfected(pos)` y el
  evento `StructureInfectedEvent`.

## Murallas
"Muralla" y arrastrar: esquinas, cruces y torretas se forman solas. "Puerta" sobre un tramo
recto, o trazar la muralla sobre una calle recta, crea una puerta que se abre y cierra desde
su panel. Se mejoran y reparan tramo a tramo; los zombis que empujan contra ellas las dañan.

## Electricidad
Los edificios solo se construyen dentro de la zona energizada (celeste en la vista RTS); los postes van en
cualquier sitio y se activan cuando el cable los alcanza desde la red. El Ayuntamiento da la
primera zona y 40 FE/t gratis. Postes: madera (alcance 3, cubre 1), concreto (alcance 4,
cubre 2). Ambos pueden ir sobre una calle, en la acera. La torre de alta tensión (alcance 8, cubre 4: un área de 9x9 módulos) necesita un módulo libre. Las distancias son módulos.

La **Planta** recibe FE por su bloque `rtscolony:acometida`, al frente del lote. Create no genera
FE por sí solo: hace falta un mod como Create Crafts & Additions u otro generador de FE.

## Tropas y mapa (sin probar)
Requiere además **Hundred Years Warfare 0.8.1r-fix1** y **TACZ** (sin HYW no se recluta; el resto del mod funciona).

- **Investiga** desde el panel del **Laboratorio**. Cada investigación desbloquea una unidad.
- **Cuartel** (sin armas de fuego): Milicia (libre), Lancero, Arquero, Ballestero, Escudero.
- Cada unidad con arma de fuego tiene su edificio, que solo se puede construir tras investigarlo:

| Edificio | Unidad | Investigación | Requiere antes |
|---|---|---|---|
| Fusilería (2x2) | Fusilero | Fusiles | Ballestas |
| Armería (1x1) | Escopetero | Escopetas | Fusiles |
| Tiradores (1x1) | Francotirador | Precisión | Fusiles |

La Policía y la Torre ya no reclutan.
- TACZ solo hace falta para las unidades con armas de fuego.
- Arrastra (sin herramienta) para seleccionar tropas; clic derecho mueve, Ctrl ataca avanzando, Shift encadena.
- Aleja la rueda hasta el tope para pasar al **mapa**; acerca para volver.
- El mapa muestra lo explorado en la sesión. Las órdenes alcanzan tropas a unos 200 bloques y zonas cargadas.

## Manejo del ejército (sin compilar ni probar)
- **Selección:** clic elige una; doble clic, todas las de su tipo en pantalla; arrastrar, un grupo; Shift suma.
- **Grupos:** Ctrl+1..9 guarda, Shift+1..9 añade, 1..9 recupera (dos veces centra la cámara).
- **Órdenes:** clic derecho mueve, Ctrl avanza atacando, Shift encadena. **X** detener, **Z** mantener posición,
  **P** patrullar, **C** atacar avanzando (clic en el destino), **Supr** dos veces licencia.
- **En reposo** cada tropa defiende su puesto (persigue hasta 12 bloques y vuelve). Médico e Ingeniero buscan heridos.
- **Reclutamiento:** cola de hasta 5 por edificio (clic en un icono para cancelar, con devolución). Con el edificio
  elegido, clic derecho en el suelo fija el punto de reunión.
- **Límite:** 12 plazas + 8 por nivel de edificio militar (máx. 120). Cada plaza ocupa un habitante. Hay
  mantenimiento diario en oro.
- **Voces:** frases propias con un personaje por tipo, al estilo de They Are Billions. Se regeneran con
  `tools/voces.py` (ejecútalo después de `sonidos.py`, que reescribe `sounds.json`). Voces Piper:
  es_MX-ald (Unlicense), es_ES-davefx (CC0) y es_ES-sharvard (CC BY 3.0, hay que citarlo al publicar).

## Superb Warfare (opcional; sin compilar ni probar en juego)
Pon **superbwarfare** y sus dependencias en `mods`. Sin él, la pestaña **Guerra** no aparece y el resto
del mod funciona igual.

**Orden de juego:** Laboratorio -> **Lab. guerra** (2x2) -> investigar -> construir el edificio -> fabricar.
Selecciona el edificio en la vista RTS para ver su lista. Los vehículos tardan un tiempo y aparecen en la
plataforma; los suministros van directo a tu inventario. Solo hay una investigación a la vez en toda la
ciudad (cuenta también la del Laboratorio normal).

| Edificio | Tamaño | Investigación para construirlo | Fabrica |
|---|---|---|---|
| Lab. guerra | 2x2 | (Laboratorio activo) | investigaciones |
| Arsenal | 1x1 | (Lab. guerra activo) | herramienta de reparación, cajas de munición, baterías |
| Garaje | 2x2 | Motorización | silla de ruedas, camionetas, camión |
| Blindados | 2x2 | Blindaje | LAV-150, LAV-25, BMP-2, Bradley, ZTZ-99A, T-90A, M1A2, YX-100, tanque prisma |
| Artillería | 2x2 | Artillería | mortero, TOW, Type-63, PLZ-05, Archer, cañones, Aniquilador |
| Antiaérea | 1x1 | Antiaérea | LAV-AD, H/PJ-11, torre láser, Wave-Force |
| Helipuerto | 2x2 | Rotores | dron, AH-6, Mi-28 |
| Aeropuerto | 3x3 | Aeronáutica | Tom F6F, Ju-87, A-10, J-16, KV-16, AC-130H, Kirov |
| Pista | 1x1 | Aeronáutica | (arrastrar) |
| Astillero | 1x1 | Náutica | bote, lancha rápida |

- **Laboratorio de guerra:** Rotores, Antiaérea, carros, artillería pesada y Aeronáutica piden nivel 2;
  Reactores, Aviación pesada y Energía dirigida, nivel 3.
- **Pista:** una recta que toque el lote del Aeropuerto: cada tramo mide 15 bloques. Mínimos: 10 tramos = 150 bloques (hélice),
  14 = 210 (reactores), 18 = 270 (AC-130) y 4 = 60 (Kirov, es un dirigible). Deja despejado lo que sigue a la pista.
  No necesita calle ni electricidad y la horda no la daña.
- **Astillero:** necesita agua abierta (5x5) a unos 20 bloques del centro del lote, a la altura del suelo o
  hasta 4 bloques por debajo. También necesita calle.
- **Recarga:** los vehículos aparcados en un lote de vehículos se recargan cada 5 s con la energía de la
  colonia (1 FE = 20 de vehículo) y solo mientras la reserva esté por encima de la mitad.
- **Obreros:** sin obreros la fabricación se detiene.
- Si la plataforma está ocupada, el pedido espera ("Esperando sitio libre"). Demoler devuelve el 40%,
  también del pedido pendiente.
- Las torres automáticas quedan a nombre de quien las encargó; hay que darles munición.

Precios, tiempos y niveles: `sbw/SwProduct.java`, `Research.java` y `Economy.java`. Estructuras:
`tools/guerra.py` (ejecútalo después de `cuadricula.py`, que borra la carpeta).

### Gasolinera
Con Superb Warfare, cada surtidor es una **estación de carga** real (1, 2 o 3 según el nivel). La ciudad le
pasa energía (1 FE de la red = 20 del surtidor, hasta 20 000 por nivel cada segundo) solo con la reserva por
encima de la mitad. El mod recarga solo los vehículos que aparques cerca (radio y capacidad: configuración de
Superb Warfare). Clic derecho en el surtidor para cargar una batería o ver su energía. Las gasolineras
construidas antes de este cambio hay que mejorarlas, o demolerlas y rehacerlas si ya son de nivel 3. Si se
infecta pierde los surtidores; vuelven al repararla. Al demoler no se recupera el bloque, solo lo que tenga dentro.

## Tropas propias (sin compilar ni probar)
Ya no usa Hundred Years Warfare. TACZ es opcional (fusilero, escopetero y francotirador). Los disparos y explosiones
atraen enemigos cercanos. Las unidades están en `UnitKind.java`.
Hay 32 unidades. Modelos y texturas: `tools/modelos.py` (vista previa en `tools/vista_tropas.png`).
Pendiente: moverse en chunks sin cargar. El Lab. Tesla y la Forja usan de momento las estructuras del
laboratorio y de blindados.

## Alcalde y comandante (sin probar en juego)
Son únicos, no cuentan como población y no se pueden dañar. Aparecen solos a los pocos segundos.
- **Alcalde** (Ayuntamiento): conoce reservas, población, economía, electricidad, obras, daños,
  edificios parados e investigación.
- **Comandante** (edificio nuevo **Sala de mando**, pestaña Militar, 100 madera y 120 piedra): conoce murallas,
  puertas, puestos, tropas, infectados cercanos y los últimos eventos. Puedes pedirle que recuerde algo.
- **Órdenes** (para las tropas propias): "arqueros al norte", "todos conmigo", "ataquen al enemigo",
  "vuelvan al cuartel". El juego confirma cuántas tropas aceptaron. Solo alcanza tropas cargadas. Si ya tenías otras tropas seleccionadas, podrían moverse también.
- Con **J** frente a ellos, **Informe** muestra los datos del juego tal cual, sin IA ni clave. Hablando con
  ellos (J o H) la respuesta la redacta la IA a partir de esos mismos datos y puede equivocarse.
- Los eventos empiezan a registrarse con esta versión (se guardan los últimos 40).
- La estructura se regenera con `tools/mando.py DIR_NBT`, después de `cuadricula.py`.


## Infección y expediciones (sin compilar ni probar)
- **Purga:** un edificio infectado tiene biomasa. Lanzallamas y Químico cerca la queman; Criogénico frena el
  contagio a los edificios contiguos; con la biomasa a 0, Ingeniero + Médico juntos 20 s lo restauran con su
  nivel. "Reparar" sigue disponible, pero cuesta el triple mientras quede biomasa.
- **Caída:** si la vida llega a 0, sus habitantes y trabajadores salen como zombis (máx. 24 a la vez).
- **Paciente cero:** un civil herido incuba 2 minutos. El Hospital lo cura, el Refugio aísla y una Comisaría
  cercana contiene el caso; si no, hay brote e infecta el edificio donde esté.
- **Expediciones:** hasta 3 ruinas a 120-320 bloques, en zonas cargadas. Si no hay terreno llano a la altura de la
  ciudad, rellenan o recortan terreno natural (hasta 16 bloques) con un talud alrededor. Purgarlas da el edificio (dañado) y un plano; las cajas solo el plano.
- **IA sin órdenes:** las unidades de rango retroceden mientras disparan y las de área buscan el grupo de
  zombis más apretado. Con marcha, patrulla, blanco fijado o **Z** (posición) no lo hacen.

## Apuntado y disparo (sin compilar ni probar en juego)
Las tropas de rango encaran al enemigo antes del primer tiro (8 ticks, `AIM_TICKS` en `army/SoldierEntity.java`).
Arqueros, exploradoras y cazadoras se ponen de medio lado, tensan y sueltan; el ballestero patea hacia arriba y
baja el arma para recargar; las armas de fuego suben en posición de tiro y tienen retroceso según el arma.
Ajustes en `army/AttackAnimations.java` (poses) y `army/RangedPose.java` (tiempos y fuerza). Sustituye la pose de
apuntado de TACZ mientras la unidad apunta. Torreta y dron no cambian.

## Fuego automático y munición (sin compilar ni probar en juego)
- Fusilero, asalto y ametrallador disparan **sin pausa**, a la cadencia del arma en TACZ (pensado para hordas).
- Con arma de fuego, al caer un blanco pasan enseguida al siguiente.
- La reserva de munición es 5 veces la anterior (`UnitKind.java`).
- Salen con el arma cargada, recargan a medias cuando no hay combate y accionan el cerrojo tras cada tiro. La
  escopeta corta la recarga para disparar si ya tiene 2 cartuchos.
- Sin munición avisan y, si no tienen órdenes, vuelven a donde se reclutaron a por más.
- Si en combate pasan 12 s sin poder disparar teniendo balas, desenfundan de nuevo para destrabar el arma.

## Guarnición (sin probar en juego)
Con tropas elegidas, clic derecho sobre un edificio militar o de defensa terminado para atrincherarlas.
Salen con una orden de marcha o con X; Z las mantiene dentro. Dentro no reciben daño (lo recibe el
edificio) y, si cae, se infecta o se demuele, salen. Las máquinas y los perros no entran.

| Edificio | Plazas | Alcance extra |
|---|---|---|
| Torre | 4 | +16 |
| Tiradores | 4 | +14 |
| Ballesta, Antiaérea | 3 | +10 |
| Mando | 8 | +8 |
| Muralla | 3 | +8 |
| Cuartel | 10 | +6 |
| Policía, Fusilería | 8 | +6 |
| Armería, Arsenal | 6 | +6 |

Cada nivel suma 2 plazas y 2 de alcance. Las unidades de rango disparan a través de las construcciones del mod.

La puerta no admite guarnición: es un paso. Murallas, puertas y torres no tienen defensa ni se
infectan; al llegar su vida a 0 se derrumban y dejan el lote libre.

Torre: 800 de vida por nivel.

## Estructuras abandonadas
Con "Selec.", un clic sobre una ruina (o edificio de CityWorld) la elige y muestra su estado y vida.

## Combate (sin probar en juego)
- Clic derecho sobre un enemigo: las tropas elegidas van a por él (Mayús encadena).
- **V** cambia la postura: agresiva (persigue y se detiene a pelear), defensiva (dispara sin detener la marcha),
  alto el fuego (solo ataca lo que le ordenes).
- **F** cambia la formación: bloque, línea, columna o dispersa. El grupo marcha al paso de la más lenta.
- Desde el mapa se puede ordenar marchar a zonas sin cargar; las tropas mantienen cargado su terreno.

## Reparar ruinas
Purga una ruina del mod, selecciónala y pulsa "Reparar": pagas y pasa a la colonia.

## v28: combate, recuperación y control de unidades (sin compilar ni probar)
- **Combate:** clic (izq. o der.) sobre un enemigo para atacarlo, también en el mapa (puntos rojos). Formaciones
  nuevas Cuña y Círculo; **F** reordena al momento. Las tropas encaran al blanco mientras marchan.
- **Edificios abandonados:** si está infestado, púrgalo atacándolo; selecciónalo y pulsa **Reparar**. Da una parte
  de su botín cada 30 s (las viviendas amplían el cupo de población).
- **Controlar:** elige una sola unidad y pulsa **U** (o el botón). **U** otra vez para salir. Si mueres, la unidad cae.
  Funciona también con unidades virtuales. Ajustes en `army/Possession.java`.

## v29: ejército virtual (sin compilar ni probar)
Lejos de todo jugador, las unidades se simulan sin cargar chunks y solo sobre terreno ya generado: marchan,
patrullan, descubren edificios y asaltan los infestados de la ciudad (pueden morir). En el mapa salen como un
punto hueco. Cruzan agua y montañas en línea recta. Ajustes en `army/VirtualArmy.java`.

## Horda como puntos (solo mundos Frontera)
Los zombis lejos de la vista son puntos (`FronteraDots`): aparecen y se mueven alrededor de jugadores,
unidades (también virtuales) y edificios sin cargar chunks. Se vuelven entidades a menos de 80 bloques del
jugador o de la cámara RTS, si el chunk está cargado. Cantidad: `multiplicadorPuntos` (3 por defecto).

## Tripulaciones de vehículos (Superb Warfare 0.8.9.2; sin probar en juego)

- **B**: las tropas elegidas suben a los vehículos libres a menos de 64 bloques. Con todas montadas, **B** desembarca. Un clic de marcha justo sobre un vehículo también las sube.
- **N**: pasa de tu inventario a sus vehículos la munición que les sirva. Sin munición no disparan.
- Las órdenes de siempre (marchar, atacar, patrullar, X, Z) las cumple el vehículo. El asiento 0 conduce; cada tripulante maneja el arma de su asiento. Si hay un solo tripulante y el conductor no tiene arma, cambia de asiento para disparar.
- **Tierra y lancha**: rodeo de obstáculos cercanos, frenan si hay aliados delante y salen marcha atrás si se atascan. No buscan rutas largas: en laberintos o bases cerradas hay que guiarlos por tramos.
- **Helicóptero**: despega, guarda altura sobre el terreno, hace pasadas y aterriza al pedir el desembarco.
- **Avión**: despega recto, así que necesita pista despejada y apuntado hacia ella. Hace pasadas, bombardea y orbita. Al pedir desembarco planea hasta el suelo en línea recta: necesita terreno llano delante.
- **Artillería**: tiro parabólico hasta 160 bloques.
- **Torres automáticas** (HPJ-11, láser, Waveforce): no se tripulan; **B** cerca las activa a tu nombre.
- Sin tripulación: mortero, Type 63 y dron. El TOW y la camioneta TOW pueden necesitar que cargues tú el misil.
- Si haces clic derecho en un vehículo para subirte, Superb Warfare baja al soldado que conducía.
- Guarnición, posesión y ejército virtual: las tropas montadas no entran en edificios ni pasan a virtuales; no se puede poseer a un tripulante en vuelo.
- Un zombi que aún es un punto: el vehículo se acerca, y dispara cuando pasa a ser entidad.
- Las aeronaves que salen de la zona cargada se detienen hasta que vuelva a cargarse.

### Conductor e IA de conducción (sin probar en juego)

- **Conductor:** se entrena en el Garaje tras investigar Motores (20 madera, 10 piedra, 15 comida). Con **B** sube
  primero al volante de cada coche, carro o lancha; si otro soldado lo ocupa, se cambian. No suelta el volante
  para disparar y circula más rápido (con acelerón en rectas largas).
- **Rutas:** cualquier soldado al volante usa ahora búsqueda A* con el ancho del vehículo, frena antes de las
  curvas, maniobra marcha atrás en sitios estrechos y, si se atasca, busca otra ruta.


### Bosques y edificios como barrera (Frontera, sin probar en juego)

- No aparecen zombis en bosques (claros ni densos); solo vuelve a contar como terreno abierto lo ya talado.
  Los puntos comunes que ya estaban dentro desaparecen.
- La horda rodea bosques, agua, acantilados y edificios. Solo golpea para pasar si los edificios cierran
  todos los caminos.
