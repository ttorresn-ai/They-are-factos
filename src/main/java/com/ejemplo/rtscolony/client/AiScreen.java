package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.ai.AiNet;
import com.ejemplo.rtscolony.ai.AiService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Charla con el NPC apuntado y pide planos. Sin NPC (entity = -1) solo diseña. */
public class AiScreen extends Screen {
    private final int entity;
    private final String npcName;
    private EditBox input, custom;
    private UiButton sizeButton, removeButton, sendButton;
    private int size = 2;

    public AiScreen(int entity, String npcName) {
        super(Component.literal("IA de la colonia"));
        this.entity = entity;
        this.npcName = npcName;
    }

    @Override
    protected void init() {
        UiScale.apply(minecraft);
        width = minecraft.getWindow().getGuiScaledWidth();
        height = minecraft.getWindow().getGuiScaledHeight();
        String typed = input == null ? "" : input.getValue();
        String description = custom == null ? "" : custom.getValue();
        int w = Math.min(316, width - 4), left = (width - w) / 2;
        if (official()) {
            addRenderableWidget(new UiButton(left, 18, w, 18, "Informe (datos del juego)",
                        ItemStack.EMPTY, () -> PacketDistributor.sendToServer(new AiNet.Say(entity, AiNet.REPORT, false, 1))));
        } else if (entity >= 0) {
            AiService.Persona[] all = AiService.Persona.values();
            int each = w / all.length;
            for (int i = 0; i < all.length; i++) {
                AiService.Persona p = all[i];
                String label = p == AiService.Persona.OTRO ? "Otro" : p.label;
                addRenderableWidget(new UiButton(left + i * each, 18, each - 2, 18, label,
                        ItemStack.EMPTY, () -> PacketDistributor.sendToServer(
                                new AiNet.SetRole(entity, p.name(), custom.getValue()))));
            }
        }
        custom = new EditBox(font, left, 39, w - 62, 16, Component.literal("Personalidad"));
        custom.setMaxLength(200);
        custom.setValue(description);
        custom.setHint(Component.literal("Para \"Otro\": describe su personalidad"));
        custom.visible = entity >= 0 && !official();
        addRenderableWidget(custom);
        removeButton = addRenderableWidget(new UiButton(left + w - 60, 38, 58, 18, "Quitar",
                        ItemStack.EMPTY, () -> PacketDistributor.sendToServer(new AiNet.SetRole(entity, "", ""))));

        input = new EditBox(font, left, height - 46, w - 52, 18, Component.literal("Mensaje"));
        input.setMaxLength(300);
        input.setValue(typed);
        input.setHint(Component.literal("Escribe... o \"diseña una catedral gótica\""));
        addRenderableWidget(input);
        setInitialFocus(input);
        sendButton = addRenderableWidget(new UiButton(left + w - 50, height - 46, 50, 18, "Enviar",
                        ItemStack.EMPTY, () -> send(false)));
        addRenderableWidget(new UiButton(left, height - 24, 110, 18, "Diseñar edificio",
                        ItemStack.EMPTY, () -> send(true)));
        sizeButton = addRenderableWidget(new UiButton(left + 114, height - 24, 90, 18, sizeLabel().getString(),
                        ItemStack.EMPTY, () -> {
            size = 3 - size;
            sizeButton.setMessage(sizeLabel());
        }));
    }

    private boolean official() {
        return minecraft != null && minecraft.level != null
                && minecraft.level.getEntity(entity) instanceof com.ejemplo.rtscolony.CivilEntity c && c.rank() > 0;
    }

    private boolean civil() {
        return minecraft.level != null
                && minecraft.level.getEntity(entity) instanceof com.ejemplo.rtscolony.CivilEntity;
    }

    private Component sizeLabel() {
        return Component.literal("Lote " + size + "x" + size);
    }

    private void send(boolean design) {
        String text = input.getValue().trim();
        if (text.isEmpty()) return;
        String lower = text.toLowerCase(Locale.ROOT);
        boolean building = design || lower.startsWith("diseña") || lower.startsWith("diseño")
                || lower.startsWith("diséñ");
        PacketDistributor.sendToServer(new AiNet.Say(entity, text, building, size));
        input.setValue("");
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && input.isFocused()) {
            send(false);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        String role = AiNet.roleEntity == entity ? AiNet.role : "";
        removeButton.visible = entity >= 0 && !role.isEmpty() && !official();
        int w = Math.min(316, width - 4), left = (width - w) / 2;
        Steam.panel(graphics, left - 4, 1, left + w + 4, height - 2);
        Steam.frame(graphics, input.getX() - 2, input.getY() - 2, input.getX() + input.getWidth() + 2,
                input.getY() + input.getHeight() + 2, Steam.BRASS_DARK, Steam.BRASS, Steam.OUTLINE);
        super.render(graphics, mouseX, mouseY, partialTick);
        String title = entity < 0 ? "Arquitecto (mira a un NPC para darle personalidad)"
                : npcName + (official() ? "" : !role.isEmpty() ? " - con cargo" : civil() ? "" : " - sin personalidad");
        graphics.drawCenteredString(font, title, width / 2, 6, Steam.TITLE);

        List<FormattedCharSequence> lines = new ArrayList<>();
        for (AiNet.Line line : AiNet.chat) {
            String text = line.speaker().isEmpty() ? line.text() : line.speaker() + ": " + line.text();
            lines.addAll(font.split(Component.literal(text), w - 8));
        }
        int top = 60, bottom = height - 50;
        Steam.frame(graphics, left, top, left + w, bottom, Steam.BRASS_DARK, Steam.BRASS, 0xF0140E09);
        int visible = (bottom - top - 4) / 10;
        int y = top + 3;
        for (int i = Math.max(0, lines.size() - visible); i < lines.size(); i++, y += 10) {
            graphics.drawString(font, lines.get(i), left + 4, y, Steam.TEXT);
        }
    }

    @Override
    public void removed() {
        UiScale.restore(minecraft);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
