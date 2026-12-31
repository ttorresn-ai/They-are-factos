#!/usr/bin/env python3
"""Runner autónomo de RTS Colony (sin dependencias externas).

Comandos:
  py -3 tools/autonomia.py estado
      Consulta y muestra el saldo de DeepSeek y los créditos de ElevenLabs.
  py -3 tools/autonomia.py iterar [--tarea TEXTO] [--local] [--sin-voz] [--sin-copiar]
      Ejecuta una iteración: presupuesto -> agente -> build/tests -> copia del jar -> registro.
  py -3 tools/autonomia.py bucle --max N [--local] [--sin-voz] [--sin-copiar]
  py -3 tools/autonomia.py bucle --hasta-presupuesto [--local] [--sin-voz] [--sin-copiar]
      Repite iteraciones con las tareas pendientes de docs/AUTONOMO_COLA.json.
      --hasta-presupuesto no tiene tope: sigue hasta agotar saldo/créditos, acabar la cola o un fallo de API;
      una tarea que falle tras los reintentos queda bloqueada y se pasa a la siguiente.
      Las tareas con "humano": true o estado "requiere_humano" se saltan.
      --sin-voz ignora ElevenLabs (solo para tareas sin audio).
      RTS_AGENTE_MODELO elige el modelo de opencode (p. ej. deepseek/deepseek-flash); sin él, el de por defecto.

Variables de entorno:
  DEEPSEEK_API_KEY, ELEVENLABS_API_KEY   claves (nunca se escriben en el repo)
  RTS_PRESUPUESTO_MIN_USD                reserva mínima DeepSeek (0.50 por defecto)
  RTS_CREDITOS_MIN                       reserva mínima ElevenLabs (6000 por defecto)
  RTS_AGENTE                             comando del agente; por defecto: opencode run --auto
  RTS_AGENTE_MODELO                      p. ej. deepseek/deepseek-chat (opcional)
  RTS_AGENTE_TIMEOUT                     segundos por llamada al agente (1800 por defecto)
  RTS_REINTENTOS                         reintentos si falla el build (2 por defecto)
  RTS_DESTINO_MODS                       carpeta de mods de Minecraft (por defecto la instancia mymod)

`--local` permite ejecutar el agente sin claves (no se puede comprobar el saldo).
"""
from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DOCS = ROOT / "docs"
LOGS = DOCS / "autonomo_logs"
COLA = DOCS / "AUTONOMO_COLA.json"
ESTADO = DOCS / "AUTONOMO_ESTADO.md"
BITACORA = DOCS / "AUTONOMO_LOG.md"
DEFAULT_MODS = Path.home() / "AppData" / "Roaming" / ".minecraft" / "versions" / "mymod" / "mods"

MIN_USD = float(os.environ.get("RTS_PRESUPUESTO_MIN_USD", "0.50"))
MIN_CREDITOS = float(os.environ.get("RTS_CREDITOS_MIN", "6000"))
AGENTE_TIMEOUT = int(os.environ.get("RTS_AGENTE_TIMEOUT", "1800"))
REINTENTOS = int(os.environ.get("RTS_REINTENTOS", "2"))
BUILD_TIMEOUT = 900


def utf8_stdout() -> None:
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8", errors="replace")
        except Exception:
            pass


def now() -> str:
    return dt.datetime.now().strftime("%Y-%m-%d %H:%M:%S")


def load_json(path: Path, default):
    if not path.exists():
        return default
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return default


def save_json(path: Path, data) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def http_json(method: str, url: str, headers: dict, body: dict | None = None, timeout: int = 25):
    data = None if body is None else json.dumps(body).encode("utf-8")
    req = urllib.request.Request(url, data=data, method=method)
    for k, v in headers.items():
        req.add_header(k, v)
    if body is not None:
        req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        raw = resp.read().decode("utf-8", errors="replace")
        return json.loads(raw) if raw.strip() else {}


# ---------- Presupuesto ----------

