#!/usr/bin/env python3
"""Voces épicas off-line con ElevenLabs (gasto mínimo de créditos).

Uso:
  py -3 tools/voces_elevenlabs.py --simular
  py -3 tools/voces_elevenlabs.py [--max-caracteres 2500]

- Lee las frases de tools/voces_elevenlabs_manifest.json.
- Reutiliza la caché por hash (texto + voz + modelo): nunca vuelve a pagar por una frase ya generada.
- Genera MP3 con ElevenLabs y lo convierte a OGG Vorbis (requiere ffmpeg) en
  src/main/resources/assets/rtscolony/sounds/voice/.
- Necesita ELEVENLABS_API_KEY en el entorno; la clave nunca se guarda en el repo.
- Respeta un tope de caracteres por ejecución para no agotar el plan Starter de golpe.
- Registra en sounds.json los avisos ya generados con el prefijo `aviso.<resto>` (por ejemplo
  `aviso_horda_1` -> `aviso.horda_1`), conservando el resto de eventos. El juego los reproduce
  con VozEpica/AvisosVoz en los avisos de horda, victoria y derrota.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import shutil
import subprocess
import sys
import tempfile
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = Path(__file__).resolve().parent / "voces_elevenlabs_manifest.json"
CACHE = Path(__file__).resolve().parent / "voces_elevenlabs_cache.json"
OUT = ROOT / "src" / "main" / "resources" / "assets" / "rtscolony" / "sounds" / "voice"
SOUNDS = ROOT / "src" / "main" / "resources" / "assets" / "rtscolony" / "sounds.json"
MODEL = os.environ.get("ELEVENLABS_MODELO", "eleven_flash_v2_5")
DEFAULT_VOICES = {
    "Charon": "pNInz6obpgDQGcFmaJgB",  # Adam
    "Orus": "TxGEqnHWrfWFTfGW9XjX",    # Josh
    "Kore": "21m00Tcm4TlvDq8ikWAM",    # Rachel
    "Aoede": "EXAVITQu4vr4xnSDxMaL",   # Bella
}


def voice_id(entry: dict) -> str:
    direct = str(entry.get("voice_id", "")).strip()
    if direct:
        return direct
    name = str(entry.get("voz", "Charon")).strip()
    return DEFAULT_VOICES.get(name, name)


def load_cache() -> dict:
    try:
        data = json.loads(CACHE.read_text(encoding="utf-8"))
        return data if isinstance(data, dict) else {}
    except (OSError, ValueError):
        return {}


def guardar_cache(cache: dict) -> None:
    CACHE.write_text(json.dumps(cache, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def clave(entry: dict) -> tuple[str, str]:
    vid = voice_id(entry)
    modelo = str(entry.get("modelo", MODEL))
    texto = str(entry.get("texto", "")).strip()
    huella = hashlib.sha256(f"{texto}|{vid}|{modelo}".encode("utf-8")).hexdigest()
    return str(entry["id"]), huella


def generar_mp3(texto: str, vid: str, modelo: str, key: str, destino: Path) -> bytes:
    base = os.environ.get("ELEVENLABS_BASE_URL", "https://api.elevenlabs.io").rstrip("/")
    url = f"{base}/v1/text-to-speech/{vid}?output_format=mp3_44100_128"
    body = {
        "text": texto,
        "model_id": modelo,
        "voice_settings": {"stability": 0.5, "similarity_boost": 0.75, "style": 0.35,
                           "use_speaker_boost": True},
    }
    req = urllib.request.Request(url, data=json.dumps(body).encode("utf-8"), method="POST", headers={
        "xi-api-key": key, "Content-Type": "application/json", "Accept": "audio/mpeg"})
    try:
        with urllib.request.urlopen(req, timeout=90) as resp:
            audio = resp.read()
        destino.write_bytes(audio)
        return audio
    except urllib.error.HTTPError as e:
        detalle = ""
        try:
            data = json.loads(e.read().decode("utf-8", errors="replace"))
            d = data.get("detail", {})
            detalle = d.get("message", "") if isinstance(d, dict) else str(d)
        except Exception:
            pass
        raise RuntimeError(f"ElevenLabs HTTP {e.code} {detalle}".strip())


def convertir_ogg(mp3: Path, ogg: Path) -> None:
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        raise RuntimeError("ffmpeg no está en el PATH")
    ogg.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run([ffmpeg, "-y", "-loglevel", "error", "-i", str(mp3), "-c:a", "libvorbis", "-q:a", "4",
                    str(ogg)], check=True)


def evento_sounds(entry_id: str) -> str:
    """aviso_horda_1 -> aviso.horda_1; unidad_soldado_ataque -> unidad.soldado.ataque."""
    if entry_id.startswith("aviso_"):
        return "aviso." + entry_id[len("aviso_"):]
    if entry_id.startswith("unidad_"):
        resto = entry_id[len("unidad_"):]
        if "_" in resto:
            perfil, evento = resto.split("_", 1)
            return "unidad." + perfil + "." + evento
        return "unidad." + resto
    return "voz.extra." + entry_id


def registrar_sounds(entries: list[dict]) -> int:
    """Da de alta en sounds.json los audios presentes, sin tocar los demás eventos."""
    try:
        events = json.loads(SOUNDS.read_text(encoding="utf-8"))
        if not isinstance(events, dict):
            events = {}
    except (OSError, ValueError):
        events = {}
    changed = 0
    for entry in entries:
        cid = str(entry.get("id", "")).strip()
        if not cid or not (OUT / f"{cid}.ogg").exists():
            continue
        key = evento_sounds(cid)
        value = {"sounds": [f"rtscolony:voice/{cid}"]}
        if events.get(key) != value:
            events[key] = value
            changed += 1
    if changed:
        SOUNDS.write_text(json.dumps(events, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    return changed


def main() -> int:
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8", errors="replace")
        except Exception:
            pass
    parser = argparse.ArgumentParser(description="Genera voces ElevenLabs con caché y tope de créditos")
    parser.add_argument("--simular", action="store_true", help="Solo muestra qué se generaría y cuántos caracteres")
    parser.add_argument("--max-caracteres", type=int, default=int(os.environ.get("RTS_MAX_CARACTERES_VOZ", "2500")))
    parser.add_argument("--manifest", default=str(MANIFEST))
    args = parser.parse_args()

    manifest = Path(args.manifest)
    if not manifest.exists():
        print(f"No existe el manifiesto: {manifest}")
        return 2
    try:
        entries = json.loads(manifest.read_text(encoding="utf-8"))
    except ValueError as e:
        print(f"Manifiesto inválido: {e}")
        return 2
    if not isinstance(entries, list):
        print("El manifiesto debe ser una lista de objetos {id, texto, voz}")
        return 2

    cache = load_cache()
    pendientes: list[tuple[dict, str, str, str]] = []
    for entry in entries:
        if not str(entry.get("id", "")).strip() or not str(entry.get("texto", "")).strip():
            print("Entrada ignorada: falta id o texto")
            continue
        cid, huella = clave(entry)
        ogg = OUT / f"{cid}.ogg"
        prev = cache.get(cid) or {}
        if prev.get("hash") == huella and ogg.exists():
            continue
        pendientes.append((entry, cid, huella, ogg))

    caracteres = sum(len(str(e.get("texto", "")).strip()) for e, *_ in pendientes)
    print(f"Frases en manifiesto: {len(entries)}; en caché: {len(entries) - len(pendientes)}; "
          f"pendientes: {len(pendientes)} ({caracteres} caracteres aprox.)")
    if not pendientes:
        cambios = registrar_sounds(entries)
        print("Nada que generar: todo está en caché." + (f" sounds.json actualizado ({cambios})." if cambios else ""))
        return 0
    if args.simular:
        for e, cid, _, _ in pendientes:
            print(f"  {cid}: {e.get('texto')}  [voz {e.get('voz', 'Charon')}, {len(str(e.get('texto')))} car.]")
        return 0
    key = os.environ.get("ELEVENLABS_API_KEY", "").strip()
    if not key:
        print("Falta ELEVENLABS_API_KEY en el entorno; no se llamó a la API.")
        return 2
    if caracteres > args.max_caracteres:
        print(f"Se necesitan {caracteres} caracteres y el tope por ejecución es {args.max_caracteres}. "
              "Sube --max-caracteres de forma consciente o recorta el manifiesto.")
        return 2

    gastados = 0
    for entry, cid, huella, ogg in pendientes:
        texto = str(entry["texto"]).strip()
        vid = voice_id(entry)
        modelo = str(entry.get("modelo", MODEL))
        try:
            with tempfile.TemporaryDirectory() as tmp:
                mp3 = Path(tmp) / f"{cid}.mp3"
                generar_mp3(texto, vid, modelo, key, mp3)
                convertir_ogg(mp3, ogg)
            cache[cid] = {"hash": huella, "archivo": str(ogg.relative_to(ROOT)).replace("\\", "/"),
                          "caracteres": len(texto), "modelo": modelo, "voz_id": vid}
            guardar_cache(cache)
            gastados += len(texto)
            print(f"  generado {cid}.ogg ({len(texto)} car.)")
        except (RuntimeError, subprocess.CalledProcessError, OSError) as e:
            print(f"  ERROR en {cid}: {e}")
            return 1
    cambios = registrar_sounds(entries)
    print(f"Listo: {gastados} caracteres usados en esta ejecución (caché guardada en {CACHE.name}; "
          f"sounds.json actualizado: {cambios}).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
