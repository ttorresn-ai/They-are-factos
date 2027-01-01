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

### Civiles (v74, T26)

- **Oficios comunes (14):** los 8 originales (Minero, Mecánico, Granjero, Cazador, Enfermero, Comerciante,
  Erudito y Vigía) más 6 nuevos al final de `CivilProfile.Trade`: Carpintero/a, Panadero/a, Herrero/a,
  Telegrafista, Maestro/a y Sastre/Costurera. Los cargos únicos Alcalde y Comandante no salen al azar y
  conservan sus ordinales; las texturas y accesorios se generan con `tools/civiles.py`.
- **Rasgos y trasfondo:** 16 rasgos con género (se añaden resuelto/a, charlatán/ana, escéptico/a,
  compasivo/a, temerario/a y paciente), 12 costumbres y 12 historias; los nombres y entradas anteriores se
  mantienen compatibles con las semillas guardadas.
- **Frases de sabor (25):** catálogo puro `CivilCharla` en español con cinco temas (saludo, queja, miedo a la
  horda, orgullo por la colonia y comentarios sobre edificios). La selección es determinista con semilla y
  evita repetir la frase anterior. Un clic derecho sobre un civil la muestra en el chat con enfriamiento de
  unos 4 s; se ve como sabor y no como mecánica de gestión.
- Pruebas en `CivilContenidoTest`; aspecto en partida, frecuencia de saludos y tono final quedan
  **pendientes de prueba humana**.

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

### Investigaciones de mejora (v76, T28)

- **Logística de campaña:** Laboratorio nivel 1, requiere Fusilería; 100 madera, 80 piedra, 30 hierro, 80 oro,
  240 s. Reduce un **10 %** el mantenimiento diario de edificios y tropas (redondeo al oro más cercano; un costo
  positivo nunca queda en 0).
- **Pólvora mejorada:** Laboratorio nivel 2, requiere Pólvora; 120 madera, 60 piedra, 80 hierro, 20 cobre, 100 oro,
  300 s. Sube un **10 %** el daño de los ataques con pólvora (armas de fuego y sus disparos de respaldo,
  granadas/explosivos y perro bomba) y de las defensas de fuego (nido, torreta, silo, misiles y dirigibles), sin
  tocar cuerpo a cuerpo, arcos, fuego, Tesla, Gauss ni Aguja Tesla.
- Ambas se añaden al final de `Research` (ordinales 37 y 38) y no cambian el orden de los bits guardados; las
  fórmulas puras están en `ResearchEffects` y las pruebas en `ResearchEffectsTest`/`ResearchTest`. El equilibrio y
  la sensación en partida quedan **pendientes de prueba humana**.

### Doctrina de colonia (v77, T29)

- **Tres estilos excluyentes:** solo puede haber una doctrina activa. Sin doctrina (valor por defecto de las
  partidas anteriores) no cambia ningún cálculo. Se elige con el Ayuntamiento en pie mediante
  `/rtscolony doctrina industrial|militar|cientifica`; la primera elección es gratis y cambiarla cuesta 300 oro.
- **Industrial:** +10 % a la producción de recursos de los productores (mismo redondeo entero que el resto de
  bonos; no toca impuestos ni el consumo de la carbonera).
- **Militar:** -10 % al mantenimiento diario de las tropas, redondeado al oro más cercano y sin dejar gratis
  ninguna tropa; se apila de forma acotada con Logística de campaña.
- **Científica:** -15 % al tiempo de investigación (puntos necesarios reducidos un 15 %), acumulable con el bono
  de la Escuela.
- Fórmulas puras en `Doctrina`, persistencia NBT en `Colony` (campo `doctrina`; ausente o desconocida equivale a
  sin doctrina) y pruebas en `DoctrinaTest`. El equilibrio queda **pendiente de prueba humana**.

### Dificultad del mundo (v79, T31)

- **Tres niveles persistentes por mundo:** Fácil, Normal y Despiadado. Las partidas anteriores (sin campo
  `dificultad` en `Colony`) cargan en Normal, que no altera ningún cálculo existente. Se consulta y cambia con
  `/rtscolony dificultad [facil|normal|despiadado]` sin costo, y el estado aparece en el panel del Ayuntamiento y
  en el informe de la ciudad.
- **Fácil:** tamaño de horda -15 %, frecuencia de hordas -15 % (intervalos entre ataques y espera tras un ataque
  más largos) y mantenimiento diario de edificios y tropas -15 %, redondeado al oro más cercano y nunca gratuito
  para un costo positivo. El ruido y el botín de ruinas no cambian.
