package com.ejemplo.rtscolony.client;

import net.minecraft.client.gui.GuiGraphics;

/** Piezas de la interfaz steampunk: chapas de latón con remaches, cuero oscuro y tubos de cobre. */
final class Steam {
    static final int TITLE = 0xFFC861, TEXT = 0xF2E3C2, DIM = 0xB49A74, GOOD = 0xA8D672, BAD = 0xFF7A5C;
    static final int OUTLINE = 0xFF140C06, BRASS_LIGHT = 0xFFF0C878, BRASS = 0xFFB8863B, BRASS_DARK = 0xFF6E4A1F;
    static final int COPPER = 0xFFC46A38, LEATHER = 0xF0241A12, LEATHER_HOVER = 0xF03D2A1A, LEATHER_CHOSEN = 0xF0634119;

    private Steam() {}

    /** Marco biselado de 2 píxeles (luz arriba e izquierda) con las esquinas recortadas. */
    static void frame(GuiGraphics g, int x0, int y0, int x1, int y1, int light, int dark, int fill) {
        g.fill(x0 + 1, y0, x1 - 1, y1, OUTLINE);
        g.fill(x0, y0 + 1, x1, y1 - 1, OUTLINE);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, dark);
        g.fill(x0 + 1, y0 + 1, x1 - 2, y1 - 2, light);
        g.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, fill);
    }

    static void rivet(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 3, y + 3, OUTLINE);
        g.fill(x, y, x + 2, y + 2, BRASS);
        g.fill(x, y, x + 1, y + 1, BRASS_LIGHT);
    }

    /** Ficha: chapa de latón, fondo de cuero y un remache en cada esquina. */
    static void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        frame(g, x0, y0, x1, y1, BRASS, BRASS_DARK, LEATHER);
        rivet(g, x0 + 3, y0 + 3);
        rivet(g, x1 - 6, y0 + 3);
        rivet(g, x0 + 3, y1 - 6);
        rivet(g, x1 - 6, y1 - 6);
    }

    /** Tubería horizontal de cobre con abrazaderas. */
    static void pipe(GuiGraphics g, int x0, int x1, int y) {
        g.fill(x0, y, x1, y + 4, OUTLINE);
        g.fill(x0, y + 1, x1, y + 2, 0xFFEFA06A);
        g.fill(x0, y + 2, x1, y + 3, COPPER);
        for (int x = x0 + 24; x < x1 - 6; x += 64) {
            g.fill(x, y - 1, x + 6, y + 5, OUTLINE);
            g.fill(x + 1, y, x + 5, y + 4, BRASS);
            g.fill(x + 1, y, x + 5, y + 1, BRASS_LIGHT);
        }
    }

    /** Tubo de vidrio con líquido: vida, defensa o progreso. */
    static void gauge(GuiGraphics g, int x0, int y0, int w, int h, float amount, int color) {
        g.fill(x0, y0, x0 + w, y0 + h, BRASS_DARK);
        g.fill(x0 + 1, y0 + 1, x0 + w - 1, y0 + h - 1, OUTLINE);
        int full = (int) ((w - 2) * Math.max(0, Math.min(1, amount)));
        g.fill(x0 + 1, y0 + 1, x0 + 1 + full, y0 + h - 1, color);
        if (h > 3) g.fill(x0 + 1, y0 + 1, x0 + 1 + full, y0 + 2, 0x60FFFFFF); // brillo del vidrio
        for (int x = x0 + w / 4; x < x0 + w - 2; x += Math.max(4, w / 4)) g.fill(x, y0 + 1, x + 1, y0 + h - 1, 0x80140C06);
    }

    static void disc(GuiGraphics g, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int) Math.sqrt(radius * radius - dy * dy);
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }
}
