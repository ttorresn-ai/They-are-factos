package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.AudioQueue;
import com.ejemplo.rtscolony.AvisosCombate;
import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.RtsColony;
import com.ejemplo.rtscolony.UnitKind;
import com.ejemplo.rtscolony.VozEpica;
import com.ejemplo.rtscolony.VozUnidad;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Lo que dicen las tropas y los avisos épicos: audio con cola de prioridad, enfriamiento y subtítulo. */
final class UnitVoice {
    static final int READY = 0, SELECT = 1, MOVE = 2, ATTACK = 3, HOLD = 4, PISSED = 5,
            RETREAT = 6, DEATH = 7;
    private static final String[] EVENTS = {"listo", "elegir", "mover", "atacar", "quieto", "harto"};

    private static final Random random = new Random();
    private static final AudioQueue QUEUE = new AudioQueue();
    private static final Map<String, SoundInstance> SONANDO = new HashMap<>();
    private static String last = "";

    /** Quién habla (null: aviso sin unidad en pantalla), qué dice, su color y hasta cuándo se muestra. */
    static UUID speaker;
    static String text = "";
    static int color = AvisosCombate.TEXTO_UNIDAD;
    static long until;

    private UnitVoice() {}

    static void reset() {
        QUEUE.limpiar();
        SONANDO.clear();
        speaker = null;
        text = "";
        color = AvisosCombate.TEXTO_UNIDAD;
        until = 0;
        last = "";
    }

    /** Parte por radio: solo texto y chasquido; nunca pisa a una unidad que está hablando. */
    static void radio(String line) {
        if (System.currentTimeMillis() < until) return;
        speaker = null;
        text = "[Radio] " + line;
        color = AvisosCombate.TEXTO_RADIO;
        until = System.currentTimeMillis() + AvisosCombate.duracionRadio(text);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(
                ResourceLocation.withDefaultNamespace("block.stone_button.click_on")), 1.6F, 0.6F));
    }

    /** Recoge los avisos épicos que hayan llegado del servidor, limpia la cola y los reproduce. */
    static void tickAvisos() {
        long now = System.currentTimeMillis();
        QUEUE.expirar(now);
        purgarSonando();
        while (!Network.avisosVoz.isEmpty()) {
            epic(Network.avisosVoz.poll());
        }
    }

    /** Voz épica off-line (horda, victoria o derrota): la cola decide si suena o desaloja otra. */
    static void epic(VozEpica.Aviso aviso) {
        long now = System.currentTimeMillis();
        AudioQueue.Pedido pedido = AudioQueue.Pedido.epica(aviso);
        AudioQueue.Decision decision = QUEUE.encolar(pedido, now);
        if (!decision.aceptado()) return;
        aplicarCancelados(decision);
        reproducir(pedido);
        speaker = null;
        text = aviso.texto();
        color = aviso.color();
        until = now + pedido.duracionMs();
    }

    static void say(UnitKind kind, int event, UUID unit) {
        if (event == SELECT || event == ATTACK) {
            VozUnidad.Evento tipo = event == SELECT ? VozUnidad.Evento.SELECCION : VozUnidad.Evento.ATAQUE;
            if (sayLinea(kind, tipo, event, unit)) return;
        }
        if (event == RETREAT) {
            sayLinea(kind, VozUnidad.Evento.RETIRADA, event, unit);
            return;
        }
        if (event == DEATH) {
            sayLinea(kind, VozUnidad.Evento.BAJA, event, unit);
            return;
        }
        String profile = VoiceLines.profile(kind);
        VoiceLines.Line[] lines = VoiceLines.of(profile)[event];
        int n = random.nextInt(lines.length);
        if (lines.length > 1 && (profile + event + n).equals(last)) n = (n + 1) % lines.length; // sin repetir
        String clave = profile + ":" + event + ":" + n;
        String sonido = "voice." + profile + "." + EVENTS[event] + n;
        long duracion = Math.max(1500, lines[n].millis() + 600);
        AudioQueue.Pedido pedido = AudioQueue.Pedido.tropa(clave, sonido,
                unit == null ? null : unit.toString(), event, duracion);
        long now = System.currentTimeMillis();
        AudioQueue.Decision decision = QUEUE.encolar(pedido, now);
        if (!decision.aceptado()) return;
        last = profile + event + n;
        aplicarCancelados(decision);
        reproducir(pedido);
        speaker = unit;
        text = kind.label + ": " + lines[n].text();
        color = AvisosCombate.TEXTO_UNIDAD;
        until = now + duracion;
    }

    /** Voces de unidad con ElevenLabs (T38): selección, ataque, retirada y baja pasan por la cola. */
    private static boolean sayLinea(UnitKind kind, VozUnidad.Evento tipo, int event, UUID unit) {
        VozUnidad.Linea linea = VozUnidad.linea(kind, tipo);
        if (linea == null) return false;
        long duracion = Math.max(1500, linea.millis() + 600);
        AudioQueue.Pedido pedido = AudioQueue.Pedido.tropa(linea.id(), linea.evento(),
                unit == null ? null : unit.toString(), event, duracion);
        long now = System.currentTimeMillis();
        AudioQueue.Decision decision = QUEUE.encolar(pedido, now);
        if (!decision.aceptado()) return true;
        aplicarCancelados(decision);
        reproducir(pedido);
        speaker = unit;
        text = kind.label + ": " + linea.texto();
        color = AvisosCombate.TEXTO_UNIDAD;
        until = now + duracion;
        return true;
    }

    private static void aplicarCancelados(AudioQueue.Decision decision) {
        if (decision.cancelados().isEmpty()) return;
        var sounds = Minecraft.getInstance().getSoundManager();
        for (AudioQueue.Activo activo : decision.cancelados()) {
            SoundInstance instance = SONANDO.remove(activo.pedido().clave());
            if (instance != null) sounds.stop(instance);
        }
    }

    private static void reproducir(AudioQueue.Pedido pedido) {
        purgarSonando();
        var sounds = Minecraft.getInstance().getSoundManager();
        SoundInstance instance = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, pedido.sonido())), 1.0F, 1.0F);
        SONANDO.put(pedido.clave(), instance);
        sounds.play(instance);
    }

    private static void purgarSonando() {
        if (SONANDO.isEmpty()) return;
        List<AudioQueue.Activo> activos = QUEUE.activos();
        SONANDO.keySet().removeIf(clave -> {
            for (AudioQueue.Activo activo : activos) {
                if (activo.pedido().clave().equals(clave)) return false;
            }
            return true;
        });
    }

    /** Subtítulo centrado sobre la barra de herramientas cuando no se está en la vista RTS. */
    static void drawOverlay(GuiGraphics g, int width, int height) {
        if (System.currentTimeMillis() > until || text.isBlank()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null) return;
        List<String> lines = AvisosCombate.envolver(text, AvisosCombate.columnasSubtitulo(width));
        int lineH = 10;
        int widest = 0;
        for (String line : lines) widest = Math.max(widest, mc.font.width(line));
        int y = height - 62 - (lines.size() - 1) * lineH;
        int x0 = (width - widest) / 2;
        Steam.frame(g, x0 - 6, y - 3, x0 + widest + 6, y + lines.size() * lineH + 1,
                Steam.BRASS, Steam.BRASS_DARK, Steam.LEATHER);
        for (int i = 0; i < lines.size(); i++) {
            g.drawCenteredString(mc.font, lines.get(i), width / 2, y + i * lineH, color);
        }
    }
}
