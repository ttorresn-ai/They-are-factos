#!/usr/bin/env python3
"""Sintetiza los sonidos de selección de edificios. Ejecutar desde la raíz del proyecto (numpy + ffmpeg)."""
import base64, json, subprocess, wave, pathlib
import numpy as np

SR = 44100
rng = np.random.default_rng(7)
def t(d): return np.arange(int(SR * d)) / SR
def env(x, decay, attack=0.004):
    n = np.arange(len(x)) / SR
    return x * np.minimum(1, n / attack) * np.exp(-n / decay)
def tone(f, d, decay, harm=(1,), attack=0.004):
    return env(sum(a * np.sin(2*np.pi*f*(i+1)*t(d)) for i, a in enumerate(harm)), decay, attack)
def sweep(f0, f1, d, decay, attack=0.01):
    f = np.linspace(f0, f1, len(t(d)))
    return env(np.sin(2*np.pi*np.cumsum(f)/SR), decay, attack)
def noise(d, lo, hi, decay, attack=0.002):
    s = np.fft.rfft(rng.standard_normal(len(t(d))))
    f = np.fft.rfftfreq(len(t(d)), 1/SR)
    s[(f < lo) | (f > hi)] = 0
    x = np.fft.irfft(s, len(t(d)))
    return env(x / np.abs(x).max(), decay, attack)
def bell(f, d, decay):
    return sum(a * tone(f*r, d, decay/(1+i*.5)) for i, (r, a) in enumerate([(1,1),(2.76,.5),(5.4,.25),(8.9,.12)]))
def metal(f, d=.5): return seq((0, bell(f, d, .12)), (0, noise(.05, 2000, 9000, .01), .5))
def thud(f=90, d=.3): return seq((0, sweep(f*1.8, f, d, .08, .002)), (0, noise(.08, 60, 900, .02), .4))
def wood(f=220): return seq((0, tone(f, .18, .035, (1, .5, .3))), (0, noise(.05, 600, 3000, .012), .5))
def stone(): return seq((0, noise(.2, 400, 5000, .03), .8), (0, thud(130, .2)))
def coin(f=1900): return bell(f, .45, .14)
def motor(f, d=.9, rate=18):
    x = tone(f, d, 2, (1,.7,.5,.35,.2), .08) + .3*noise(d, 80, 700, 2, .08)
    return x * (1 + .5*np.sin(2*np.pi*rate*t(d))) * np.minimum(1, (d - t(d)) / .25)
def chord(fs, d=1.0, decay=.35, harm=(1,.3,.15)): return sum(tone(f, d, decay, harm, .02) for f in fs)
def seq(*parts):
    """parts = (segundo de inicio, señal[, volumen])"""
    out = np.zeros(max(int(p[0]*SR) + len(p[1]) for p in parts))
    for p in parts:
        i = int(p[0]*SR)
        out[i:i+len(p[1])] += p[1] * (p[2] if len(p) > 2 else 1)
    return out
def rep(x, times, gap, vol=1): return seq(*[(i*gap, x, vol) for i in range(times)])
brass = (1, .7, .5, .3, .2)
def horn(f, d=.35): return tone(f, d, .25, brass, .03)