def deepseek_balance() -> dict:
    key = os.environ.get("DEEPSEEK_API_KEY", "").strip()
    if not key:
        return {"ok": None, "error": "sin DEEPSEEK_API_KEY"}
    base = os.environ.get("DEEPSEEK_BASE_URL", "https://api.deepseek.com").rstrip("/")
    try:
        data = http_json("GET", base + "/user/balance", {"Authorization": "Bearer " + key})
    except urllib.error.HTTPError as e:
        return {"ok": False, "error": f"HTTP {e.code}"}
    except Exception as e:  # red, DNS, timeout
        return {"ok": False, "error": type(e).__name__}
    infos = data.get("balance_infos") or []
    chosen = next((i for i in infos if str(i.get("currency", "")).upper() == "USD"), infos[0] if infos else None)
    if not chosen:
        return {"ok": False, "error": "respuesta sin balance_infos"}
    try:
        amount = float(chosen.get("total_balance", "0"))
    except (TypeError, ValueError):
        return {"ok": False, "error": "balance no numérico"}
    return {"ok": True, "usd": amount, "currency": chosen.get("currency", "?"),
            "disponible": bool(data.get("is_available", True))}


def eleven_credits() -> dict:
    key = os.environ.get("ELEVENLABS_API_KEY", "").strip()
    if not key:
        return {"ok": None, "error": "sin ELEVENLABS_API_KEY"}
    base = os.environ.get("ELEVENLABS_BASE_URL", "https://api.elevenlabs.io").rstrip("/")
    try:
        data = http_json("GET", base + "/v1/user/subscription", {"xi-api-key": key})
    except urllib.error.HTTPError as e:
        detalle = ""
        try:
            cuerpo = json.loads(e.read().decode("utf-8", errors="replace"))
            d = cuerpo.get("detail", cuerpo) if isinstance(cuerpo, dict) else cuerpo
            if isinstance(d, dict):
                detalle = str(d.get("status") or d.get("message") or "")
            elif isinstance(d, str):
                detalle = d
        except Exception:
            pass
        if e.code == 401:
            extra = f": {detalle}" if detalle else ""
            return {"ok": False, "error": f"HTTP 401, clave rechazada{extra}"}
        return {"ok": False, "error": f"HTTP {e.code}" + (f" ({detalle})" if detalle else "")}
    except Exception as e:
        return {"ok": False, "error": type(e).__name__}
    try:
        limit = int(data.get("character_limit") or 0)
        used = int(data.get("character_count") or 0)
    except (TypeError, ValueError):
        return {"ok": False, "error": "respuesta sin límite/consumo"}
    return {"ok": True, "restantes": limit - used, "limite": limit, "usados": used,
            "reserva": max(MIN_CREDITOS, limit * 0.2)}


def fmt_ds(ds: dict) -> str:
    if ds.get("ok") is None:
        return "sin clave (desconocido)"
    if not ds.get("ok"):
        return f"error al consultar ({ds.get('error')})"
    return f"US$ {ds['usd']:.2f} {ds.get('currency', '')} (reserva US$ {MIN_USD:.2f})"


def fmt_el(el: dict) -> str:
    if el.get("ok") is None:
        return "sin clave (desconocido)"
    if not el.get("ok"):
        return f"error al consultar ({el.get('error')})"
    return f"{el['restantes']} créditos restantes de {el['limite']} (reserva {el['reserva']:.0f})"


def budget_report() -> dict:
    ds, el = deepseek_balance(), eleven_credits()
    motivos: list[str] = []
    if ds.get("ok") is True:
        if not ds.get("disponible", True):
            motivos.append("DeepSeek marca la cuenta como no disponible")
        if ds["usd"] < MIN_USD:
            motivos.append(f"saldo DeepSeek US$ {ds['usd']:.2f} por debajo de la reserva US$ {MIN_USD:.2f}")
    if el.get("ok") is True and el["restantes"] < el["reserva"]:
        motivos.append(f"créditos ElevenLabs {el['restantes']} por debajo de la reserva {el['reserva']:.0f}")
    return {"deepseek": ds, "elevenlabs": el, "motivos": motivos}


def imprimir_presupuesto(rep: dict, sin_voz: bool = False) -> None:
    print("DeepSeek:   " + fmt_ds(rep["deepseek"]))
    print("ElevenLabs: " + fmt_el(rep["elevenlabs"]) + (" (ignorado con --sin-voz)" if sin_voz else ""))
    for m in rep["motivos"]:
        if sin_voz and "ElevenLabs" in m:
            continue
        print("ALTO: " + m)