- **Despiadado:** tamaño de horda +25 %, frecuencia de hordas +25 % (intervalos más cortos), ruido acumulado
  +25 % (disparos/explosiones) y botín de ruinas -15 % (redondeado, sin inventar recursos que la ruina no tenía).
  El mantenimiento no cambia.
- Fórmulas puras en `Dificultad`; se aplican en `Economy.cycle`, `Colony.armyUpkeep`, `RuinKind.loot`/`Ruins`,
  `Nests` (tamaño y calendario), `FronteraNoise` (ruido, tamaño y espera) y `FronteraHorde.maxMarchers`. Pruebas
  en `DificultadTest` (Normal idéntico a hoy y Fácil/Despiadado monótonos). El equilibrio y la sensación de cada
  nivel quedan **pendientes de prueba humana**.

### Modo Historia procedimental y Crónica viva (v81, T33)

- **Arcos:** cuatro hilos encadenados (*Raíces de hormigón*, *El cerco de la Frontera*, *La chispa del
  Laboratorio* y *La despensa de la comarca*) con tres capítulos cada uno; al cerrar uno se elige el siguiente
  según el estado de la colonia y la semilla. Solo hay un hilo argumental activo a la vez y como máximo tres
  misiones activas en total.
- **Consejeros:** Alcalde, Coronel, Ingeniero, Científico y Médico firman los textos con el mismo tono que sus
  roles de IA; no se llama a ninguna API en tiempo de ejecución, la generación es determinista por semilla.
- **Crónica viva:** el motor lee las entradas nuevas de `Cronica` y reacciona a hordas, derrotas, bajas,
  apagones, quiebras, infecciones, suministros, investigaciones, hitos, doctrina, dificultad y nacimientos.
  Escribe líneas con prefijo `Crónica viva — ` (que el propio analizador ignora para no realimentarse) y
  activa misiones secundarias reactivas con plazo de cuatro días según el caso; los eventos negativos tienen un
  enfriamiento de un día.
- **Interfaz de misiones (v82, T34):** `Misiones.java` deriva una vista pura del registro y del estado de la
  colonia (arco actual, premisa, consejero, capítulos, misiones activas con avance y plazo, recompensas
  pendientes, contadores e historial reciente); `HistoriaMundo` la sincroniza por jugador solo cuando cambia
  con `Network.MisionesSync`. El panel `MisionesScreen` se abre con **M**, con el botón `M` de la vista RTS
  (muestra `M` + misiones activas) o desde `/rtscolony historia`, y se dibuja en ámbar/latón con scroll
  acotado. Pruebas en `MisionesTest`; aspecto y legibilidad en partida quedan **pendientes de prueba humana**.
- **Metas y recompensas:** cada misión pide un avance real medido sobre la instantánea de la colonia (casas,
  productores, defensas, tropas, reservas, días, etc.). Las recompensas suman como máximo 300 unidades por
  misión, se entregan una sola vez respetando el tope del almacén (el oro no tiene tope) y las misiones
  reactivas caducan al superar su día límite.
- **Persistencia y consulta:** `Historia.java` es lógica pura y `HistoriaMundo.java` guarda el registro en
  SavedData `rtscolony_historia` (compatible con partidas anteriores); `Colony.historiaSnapshot()` aporta los
  datos. Se consulta con `/rtscolony historia` y las reacciones quedan en `/rtscolony cronica`. Pruebas en
  `HistoriaTest` (12 nuevas; 200 en total). Ritmo, equilibrio de recompensas y la interfaz de misiones (T34)
  quedan **pendientes de prueba humana**.

### Órdenes avanzadas a unidades (v83, T35)

- **Formaciones tácticas:** `Ordenes.formacion` (Java puro) calcula el puesto de cada unidad para Bloque,
  Línea, Columna, Dispersa, Cuña, Círculo y Táctica; ordena por rol (tanque, cuerpo a cuerpo, línea de fuego,
  distancia y apoyo) y, a igualdad, por alcance, de delante hacia atrás. `Army.place` consume esos puestos y la
  vista RTS conserva **F** para recorrer las siete; la formación Táctica mantiene el orden de roles del diseño.
- **Retaguardia y atrincheramiento:** **G** (botón «Retaguardia» y paquete `TroopNet.SetRearguard`) marca
  unidades como retaguardia. En formación se colocan **4 bloques más atrás**; sin orden de marcha ni blanco
  fijado se atrincheran en su puesto (no maniobran ni persiguen cuerpo a cuerpo y siguen disparando). La
  guarnición dentro de edificios no cambia.
