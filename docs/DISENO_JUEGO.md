# Diseño de RTS Colony — visión cerrada (v53)

Documento de dirección creativa y de sistema para RTS Colony (NeoForge 1.21.1). Toda tarea autónoma debe
respetarlo; si un cambio lo contradice, no se hace. Lo que aún no se ha comprobado en partida se marca como
**hipótesis** o **pendiente de prueba humana**.

## 1. Frase de diseño

> Defiende una colonia nacida entre las ruinas de la Frontera contra hordas infectadas, con soldados de
> equipo moderno y viejas máquinas de guerra recuperadas. Cada decisión de construcción y cada disparo
> cuentan; cuando llega la horda, la preparación se convierte en espectáculo.

## 2. Pilares

1. **Combate intenso y legible.** Mucho ruido, fogonazos, trazadoras, humo y temblor, pero el jugador siempre
   entiende qué le está disparando, a quién y qué unidad está ganando o perdiendo.
2. **Gestión con consecuencias.** La economía obliga a elegir entre crecer, defender o investigar. Nada es
   gratis: cada edificio cuesta trabajadores, mantenimiento diario y espacio; cada tropa come y cobra.
3. **Épica de preparación.** Los momentos grandes (primera horda contenida, ametralladora, tren blindado,
   dirigible, reactor Tesla) se ganan preparándose y se cobran con una avalancha que se ve y se oye venir.
4. **Mundo coherente.** Frontera es un lugar, no un conjunto de sistemas: ruinas de la ciudad anterior,
   asfalto roto, óxido, bosque que se come las calles, colonos con armas recuperadas.
5. **Sistemas honestos.** La simulación por puntos de zombis y la IA de las tropas deben ser baratas y
   predecibles; el rendimiento es parte del diseño, no una optimización posterior.

## 3. Mundo: la Frontera

- **Geografía:** llanuras planas a la altura 63 separadas por acantilados, bosque cerrado y lagos con pasos
  de 20–35 bloques. Comarca inicial despejada en 0,0 con bosque, cantera, laguna, hierro y carbón. La espesura
  no se limpia; el bosque claro sí. Oro a ~500 bloques del origen, diamante a ~900.
- **Peligro:** sin monstruos naturales; cada chunk nuevo nace con infectados que no arden ni desaparecen. Zona
  segura de 90 bloques alrededor del origen; más densidad y nidos grandes desde 200. El peligro crece con la
  distancia al ayuntamiento.
- **Lectura visual:** ruinas reconocibles (gasolineras, comercios, torres, aeropuertos), vegetación invadiendo
  el hormigón, luces ámbar en ventanas y farolas, rojo reservado para infección y amenaza. La vista RTS debe
  parecer un mapa de operaciones: relieve, iconos con vida/defensa, brújula y radar.