def comprobar_para_gastar(local: bool, sin_voz: bool = False) -> tuple[bool, str, dict]:
    """Devuelve (puede_gastar, motivo, informe).

    `sin_voz` permite iterar solo con DeepSeek aunque ElevenLabs falle o esté por debajo de la reserva;
    nunca gastaría créditos de voz en esa iteración.
    """
    rep = budget_report()
    ds = rep["deepseek"]
    if not local:
        if ds.get("ok") is None:
            return False, "Falta DEEPSEEK_API_KEY: no se puede invocar al agente ni vigilar el saldo (usa --local para saltarlo)", rep
        if not ds.get("ok"):
            return False, "No se pudo consultar el saldo de DeepSeek: " + str(ds.get("error")), rep
        if ds.get("ok") is True and ds["usd"] < MIN_USD:
            return False, f"Saldo DeepSeek US$ {ds['usd']:.2f} por debajo de la reserva US$ {MIN_USD:.2f}", rep
        if ds.get("ok") is True and not ds.get("disponible", True):
            return False, "DeepSeek marca la cuenta como no disponible", rep
        if not sin_voz:
            el = rep["elevenlabs"]
            if el.get("ok") is False:
                return False, "No se pudieron consultar los créditos de ElevenLabs: " + str(el.get("error")), rep
            if el.get("ok") is True and el["restantes"] < el["reserva"]:
                return False, f"Créditos ElevenLabs {el['restantes']} por debajo de la reserva {el['reserva']:.0f}", rep
    motivos = [m for m in rep["motivos"] if not (sin_voz and "ElevenLabs" in m)]
    if motivos and not local:
        return False, "; ".join(motivos), rep
    return True, "", rep


# ---------- Cola y documentos ----------

def cargar_cola() -> list[dict]:
    cola = load_json(COLA, [])
    return cola if isinstance(cola, list) else []


def escribir_estado(rep: dict, mensaje: str = "") -> None:
    cola = cargar_cola()
    lineas = [
        "# Estado de la automatización — RTS Colony",
        "",
        f"Actualizado: {now()}",
        "",
        "## Presupuesto",
        f"- DeepSeek: {fmt_ds(rep['deepseek'])}",
        f"- ElevenLabs: {fmt_el(rep['elevenlabs'])}",
        f"- Umbrales: reserva DeepSeek US$ {MIN_USD:.2f}; reserva ElevenLabs {MIN_CREDITOS:.0f} créditos o 20 % del plan.",
        "",
        "## Cola de tareas (`docs/AUTONOMO_COLA.json`)",
        "",
        "| ID | Tarea | Estado | Nota |",
        "|---|---|---|---|",
    ]
    for t in cola:
        lineas.append(f"| {t.get('id', '?')} | {t.get('titulo', '')} | {t.get('estado', 'pendiente')} | {t.get('nota', '')} |")
    if not cola:
        lineas.append("| — | Sin tareas en la cola | — | Añade tareas a `docs/AUTONOMO_COLA.json` |")
    lineas += ["", "## Último resultado", "", mensaje or "Sin ejecuciones del runner todavía.", ""]
    DOCS.mkdir(parents=True, exist_ok=True)
    ESTADO.write_text("\n".join(lineas), encoding="utf-8")


def append_bitacora(texto: str) -> None:
    DOCS.mkdir(parents=True, exist_ok=True)
    if not BITACORA.exists():
        BITACORA.write_text("# Bitácora autónoma — RTS Colony\n", encoding="utf-8")
    with BITACORA.open("a", encoding="utf-8") as f:
        f.write("\n" + texto.rstrip() + "\n")


def siguiente_tarea(cola: list[dict]) -> dict | None:
    """Primera tarea pendiente que el agente puede hacer solo (las humanas se saltan)."""
    return next((t for t in cola if t.get("estado", "pendiente") == "pendiente" and not t.get("humano")), None)


