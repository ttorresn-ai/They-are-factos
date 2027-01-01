#!/usr/bin/env python3
"""Voces de las tropas, con personalidad al estilo de They Are Billions (frases propias).

Genera los .ogg, añade los eventos a sounds.json y escribe client/VoiceLines.java.
Ejecutar desde la raíz del proyecto:  python3 tools/voces.py CARPETA_DE_VOCES
Con --solo-java reescribe client/VoiceLines.java reutilizando los .ogg ya generados (no gasta TTS
ni toca sounds.json); útil al añadir unidades que reutilizan un perfil de voz existente.
Requiere numpy, ffmpeg, sherpa-onnx y, en CARPETA_DE_VOCES, los modelos Piper de sherpa-onnx
vits-piper-es_MX-ald-medium (Unlicense), es_ES-davefx-medium (CC0) y es_ES-sharvard-medium (CC BY 3.0).
Los perros no usan modelo: el ladrido se sintetiza.
"""
import json, pathlib, subprocess, sys, tempfile, wave
import numpy as np

EVENTS = ["listo", "elegir", "mover", "atacar", "quieto", "harto"]
ALD, DAVE, SHARV = "es_MX-ald-medium", "es_ES-davefx-medium", "es_ES-sharvard-medium"
ROBOT = "aecho=0.8:0.7:9|17:0.6|0.4,highpass=f=250,lowpass=f=3800,tremolo=f=45:d=0.45"