- **Rutas de patrulla entre puntos de control:** `RutaPatrulla` (Java puro) guarda hasta 16 puntos con
  recorrido de ida y vuelta; **P** inicia una patrulla y **Mayús+clic** añade puntos a la ruta en curso, tanto en
  tropas cargadas como en el ejército virtual. El estado se persiste en NBT con migración automática de las
  rutas antiguas de dos puntos.
- **Pruebas y pendiente humano:** 7 pruebas en `OrdenesTest` (215 en total). Sensación de las formaciones,
  retaguardia y rutas largas con obstáculos queda **pendiente de prueba humana**.

### Moral de la ciudad (v84, T36)

- **Estado persistente:** `Moral` (Java puro) define un valor de 0 a 100 con neutro 60; `Colony` guarda `moral`,
  las bajas y hordas recientes con su decaimiento diario y los avisos ya mostrados. Las partidas anteriores
  cargan en 60 (sin cambios de producción ni defensa).
- **Factores:** el objetivo baja con hambre abierta (comida ≤ 0), despensa escasa (comida < población + tropas),
  bajas recientes de soldados y civiles, hordas recientes, apagón y edificios públicos dañados o infectados;
  sube con despensa holgada, red eléctrica con postes, edificios públicos sanos (Ayuntamiento, Escuela,
  Hospital, Comisaría, Bomberos, Parque, Mercado y Banco) y al contener hordas o destruir nidos.
- **Efectos:** la moral se acerca un punto por segundo al objetivo. Por debajo de 30 los trabajadores rinden
  entre 85 % y 60 %; en crisis (≤ 20) hay deserciones al cambiar el día (1, o 2 con moral ≤ 10) y la defensa
  baja hasta 80 %. Desde 70 la producción y la defensa ganan +5 %, y desde 85 (euforia) +15 %. Se muestra en el
  Ayuntamiento, `cityReport` y `/rtscolony moral`; los umbrales de crisis (≤ 25) y euforia (≥ 80) lanzan un
  aviso épico en el chat y la crónica (sin audio nuevo; T38 cubre las voces). Pruebas en `MoralTest` (7 nuevas;
  222 en total). El ritmo, la frecuencia de deserciones y el peso de los bonos quedan **pendientes de prueba
  humana**.

### Edificios cívicos útiles (v85, T37)

- **Banco:** mantiene +150 oro/día por nivel con obreros y suma un 1 % de interés diario por nivel sobre el oro
  guardado (tope 100 oro/nivel). Permite préstamos regulados con `/rtscolony prestamo <cantidad>`: hasta
  250 oro por nivel del Banco, 20 % de recargo y cuota diaria automática de un quinto de la deuda restante.
- **Ayuntamiento:** desbloquea tres decretos cívicos excluyentes con `/rtscolony decreto raciones|toque|servicio`.
  Raciones de guerra (+8 % producción, −6 de moral objetivo), Toque de queda (+4 de moral objetivo y evita
  deserciones salvo crisis extrema) y Servicio cívico (+10 % investigación, −5 % producción). El primero es gratis
  y cambiarlo cuesta 100 oro.
- **Escuela:** mantiene su +20 % de investigación global por nivel (máx. +60 %) con obreros y sin apagón; se suma
  al Servicio cívico y a la doctrina Científica.
- **Hospital:** con obreros y luz evita un 10 % de bajas de tropas por nivel (máx. 30 %) mediante triaje con
  enfriamiento de 2 minutos por tropa y acelera x2/x3/x4 la recuperación de civiles heridos en 24 bloques.
- Fórmulas puras en `Civicos.java` y `Decreto.java`; NBT nuevo `decreto`/`deudaBanco` (ausentes = sin cambios).
  Pruebas en `CivicosTest` y `DecretoTest`. El equilibrio y la sensación en partida quedan **pendientes de prueba
  humana**.

### Lategame de edificios avanzados (v87, T39)

- **Torre de Radar:** alcance 400/650/900 m por nivel; el aviso cercano de horda llega con 60/120/180 s de
  antelación y desde nivel 2 la torre identifica contactos sola (1/2 exploradores virtuales). Con
  `/rtscolony radar marcar <x> <z>` se marca un objetivo de bombardeo fuera del casco urbano (≥ 96 m) y dentro
  del alcance; los silos de misiles en alcance lo atacan gastando su munición normal. El objetivo persiste en
  `Radar` y se cancela con `/rtscolony radar cancelar`.
