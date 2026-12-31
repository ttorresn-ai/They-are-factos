# Auditoría de legibilidad del combate y avisos de horda (T9)

Fecha: 2026-12-30. Alcance: texto, UI y sonido de avisos de combate/horda. **No** se cambió el ritmo, el daño ni las
reglas de combate. Lo que depende de ver/escuchar una partida real queda **pendiente de prueba humana** (T11).

## Hallazgos y cambios acotados

| Hallazgo | Riesgo | Cambio aplicado | Verificación |
|---|---|---|---|
| `CityAlert` usaba `⚠` y `☣`, que pueden salir como hueco en la fuente; los fondos eran semitransparentes (`0xD0`) sobre terreno claro | Aviso difícil de leer en plena horda | Textos en `AvisosCombate.textoAlerta` sin símbolos exóticos; fondos opacos (`0xE0`) y ámbar oscurecido para "cerca"; contraste con texto blanco ≥ 4,5:1 | `AvisosCombateTest` |
| La ayuda `[Espacio] ir al ataque` se dibujaba también en el mapa, donde Espacio no hace nada | Indicación falsa | `CityAlert.draw(..., showHint)` recibe `!screen.mapOpen()`; en el mapa no se muestra | `RtsScreen.mapOpen` + `ClientSetup` |
| Un subtítulo largo (p. ej. aviso épico de ~100 caracteres) se dibujaba en una sola línea y podía salirse o tapar el radar | Texto cortado o solapado | Envoltura por palabras (`AvisosCombate.envolver`), ancho máximo 64 columnas según pantalla; marco del tamaño de todas las líneas | `AvisosCombateTest.envolver...` y `columnas...` |
| Los avisos épicos (horda/victoria/derrota) solo mostraban subtítulo dentro de la vista RTS; fuera de ella solo sonaba el audio | Jugador en primera persona no lee el aviso | `UnitVoice.drawOverlay` centrado sobre la barra rápida en el HUD normal; color por tipo de aviso (amenaza rojo cálido, victoria verde, derrota rojo) | `VozEpicaTest.losSubtitulos...` |
| Las partes de radio duraban siempre 2,5 s y compartían color con las voces de unidades | Frases largas se cortaban y no se distinguían del habla de tropas | Duración proporcional al largo (1,8–5 s) en `AvisosCombate.duracionRadio`; texto de radio en cian claro; `UnitVoice.reset()` al salir del mundo | `AvisosCombateTest` |
| `AvisosVoz` aplicaba 60 s de espera también a `HORDA_2` (llega en < 1 min): si `HORDA_1` sonaba 50 s antes, la urgente se perdía | Alerta crítica silenciada | Reglas puras `AvisosVoz.Reglas`: `HORDA_1 → HORDA_2` escala sin esperar; `HORDA_2` repetida y `HORDA_1` tras `HORDA_2` siguen en enfriamiento; victoria/derrota mantienen 5 s | `AvisosVozTest` |
| Radio del francotirador decía "Objetivo abatido" / "Uno menos" al impactar, aunque el evento no garantiza la baja | Información engañosa al jugador | Catálogo puro `RadioCombate` con frases ajustadas ("¡Blanco alcanzado!", "Ajustando la mira.") y resto de situaciones existentes | `RadioCombateTest` |
| Al dibujar el mapa, el subtítulo usaba el `hudBottom` del frame 3D anterior | Subtítulo podía solaparse con el texto del mapa | `renderMap` fija `hudBottom = 36` antes de `drawSpeech` | Revisión de código / build |

## Lo que no se puede validar sin jugar

- Legibilidad real de los avisos sobre terreno claro, noche, bosque y humo; tamaño percibido a distintas escalas de GUI.
- Si la envoltura de subtítulos tapa la acción en la vista RTS o en primera persona, y el momento/volumen de los avisos de voz.
- Mezcla de radio, cuernos, sirenas y música (la cola anti-spam con prioridades es T23).
- Distinción en partida de colores por rol y bando (azul/amarillo/naranja/verde/magenta y rojo enemigo) y de los iconos.
- La frase `HORDA_1` generada off-line menciona "sector norte" aunque la horda llegue de otro rumbo; el chat/radar sí da
  el rumbo real. No se regeneró el audio (eso pertenece a T19).

## Pruebas añadidas en esta iteración

- `AvisosCombateTest` (6): textos de alerta, contraste de fondos, altura de la lista, envoltura con acentos, duración de
  radio y columnas de subtítulo.
- `AvisosVozTest` (5): enfriamientos de horda, escalada `HORDA_1 → HORDA_2`, bloqueo de horda lejana tras la inminente,
  victoria/derrota y rechazo de avisos del otro tipo.
- `RadioCombateTest` (4): nombre de tropa, francotirador sin promesas de baja, selección determinista y variada, textos
  de explosión/misil.
- `VozEpicaTest` (+1): colores de subtítulo distinguibles y con contraste ≥ 4,5 sobre cuero.

Total tras la iteración: **65 pruebas JUnit**, 0 fallidas (`.\gradlew.bat build`).
