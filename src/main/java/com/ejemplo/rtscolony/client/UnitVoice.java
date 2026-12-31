package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.AvisosCombate;
import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.RtsColony;
import com.ejemplo.rtscolony.UnitKind;
import com.ejemplo.rtscolony.VozEpica;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Lo que dicen las tropas: un audio y su frase. Solo habla una a la vez. */
final class UnitVoice {
    static final int READY = 0, SELECT = 1, MOVE = 2, ATTACK = 3, HOLD = 4, PISSED = 5;
    private static final String[] EVENTS = {"listo", "elegir", "mover", "atacar", "quieto", "harto"};

    private static final Random random = new Random();
    private static SoundInstance playing;
    private static String last = "";

    /** Quién habla (null: aviso sin unidad en pantalla), qué dice, su color y hasta cuándo se muestra. */
    static UUID speaker;
    static String text = "";
    static int color = AvisosCombate.TEXTO_UNIDAD;
    static long until;

    private UnitVoice() {}

    static void reset() {
        playing = null;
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

    /** Recoge el aviso épico que haya llegado del servidor y lo reproduce. */
    static void tickAvisos() {
        VozEpica.Aviso aviso = Network.avisoVoz;
        if (aviso == null) return;
        Network.avisoVoz = null;
        epic(aviso);
    }

    /** Voz épica off-line (horda, victoria o derrota): suena una vez y muestra su frase. */
    static void epic(VozEpica.Aviso aviso) {
        var sounds = Minecraft.getInstance().getSoundManager();
        if (playing != null) sounds.stop(playing);
        playing = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(
                RtsColony.MODID, aviso.evento())), 1.0F, 1.0F);
        sounds.play(playing);
        speaker = null;
        text = aviso.texto();
        color = aviso.color();
        until = System.currentTimeMillis() + Math.max(3000, aviso.millis() + 400);
    }

    static void say(UnitKind kind, int event, UUID unit) {
        String profile = VoiceLines.profile(kind);
        VoiceLines.Line[] lines = VoiceLines.of(profile)[event];
        int n = random.nextInt(lines.length);
        if (lines.length > 1 && (profile + event + n).equals(last)) n = (n + 1) % lines.length; // sin repetir
        last = profile + event + n;
        var sounds = Minecraft.getInstance().getSoundManager();
        if (playing != null) sounds.stop(playing);
        playing = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(
                RtsColony.MODID, "voice." + profile + "." + EVENTS[event] + n)), 1.0F, 1.0F);
        sounds.play(playing);
        speaker = unit;
        text = kind.label + ": " + lines[n].text();
        color = AvisosCombate.TEXTO_UNIDAD;
        until = System.currentTimeMillis() + Math.max(1500, lines[n].millis() + 600);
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