def siguiente_numero() -> int:
    """Número de iteración siguiente según la bitácora (1 si está vacía)."""
    if not BITACORA.exists():
        return 1
    try:
        nums = [int(m.group(1)) for m in re.finditer(r"^## Iteración (\d+)", BITACORA.read_text(encoding="utf-8"), re.M)]
    except (OSError, ValueError):
        return 1
    return max(nums, default=0) + 1


def guardar_resultado_tarea(tarea: dict | None, estado: str, nota: str) -> None:
    if tarea is None:
        return
    cola = cargar_cola()
    for t in cola:
        if t.get("id") == tarea.get("id"):
            t["estado"] = estado
            t["nota"] = nota[:300]
    save_json(COLA, cola)


# ---------- Agente, build, jar ----------

def construir_prompt(tarea: dict, extra: str = "") -> str:
    base = (
        "Trabajas solo dentro del repositorio RTS Colony. Lee AGENTS.md, docs/AUTONOMO_ESTADO.md y "
        "docs/DISENO_JUEGO.md antes de tocar nada. Tarea de esta iteración: "
        f"{tarea.get('id', '?')} — {tarea.get('titulo', '')}. "
        "Haz solo cambios relacionados con la tarea, mantén el juego compilando, añade o actualiza pruebas si "
        "tocas lógica pura y actualiza README.md si cambia el comportamiento. No toques claves ni archivos de "
        "configuración con secretos. No hagas commit. No ejecutes el juego. El runner compilará, pasará los tests, "
        "copiará el jar y registrará el resultado; termina con un resumen breve de archivos y pruebas."
    )
    detalle = str(tarea.get("detalle", "")).strip()
    if detalle:
        base += "\n\nAlcance y criterios de aceptación de esta tarea:\n" + detalle
    if extra:
        base += "\n\nEl intento anterior falló al compilar o pasar las pruebas. Corrige esto:\n" + extra[-4000:]
    return base


def comando_agente(prompt: str) -> tuple[list[str] | str, bool]:
    custom = os.environ.get("RTS_AGENTE", "").strip()
    if custom:
        return custom + " " + subprocess.list2cmdline([prompt]), True
    if os.name == "nt":
        # En Windows npm deja opencode, opencode.cmd y opencode.ps1; shutil.which("opencode") devuelve el
        # script sin extensión (sh) y CreateProcess falla con WinError 193. Hay que usar el .cmd/.bat/.exe.
        exe = next((p for name in ("opencode.cmd", "opencode.bat", "opencode.exe")
                    if (p := shutil.which(name))), None)
    else:
        exe = shutil.which("opencode")
    if not exe:
        raise FileNotFoundError("No se encontró el comando 'opencode' ni la variable RTS_AGENTE")
    args = ["run", "--auto", "--title", "RTS autonomo"]
    modelo = os.environ.get("RTS_AGENTE_MODELO", "").strip()
    if modelo:
        args += ["--model", modelo]
    args.append(prompt)
    if os.name == "nt" and exe.lower().endswith((".cmd", ".bat")):
        return ["cmd", "/c", exe, *args], False
    return [exe, *args], False


def ejecutar_agente(prompt: str, iter_no: int, intento: int) -> tuple[bool, str, Path]:
    LOGS.mkdir(parents=True, exist_ok=True)
    log = LOGS / f"iter-{iter_no}-agente-{intento}.log"
    cmd, shell = comando_agente(prompt)
    try:
        with log.open("w", encoding="utf-8", errors="replace") as out:
            proc = subprocess.run(cmd, cwd=ROOT, shell=shell, stdout=out, stderr=subprocess.STDOUT,
                                  timeout=AGENTE_TIMEOUT)
        ok = proc.returncode == 0
        return ok, f"código {proc.returncode}", log
    except subprocess.TimeoutExpired:
        return False, f"tiempo agotado tras {AGENTE_TIMEOUT}s", log
    except OSError as e:
        return False, f"no se pudo ejecutar el agente: {e}", log


