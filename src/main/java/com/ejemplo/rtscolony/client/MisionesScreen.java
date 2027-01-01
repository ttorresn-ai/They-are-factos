package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.Historia;
import com.ejemplo.rtscolony.Misiones;
import com.ejemplo.rtscolony.Network;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * Panel ligero de Misiones y Modo Historia (T34): historia actual de la Frontera, progreso del
 * arco, misiones activas con su avance y recompensa, recompensas pendientes e historial reciente.
 * Usa la vista sincronizada en {@link Network#misiones} y se abre con M, con el botón «M» de la
 * vista RTS o con /rtscolony historia desde el chat. Sigue la paleta de la Frontera (ámbar,
 * latón y cuero) y se dibuja con scroll acotado para no solapar el HUD.
 */
final class MisionesScreen extends Screen {
    private final Screen parent;
    private int scroll, maxScroll;

    MisionesScreen(Screen parent) {
        super(Component.literal(Misiones.TITULO));
        this.parent = parent;
    }

    private int panelW() {
        return Math.min(390, width - 12);
    }

    private int panelH() {
        return Math.min(280, height - 12);
    }

    @Override
    protected void init() {
        int w = 120;
        int top = (height - panelH()) / 2;
        addRenderableWidget(Button.builder(Component.literal("Cerrar"), b -> onClose())
                .bounds((width - w) / 2, top + panelH() - 26, w, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int left = (width - panelW()) / 2, top = (height - panelH()) / 2;
        Steam.panel(graphics, left, top, left + panelW(), top + panelH());
    }

    private int wrap(GuiGraphics graphics, String text, int color, int x, int width, int y) {
        for (FormattedCharSequence line : font.split(Component.literal(text), Math.max(40, width))) {
            graphics.drawString(font, line, x, y, color);
            y += 10;
        }
        return y;
    }

    private int heading(GuiGraphics graphics, String text, int left, int y) {
        graphics.drawString(font, text, left + 12, y, Steam.TITLE);
        return y + 12;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = (width - panelW()) / 2, top = (height - panelH()) / 2;
        int panelW = panelW();
        int contentW = panelW - 24;
        Misiones.Vista v = Network.misiones == null ? Misiones.Vista.vacia() : Network.misiones;
        graphics.drawCenteredString(font, Misiones.TITULO, width / 2, top + 9, Steam.TITLE);

        int from = top + 26, to = top + panelH() - 32, y = from - scroll;
        graphics.enableScissor(left, from, left + panelW, to);

        if (!v.fundada()) {
            y = wrap(graphics, "La colonia aún no está fundada. Coloca el Ayuntamiento para que la "
                    + "Frontera empiece a escribir su historia y aparezcan las primeras misiones.",
                    Steam.TEXT, left + 12, contentW, y);
            y += 6;
            y = wrap(graphics, "Las misiones de arco no caducan; las reactivas (hordas, derrotas, "
                    + "apagones o infecciones) dan 4 días. Las recompensas se entregan una sola vez al "
                    + "cumplirlas y respetan el tope del almacén.", Steam.DIM, left + 12, contentW, y);
        } else {
            y = heading(graphics, "Historia actual", left, y);
            y = wrap(graphics, v.tieneArco() ? v.resumenArco() : "Sin hilo argumental activo",
                    0xFFE0A040, left + 12, contentW, y);
            if (!v.premisa().isEmpty()) {
                y = wrap(graphics, v.premisa(), Steam.TEXT, left + 12, contentW, y);
            }
            if (v.capitulos() > 0) {
                y += 1;
                graphics.drawString(font, "Progreso del arco: " + v.capitulo() + "/" + v.capitulos()
                        + " capítulos", left + 12, y, Steam.DIM);
                y += 11;
                Steam.gauge(graphics, left + 12, y, contentW, 6, v.progresoArco(), 0xFFE08A2C);
                y += 10;
            }
            y = wrap(graphics, "Completadas: " + v.completadas() + " · Fallidas: " + v.fallidas()
                    + " · Arcos completados: " + v.arcosCompletados() + "/" + Historia.Arco.values().length,
                    Steam.DIM, left + 12, contentW, y);
            y += 4;

            y = heading(graphics, "Misiones activas (" + v.activas() + "/" + v.activasMax() + ")", left, y);
            if (v.misiones().isEmpty()) {
                y = wrap(graphics, "Sin misiones activas. La colonia espera acontecimientos o el "
                        + "siguiente capítulo del arco.", Steam.DIM, left + 12, contentW, y);
            } else {
                for (Misiones.MisionVista m : v.misiones()) {
                    y = wrap(graphics, "[" + m.origenTexto() + "] " + m.titulo() + " (" + m.perfil() + ")",
                            0xFFE0A040, left + 12, contentW, y);
                    if (!m.descripcion().isEmpty()) {
                        y = wrap(graphics, m.descripcion(), Steam.TEXT, left + 16, contentW - 4, y);
                    }
                    String avance = "Avance: " + m.progreso();
                    if (m.tienePlazo()) {
                        avance += " · Límite: día " + m.diaLimite() + (m.caducada() ? " (vencida)" : "");
                    }
                    y = wrap(graphics, avance, m.caducada() ? Steam.BAD : Steam.TEXT,
                            left + 16, contentW - 4, y);
                    Steam.gauge(graphics, left + 16, y, contentW - 8, 5, m.fraccion(),
                            m.actual() >= m.total() ? Steam.GOOD : 0xFFE08A2C);
                    y += 9;
                    y = wrap(graphics, "Recompensa: " + m.recompensa(), 0xFFD8A21B,
                            left + 16, contentW - 4, y);
                    y += 2;
                    graphics.fill(left + 12, y, left + panelW - 12, y + 1, 0x60B8863B);
                    y += 5;
                }
            }
            y += 2;

            y = heading(graphics, "Recompensas pendientes (" + v.recompensasPendientes() + ")", left, y);
            List<String> pendientes = v.recompensasPendientesTexto();
            if (pendientes.isEmpty()) {
                y = wrap(graphics, "Ninguna: no hay misiones activas con premio.", Steam.DIM,
                        left + 12, contentW, y);
            } else {
                for (String line : pendientes) {
                    y = wrap(graphics, line, 0xFFD8A21B, left + 12, contentW, y);
                }
            }
            y += 4;

            y = heading(graphics, "Historial reciente", left, y);
            List<String> historial = v.historialReciente(6);
            if (historial.isEmpty()) {
                y = wrap(graphics, "Sin misiones completadas ni fallidas todavía.", Steam.DIM,
                        left + 12, contentW, y);
            } else {
                for (String line : historial) {
                    y = wrap(graphics, line, Steam.DIM, left + 12, contentW, y);
                }
            }
        }

        graphics.disableScissor();
        maxScroll = Misiones.maxScroll(y + scroll - from, to - from);
        scroll = Math.min(scroll, maxScroll);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Misiones.limitarScroll(scroll, (int) (-scrollY * 11), maxScroll);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_M) {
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
