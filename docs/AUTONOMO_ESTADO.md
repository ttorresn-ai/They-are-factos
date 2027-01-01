# Estado de la automatización — RTS Colony

Actualizado: 2026-12-30 11:52:50

## Presupuesto
- DeepSeek: US$ 0.32 USD (reserva US$ 0.00)
- ElevenLabs: 39577 créditos restantes de 40000 (reserva 8000)
- Umbrales: reserva DeepSeek US$ 0.00; reserva ElevenLabs 6000 créditos o 20 % del plan.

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
| T14 | Hacer útiles Escuela y Hospital: efectos reales, persistencia compatible y pruebas | hecha | 2026-12-30 08:04:33 build verde; 81 pruebas, 0 fallidas, 0 omitidas |
| T15 | Sistema de 12 hitos de colonia con recompensas, anuncios y pruebas | hecha | 2026-12-30 08:08:13 build verde; 87 pruebas, 0 fallidas, 0 omitidas |
| T16 | Crónica de la colonia: registro persistente de 100 eventos y consulta desde el chat o panel | hecha | 2026-12-30 08:11:42 build verde; 92 pruebas, 0 fallidas, 0 omitidas |
| T17 | Dos variantes nuevas de infectados (Corredor y Bruto) con tabla de aparición testeable | hecha | 2026-12-30 08:12:32 build verde; 96 pruebas, 0 fallidas, 0 omitidas |
| T18 | Ampliar RuinKind con Emergencias y Comisaría: botín, mapeo de lotes y pruebas | hecha | 2026-12-30 08:13:57 build verde; 101 pruebas, 0 fallidas, 0 omitidas |
| T19 | Cuatro avisos épicos nuevos con ElevenLabs (investigación, nido, horda contenida, primera noche) | hecha | 2026-12-30 08:17:21 build verde; 104 pruebas, 0 fallidas, 0 omitidas |
| T20 | Optimizar FronteraDots: menos asignaciones y recorridos O(n²) sin cambiar el comportamiento | hecha | 2026-12-30 08:19:56 build verde; 110 pruebas, 0 fallidas, 0 omitidas |
| T21 | Optimizar el tick de Colony y la sincronización de red: caché por tick y menos paquetes redundantes | hecha | 2026-12-30 08:23:43 build verde; 117 pruebas, 0 fallidas, 0 omitidas |
| T22 | Optimizar RtsScreen y MapView: cachear textos, iconos y relieve sin cambiar la estética | hecha | 2026-12-30 08:28:55 build verde; 126 pruebas, 0 fallidas, 0 omitidas |
| T23 | Cola de audio anti-spam para voces y avisos épicos con pruebas puras | hecha | 2026-12-30 08:31:56 build verde; 135 pruebas, 0 fallidas, 0 omitidas |
| T24 | Parte de guerra diario de la colonia con resumen en chat y últimos 7 partes | hecha | 2026-12-30 09:08:00 build verde; 141 pruebas, 0 fallidas, 0 omitidas |
| T25 | Dos unidades nuevas al final de UnitKind con nicho claro, icono, voces y pruebas | hecha | 2026-12-30 09:12:13 build verde; 148 pruebas, 0 fallidas, 0 omitidas |
| T26 | Ampliar contenido de civiles: 6 rasgos u oficios nuevos y 20 frases en español | hecha | 2026-12-30 09:14:47 build verde; 153 pruebas, 0 fallidas, 0 omitidas |
| T27 | Ampliar las partes de radio de combate en español con 20 frases y selección sin repetición | hecha | 2026-12-30 09:17:16 build verde; 157 pruebas, 0 fallidas, 0 omitidas |
| T28 | Añadir dos investigaciones nuevas al final de Research con efectos reales y pruebas | hecha | 2026-12-30 09:19:49 build verde; 163 pruebas, 0 fallidas, 0 omitidas |
| T29 | Doctrina de colonia: tres estilos estratégicos excluyentes con persistencia y pruebas | hecha | 2026-12-30 09:22:06 build verde; 168 pruebas, 0 fallidas, 0 omitidas |
| T30 | Evento de suministros periódico: aviso, punto de caída, recompensa y pruebas | hecha | 2026-12-30 09:25:13 build verde; 175 pruebas, 0 fallidas, 0 omitidas |
| T31 | Dificultad configurable (Fácil/Normal/Despiadado) con multiplicadores y pruebas | hecha | 2026-12-30 09:27:26 build verde; 182 pruebas, 0 fallidas, 0 omitidas |
| T32 | Panel de ayuda y primeros pasos en español con atajos y objetivos | hecha | 2026-12-30 09:30:24 build verde; 188 pruebas, 0 fallidas, 0 omitidas |
| T33 | Modo Historia Procedural con IA y Crónica de Colonia reactiva (lógica pura y SavedData) | hecha | 2026-12-30 09:35:36 build verde; 200 pruebas, 0 fallidas, 0 omitidas |
| T34 | Interfaz de Misiones y Modo Historia (integrada en RtsScreen existente) | hecha | 2026-12-30 09:38:22 build verde; 208 pruebas, 0 fallidas, 0 omitidas |
| T35 | Sistema de Órdenes Avanzadas a Unidades (formaciones, patrulla y retaguardia) | hecha | 2026-12-30 09:42:50 build verde; 215 pruebas, 0 fallidas, 0 omitidas |
| T36 | Sistema de Moral de la Ciudad (impacto de hambre, hordas, bajas e iluminación) | hecha | 2026-12-30 09:46:24 build verde; 222 pruebas, 0 fallidas, 0 omitidas |
| T37 | Hacer útiles todos los edificios desatendidos (escuela, hospital, banco, ayuntamiento) | hecha | 2026-12-30 11:37:01 build verde; 230 pruebas, 0 fallidas, 0 omitidas |
| T38 | Generar y registrar voces épicas en español con ElevenLabs para todas las unidades actuales | hecha | 2026-12-30 11:41:34 build verde; 234 pruebas, 0 fallidas, 0 omitidas |
| T39 | Funcionalidades y Objetivos de Lategame para Edificios Avanzados (Torre de Radar, Planta de Energía, Búnker) | hecha | 2026-12-30 11:46:25 build verde; 241 pruebas, 0 fallidas, 0 omitidas |
| T40 | Sistema de Diplomacia, Facciones Rival y Tienda Física de la Colonia (intercambio por recursos y Create) | hecha | 2026-12-30 11:52:50 build verde; 256 pruebas, 0 fallidas, 0 omitidas |

## Último resultado

Iteración 42 COMPLETADA: T40 — Sistema de Diplomacia, Facciones Rival y Tienda Física de la Colonia (intercambio por recursos y Create).

BUILD SUCCESSFUL; 256 pruebas, 0 fallidas, 0 omitidas

copiado rtscolony-0.1.0.jar (20565465 bytes, sha256 6ec628d630f9caa1…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