def ejecutar_build(iter_no: int, intento: int) -> tuple[bool, str, Path, dict]:
    LOGS.mkdir(parents=True, exist_ok=True)
    log = LOGS / f"iter-{iter_no}-build-{intento}.log"
    if os.name == "nt":
        cmd = ["cmd", "/c", str(ROOT / "gradlew.bat"), "build", "--console=plain"]
    else:
        cmd = [str(ROOT / "gradlew"), "build", "--console=plain"]
    try:
        with log.open("w", encoding="utf-8", errors="replace") as out:
            proc = subprocess.run(cmd, cwd=ROOT, stdout=out, stderr=subprocess.STDOUT, timeout=BUILD_TIMEOUT)
        texto = log.read_text(encoding="utf-8", errors="replace")
        resumen = resumen_tests()
        if proc.returncode == 0 and "BUILD SUCCESSFUL" in texto:
            return True, f"BUILD SUCCESSFUL; {resumen}", log, resumen
        cola = "\n".join([ln for ln in texto.splitlines() if re.search(r"error:|FAILED|AssertionFailed|Exception|BUILD ", ln)][-25:])
        return False, f"build falló (código {proc.returncode}); {resumen}\n{cola}", log, resumen
    except subprocess.TimeoutExpired:
        return False, f"build agotó {BUILD_TIMEOUT}s", log, {}


def resumen_tests() -> str:
    import xml.etree.ElementTree as ET
    total = fallos = errores = omitidos = 0
    for xml in (ROOT / "build" / "test-results" / "test").glob("TEST-*.xml"):
        try:
            raiz = ET.parse(xml).getroot()
        except ET.ParseError:
            continue
        total += int(raiz.attrib.get("tests", 0))
        fallos += int(raiz.attrib.get("failures", 0))
        errores += int(raiz.attrib.get("errors", 0))
        omitidos += int(raiz.attrib.get("skipped", 0))
    if total == 0:
        return "sin pruebas ejecutadas"
    return f"{total} pruebas, {fallos + errores} fallidas, {omitidos} omitidas"


def copiar_jar(destino: Path, iter_no: int) -> str:
    libs = ROOT / "build" / "libs"
    jars = sorted((p for p in libs.glob("rtscolony-*.jar")
                   if not p.name.endswith(("-sources.jar", "-javadoc.jar"))), key=lambda p: p.stat().st_mtime)
    if not jars:
        return "no se encontró ningún jar en build/libs"
    jar = jars[-1]
    destino.mkdir(parents=True, exist_ok=True)
    # Quita versiones anteriores con el mismo nombre base para no dejar jars viejos conviviendo.
    for old in destino.glob("rtscolony-*.jar"):
        if old.name != jar.name:
            old.unlink()
    target = destino / jar.name
    shutil.copy2(jar, target)
    digest = hashlib.sha256(target.read_bytes()).hexdigest()
    return f"copiado {jar.name} ({jar.stat().st_size} bytes, sha256 {digest[:16]}…) a {destino}"


# ---------- Iteraciones ----------

