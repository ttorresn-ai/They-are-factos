# Estado de la automatización — RTS Colony

Actualizado: 2026-12-30 00:48:21

## Presupuesto
- DeepSeek: US$ 1.69 USD (reserva US$ 0.50)
- ElevenLabs: 39929 créditos restantes de 40000 (reserva 8000)
- Umbrales: reserva DeepSeek US$ 0.50; reserva ElevenLabs 6000 créditos o 20 % del plan.

## Cola de tareas (`docs/AUTONOMO_COLA.json`)

| ID | Tarea | Estado | Nota |
|---|---|---|---|
| T1 | Build reproducible, wrapper Gradle y primera compilación verde | hecha | 2026-12-29: wrapper 8.10.2, arreglo TaczGun.ready en SoldierEntity, BUILD SUCCESSFUL |
| T2 | Red de pruebas JUnit para economía, investigación, cuadrillas y planos | hecha | 2026-12-29: 23 pruebas en verde; incluye AiClient y VoiceApi con servidor HTTP falso |
| T3 | Runner autónomo con presupuesto DeepSeek/ElevenLabs y copia del jar a mods | hecha | 2026-12-29: tools/autonomia.py (estado, iterar, bucle) y docs de seguimiento |
| T4 | Integrar DeepSeek (texto) y ElevenLabs (voz) en tiempo de juego con proveedor configurable | hecha | 2026-12-29: AiService/VoiceApi, plantilla nueva, compatible con Gemini/Groq antiguos; falta caché de voz en disco |
| T5 | Caché de voz en disco (texto+voz+modelo) y fallback a texto | hecha | 2026-12-30 00:04:01 build verde; 27 pruebas, 0 fallidas, 0 omitidas |
| T6 | Conectar las voces ElevenLabs off-line a sounds.json/avisos de horda | hecha | 2026-12-30 00:07:40 build verde; 29 pruebas, 0 fallidas, 0 omitidas |
| T7 | Simulador de economía: recuperación de inversión, mantenimiento y estrategia dominante | hecha | 2026-12-30 00:12:39 build verde; 37 pruebas, 0 fallidas, 0 omitidas |
| T8 | Simulador de combate por composiciones y oleadas; detectar unidades dominantes | hecha | 2026-12-30 00:25:12 build verde; 49 pruebas, 0 fallidas, 0 omitidas |
| T9 | Auditoría de legibilidad del combate y avisos de horda (texto/UI/sonido) | hecha | 2026-12-30 00:29:09 build verde; 65 pruebas, 0 fallidas, 0 omitidas |
| T10 | Pulido visual de la Frontera: coherencia de ruinas, iluminación y siluetas de edificios | hecha | 2026-12-30 00:38:31 build verde; 70 pruebas, 0 fallidas, 0 omitidas |
| T11 | Prueba humana en juego con NeoForge 21.1.233 y mods opcionales | requiere_humano | REQUIERE HUMANO: abrir mundo Frontera, fundar colonia, combatir una horda y revisar IA/voz |
| T12 | Aplicar el informe de economía de T7: ajustar costos, mantenimiento o ingresos y actualizar pruebas | hecha | 2026-12-30 00:42:59 build verde; 74 pruebas, 0 fallidas, 0 omitidas |
| T13 | Aplicar el informe de combate de T8: corregir unidades dominantes o inútiles con pruebas | hecha | 2026-12-30 00:48:21 build verde; 76 pruebas, 0 fallidas, 0 omitidas |
| T14 | Hacer útiles Escuela y Hospital: efectos reales, persistencia compatible y pruebas | pendiente | Backlog autónomo 2026-12-30 |
| T15 | Sistema de 12 hitos de colonia con recompensas, anuncios y pruebas | pendiente | Backlog autónomo 2026-12-30 |
| T16 | Crónica de la colonia: registro persistente de 100 eventos y consulta desde el chat o panel | pendiente | Backlog autónomo 2026-12-30 |
| T17 | Dos variantes nuevas de infectados (Corredor y Bruto) con tabla de aparición testeable | pendiente | Backlog autónomo 2026-12-30 |
| T18 | Ampliar RuinKind con Emergencias y Comisaría: botín, mapeo de lotes y pruebas | pendiente | Backlog autónomo 2026-12-30 |
| T19 | Cuatro avisos épicos nuevos con ElevenLabs (investigación, nido, horda contenida, primera noche) | pendiente | Backlog autónomo 2026-12-30 |
| T20 | Optimizar FronteraDots: menos asignaciones y recorridos O(n²) sin cambiar el comportamiento | pendiente | Backlog autónomo 2026-12-30 |
| T21 | Optimizar el tick de Colony y la sincronización de red: caché por tick y menos paquetes redundantes | pendiente | Backlog autónomo 2026-12-30 |
| T22 | Optimizar RtsScreen y MapView: cachear textos, iconos y relieve sin cambiar la estética | pendiente | Backlog autónomo 2026-12-30 |
| T23 | Cola de audio anti-spam para voces y avisos épicos con pruebas puras | pendiente | Backlog autónomo 2026-12-30 |
| T24 | Parte de guerra diario de la colonia con resumen en chat y últimos 7 partes | pendiente | Backlog autónomo 2026-12-30 |
| T25 | Dos unidades nuevas al final de UnitKind con nicho claro, icono, voces y pruebas | pendiente | Backlog autónomo 2026-12-30 |
| T26 | Ampliar contenido de civiles: 6 rasgos u oficios nuevos y 20 frases en español | pendiente | Backlog autónomo 2026-12-30 |
| T27 | Ampliar las partes de radio de combate en español con 20 frases y selección sin repetición | pendiente | Backlog autónomo 2026-12-30 |
| T28 | Añadir dos investigaciones nuevas al final de Research con efectos reales y pruebas | pendiente | Backlog autónomo 2026-12-30 |
| T29 | Doctrina de colonia: tres estilos estratégicos excluyentes con persistencia y pruebas | pendiente | Backlog autónomo 2026-12-30 |
| T30 | Evento de suministros periódico: aviso, punto de caída, recompensa y pruebas | pendiente | Backlog autónomo 2026-12-30 |
| T31 | Dificultad configurable (Fácil/Normal/Despiadado) con multiplicadores y pruebas | pendiente | Backlog autónomo 2026-12-30 |
| T32 | Panel de ayuda y primeros pasos en español con atajos y objetivos | pendiente | Backlog autónomo 2026-12-30 |

## Último resultado

Iteración 12 COMPLETADA: T13 — Aplicar el informe de combate de T8: corregir unidades dominantes o inútiles con pruebas.

BUILD SUCCESSFUL; 76 pruebas, 0 fallidas, 0 omitidas

copiado rtscolony-0.1.0.jar (15486383 bytes, sha256 f7a7e1d28eb2f037…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
