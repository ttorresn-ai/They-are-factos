# RTS Colony (prototipo, NeoForge 1.21.1)

**Estado: sin compilar ni probar.** Puede haber errores en el primer build.

## Compilar
- En GitHub: sube esta carpeta a un repositorio; la pestaña Actions genera el `.jar`.
- En PC: con JDK 21 y Gradle 8.10, `gradle build` (o `gradle runClient` para probar).

## Jugar (en un mundo plano)
1. Pulsa **K** para la vista aérea.
2. Coloca el Ayuntamiento: fija el origen y la altura de la cuadrícula.
3. Elige Calle y arrastra. Las curvas y cruces se forman solas.
4. Coloca edificios en lotes que toquen una calle; la puerta mira hacia ella.
5. "Paso" sobre un tramo recto pone o quita el paso peatonal.
6. Con un Depósito terminado, "Depositar" convierte troncos, piedra, comida y oro del inventario.

Controles: WASD mueve, Q/E gira, rueda zoom, Esc sale.

## Límites actuales
Una colonia por mundo; solo Overworld; no se puede demoler. Los Civiles aún
llegan solos (falta el rescate). Escuela y Hospital todavía no tienen efecto.
No está automatizado con Create.

## Niveles, casas y decoración
"Mejorar", en el panel de un edificio terminado, lo sube hasta el nivel 3 (un piso más por nivel).
Cada casa nueva elige al azar uno de 4 estilos, que conserva al mejorar.

**Requiere Create, Create Deco, Refurbished Furniture y su librería Framework** (1.21.1). Para `gradle runClient`, copia sus `.jar` en `run/mods`.

## Estructuras
Módulo de 15x15. Se regeneran con `tools/cuadricula.py` (requiere Pillow).

## Selección
Sin herramienta elegida (botón "Selec." o clic derecho), haz clic en un edificio para ver
su nivel, estado, defensa y vida, y para mejorarlo o repararlo desde el panel.

## Interfaz
Abajo hay pestañas (Ciudad, Servicios, Militar, Defensa, Energía) con un botón de icono por edificio;
"Seleccionar" y "Depositar" quedan a los lados. Al pasar el cursor sale una ficha con los costos
(verde si alcanza, rojo si no) y el requisito. Candado = falta investigar. El Laboratorio muestra
la barra de progreso de la investigación en curso.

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
Solo se construye dentro de la zona energizada (celeste en la vista RTS). El Ayuntamiento da la
primera zona y 40 FE/t gratis. Postes: madera (alcance 3, cubre 1), concreto (alcance 4,
cubre 2) y torre de alta tensión (alcance 8, para llegar lejos). Las distancias son módulos.

La **Planta** recibe FE por su bloque `rtscolony:acometida`, al frente del lote. Create no genera
FE por sí solo: hace falta un mod como Create Crafts & Additions u otro generador de FE.

## Tropas y mapa (sin probar)
Requiere además **Hundred Years Warfare 0.8.1r-fix2** y **TACZ** (sin HYW no se recluta; el resto del mod funciona).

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

## IA: personajes y diseños (sin compilar ni probar dentro del juego)

### Clave gratuita
Elige un proveedor, crea la clave en su web y escríbela en el juego:

- **Gemini** (predeterminado): clave en Google AI Studio. `/ia clave TU_CLAVE`
- **Groq**: clave en la consola de Groq. `/ia proveedor groq` y luego `/ia clave TU_CLAVE`

`/ia estado` muestra la configuración. Se guarda en `config/rtscolony-ia.json` (la clave va en texto plano:
no compartas ese archivo; también sirve la variable de entorno `RTSCOLONY_IA_KEY`). Si un modelo deja de
existir, cámbialo con `/ia modelo ID`. Los límites gratuitos cambian; en el plan gratuito de Gemini, Google
usa el contenido para mejorar sus productos.

### Personajes (máximo 6)
Solo los Civiles que elijas tienen IA.

- Clic derecho sobre un Civil y pulsa el rol en el chat (o `/npc dar coronel Vargas` mirándolo).
- Roles: alcalde, coronel, ingeniero, cientifico, medico, comerciante, ciudadano.
- Hablar: `@coronel ¿estamos listos?` o `/hablar coronel ...`
- `/npc rasgo NOMBRE texto`, `/npc lista`, `/npc quitar NOMBRE`. Nombres sin espacios ni tildes.

### Diseñar edificios
- `/disenar una catedral de estilo gótico` o `@ingeniero diseña una catedral gótica`
- Mira la esquina noroeste del lote (con calle, electricidad y terreno plano) y pulsa **[Construir]**.
- `/disenar ejemplo` carga una catedral incluida, sin necesitar clave.

Los diseños cuestan según sus bloques, se levantan capa por capa, se pueden infectar y reparar, y no se mejoran.
La calidad depende del modelo gratuito: si no te gusta, descártalo y pide otro con más detalle.
