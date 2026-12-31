# Bitácora autónoma — RTS Colony

Registro de iteraciones del runner (`tools/autonomia.py`) y de las sesiones manuales asimiladas.

## Iteración 1 — 2026-12-29 (manual, sin claves de API en el entorno)

- Tarea: montar la base autónoma (T1–T4): build reproducible, pruebas, runner/presupuesto, DeepSeek + ElevenLabs.
- Cambios:
  - `gradlew`, `gradlew.bat`, `gradle/wrapper/*` (Gradle 8.10.2) y `build.gradle` con JUnit 5/Gson de prueba.
  - `army/SoldierEntity.java`: `TaczGun.ready(this, target != null, false)` en la rama de pasajero de vehículo (error de compilación de la v52).
  - `ai/AiClient.java`: mensajes específicos para 402 (saldo insuficiente) y 429 (límite o saldo).
  - `ai/VoiceApi.java`: enrutado Gemini/ElevenLabs, cliente ElevenLabs PCM 24 kHz, mapeo de voces `voz_mapa`, errores claros.
  - `ai/AiService.java`: configuración nueva DeepSeek + ElevenLabs, compatibilidad con archivos Gemini/Groq anteriores, claves por entorno, prompt de NPC alineado con la Frontera post-apocalíptica.
  - `src/test/java/...`: 23 pruebas (Economía, Investigación, CrewPlan, DesignSpec, AiClient, VoiceApi).
  - `tools/autonomia.py`, `tools/voces_elevenlabs.py`, manifiesto de voces, `docs/*`, `.gitignore`.
  - `Research.java`: comentario corregido (el orden se guarda en long, hasta 64; la v52 ya tiene 42 entradas).
- Build/tests: `.\gradlew.bat clean build --console=plain` → BUILD SUCCESSFUL; 23 pruebas, 0 fallidas (2026-12-29 23:28 local).
- Jar: `build/libs/rtscolony-0.1.0.jar` (15 849 413 bytes, sha256 `7d2633a59f6f9c8c487c08d30dc66039e2e754f768480bcbf30aec3d19cdc8a1`), copiado a `...\.minecraft\versions\mymod\mods` y verificado por hash.
- Config de la instancia `mymod`: migrada a la plantilla DeepSeek + ElevenLabs (estaba vacía de claves); respaldo en `rtscolony-ia.properties.bak-groq-20261229`.
- Rúbrica: sin cambio de jugabilidad jugada; legibilidad de combate/gestión/arte no evaluada en partida.
- Pendiente de probar en juego: TODO (el proyecto nunca se ha abierto en un cliente con la v52; solo compilación y tests puros).
- Costo: DeepSeek US$ 0.00 (no había DEEPSEEK_API_KEY); ElevenLabs 0 créditos (no había ELEVENLABS_API_KEY).
- Saldo restante: desconocido para el runner (claves no presentes en el entorno).
- Siguiente tarea: T5 (caché de voz en disco), luego T7/T8 (simuladores de balance). T11 requiere humano.

## Iteración 2 — 2026-12-29 23:50:16
- Resultado: DETENIDA
- Motivo: No se pudieron consultar los créditos de ElevenLabs: HTTP 401

## Iteración 3 — 2026-12-29 23:52:34
- Resultado: DETENIDA
- Motivo: No se pudieron consultar los créditos de ElevenLabs: HTTP 401

## Iteración 4 — 2026-12-30 00:00:01
- Tarea: T5 — Caché de voz en disco (texto+voz+modelo) y fallback a texto
- Resultado: FALLIDA
- Build/tests: rojo — el agente falló (no se pudo ejecutar el agente: [WinError 193] %1 no es una aplicación Win32 válida); build: BUILD SUCCESSFUL; 23 pruebas, 0 fallidas, 0 omitidas
- Jar: no copiado
- Costo observado: DeepSeek US$ 0.0000; ElevenLabs 0 créditos
- Saldo restante: DeepSeek US$ 1.99 USD (reserva US$ 0.50); ElevenLabs 40000 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.


## Correcci?n ? 2026-12-30 (tras iteraci?n 4)
- Causa del fallo: en Windows `shutil.which("opencode")` devolv?a el script sin extensi?n (`npm\opencode`), que `CreateProcess` no puede ejecutar (`WinError 193`). El build s? qued? verde; no se gast? DeepSeek ni ElevenLabs.
- Arreglo en `tools/autonomia.py`: en Windows se lanza `opencode.cmd` (o `.bat`/`.exe`) mediante `cmd /c`.
- Verificado: `opencode.cmd --version` ? v2.6.7 y `run --help` acepta `--auto`, `--title`, `--model`. T5 devuelta a `pendiente` en `docs/AUTONOMO_COLA.json`.

