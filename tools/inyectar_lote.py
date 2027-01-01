# -*- coding: utf-8 -*-
"""Inserta las peticiones de contenido masivo, modo historia procedural, moral, voces y lategame en AUTONOMO_COLA.json."""
import json
from pathlib import Path

COLA = Path(r"C:\Users\ESTUDIANTE\rtscolony\docs\AUTONOMO_COLA.json")
cola = json.loads(COLA.read_text(encoding="utf-8"))
existentes_titulos = {t["titulo"].strip().lower() for t in cola}

max_num = max([int(t["id"][1:]) for t in cola if t["id"].startswith("T") and t["id"][1:].isdigit()], default=32)

NUEVAS = [
    {
        "titulo": "Modo Historia Procedural con IA y Crónica de Colonia reactiva (lógica pura y SavedData)",
        "nota": "Solicitud masiva usuario",
        "detalle": "Implementa un motor de misiones procedimentales en español que genere arcos argumentales, misiones secundarias, recompensas y eventos narrativos basados en los eventos de la Crónica de Colonia y el estado actual de la colonia. Debe reaccionar a tus acciones (derrotas, hordas, edificios clave, escasez de recursos). Extrae la generación de misiones a lógica pura testeable con JUnit (sin llamadas en tiempo de ejecución a la API para evitar bloqueos, usando plantillas estocásticas o generador determinista enriquecido por IA/perfiles). Actualiza README.md y docs/DISENO_JUEGO.md."
    },
    {
        "titulo": "Interfaz de Misiones y Modo Historia (integrada en RtsScreen existente)",
        "nota": "Solicitud masiva usuario",
        "detalle": "Añade una pestaña o panel ligero en RtsScreen.java (o un atajo dedicado sin saturar la pantalla) para consultar las misiones procedimentales activas, la historia actual de la Frontera, el progreso del modo historia y las recompensas pendientes. Sigue las normas de UI de la Frontera (ámbar, hormigón, sin parpadeos ni solapamientos). Añade tests de lógica de UI/estado y documenta en README.md."
    },
    {
        "titulo": "Sistema de Órdenes Avanzadas a Unidades (formaciones, patrulla y retaguardia)",
        "nota": "Solicitud masiva usuario",
        "detalle": "Mejora el sistema de órdenes en SoldierEntity.java / RtsScreen.java permitiendo asignar formaciones tácticas (línea, cuña, dispersos), rutas de patrulla entre puntos de control y comportamiento de retaguardia/atrincheramiento. Extrae el cálculo de formaciones y ruteo a métodos puros con tests JUnit. Documenta en README.md y docs/DISENO_JUEGO.md; comportamiento exacto en partida pendiente de prueba humana."
    },
    {
        "titulo": "Sistema de Moral de la Ciudad (impacto de hambre, hordas, bajas e iluminación)",
        "nota": "Solicitud masiva usuario",
        "detalle": "Implementa un subsistema de moral persistente en Colony.java que fluctúa según las raciones de comida, las bajas de civiles y soldados, las hordas recientes, la luz y el estado de los edificios públicos. Una moral baja reduce la eficiencia de los trabajadores o causa huelgas/deserciones; una moral alta otorga bonificaciones de producción y defensa. Extrae la fórmula de moral a lógica pura testeable con JUnit. Añade avisos épicos y actualiza README.md."
    },
    {
        "titulo": "Hacer útiles todos los edificios desatendidos (escuela, hospital, banco, ayuntamiento)",
        "nota": "Solicitud masiva usuario",
        "detalle": "Conecta y dota de efectos mecánicos profundos y medibles a los edificios que hoy tienen poco uso: el Banco genera intereses de oro o permite préstamos regulados; la Escuela acelera de verdad la investigación global; el Ayuntamiento desbloquea decretos o leyes cívicas de colonia; el Hospital reduce permanentemente el porcentaje de bajas de tropas y acelera civiles heridos. Extrae todas las reglas a lógica pura testeable con JUnit, mantén compatibilidad de guardados y actualiza README.md."
    },
    {
        "titulo": "Generar y registrar voces épicas en español con ElevenLabs para todas las unidades actuales",
        "nota": "Solicitud masiva usuario",
        "detalle": "Amplía tools/voces_elevenlabs_manifest.json con líneas de voz en español y tono Frontera para cada tipo de tropa (milicia, lancero, arquero, fusileros, etc.) cubriendo selección, ataque, retirada y baja. Ejecuta o simula con el manifiesto actualizado, registra los nuevos .ogg en sounds.json y conéctalos a UnitVoice.java sin saturar el canal de audio. Respeta el límite de créditos y la caché por hash. Documenta en README.md."
    },
    {
        "titulo": "Funcionalidades y Objetivos de Lategame para Edificios Avanzados (Torre de Radar, Planta de Energía, Búnker)",
        "nota": "Solicitud masiva usuario",
        "detalle": "Añade mecánicas de lategame para edificios avanzados: la Torre de Radar revela hordas y nidos lejanos con mucha antelación o permite marcar objetivos de bombardeo/artillería; la Planta de Energía o Generador eléctrico alimenta luces automáticas, torretas defensivas o fábricas avanzadas con carbón/combustible; los Búnkeres pesados otorgan protección balística masiva. Extrae las mecánicas a lógica pura con tests JUnit, persiste el estado de energía/radar de forma compatible y actualiza README.md."
    }
]

for t in NUEVAS:
    if t["titulo"].strip().lower() in existentes_titulos:
        continue
    max_num += 1
    tid = f"T{max_num}"
    item = {
        "id": tid,
        "titulo": t["titulo"],
        "estado": "pendiente",
        "nota": t["nota"],
        "detalle": t["detalle"]
    }
    cola.append(item)
    existentes_titulos.add(t["titulo"].strip().lower())
    print(f"Añadida {tid}: {t['titulo']}")

COLA.write_text(json.dumps(cola, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(f"Cola actualizada correctamente. Total de tareas autónomas: {sum(1 for t in cola if t.get('estado') == 'pendiente' and not t.get('humano'))}")