- **Planta de Energía:** mantiene 120 FE/t por nivel; con obreros quema 2 carbón por nivel y ciclo para sumar
  +60 FE/t por nivel y mantener radar, ballestas y torretas automáticas durante un apagón (circuitos esenciales).
  El estado de sobrealimentación se guarda por edificio y las partidas viejas cargan sin combustible.
- **Búnker:** edificio avanzado con Fortificaciones que usa el refugio acorazado como plantilla; 8/10/12 plazas de
  guarnición, +8/+10/+12 de alcance para atrincherados y 40/50/60 % menos daño recibido por nivel.
- Fórmulas puras en `Lategame.java`, pruebas en `LategameTest`; sensación en combate y equilibrio de costos
  quedan **pendientes de prueba humana**.

### Diplomacia, facciones rivales y tienda física (v88, T40)

- **Facciones rivales:** `Chatarreros` (relación inicial 45), `Hermandad del Grano` (55) y `Vigías del Asfalto`
  (28, la más desconfiada). La relación va de 0 a 100 con cinco estados (hostil ≤ 19, recelosa 20–39, neutral
  40–59, cordial 60–79 y aliada ≥ 80). Por debajo de 30 sin pacto la relación se enfría un punto al día y avisa
  cada 3 días; al llegar a hostil la facción asalta un convoy robando los recursos indicados por su tabla de
  asalto, sin bajar nunca de cero.
- **Tributos, pactos y comercio:** el **tributo** diario sube +12 de relación y cuesta recursos propios de cada
  facción; el **pacto de no agresión** exige relación ≥ 50, cuesta recursos, dura 7 días y evita asaltos
  (además la relación sube +1/día mientras esté activo); el **comercio** diario intercambia recursos con un
  +25 % (cordial) o +50 % (aliada) de lo recibido, respeta el tope del almacén y no está disponible con una
  facción hostil. Se opera con `/rtscolony diplomacia` y sus subcomandos `tributo`, `pacto` y `comercio` con el
  Ayuntamiento en pie. El estado se guarda en `Colony` (NBT `diplomacia`; partidas anteriores cargan los
  valores iniciales).
- **Tienda física de la colonia:** edificio **Bazar** (`SHOP`) con plantilla del mercado, 3 obreros, 25 oro/día
  y acceso obligatoriamente en persona (a menos de 24 bloques de un Bazar terminado, o clic derecho sobre su
  lote). Ofrece un **stock rotatorio diario** de 4 ofertas deterministas de comida/recursos con packs limitados
  y trueques, más un **catálogo fijo de piezas de Create** (engranajes, ejes, placas, aleación, mecanismo de
  precisión, válvula, hélice y carcasa). Se compra con los recursos acumulados de la colonia mediante
  `/rtscolony tienda`, `/rtscolony tienda oferta <n>` y `/rtscolony tienda objeto <id>`; las piezas se entregan
  al inventario del jugador y, si Create no está instalado, la compra se rechaza sin cobrar. El stock y el día de
  rotación persisten en `Colony` (NBT `tienda`; ausente = se regenera al abrir).
- Fórmulas puras en `Diplomacia.java` y `Tienda.java`, pruebas en `DiplomaciaTest` y `TiendaTest`. El
  equilibrio de precios y tributos, la rotación y la experiencia del mostrador físico quedan **pendientes de
  prueba humana**.

## 7. Audio y voz

- **Voces de tropas:** perfiles con personalidad (exploradora, soldado, francotirador, pirómano, borrachín,
  caballero, bruto, doctora, científico, máquina, perro) para las órdenes listo/elegir/mover/atacar/quieto/
  harto. La voz debe ser corta, reconocible y no repetirse sin tregua.
- **Voces épicas:** avisos de horda, victoria y derrota. Se generan off-line con ElevenLabs (`tools/voces_elevenlabs.py`),
  con caché por hash y tope de créditos; los `.ogg` resultantes se enganchan a `sounds.json` y a `VozEpica`/`UnitVoice`.
- **Voces de unidad (v86, T38):** 11 perfiles de personalidad × selección, ataque, retirada y baja generados
  con ElevenLabs Flash y registrados como `unidad.<perfil>.<evento>`; todas las tropas actuales usan su perfil
  y pasan por `AudioQueue` para no saturar el canal. Mezcla y naturalidad quedan **pendientes de prueba humana**.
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