S = {
 # ciudad
 "town_hall": ("Campana grave de dos toques", seq((0, bell(330,1.4,.5)), (.45, bell(440,1.2,.45), .8))),
 "tent": ("Lona que se sacude", seq((0, noise(.25,300,2500,.07,.05)), (.18, noise(.3,200,1800,.09,.06)))),
 "house": ("Dos golpes en la puerta", rep(wood(180), 2, .17)),
 "apartments": ("Timbre ding-dong", seq((0, bell(660,.6,.2)), (.25, bell(523,.8,.28)))),
 "school": ("Campanilla de recreo", rep(bell(1050,.25,.07), 8, .075)),
 "hospital": ("Pitido de monitor", rep(tone(940,.12,.2), 2, .4)),
 "deposit": ("Caja que cae y se asienta", seq((0, thud(100)), (.14, wood(130), .7))),
 "park": ("Pájaros", seq(*[(a, sweep(f, g, .1, .05)) for a,f,g in [(0,2600,3400),(.13,3100,2500),(.4,2800,3900),(.52,2800,3900)]])),
 "market": ("Monedas sobre el mostrador", seq((0, coin(2100)), (.09, coin(1700)), (.2, coin(2400), .8))),
 "bank": ("Caja registradora", seq((0, noise(.08,800,4000,.03)), (.1, coin(1760)), (.2, coin(2217)))),
 "water": ("Gotas de agua", seq(*[(a, sweep(f, f*2.2, .09, .03)) for a,f in [(0,500),(.17,700),(.29,420)]])),
 "gas": ("Surtidor: chorro y clic", seq((0, noise(.55,1500,6000,.5,.05), .5), (.58, metal(700,.2)))),
 "police": ("Sirena corta", seq((0, sweep(600,1100,.35,1)), (.35, sweep(1100,600,.35,.3)))),
 "fire": ("Campana de alarma", rep(bell(800,.3,.1), 5, .12)),
 "laboratory": ("Burbujas", seq(*[(i*.07, sweep(f, f*1.9, .08, .03)) for i,f in enumerate(rng.uniform(300,900,9))])),
 # producción
 "greenhouse": ("Aspersor", rep(noise(.1,3000,9000,.04), 5, .12)),
 "sawmill": ("Dos hachazos", rep(seq((0, wood(260)), (0, noise(.1,1500,6000,.02))), 2, .36)),
 "quarry": ("Pico contra roca", rep(seq((0, stone()), (0, metal(1300,.25), .5)), 2, .33)),
 "mine": ("Pico con eco de túnel", seq(*[(i*.22, metal(900,.4), .8**(i*3)) for i in range(4)])),
 "farm": ("Mugido suave", sweep(170,125,.9,.6,.12) + .5*sweep(340,250,.9,.5,.12) + .25*sweep(510,375,.9,.4,.12)),
 "hunter": ("Cuerda de arco", seq((0, tone(150,.35,.07,(1,.8,.5,.3))), (.02, noise(.25,900,5000,.06,.05), .6))),
 "fishery": ("Chapuzón", seq((0, noise(.5,300,4000,.11,.01)), (.12, sweep(300,800,.12,.04)))),
 "mill": ("Aspas girando", rep(noise(.3,150,900,.12,.12), 4, .24)),
 "wood_workshop": ("Serrucho", rep(noise(.2,900,3500,.15,.08), 4, .22)),
 "stone_workshop": ("Cincel", rep(seq((0, metal(1700,.15)), (0, stone(), .5)), 3, .16)),
 "foundry": ("Yunque", seq((0, metal(620,.8)), (.3, metal(620,.8), .7), (0, noise(.8,100,600,.4), .3))),
 "coal_plant": ("Carbón ardiendo", seq((0, noise(.9,80,500,.7,.1), .6), *[(a, noise(.03,2000,8000,.006)) for a in rng.uniform(0,.8,14)])),
 "plant": ("Zumbido eléctrico", sweep(60,120,.9,.7,.15) + .5*tone(240,.9,.5,attack=.2) + .25*tone(360,.9,.5,attack=.2)),
 "pole_wood": ("Chispa en poste de madera", seq((0, wood(150)), (.05, noise(.15,3000,10000,.04), .6))),
 "pole_concrete": ("Chispa en poste de concreto", seq((0, stone()), (.05, noise(.15,3000,10000,.04), .6))),
 "pylon": ("Chisporroteo de alta tensión", tone(100,.7,.5,brass,.05) + noise(.7,4000,11000,.3)),
 # defensa
 "wall": ("Golpe seco de piedra", seq((0, thud(75,.4)), (0, stone(), .6))),
 "gate": ("Reja de hierro", seq((0, motor(70,.5,30), .5), (.4, metal(240,.6)))),
 "tower": ("Toque de vigía", seq((0, horn(392)), (.22, horn(587,.6)))),
 "ballista": ("Tensado y disparo", seq((0, motor(110,.35,40), .5), (.38, tone(120,.4,.08,brass)), (.38, noise(.2,500,4000,.04)))),
 "barracks": ("Redoble de tambor", seq(*[(a, thud(160,.2) + seq((0, noise(.2,200,3000,.04))), .7) for a in [0,.07,.14,.21,.42]])),
 "rifle_range": ("Disparo con eco", seq((0, noise(.4,100,7000,.05)), (.25, noise(.4,100,2500,.07), .3))),
 "armory": ("Cerrojo de escopeta", seq((0, metal(500,.2)), (.2, metal(750,.25)))),
 "sniper_post": ("Recarga y silbido lejano", seq((0, metal(900,.2)), (.25, sweep(3000,700,.5,.2)), (.25, noise(.4,100,3000,.06), .6))),
 "arsenal": ("Cajas de munición", seq((0, thud(120)), (.1, metal(380,.3)), (.22, metal(430,.3)))),
 "war_lab": ("Secuencia de computadora", seq(*[(i*.08, tone(f,.09,.05,(1,0,.3))) for i,f in enumerate([880,1320,990,1480,1760])])),
 "garage": ("Motor que arranca", seq((0, rep(thud(70,.15), 3, .11)), (.33, motor(65,.8,22)))),
 "tank_factory": ("Motor pesado y orugas", seq((0, motor(42,1.2,12)), *[(i*.14, metal(300,.15), .35) for i in range(7)])),
 "artillery_park": ("Cañonazo lejano", seq((0, thud(45,1.0)), (0, noise(1.2,30,900,.3)))),
 "air_defense": ("Radar y alarma", rep(tone(1500,.35,.09), 3, .3)),
 "helipad": ("Rotor de helicóptero", motor(55,1.3,11) * (.6 + .4*np.sign(np.sin(2*np.pi*11*t(1.3))))),
 "airport": ("Aviso de megafonía", seq((0, chord([659],.5,.2)), (.28, chord([523],.5,.2)), (.56, chord([784],.8,.3)))),
 "runway": ("Avión que pasa", noise(1.3,100,2500,9,.6) * np.minimum(1, (1.3 - t(1.3))/.6) + .3*sweep(500,220,1.3,.8,.5)),
 "naval_yard": ("Sirena de barco", chord([110,139],1.3,.9,brass)),
 "design": ("Lápiz sobre plano", rep(noise(.12,2500,7000,.08,.03), 3, .14)),
 "default": ("Clic de selección", chord([520,780],.25,.07)),
}

out = pathlib.Path("src/main/resources/assets/rtscolony/sounds/select")
prev = pathlib.Path("/tmp/prev"); prev.mkdir(exist_ok=True)
rows = []
for name, (desc, x) in S.items():
    fade = min(len(x), 900)
    x = x.copy(); x[-fade:] *= np.linspace(1, 0, fade)
    x = x / np.abs(x).max() * 0.75
    w = prev / f"{name}.wav"
    with wave.open(str(w), "wb") as f:
        f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR); f.writeframes((x*32767).astype("<i2").tobytes())
    q = ["ffmpeg", "-loglevel", "error", "-y", "-i", str(w)]
    subprocess.run(q + ["-c:a", "libvorbis", "-q:a", "3", str(out / f"{name}.ogg")], check=True)
    subprocess.run(q + ["-b:a", "64k", str(prev / f"{name}.mp3")], check=True)
    rows.append((name, desc, base64.b64encode((prev / f"{name}.mp3").read_bytes()).decode()))

(out.parent.parent / "sounds.json").write_text(json.dumps(
    {f"select.{n}": {"sounds": [f"rtscolony:select/{n}"]} for n in S}, indent=2))
pathlib.Path("/tmp/rows.json").write_text(json.dumps(rows))