## Iteración 5 — 2026-12-30 00:02:06
- Tarea: T5 — Caché de voz en disco (texto+voz+modelo) y fallback a texto
- Resultado: COMPLETADA
- Build/tests: verde — BUILD SUCCESSFUL; 27 pruebas, 0 fallidas, 0 omitidas
- Jar: copiado rtscolony-0.1.0.jar (15853187 bytes, sha256 28892ae4dcbbb2b0…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
- Costo observado: DeepSeek US$ 0.0000; ElevenLabs 0 créditos
- Saldo restante: DeepSeek US$ 1.99 USD (reserva US$ 0.50); ElevenLabs 40000 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.

## Iteración 6 — 2026-12-30 00:04:01
- Tarea: T6 — Conectar las voces ElevenLabs off-line a sounds.json/avisos de horda
- Resultado: COMPLETADA
- Build/tests: verde — BUILD SUCCESSFUL; 29 pruebas, 0 fallidas, 0 omitidas
- Jar: copiado rtscolony-0.1.0.jar (16111511 bytes, sha256 b624d00e132eebbd…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
- Costo observado: DeepSeek US$ 0.0000; ElevenLabs 71 créditos
- Saldo restante: DeepSeek US$ 1.99 USD (reserva US$ 0.50); ElevenLabs 39929 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.

## Iteración 7 — 2026-12-30 00:07:40
- Tarea: T7 — Simulador de economía: recuperación de inversión, mantenimiento y estrategia dominante
- Resultado: COMPLETADA
- Build/tests: verde — BUILD SUCCESSFUL; 37 pruebas, 0 fallidas, 0 omitidas
- Jar: copiado rtscolony-0.1.0.jar (16128114 bytes, sha256 c52d951ef96687b5…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
- Costo observado: DeepSeek US$ 0.0000; ElevenLabs 0 créditos
- Saldo restante: DeepSeek US$ 1.99 USD (reserva US$ 0.50); ElevenLabs 39929 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.

## Iteración 8 — 2026-12-30 00:17:02
- Tarea: T8 — Simulador de combate por composiciones y oleadas; detectar unidades dominantes
- Modelo del agente: deepseek/deepseek-flash
- Resultado: COMPLETADA
- Build/tests: verde — BUILD SUCCESSFUL; 49 pruebas, 0 fallidas, 0 omitidas
- Jar: copiado rtscolony-0.1.0.jar (16161937 bytes, sha256 772bb477339ac8e5…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
- Costo observado: DeepSeek US$ 0.0500; ElevenLabs 0 créditos
- Saldo restante: DeepSeek US$ 1.93 USD (reserva US$ 0.50); ElevenLabs 39929 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.

## Iteración 9 — 2026-12-30 00:25:43
- Tarea: T9 — Auditoría de legibilidad del combate y avisos de horda (texto/UI/sonido)
- Modelo del agente: deepseek/deepseek-flash
- Resultado: COMPLETADA
- Build/tests: verde — BUILD SUCCESSFUL; 65 pruebas, 0 fallidas, 0 omitidas
- Jar: copiado rtscolony-0.1.0.jar (16169118 bytes, sha256 4bcc007a84f5a309…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
- Costo observado: DeepSeek US$ 0.0400; ElevenLabs 0 créditos
- Saldo restante: DeepSeek US$ 1.88 USD (reserva US$ 0.50); ElevenLabs 39929 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.

## Iteración 10 — 2026-12-30 00:29:09
- Tarea: T10 — Pulido visual de la Frontera: coherencia de ruinas, iluminación y siluetas de edificios
- Modelo del agente: deepseek/deepseek-flash
- Resultado: COMPLETADA
- Build/tests: verde — BUILD SUCCESSFUL; 70 pruebas, 0 fallidas, 0 omitidas
- Jar: copiado rtscolony-0.1.0.jar (15486331 bytes, sha256 5fdea21ed4293656…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
- Costo observado: DeepSeek US$ 0.1000; ElevenLabs 0 créditos
- Saldo restante: DeepSeek US$ 1.78 USD (reserva US$ 0.50); ElevenLabs 39929 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.

## Iteración 11 — 2026-12-30 00:38:32
- Tarea: T12 — Aplicar el informe de economía de T7: ajustar costos, mantenimiento o ingresos y actualizar pruebas
- Modelo del agente: deepseek/deepseek-flash
- Resultado: COMPLETADA
- Build/tests: verde — BUILD SUCCESSFUL; 74 pruebas, 0 fallidas, 0 omitidas
- Jar: copiado rtscolony-0.1.0.jar (15486385 bytes, sha256 8454fd27c43045f1…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
- Costo observado: DeepSeek US$ 0.0400; ElevenLabs 0 créditos
- Saldo restante: DeepSeek US$ 1.74 USD (reserva US$ 0.50); ElevenLabs 39929 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.

## Iteración 12 — 2026-12-30 00:42:59
- Tarea: T13 — Aplicar el informe de combate de T8: corregir unidades dominantes o inútiles con pruebas
- Modelo del agente: deepseek/deepseek-flash
- Resultado: COMPLETADA
- Build/tests: verde — BUILD SUCCESSFUL; 76 pruebas, 0 fallidas, 0 omitidas
- Jar: copiado rtscolony-0.1.0.jar (15486383 bytes, sha256 f7a7e1d28eb2f037…) a C:\Users\ESTUDIANTE\AppData\Roaming\.minecraft\versions\mymod\mods
- Costo observado: DeepSeek US$ 0.0500; ElevenLabs 0 créditos
- Saldo restante: DeepSeek US$ 1.69 USD (reserva US$ 0.50); ElevenLabs 39929 créditos restantes de 40000 (reserva 8000)
- Logs: C:\Users\ESTUDIANTE\rtscolony\docs\autonomo_logs
- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.