# perfil: (modelo, hablante, velocidad, tono, filtro extra, unidades, frases por evento)
P = {
 "exploradora": (SHARV, 1, 1.12, 1.10, "", "ARCHER RANGER SCOUT", [
  ["¡Ya llegué! ¿Cuánto pagan?"],
  ["¿Qué pasa, jefe?", "Aquí estoy, y sin un céntimo.", "Dime, pero rápido."],
  ["¡Voy volando!", "Vale, vale, ya camino.", "Si hay taberna, mejor."],
  ["¡A cazar podridos!", "¡Esta va gratis!", "¡Uno menos, y contando!"],
  ["De aquí no me muevo.", "Me siento un ratito."],
  ["¿Me vas a pagar por cada clic?", "¡Que ya te oí, pesado!"]]),
 "soldado": (ALD, 0, 1.0, 0.92, "", "MILITIA SPEARMAN SHIELD HALBERDIER RIFLE ASSAULT GUNNER MARSHAL DRUMMER DRIVER CARABINERO", [
  ["¡Soldado listo para servir!"],
  ["¡A la orden, señor!", "¡Por la humanidad!", "Diga usted, comandante."],
  ["¡En marcha!", "¡Sí, señor!", "¡Avanzando con orgullo!"],
  ["¡Por la colonia!", "¡No pasará ni uno!", "¡Fuego sin piedad!"],
  ["¡Posición asegurada!", "¡Aquí resisto, señor!"],
  ["¡Con respeto, señor, ya lo escuché!", "¡Mi mamá estaría tan orgullosa!"]]),
 "francotirador": (DAVE, 0, 0.88, 0.90, "", "SNIPER CROSSBOW CAZADOR", [
  ["Alguien va a perder la cabeza."],
  ["Te escucho.", "Silencio.", "¿A quién?"],
  ["Entendido.", "Sin ruido.", "Buscaré un buen ángulo."],
  ["Justo entre los ojos.", "Qué bonito estallan.", "No respires."],
  ["Espero. Siempre espero.", "Desde aquí lo veo todo."],
  ["Tu cabeza también es redonda.", "Sigue tocando. A ver qué pasa."]]),
 "piromano": (DAVE, 0, 1.18, 1.14, "", "FLAMER SHOTGUN", [
  ["¿Alguien pidió fuego? ¡Ja, ja, ja!"],
  ["¿Hueles eso? ¡Soy yo!", "¿Quemamos algo?", "¡Calentito, calentito!"],
  ["¡Voy, voy, con la llama encendida!", "¿Allá hay cosas que arden?", "¡Je, je, vamos!"],
  ["¡Arde, arde, arde!", "¡Barbacoa de zombi!", "¡Ja, ja, ja, fuego!"],
  ["Me quedo mirando la llamita.", "Quieto... pero caliente."],
  ["¡No me toques, que me enciendo!", "¿Quieres que te chamusque las cejas?"]]),
 "borrachin": (ALD, 0, 0.90, 1.0, "vibrato=f=4:d=0.25", "ROCKET MORTAR GRENADIER", [
  ["Llegó el mejor. De nada."],
  ["¿Quién me llama? Ah, tú.", "El genio te escucha.", "No estoy borracho, estoy apuntando."],
  ["Ya voy, no empujes.", "En línea recta... más o menos.", "Sí, sí, para allá."],
  ["¡Allá va el regalito!", "¡Miren y aprendan!", "¡Bum! Soy un artista."],
  ["Buena idea, descansemos.", "Aquí me planto, como un barril."],
  ["¡Más respeto a una leyenda!", "¿Invitas tú la siguiente, o no?"]]),
 "caballero": (DAVE, 0, 0.90, 0.76, "aecho=0.8:0.6:14:0.3", "COLOSSUS WALKER", [
  ["Buenos días. ¿En qué puedo aplastar?"],
  ["A su servicio, estimado.", "Dígame usted.", "Un placer, como siempre."],
  ["Con mucho gusto.", "Allá voy, con permiso.", "Caminando con elegancia."],
  ["Disculpen la molestia.", "Lamento mucho este golpe.", "¡Por la colonia, caballeros!"],
  ["Aguardaré aquí, con paciencia.", "Nadie pasará, se lo aseguro."],
  ["Le ruego un poco de compostura.", "Mi paciencia tiene blindaje, pero no tanto."]]),
 "bruto": (ALD, 0, 1.05, 0.80, "acompressor=ratio=6,volume=1.6", "BERSERKER", [
  ["¡Tengo hambre de pelea!"],
  ["¿Qué quieres?", "¡Habla ya!", "¡Rrr! ¡Dime!"],
  ["¡Muévete, muévete!", "¡Allá voy!", "¡Fuera del camino!"],
  ["¡Aaah! ¡Sangre!", "¡Los parto en dos!", "¡Vengan todos!"],
  ["¡Odio esperar!", "Está bien. Me aguanto."],
  ["¡Deja de picarme!", "¡Te voy a morder el dedo!"]]),
 "doctora": (SHARV, 1, 0.98, 1.0, "", "MEDIC", [
  ["Doctora de guardia. Intenten no morirse."],
  ["¿Dónde te duele?", "Te escucho.", "¿Otro herido?"],
  ["Voy enseguida.", "Que nadie sangre hasta que llegue.", "En camino."],
  ["¡Les daré su última receta!", "Cuidado, muerden.", "Esto no es muy médico."],
  ["Monto el consultorio aquí.", "Me quedo cerca."],
  ["Para eso no hay pastillas.", "¿Quieres una inyección? Grande."]]),
 "cientifico": (SHARV, 0, 1.06, 1.04, "", "TESLA GAUSS CRYO ACID ENGINEER", [
  ["¡Excelente! Sujetos de prueba gratis."],
  ["¿Sí? Estaba calculando.", "Fascinante, dime.", "¿Un experimento?"],
  ["Procedo al punto indicado.", "Trasladando el laboratorio.", "Sí, sí, ya voy."],
  ["¡Por la ciencia!", "¡Observen la reacción!", "¡Veamos cuánto aguantan!"],
  ["Aquí instalo mis instrumentos.", "Observaré sin moverme."],
  ["¡Me haces perder los decimales!", "No toques los botones. Ni a mí."]]),
 "maquina": (DAVE, 0, 0.95, 0.95, ROBOT, "DRONE SENTRY", [
  ["Unidad en línea."],
  ["Esperando órdenes.", "Sistema activo.", "Afirmativo."],
  ["Desplazando.", "Ruta calculada.", "Coordenadas aceptadas."],
  ["Objetivo fijado.", "Eliminando amenaza.", "Fuego autorizado."],
  ["Modo centinela.", "Posición fija."],
  ["Error. Demasiados clics.", "Deje de pulsar, humano."]]),
}
DOGS = {"listo": 1, "elegir": 3, "mover": 3, "atacar": 3, "quieto": 2, "harto": 2}
DOG_TEXT = {"listo": "¡Guau!", "elegir": "¡Guau!", "mover": "¡Guau, guau!", "atacar": "¡Grrr! ¡Guau!",
            "quieto": "Auuu...", "harto": "Grrrr..."}


