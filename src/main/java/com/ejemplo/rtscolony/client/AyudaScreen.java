package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.Ayuda;
import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.Economy;
import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.TroopNet;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * Panel ligero de ayuda y primeros pasos (T32): controles, bucle de juego y seis objetivos
 * iniciales que se marcan solos a partir del estado sincronizado de la colonia. Se abre con F2,
 * con el botón ? de la vista RTS o con /rtscolony ayuda en el chat.
 */
final class AyudaScreen extends Screen {
    private final Screen parent;
    private int scroll, maxScroll;

    AyudaScreen(Screen parent) {
        super(Component.literal(Ayuda.TITULO));
        this.parent = parent;
    }

    /** Instantánea de solo lectura con los datos que el cliente ya recibe del servidor. */
    static Ayuda.Snapshot snapshotCliente() {
        boolean hall = false, lab = false;
        int houses = 0, producers = 0;
        for (Network.Info info : Network.buildings) {
            if (info.infected()) continue;
            BuildingType type = info.buildingType();
            if (type == BuildingType.TOWN_HALL) {
                hall = true;
                continue;
            }
            if (!info.complete()) continue;
            switch (type) {
                case HOUSE -> houses++;
                case LABORATORY -> lab = true;
                default -> {}
            }
            if (Economy.isProducer(type)) producers++;
        }
        return new Ayuda.Snapshot(hall, Network.roads.size(), houses, producers, lab ? 1 : 0,
                TroopNet.research.done() != 0);
    }

    private int panelW() {
        return Math.min(360, width - 12);
    }

    private int panelH() {
        return Math.min(250, height - 12);
    }

    @Override
    protected void init() {
        int left = (width - panelW()) / 2, y = (height + panelH()) / 2 - 26;
        int half = (panelW() - 12) / 2;
        button("Tutorial completo", left + 8, y, half - 2,
                () -> minecraft.setScreen(new TutorialScreen(this)));
        button("Cerrar", left + 12 + half, y, half - 2, this::onClose);
    }

    private Button button(String label, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, w, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int left = (width - panelW()) / 2, top = (height - panelH()) / 2;
        Steam.panel(graphics, left, top, left + panelW(), top + panelH());
    }

    private int heading(GuiGraphics graphics, String text, int left, int y) {
        graphics.drawString(font, text, left + 12, y, Steam.TITLE);
        return y + 12;
    }

    private int paragraph(GuiGraphics graphics, String text, int color, int left, int y) {
        for (FormattedCharSequence line : font.split(Component.literal(text), panelW() - 24)) {
            graphics.drawString(font, line, left + 12, y, color);
            y += 10;
        }
        return y;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = (width - panelW()) / 2, top = (height - panelH()) / 2;
        Ayuda.Snapshot snapshot = snapshotCliente();
        graphics.drawCenteredString(font, Ayuda.TITULO, width / 2, top + 9, Steam.TITLE);

        int from = top + 28, to = top + panelH() - 32, y = from - scroll;
        graphics.enableScissor(left, from, left + panelW(), to);

        y = heading(graphics, "Controles", left, y);
        for (Ayuda.Control c : Ayuda.controles()) {
            y = paragraph(graphics, c.tecla() + " — " + c.accion(), 0xEEEEEE, left, y);
        }
        y += 5;

        y = heading(graphics, "Bucle de juego", left, y);
        for (Ayuda.Paso p : Ayuda.bucle()) {
            y = paragraph(graphics, p.titulo() + ": " + p.texto(), 0xEEEEEE, left, y);
            y += 2;
        }
        y += 3;

        y = heading(graphics, "Objetivos iniciales (" + Ayuda.progreso(snapshot) + ")", left, y);
        for (Ayuda.Objetivo o : Ayuda.Objetivo.values()) {
            boolean done = Ayuda.cumple(o, snapshot);
            String text = Ayuda.marca(o, snapshot) + " " + o.label + (done ? "" : " — " + o.hint);
            y = paragraph(graphics, text, done ? Steam.GOOD : 0xEEEEEE, left, y);
            y += 1;
        }

        graphics.disableScissor();
        maxScroll = Math.max(0, y + scroll - to);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (scrollY * 11)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_F2) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return parent == null;
    }
}
