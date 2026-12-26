package com.ejemplo.rtscolony.client;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Botón del RTS. Cuadrado (solo icono), tarjeta (icono y texto) o pestaña (solo texto).
 * La pantalla actualiza su estado en cada cuadro y dibuja la ficha al pasar el cursor.
 */
class UiButton extends AbstractButton {
    private final ItemStack icon; // vacío: pestaña
    private final Runnable action;
    Supplier<List<Component>> card = List::of;
    boolean chosen;            // herramienta o pestaña activa
    boolean locked;            // falta una investigación
    boolean poor;              // no alcanzan los recursos
    boolean done;              // investigación terminada
    float progress = -1;       // 0..1 en la investigación en curso
    String note = "";          // segunda línea de una tarjeta

    UiButton(int x, int y, int w, int h, String label, ItemStack icon, Runnable action) {
        super(x, y, w, h, Component.literal(label));
        this.icon = icon;
        this.action = action;
    }

    @Override
    public void onPress() {
        action.run();
    }

    boolean contains(double mouseX, double mouseY) {
        return visible && mouseX >= getX() && mouseX < getX() + width
                && mouseY >= getY() && mouseY < getY() + height;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY(), x2 = x + width, y2 = y + height;
        boolean hover = active && contains(mouseX, mouseY);
        int border = chosen ? 0xFFFFD24A : done ? 0xFF4CAF50 : hover ? 0xFFB8C4D8 : 0xFF4A5160;
        g.fill(x, y, x2, y2, border);
        g.fill(x + 1, y + 1, x2 - 1, y2 - 1, chosen ? 0xF05A4A20 : hover ? 0xF03A4254 : 0xF01E222C);
        if (progress >= 0) {
            g.fill(x + 1, y2 - 4, x2 - 1, y2 - 1, 0xFF303030);
            g.fill(x + 1, y2 - 4, x + 1 + (int) ((width - 2) * Math.min(1.0F, progress)), y2 - 1, 0xFF3399FF);
        }
        var font = Minecraft.getInstance().font;
        int text = locked ? 0x808080 : done ? 0x88DD88 : poor ? 0xFF7777 : 0xFFFFFF;
        if (icon.isEmpty()) {
            g.drawCenteredString(font, getMessage(), x + width / 2, y + (height - 8) / 2, text);
            return;
        }
        boolean square = width == height;
        int iconX = square ? x + (width - 16) / 2 : x + 3;
        int iconY = y + (height - 16) / 2;
        g.renderItem(icon, iconX, iconY);
        if (!square) {
            boolean two = !note.isEmpty();
            g.drawString(font, getMessage(), x + 23, two ? y + 3 : y + (height - 8) / 2, text);
            if (two) g.drawString(font, note, x + 23, y + 13, poor && !locked ? 0xFF7777 : 0xA0A8B8);
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 200); // por encima del icono
        if (locked || poor && square) g.fill(iconX, iconY, iconX + 16, iconY + 16, locked ? 0xB0101010 : 0x60FF2020);
        if (locked) { // candado
            int lx = iconX + 5, ly = iconY + 4;
            g.fill(lx + 1, ly, lx + 5, ly + 1, 0xFFE0E0E0);
            g.fill(lx + 1, ly, lx + 2, ly + 4, 0xFFE0E0E0);
            g.fill(lx + 4, ly, lx + 5, ly + 4, 0xFFE0E0E0);
            g.fill(lx, ly + 4, lx + 6, ly + 9, 0xFFFFD24A);
        }
        g.pose().popPose();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
