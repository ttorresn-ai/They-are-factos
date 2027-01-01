package com.ejemplo.rtscolony.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.fml.loading.FMLPaths;

/** Tutorial opcional: se ofrece una vez y se puede reabrir con el botón ? de la vista RTS. */
final class TutorialScreen extends Screen {
    private record Page(String title, String... paragraphs) {}

    private static final List<Page> PAGES = List.of(
            new Page("Primeros pasos",
                    "Pulsa K para abrir la vista aérea. WASD mueve, Q/E gira, la rueda hace zoom y Esc sale.",
                    "Coloca primero el Ayuntamiento: fija el centro de tu cuadrícula. Usa un mundo Frontera o plano."),
            new Page("Calles y edificios",
                    "Elige Calle y arrastra: curvas y cruces se forman solos. Los edificios van en lotes que toquen una calle.",
                    "Las pestañas de abajo agrupan los edificios. Pasa el ratón para ver costo y requisitos. El candado significa que falta investigar."),
            new Page("Electricidad",
                    "Solo puedes construir dentro de la zona celeste. El Ayuntamiento da la primera; amplíala con postes y torres.",
                    "Molinos y Carboneras generan energía. La Planta también recibe FE externa por su acometida."),
            new Page("Recursos",
                    "Cada 30 s los productores explotan lo que tienen cerca: Leñador, Cantera, Mina, Granja, Cazador y Pescador.",
                    "El almacén guarda 1000 por recurso, más 1000 por nivel de Depósito. Con un Depósito puedes Depositar tus materiales."),
            new Page("Población y oro",
                    "Las viviendas suben la población, que aporta obreros y tropas. Sin obreros un edificio no rinde. Con Detener, en su panel, liberas los obreros de un edificio.",
                    "Los impuestos y gastos se cobran una vez al día. Si falta oro, la producción baja a la mitad."),
            new Page("Mejoras y ciudad",
                    "Mejora hasta nivel 3. El nivel 2 pide Carpintería y el 3 Cantería.",
                    "Mercado y Banco suben ingresos, la Escuela acelera investigaciones y el Hospital cura tropas.",
                    "Limpiar terreno da materiales; Demoler devuelve el 40%."),
            new Page("Investigación",
                    "Investiga en el Laboratorio y en el Laboratorio de guerra. Solo hay una investigación a la vez.",
                    "Cada avance desbloquea unidades, edificios o vehículos."),
            new Page("Tropas",
                    "Recluta desde cada edificio militar; hay cola de 5. Arrastra para seleccionar y usa clic derecho para mover.",
                    "X detiene, Z mantiene, P patrulla (Mayús añade puntos de control), C ataca avanzando. Ctrl+1 a 9 guarda grupos.",
                    "F cambia la formación, V la postura, G activa retaguardia, R abre las órdenes y U controla una unidad."),
            new Page("Defensa e infección",
                    "Murallas, puertas y torres frenan a la horda y caen cuando su vida llega a 0.",
                    "Clic derecho con tropas sobre un edificio militar o de defensa para atrincherarlas.",
                    "Los demás edificios gastan defensa y luego vida; si se infectan, repáralos."),
            new Page("Exploración",
                    "Aleja del todo el zoom para ver el mapa. Desde allí puedes enviar tropas lejos, aunque no haya chunks cargados.",
                    "Purga las ruinas infestadas y repáralas para sumarlas a tu colonia y conseguir planos."),
            new Page("Vehículos",
                    "Con Superb Warfare: Laboratorio de guerra, investigar, construir el edificio y fabricar.",
                    "Los aviones necesitan una Pista y los barcos agua abierta. B sube o baja tripulaciones; N les pasa munición."),
            new Page("Create y trenes",
                    "El Muelle de carga conecta embudos de Create con un Depósito. Conectado, recibe recursos; con redstone, los entrega y conserva 100.",
                    "Un Depósito remoto carga sus recursos a los trenes."),
            new Page("Alcalde y comandante",
                    "El Alcalde informa de la ciudad y el Comandante (Sala de mando) del ejército. J para hablar o pedir informe, H para voz.",
                    "La IA y la voz necesitan configurar una clave."),
            new Page("Modo creativo",
                    "En creativo tienes recursos y energía ilimitados y todas las investigaciones libres.",
                    "Al volver a supervivencia recuperas tus reservas e investigaciones de antes.",
                    "Puedes reabrir este tutorial con el botón ? de la vista RTS."));

    private static Boolean offered; // null: aún no se ha leído el archivo

    private final Screen parent;
    private int page; // -1: la pregunta inicial
    private int scroll, maxScroll;

    TutorialScreen(Screen parent) {
        super(Component.literal("Tutorial de RTS Colony"));
        this.parent = parent;
    }

    private static Path marker() {
        return FMLPaths.CONFIGDIR.get().resolve("rtscolony-tutorial.txt");
    }

    /** La primera vez que se entra a un mundo pregunta si se quiere ver; nunca vuelve a salir solo. */
    static void offerOnce(Minecraft mc) {
        if (offered == null) offered = Files.exists(marker());
        if (offered || mc.player == null || mc.screen != null || mc.player.tickCount < 60) return;
        offered = true;
        try {
            Files.writeString(marker(), "ofrecido");
        } catch (IOException e) {
            // Sin permiso de escritura solo se volverá a ofrecer en la próxima sesión.
        }
        TutorialScreen screen = new TutorialScreen(null);
        screen.page = -1;
        mc.setScreen(screen);
    }

    private int panelW() {
        return Math.min(320, width - 12);
    }

    private int panelH() {
        return Math.min(220, height - 12);
    }

    @Override
    protected void init() {
        int left = (width - panelW()) / 2, y = (height + panelH()) / 2 - 26;
        int third = (panelW() - 16) / 3;
        if (page < 0) {
            button("Ver tutorial", left + 8, y, third * 3 / 2 - 2, () -> go(0));
            button("Ahora no", left + 10 + third * 3 / 2, y, third * 3 / 2 - 2, this::onClose);
            return;
        }
        button("Anterior", left + 8, y, third - 2, () -> go(page - 1)).active = page > 0;
        button("Cerrar", left + 8 + third, y, third - 2, this::onClose);
        boolean last = page == PAGES.size() - 1;
        button(last ? "Terminar" : "Siguiente", left + 8 + third * 2, y, third - 2, () -> {
            if (last) onClose();
            else go(page + 1);
        });
    }

    private Button button(String label, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, w, 20).build());
    }

    private void go(int to) {
        page = to;
        scroll = 0;
        rebuildWidgets();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int left = (width - panelW()) / 2, top = (height - panelH()) / 2;
        Steam.panel(graphics, left, top, left + panelW(), top + panelH());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = (width - panelW()) / 2, top = (height - panelH()) / 2;
        String heading = page < 0 ? "¿Quieres ver el tutorial?"
                : PAGES.get(page).title() + "  (" + (page + 1) + "/" + PAGES.size() + ")";
        graphics.drawCenteredString(font, heading, width / 2, top + 9, Steam.TITLE);
        String[] text = page < 0
                ? new String[] {"Es opcional. Puedes abrirlo después con el botón ? de la vista RTS (tecla K)."}
                : PAGES.get(page).paragraphs();
        int from = top + 28, to = top + panelH() - 32, y = from - scroll;
        graphics.enableScissor(left, from, left + panelW(), to);
        for (String paragraph : text) {
            for (FormattedCharSequence line : font.split(Component.literal(paragraph), panelW() - 24)) {
                graphics.drawString(font, line, left + 12, y, 0xEEEEEE);
                y += 11;
            }
            y += 6;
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
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return parent == null;
    }
}
