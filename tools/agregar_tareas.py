# -*- coding: utf-8 -*-
"""Inserta o añade tareas específicas en docs/AUTONOMO_COLA.json con estado 'pendiente'."""
import json
from pathlib import Path

COLA = Path(r"C:\\Users\\ESTUDIANTE\\rtscolony\\docs\\AUTONOMO_COLA.json")

def agregar_tareas(nuevas):
    cola = json.loads(COLA.read_text(encoding="utf-8")) if COLA.exists() else []
    existentes = {t["id"] for t in cola}
    
    # Calcular siguiente ID libre (ej. T33, T34...)
    max_num = max([int(t["id"][1:]) for t in cola if t["id"].startswith("T") and t["id"][1:].isdigit()], default=32)
    
    for t in nuevas:
        max_num += 1
        tid = f"T{max_num}"
        if any(item.get("titulo", "").strip().lower() == t["titulo"].strip().lower() for item in cola):
            print(f"La tarea '{t['titulo']}' ya existe en la cola. Omitiendo.")
            continue
        
        item = {
            "id": tid,
            "titulo": t["titulo"],
            "estado": "pendiente",
            "nota": t.get("nota", "Añadida por el usuario"),
            "detalle": t.get("detalle", "")
        }
        cola.append(item)
        print(f"Añadida {tid}: {t['titulo']}")
        
    COLA.write_text(json.dumps(cola, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("Cola actualizada. Total de tareas:", len(cola))

if __name__ == "__main__":
    import sys
    # Ejemplo de uso interactivo o mediante argumentos
    print("Introduce los títulos de tus tareas específicas (línea en blanco para terminar):")
    nuevas = []
    while True:
        try:
            titulo = input("Título de la tarea: ").strip()
            if not titulo:
                break
            detalle = input("  Detalle o criterios de aceptación (opcional): ").strip()
            nuevas.append({"titulo": titulo, "detalle": detalle, "nota": "Solicitud manual de usuario"})
        except (KeyboardInterrupt, EOFError):
            break
    if nuevas:
        agregar_tareas(nuevas)
    else:
        print("No se añadió ninguna tarea.")