- **Paleta:** óxido (#8a4b2d), hormigón (#8b8d8a), asfalto (#3b3d40), verde oliva (#5c6248), amarillo de
  peligro (#d8a21b), ámbar de luz (#ffb454), rojo de amenaza (#b33a2e). Los acentos cian/azul solo para
  tecnología propia (Tesla, radar, interfaz).
- **Tono:** supervivencia dura con destellos de humor de trinchera; sin gore gratuito ni desesperanza nihilista.

## 4. Bucle de juego

1. **Explorar y reclamar:** radar, exploradores y ruinas dan recursos, planos y avisos de horda.
2. **Producir:** leñador, cantera, granja, coto, pesca y mina explotan el terreno de alrededor (radio 1–2
   módulos según nivel). La producción exige obreros y los edificios pagan mantenimiento diario en oro.
3. **Construir y fortificar:** calles, casas, murallas, puertas, torres, radar, energía y fábricas; la
   electricidad y el agua/gas amplían lo que la colonia puede sostener.
4. **Investigar y reclutar:** el Laboratorio abre la línea de pólvora y armas modernas; el Laboratorio de
   guerra abre vehículos, aviación, artillería y energía dirigida. Cada unidad nueva debe tener un nicho.
5. **Resistir la horda:** el ruido de disparos y explosiones atrae refuerzos; las hordas lejanas y los nidos
   crecen con el tiempo. Las murallas y la defensa en profundidad convierten una derrota anunciada en una
   victoria costosa.

### Economía (referencia de la v52; hipótesis a validar)

- Ciclo de producción: **30 s**. Impuestos y mantenimiento: **diarios**. Recursos: madera, piedra, comida,
  oro, hierro, carbón, cobre, diamante. Almacén base 1 000; cada Depósito suma 1 000 por nivel.
- Edificios y unidades asignan obreros por antigüedad; sin obreros no producen ni cobran mantenimiento.
- Mercado +25 % de impuestos por nivel (máximo +100 %). Banco produce 150 oro/día por nivel si tiene obreros.
- Día de juego: 10 minutos reales. Un día sin pagar el mantenimiento ("broke") reduce la producción a la mitad
  y no debe ser una estrategia sostenible.
- **Criterios de balance:** ningún productor debe pagar su costo de inversión en menos de ~3 días ni tardar
  más de ~15 días en condiciones normales; el mantenimiento de una colonia inicial no debe quebrarla si el
  jugador construye de forma sensata; cada edificio militar debe tener una amenaza concreta para la que sea
  la respuesta más eficiente. Son hipótesis: medir con simulación y partida.

### Servicios cívicos: Escuela y Hospital (v62)

- **Escuela:** consume 4 obreros y acelera la investigación un +20 % por nivel (máx. +60 % a nivel 3) solo si
  está terminada, sana, con obreros y sin apagón. El avance se guarda en puntos de 1/100 s (`studiedPts`),
  con migración del `studied` en segundos de partidas anteriores. El panel del edificio muestra el bono activo.
- **Hospital:** consume 6 obreros y cada 5 s cura 1 vida por nivel (12/24/36 de vida por minuto a nivel 1/2/3)
  a cada tropa viva no mecánica dentro de 24 bloques de su lote; sin obreros no cura. Mantiene su cura de
  civiles infectados y la formación de médicos. El panel muestra la curación activa.
- Fórmulas puras en `Services.java` y pruebas en `ServicesTest`; el equilibrio de costos/obreros y la
  sensación en combate quedan **pendientes de prueba humana**.

## 5. Combate

- **Capas:** línea de choque (milicia, lanceros, antidisturbios, perros, lanzallamas, caminantes), línea de
  fuego (escopeteros, asalto, fusileros, ametralladores, ácido, Tesla), distancia (arqueros, exploradores,
  francotiradores, granaderos, morteros, cañones Gauss, drones) y apoyo (médicos, ingenieros, tambores,
  coheteros). La formación debe respetar esos papeles.
- **Modernidad:** las unidades con arma TACZ usan el arma real (daño, cadencia y recarga de TACZ) y se apoyan
  en poses de puntería, recarga y pelotón. Las unidades sin TACZ conservan arco/ballesta/cuerpo a cuerpo para
  no romper partidas sin el mod.
- **Respuestas concretas:** nido de ametralladoras contra oleadas densas de carne; mortero y artillería contra
  grupos lentos y nidos; francotiradores contra mutantes y unidades de élite; Tesla y cañón Gauss contra
  blindados; antiaéreos y cazas contra amenazas aéreas. Ninguna unidad debe ser la respuesta universal.
- **Lectura:** aviso de ruido y de horda con cuerno/luz/panel; iconos de estado sobre unidades y edificios;
  trazadoras y fogonazos distinguibles por bando; muerte y derrumbe con feedback breve; nunca partículas que
  oculten la línea de fuego.
- **Ritmo:** las hordas por ruido tienen un máximo cada ~10 minutos; las lejanas llegan a partir de ~60 minutos
  y luego cada ~45. La primera horda debe ser sobrevivible con la guardia inicial (3 arqueros + 1 Alguacil o
  Milicia gratis) más una o dos decisiones razonables del jugador. **Hipótesis a probar.**
- **Victoria/derrota:** la colonia resiste mientras el Ayuntamiento y la cadena de mando sigan en pie; perder
  edificios clave debe doler (producción, capacidad, investigación) sin borrar la partida de golpe.

## 6. Progresión tecnológica

- **Laboratorio:** Pólvora → Fusilería → Armas de apoyo → Granadas → Explosivos pesados. Especialidades:
  Combustibles, Medicina de campo, Adiestramiento, Química, Electricidad Tesla → Exoesqueletos / Magnetismo,
  Robótica.
- **Laboratorio de guerra:** Motorización → Armas montadas / Blindaje / Artillería / Náutica; Rotores →
  Aeronáutica → Reactores → Aviación pesada; ramas de energía dirigida, autopropulsada y cañones pesados.
- **Ingeniería avanzada:** Fortificaciones (nido de ametralladoras), Cohetería (silo de misiles), Trenes de
  guerra (vagones artillados), Dirigibles (muelle de dirigibles), Reactor de éter (aguja Tesla).
- **Regla de guardado:** las investigaciones se guardan por bits en el orden del enum. Se añaden solo al final;
  el campo es un `long` (máximo 64; en la v52 hay 42 entradas). Las casillas reservadas no se muestran ni se
  investigan. Cualquier cambio de orden exige migración y prueba.

## 7. Audio y voz

- **Voces de tropas:** perfiles con personalidad (exploradora, soldado, francotirador, pirómano, borrachín,
  caballero, bruto, doctora, científico, máquina, perro) para las órdenes listo/elegir/mover/atacar/quieto/
  harto. La voz debe ser corta, reconocible y no repetirse sin tregua.
- **Voces épicas:** avisos de horda, victoria y derrota. Se generan off-line con ElevenLabs (`tools/voces_elevenlabs.py`),
  con caché por hash y tope de créditos; los `.ogg` resultantes se engancharán a `sounds.json` en una tarea
  posterior.
- **Voz en vivo (DeepSeek + ElevenLabs):** los NPC hablan por chat con DeepSeek (`deepseek-chat`) y, si el
  jugador tiene créditos y Simple Voice Chat, su respuesta se locuta con ElevenLabs. Si falla la voz, queda el
  texto y un aviso; nunca se bloquea la conversación. Las claves son siempre del jugador.
- **Música y ambiente:** cuatro temas en orden aleatorio con pausas; el silencio antes de una horda es una
  herramienta de tensión.

## 8. Arte y interfaz

- Modelos y texturas generados por `tools/modelos.py` y `tools/civiles.py`; estructuras por `tools/cuadricula.py`,
  `produccion.py`, `avanzado.py`, `guerra.py`, `mando.py`. No editar a mano lo generado.
- Uniformes: cascos, chalecos, radio, visión nocturna, ghillie y antidisturbios; cada rol debe distinguirse a
  distancia de juego.
- Interfaz RTS: iconos legibles, colores de rol (azul tanque, amarillo cuerpo a cuerpo, naranja línea de fuego,
  verde distancia, magenta apoyo), mapas con relieve y curvas de nivel, y avisos que no tapen la acción.
- Todo asset nuevo debe verse a 16 px de icono y a tamaño completo; si no se distingue, no vale.

## 9. Qué está hecho y qué no (v53)

- **Hecho y comprobado por máquina:** compilación Gradle 8.10.2; 23 pruebas JUnit; cliente DeepSeek
  compatible con OpenAI (errores 402/429 claros); TTS ElevenLabs con proveedor configurable, mapeo de voces y
  compatibilidad con Gemini; runner con presupuesto y copia del jar; generador off-line de voces con caché
  (sin ejecutar contra la API real por falta de claves); documentación de dirección.
- **Hecho, sin probar en juego:** todo lo anterior dentro de Minecraft; la v52 nunca se abrió en un cliente.
- **Pendiente (cola autónoma):** caché de voz en disco, enganche de voces off-line, simuladores de economía y
  combate, auditoría de legibilidad, pulido visual, pruebas humanas.
