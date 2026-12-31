package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.TroopNet;
import com.ejemplo.rtscolony.UnitKind;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Control directo de una unidad: tecla para salir, aviso en pantalla y efecto de llegada. */
public final class ControlClient {
    private ControlClient() {}

    static final KeyMapping KEY = new KeyMapping("key.rtscolony.control",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "key.categories.rtscolony");
    private static final long ARRIVAL = 900; // ms
    private static int kind = -1;
    private static long changedAt;

    static void register() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (KEY.consumeClick()) {
                if (kind >= 0 && Minecraft.getInstance().screen == null) {
                    PacketDistributor.sendToServer(new TroopNet.Possess(new UUID(0, 0)));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            kind = -1;
            changedAt = 0;
        });
        NeoForge.EVENT_BUS.addListener((ViewportEvent.ComputeFov e) -> {
            double left = remaining();
            if (left > 0) e.setFOV(e.getFOV() * (1 - 0.6 * left * left));
        });
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            var g = e.getGuiGraphics();
            double left = remaining();
            if (left > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) (255 * left) << 24);
            if (kind >= 0 && !mc.options.hideGui) {
                g.drawCenteredString(mc.font, "Controlando: " + UnitKind.values()[kind].label + "  ["
                        + KEY.getTranslatedKeyMessage().getString() + "] salir", g.guiWidth() / 2, 6, 0xFFD24A);
            }
        });
    }

    private static double remaining() {
        return Math.max(0, 1 - (System.currentTimeMillis() - changedAt) / (double) ARRIVAL);
    }

    public static void possessed(int value) {
        kind = value;
        changedAt = System.currentTimeMillis();
        sound(value >= 0 ? SoundEvents.ENDERMAN_TELEPORT : SoundEvents.BEACON_DEACTIVATE, 0.8F);
    }

    static void sound(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }
}