def una_iteracion(tarea: dict | None, local: bool, copiar: bool, iter_no: int, destino: Path,
                  sin_voz: bool = False) -> tuple[bool, str, bool]:
    """Devuelve (completada, mensaje, parada). `parada` es True si hay que dejar de iterar (presupuesto/cola vacía)."""
    inicio = now()
    ok, motivo, rep_antes = comprobar_para_gastar(local, sin_voz)
    imprimir_presupuesto(rep_antes, sin_voz)
    if not ok:
        mensaje = "Iteración detenida antes de gastar: " + motivo
        append_bitacora(f"## Iteración {iter_no} — {inicio}\n- Resultado: DETENIDA\n- Motivo: {motivo}\n")
        escribir_estado(rep_antes, mensaje)
        return False, mensaje, True

    if tarea is None:
        mensaje = "No hay tareas pendientes en docs/AUTONOMO_COLA.json"
        append_bitacora(f"## Iteración {iter_no} — {inicio}\n- Resultado: SIN TAREAS\n")
        escribir_estado(rep_antes, mensaje)
        return False, mensaje, True

    print(f"Iteración {iter_no}: {tarea.get('id')} — {tarea.get('titulo')}")
    extra = ""
    build_ok = False
    motivo_build = ""
    resumen = "sin pruebas ejecutadas"
    agente_ok_alguna = False
    sin_presupuesto_para_reintentar = False
    ultimo_detalle_agente = "sin intentos"
    for intento in range(1, REINTENTOS + 2):
        ok_agente, detalle_agente, log_agente = ejecutar_agente(construir_prompt(tarea, extra), iter_no, intento)
        ultimo_detalle_agente = detalle_agente
        print(f"  agente intento {intento}: {detalle_agente} ({log_agente.name})")
        build_ok, motivo_build, log_build, resumen = ejecutar_build(iter_no, intento)
        print(f"  build intento {intento}: {'verde' if build_ok else 'rojo'} — {motivo_build.splitlines()[0]}")
        if ok_agente and build_ok:
            agente_ok_alguna = True
            break
        if not ok_agente:
            # Un build verde con el agente caído no completa la tarea: el repo puede estar igual que antes.
            build_ok = False
            motivo_build = f"el agente falló ({detalle_agente}); build: {motivo_build}"
        else:
            agente_ok_alguna = True
        extra = motivo_build
        # Antes de reintentar, comprobar que aún hay presupuesto para otra llamada.
        if intento <= REINTENTOS and not local:
            sigue, causa, _ = comprobar_para_gastar(False, sin_voz)
            if not sigue:
                motivo_build += "\nSin presupuesto para reintentar: " + causa
                sin_presupuesto_para_reintentar = True
                break

    # Si el agente nunca llegó a responder (clave rechazada, modelo inexistente, red, timeout), el fallo es
    # de infraestructura, no de la tarea: se deja pendiente para otro intento y el bucle se detiene, en vez de
    # ir marcando bloqueada toda la cola. Si el agente trabajó pero el build quedó rojo, la tarea sí se bloquea.
    fallo_infra = not agente_ok_alguna
    parada = fallo_infra or sin_presupuesto_para_reintentar
    rep_despues = budget_report()
    ds_antes, ds_despues = rep_antes["deepseek"], rep_despues["deepseek"]
    el_antes, el_despues = rep_antes["elevenlabs"], rep_despues["elevenlabs"]
    costo_ds = (f"US$ {ds_antes['usd'] - ds_despues['usd']:.4f}" if ds_antes.get("ok") and ds_despues.get("ok")
                else "desconocido")
    costo_el = (f"{el_antes['restantes'] - el_despues['restantes']} créditos" if el_antes.get("ok") and el_despues.get("ok")
                else "desconocido")
    copia = ""
    if build_ok:
        guardar_resultado_tarea(tarea, "hecha", f"{now()} build verde; {resumen}")
        if copiar:
            try:
                copia = copiar_jar(destino, iter_no)
            except OSError as e:
                copia = f"ERROR al copiar el jar: {e}"
                build_ok = False
    elif fallo_infra:
        guardar_resultado_tarea(tarea, "pendiente",
                                f"{now()} no se completó: el agente no respondió ({ultimo_detalle_agente}); "
                                "se reintentará en otra ejecución"[:280])
    elif sin_presupuesto_para_reintentar:
        guardar_resultado_tarea(tarea, "pendiente",
                                f"{now()} sin presupuesto para reintentar; build rojo: "
                                f"{motivo_build.splitlines()[0]}"[:280])
    else:
        guardar_resultado_tarea(tarea, "bloqueada", f"{now()} {motivo_build.splitlines()[0]}"[:280])

    linea_resultado = ("COMPLETADA" if build_ok else
                       ("DETENIDA (el agente no respondió)" if fallo_infra else
                        ("DETENIDA (sin presupuesto para reintentar)" if sin_presupuesto_para_reintentar else "FALLIDA")))
    modelo = os.environ.get("RTS_AGENTE_MODELO", "").strip() or "por defecto de opencode"
    registro = [
        f"## Iteración {iter_no} — {inicio}",
        f"- Tarea: {tarea.get('id')} — {tarea.get('titulo')}",
        f"- Modelo del agente: {modelo}",
        f"- Resultado: {linea_resultado}",
        f"- Build/tests: {'verde' if build_ok else 'rojo'} — {motivo_build.splitlines()[0] if motivo_build else 'sin detalle'}",
        f"- Jar: {copia or 'no copiado'}",
        f"- Costo observado: DeepSeek {costo_ds}; ElevenLabs {costo_el}",
        f"- Saldo restante: DeepSeek {fmt_ds(ds_despues)}; ElevenLabs {fmt_el(el_despues)}",
        f"- Logs: {LOGS}",
        "- Pendiente de probar en juego: todo cambio de jugabilidad o arte requiere partida humana.",
    ]
    append_bitacora("\n".join(registro))
    etiqueta = "COMPLETADA" if build_ok else ("DETENIDA" if parada else "FALLIDA")
    mensaje = (f"Iteración {iter_no} {etiqueta}: {tarea.get('id')} — "
               f"{tarea.get('titulo')}.\n\n{motivo_build}\n\n{copia}")
    escribir_estado(rep_despues, mensaje)
    return build_ok, mensaje, parada