def bark(event, n):
    rate = 22050
    rng = np.random.default_rng(100 * EVENTS.index(event) + n)
    def one(f0, f1, d, grit):
        t = np.arange(int(rate * d)) / rate
        phase = np.cumsum(np.linspace(f0, f1, len(t))) / rate
        x = sum(np.sin(2 * np.pi * phase * k) / k for k in range(1, 9)) + grit * rng.standard_normal(len(t))
        return x * np.minimum(1, t / 0.012) * np.minimum(1, (d - t) / (d * 0.5))
    gap = np.zeros(int(rate * 0.09))
    p = 1 + 0.08 * (n - 1)
    if event == "quieto":
        x = one(520 * p, 300 * p, 0.7, 0.05)
    elif event == "harto":
        x = one(95 * p, 85 * p, 0.8, 0.9) * (1 + 0.6 * np.sin(2 * np.pi * 24 * np.arange(int(rate * 0.8)) / rate))
    else:
        x = one(430 * p, 260 * p, 0.16, 0.35)
        if event != "elegir":
            x = np.concatenate([x, gap, one(470 * p, 280 * p, 0.17, 0.35)])
        if event == "atacar":
            x = np.concatenate([one(110, 100, 0.4, 0.8), gap, x])
    return x / np.abs(x).max(), rate


def write_wav(path, x, rate):
    with wave.open(str(path), "wb") as f:
        f.setnchannels(1); f.setsampwidth(2); f.setframerate(rate)
        f.writeframes((np.clip(x, -1, 1) * 32767).astype("<i2").tobytes())


def ogg_ms(path):
    length = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0",
                             str(path)], check=True, capture_output=True, text=True).stdout
    return int(float(length) * 1000)


