# -*- coding: utf-8 -*-
"""Añade la tarea T40 sobre guerra/diplomacia y tienda física de la colonia (Create + recursos)."""
import json
from pathlib import Path

COLA = Path(r"C:\Users\ESTUDIANTE\rtscolony\docs\AUTONOMO_COLA.json")
cola = json.loads(COLA.read_text(encoding="utf-8"))

nuevas = [
    {
        "titulo": "Sistema de Diplomacia, Facciones Rival y Tienda Física de la Colonia (intercambio por recursos y Create)",
        "nota": "Solicitud masiva usuario",
        "detalle": "Implementa un sistema dual: 1) Diplomacia y relaciones con facciones o enclaves rivales en la Frontera (pactos de no agresión, tributos y comercio). 2) Una Tienda Física de la Colonia (un edificio o mostrador interactivo donde el jugador acude en persona) con stock rotatorio de comida/recursos y catálogo fijo de objetos de Create (como engranajes, mecanismos, placas y piezas industriales) comprables gastando los recursos acumulados de la colonia con precios coherentes y balanceados. Extrae la lógica a métodos puros testeables con JUnit, persiste el inventario/stock de la tienda y relaciones diplomáticas de forma compatible, y actualiza README.md y docs/DISENO_JUEGO.md."
    }
]

max_num = max([int(t["id"][1:]) for t in cola if t["id"].startswith("T") and t["id"][1:].isdigit()], default=39)
max_num += 1
tid = f"T{max_num}"

item = {
    "id": tid,
    "titulo": nuevas[0]["titulo"],
    "estado": "pendiente",
    "nota": nuevas[0]["nota"],
    "detalle": nuevas[0]["detalle"]
}
cola.append(item)
COLA.write_text(json.dumps(cola, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(f"Añadida {tid}: {nuevas[0]['titulo']}")
print("Total de tareas en cola:", len(cola))