def main() -> int:
    utf8_stdout()
    parser = argparse.ArgumentParser(description="Runner autónomo de RTS Colony")
    sub = parser.add_subparsers(dest="cmd", required=True)
    sub.add_parser("estado", help="Muestra el saldo de las APIs")
    p_iter = sub.add_parser("iterar", help="Ejecuta una iteración")
    p_iter.add_argument("--tarea", help="Trabajo libre en vez de tomar la primera tarea pendiente")
    p_iter.add_argument("--local", action="store_true", help="Permite ejecutar sin claves/consulta de saldo")
    p_iter.add_argument("--sin-voz", action="store_true",
                        help="No exige ni vigila ElevenLabs (solo tareas sin audio)")
    p_iter.add_argument("--sin-copiar", action="store_true", help="No copia el jar a la carpeta de mods")
    p_iter.add_argument("--destino", default=os.environ.get("RTS_DESTINO_MODS", str(DEFAULT_MODS)))
    p_bucle = sub.add_parser("bucle", help="Ejecuta varias iteraciones")
    p_bucle.add_argument("--max", type=int, default=None,
                         help="Máximo de iteraciones (por defecto 3; con --hasta-presupuesto no hay tope)")
    p_bucle.add_argument("--hasta-presupuesto", action="store_true",
                         help="Sigue con las tareas pendientes hasta agotar el presupuesto o la cola; si el build "
                              "sigue rojo tras los reintentos la marca bloqueada y pasa a la siguiente; si el "
                              "agente no responde (API/clave/modelo/red) se detiene y deja la tarea pendiente")
    p_bucle.add_argument("--local", action="store_true")
    p_bucle.add_argument("--sin-voz", action="store_true",
                         help="No exige ni vigila ElevenLabs (solo tareas sin audio)")
    p_bucle.add_argument("--sin-copiar", action="store_true")
    p_bucle.add_argument("--destino", default=os.environ.get("RTS_DESTINO_MODS", str(DEFAULT_MODS)))
    args = parser.parse_args()

    if args.cmd == "estado":
        rep = budget_report()
        imprimir_presupuesto(rep)
        if not ESTADO.exists():
            escribir_estado(rep)
        return 1 if rep["motivos"] else 0

    if args.cmd == "iterar":
        if args.tarea:
            tarea = {"id": "libre", "titulo": args.tarea}
        else:
            tarea = siguiente_tarea(cargar_cola())
        ok, mensaje, _parada = una_iteracion(tarea, args.local, not args.sin_copiar, siguiente_numero(),
                                             Path(args.destino), args.sin_voz)
        print(mensaje)
        return 0 if ok else 1

    if args.cmd == "bucle":
        tope = args.max if args.max is not None else (None if args.hasta_presupuesto else 3)
        hechas = 0
        while tope is None or hechas < tope:
            tarea = siguiente_tarea(cargar_cola())
            if tarea is None:
                print("No quedan tareas pendientes en la cola. Añade más a docs/AUTONOMO_COLA.json.")
                return 0
            ok, mensaje, parada = una_iteracion(tarea, args.local, not args.sin_copiar, siguiente_numero(),
                                                Path(args.destino), args.sin_voz)
            print(mensaje)
            hechas += 1
            if not ok:
                if parada or not args.hasta_presupuesto:
                    print("Bucle detenido tras una iteración fallida o sin presupuesto.")
                    return 1
                print(f"  {tarea.get('id')} quedó bloqueada; continúo con la siguiente tarea.")
        return 0
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