def main(models, solo_java=False):
    root = pathlib.Path("src/main/resources/assets/rtscolony")
    table, units = {}, {}
    if solo_java:
        for name, (_, _, _, _, _, kinds, lines) in P.items():
            table[name] = []
            for event, phrases in zip(EVENTS, lines):
                row = []
                for n, text in enumerate(phrases):
                    ogg = root / "sounds" / "voz" / name / f"{event}{n}.ogg"
                    if not ogg.exists():
                        raise SystemExit(f"Falta {ogg}; ejecuta voces.py con modelos para generarlo")
                    row.append((text, ogg_ms(ogg)))
                table[name].append(row)
            for kind in kinds.split():
                units[kind] = name
        table["perro"] = []
        for event in EVENTS:
            row = []
            for n in range(DOGS[event]):
                ogg = root / "sounds" / "voz" / "perro" / f"{event}{n}.ogg"
                if not ogg.exists():
                    raise SystemExit(f"Falta {ogg}; ejecuta voces.py con modelos para generarlo")
                row.append((DOG_TEXT[event], ogg_ms(ogg)))
            table["perro"].append(row)
        units["DOG"] = units["BOMB_DOG"] = "perro"
    else:
        import sherpa_onnx
        cache = {}
        def tts(model):
            if model not in cache:
                d = models / f"vits-piper-{model}"
                cache[model] = sherpa_onnx.OfflineTts(sherpa_onnx.OfflineTtsConfig(model=sherpa_onnx.OfflineTtsModelConfig(
                    vits=sherpa_onnx.OfflineTtsVitsModelConfig(model=str(d / f"{model}.onnx"), tokens=str(d / "tokens.txt"),
                                                              data_dir=str(d / "espeak-ng-data")), num_threads=2)))
            return cache[model]

        events = {k: v for k, v in json.loads((root / "sounds.json").read_text()).items() if not k.startswith("voice.")}
        tmp = pathlib.Path(tempfile.mkdtemp())

        def encode(profile, event, n, x, rate, filters):
            src = tmp / "a.wav"
            write_wav(src, x, rate)
            out = root / "sounds" / "voz" / profile
            out.mkdir(parents=True, exist_ok=True)
            ogg = out / f"{event}{n}.ogg"
            subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(src), "-af", filters, "-ac", "1",
                            "-ar", "22050", "-c:a", "libvorbis", "-q:a", "3", str(ogg)], check=True)
            events[f"voice.{profile}.{event}{n}"] = {"sounds": [f"rtscolony:voz/{profile}/{event}{n}"]}
            return ogg_ms(ogg)

        for name, (model, speaker, speed, pitch, extra, kinds, lines) in P.items():
            table[name] = []
            for event, phrases in zip(EVENTS, lines):
                row = []
                for n, text in enumerate(phrases):
                    audio = tts(model).generate(text, sid=speaker, speed=speed / pitch)
                    rate = audio.sample_rate
                    chain = [f"asetrate={int(rate * pitch)}", f"aresample={rate}"] + ([extra] if extra else [])
                    chain += ["loudnorm=I=-16:TP=-1.5"]
                    row.append((text, encode(name, event, n, np.array(audio.samples), rate, ",".join(chain))))
                table[name].append(row)
            for kind in kinds.split():
                units[kind] = name
        table["perro"] = []
        for event in EVENTS:
            row = []
            for n in range(DOGS[event]):
                x, rate = bark(event, n)
                row.append((DOG_TEXT[event], encode("perro", event, n, x * 0.8, rate, "anull")))
            table["perro"].append(row)
        units["DOG"] = units["BOMB_DOG"] = "perro"
        (root / "sounds.json").write_text(json.dumps(events, indent=2) + "\n")

    j = ["package com.ejemplo.rtscolony.client;", "", "import com.ejemplo.rtscolony.UnitKind;", "",
         "/** Generado por tools/voces.py: no editar a mano. */", "final class VoiceLines {",
         "    record Line(String text, int millis) {}", "", "    private VoiceLines() {}", "",
         "    static String profile(UnitKind kind) {", "        return switch (kind) {"]
    for name in table:
        cases = [k for k, v in units.items() if v == name]
        j.append(f'            case {", ".join(cases)} -> "{name}";')
    j += ["        };", "    }", "", "    /** Frases por evento: " + ", ".join(EVENTS) + ". */",
          "    static Line[][] of(String profile) {", "        return switch (profile) {"]
    for name in table:
        j.append(f'            case "{name}" -> {name.upper()};')
    j += ["            default -> SOLDADO;", "        };", "    }"]
    for name, rows in table.items():
        j += ["", f"    private static final Line[][] {name.upper()} = {{"]
        for row in rows:
            j.append("        {" + ", ".join(f"new Line({json.dumps(t, ensure_ascii=False)}, {ms})" for t, ms in row) + "},")
        j.append("    };")
    j.append("}")
    pathlib.Path("src/main/java/com/ejemplo/rtscolony/client/VoiceLines.java").write_text(
        "\n".join(j) + "\n", encoding="utf-8", newline="\n")
    print(sum(len(r) for rows in table.values() for r in rows), "frases;", len(units), "unidades")


if __name__ == "__main__":
    solo = "--solo-java" in sys.argv[1:]
    args = [a for a in sys.argv[1:] if a != "--solo-java"]
    if not solo and not args:
        raise SystemExit("Uso: python3 tools/voces.py CARPETA_DE_VOCES [--solo-java]")
    main(pathlib.Path(args[0]).resolve() if args else None, solo)
