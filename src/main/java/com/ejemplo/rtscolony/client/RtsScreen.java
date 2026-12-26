package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.Research;
import com.ejemplo.rtscolony.TroopNet;
import com.ejemplo.rtscolony.UnitKind;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Cámara aérea: WASD mueve, Q/E gira, rueda acerca o aleja, clic selecciona un edificio
 * o usa la herramienta elegida (arrastra para calles); clic derecho la suelta.
 * La cámara es una entidad que solo existe en el cliente; el jugador no se mueve.
 */
public class RtsScreen extends Screen {
    private static final float PITCH = 60.0F;

    private Entity camera;
    private double x, y, z;
    private float yaw;
    private long lastFrame;
    private static final int PANEL_W = 150, PANEL_H = 128, PANEL_Y = 20;

    /** Herramienta de construcción; null = modo selección. */
    private BuildingType selected = Network.latest.founded() ? null : BuildingType.TOWN_HALL;
    /** Celda (noroeste) del edificio seleccionado. */
    private int selectedX, selectedZ;
    private boolean hasSelection;
    private UiButton upgradeButton, repairButton, gateButton;
    private BlockPos hovered;
    private BlockPos dragStart;

    private final Set<UUID> troops = new HashSet<>();
    private final UiButton[] recruitButtons = new UiButton[UnitKind.values().length];
    private final UiButton[] studyButtons = new UiButton[Research.values().length];
    private final Map<BuildingType, UiButton> tools = new EnumMap<>(BuildingType.class);
    private final UiButton[] tabs = new UiButton[Category.values().length];
    private final List<UiButton> buttons = new ArrayList<>(); // todos, para fichas y clics
    private UiButton selectButton, depositButton;
    private Category category = Category.CITY;

    private static final int BAR_H = 52, SLOT = 24;

    private enum Category {
        CITY("Ciudad", BuildingType.TOWN_HALL, BuildingType.ROAD, BuildingType.CROSSWALK, BuildingType.HOUSE,
                BuildingType.APARTMENTS, BuildingType.PARK, BuildingType.MARKET, BuildingType.GREENHOUSE),
        SERVICES("Servicios", BuildingType.SCHOOL, BuildingType.HOSPITAL, BuildingType.DEPOSIT,
                BuildingType.POLICE, BuildingType.FIRE, BuildingType.WATER, BuildingType.GAS),
        MILITARY("Militar", BuildingType.BARRACKS, BuildingType.LABORATORY, BuildingType.RIFLE_RANGE,
                BuildingType.ARMORY, BuildingType.SNIPER_POST),
        DEFENSE("Defensa", BuildingType.WALL, BuildingType.GATE, BuildingType.TOWER),
        ENERGY("Energía", BuildingType.PLANT, BuildingType.POLE_WOOD, BuildingType.POLE_CONCRETE,
                BuildingType.PYLON);

        final String label;
        final List<BuildingType> types;

        Category(String label, BuildingType... types) {
            this.label = label;
            this.types = List.of(types);
        }
    }

    private static Item icon(BuildingType type) {
        return switch (type) {
            case ROAD -> Items.GRAY_CONCRETE;
            case CROSSWALK -> Items.WHITE_CARPET;
            case TOWN_HALL -> Items.BELL;
            case HOUSE -> Items.OAK_DOOR;
            case APARTMENTS -> Items.BRICKS;
            case PARK -> Items.OAK_SAPLING;
            case MARKET -> Items.EMERALD;
            case GREENHOUSE -> Items.GLASS;
            case SCHOOL -> Items.BOOK;
            case HOSPITAL -> Items.GOLDEN_APPLE;
            case DEPOSIT -> Items.BARREL;
            case POLICE -> Items.BLUE_BANNER;
            case FIRE -> Items.RED_BANNER;
            case WATER -> Items.WATER_BUCKET;
            case GAS -> Items.LAVA_BUCKET;
            case BARRACKS -> Items.IRON_SWORD;
            case LABORATORY -> Items.BREWING_STAND;
            case RIFLE_RANGE -> Items.TARGET;
            case ARMORY -> Items.ANVIL;
            case SNIPER_POST -> Items.SPYGLASS;
            case WALL -> Items.STONE_BRICK_WALL;
            case GATE -> Items.IRON_DOOR;
            case TOWER -> Items.LADDER;
            case PLANT -> Items.REDSTONE_BLOCK;
            case POLE_WOOD -> Items.OAK_FENCE;
            case POLE_CONCRETE -> Items.END_ROD;
            case PYLON -> Items.LIGHTNING_ROD;
            case UPGRADE -> Items.EXPERIENCE_BOTTLE;
            case REPAIR -> Items.IRON_PICKAXE;
            case TOGGLE -> Items.LEVER;
            case CUSTOM_1, CUSTOM_2, CUSTOM_3 -> Items.CHISELED_STONE_BRICKS;
        };
    }

    private static Item icon(UnitKind kind) {
        return switch (kind) {
            case MILITIA -> Items.STONE_SWORD;
            case SPEARMAN -> Items.TRIDENT;
            case ARCHER -> Items.BOW;
            case CROSSBOW -> Items.CROSSBOW;
            case SHIELD -> Items.SHIELD;
            case RIFLE -> Items.GUNPOWDER;
            case SHOTGUN -> Items.FIRE_CHARGE;
            case SNIPER -> Items.SPYGLASS;
        };
    }

    private static String name(BuildingType type) {
        return switch (type) {
            case TOWN_HALL -> "Ayuntamiento";
            case APARTMENTS -> "Apartamentos";
            case GREENHOUSE -> "Invernadero";
            case GAS -> "Gasolinera";
            case LABORATORY -> "Laboratorio";
            case CROSSWALK -> "Paso peatonal";
            case POLE_WOOD -> "Poste de madera";
            case POLE_CONCRETE -> "Poste de concreto";
            case PYLON -> "Torre de alta tensión";
            default -> type.label;
        };
    }
    private boolean mapMode;
    private double mapX, mapZ, mapScale = 1.0; // píxeles de interfaz por bloque
    private double boxX = -1, boxY; // inicio del recuadro de selección

    public RtsScreen() {
        super(Component.literal("RTS"));
    }

    @Override
    protected void init() {
        if (camera == null) {
            ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, minecraft.level);
            camera = stand;
            x = minecraft.player.getX();
            y = minecraft.player.getY() + 45;
            z = minecraft.player.getZ() - 25;
            lastFrame = System.nanoTime();
            moveCamera();
            minecraft.setCameraEntity(camera);
        }
        buttons.clear();
        tools.clear();
        for (Category c : Category.values()) {
            int w = Math.min(60, (width - 8) / Category.values().length);
            int left = (width - w * Category.values().length) / 2;
            tabs[c.ordinal()] = add(new UiButton(left + c.ordinal() * w, height - BAR_H + 3, w - 2, 15,
                    c.label, ItemStack.EMPTY, () -> category = c));
            for (int i = 0; i < c.types.size(); i++) {
                BuildingType type = c.types.get(i);
                int start = (width - c.types.size() * (SLOT + 2)) / 2;
                UiButton button = add(new UiButton(start + i * (SLOT + 2), height - SLOT - 4, SLOT, SLOT,
                        name(type), new ItemStack(icon(type)), () -> {
                    selected = type;
                    hasSelection = false;
                }));
                button.card = () -> buildingCard(type);
                tools.put(type, button);
            }
        }
        selectButton = add(new UiButton(6, height - SLOT - 4, SLOT, SLOT, "Seleccionar",
                new ItemStack(Items.SPECTRAL_ARROW), () -> selected = null));
        selectButton.card = () -> List.of(Component.literal("Seleccionar"),
                gray("Clic en un edificio o arrastra sobre tus tropas"));
        depositButton = add(new UiButton(width - SLOT - 6, height - SLOT - 4, SLOT, SLOT, "Depositar",
                new ItemStack(Items.CHEST),
                () -> PacketDistributor.sendToServer(new Network.Place(-1, BlockPos.ZERO))));
        depositButton.card = () -> List.of(Component.literal("Depositar"),
                gray("Pasa tus materiales a la colonia (requiere Depósito)"));

        int panelX = width - PANEL_W - 4;
        upgradeButton = add(new UiButton(panelX + 4, PANEL_Y + PANEL_H - 24, 70, 20, "Mejorar",
                new ItemStack(icon(BuildingType.UPGRADE)), () -> act(BuildingType.UPGRADE)));
        upgradeButton.card = this::upgradeCard;
        repairButton = add(new UiButton(panelX + 76, PANEL_Y + PANEL_H - 24, 70, 20, "Reparar",
                new ItemStack(icon(BuildingType.REPAIR)), () -> act(BuildingType.REPAIR)));
        repairButton.card = this::repairCard;
        gateButton = add(new UiButton(panelX + 4, PANEL_Y + PANEL_H - 46, 142, 20, "Abrir / Cerrar",
                new ItemStack(icon(BuildingType.TOGGLE)), () -> act(BuildingType.TOGGLE)));
        for (UnitKind kind : UnitKind.values()) {
            UiButton button = add(new UiButton(panelX - 146, PANEL_Y, 142, 24, kind.label,
                    new ItemStack(icon(kind)), () -> PacketDistributor.sendToServer(
                            new TroopNet.Recruit(selectedX, selectedZ, kind.ordinal()))));
            button.card = () -> unitCard(kind);
            recruitButtons[kind.ordinal()] = button;
        }
        for (Research r : Research.values()) {
            UiButton button = add(new UiButton(panelX - 146, PANEL_Y, 142, 21, r.label,
                    new ItemStack(icon(unitOf(r))),
                    () -> PacketDistributor.sendToServer(new TroopNet.Study(r.ordinal()))));
            button.card = () -> researchCard(r);
            studyButtons[r.ordinal()] = button;
        }
    }

    private UiButton add(UiButton button) {
        buttons.add(button);
        return addRenderableWidget(button);
    }

    private static UnitKind unitOf(Research r) {
        for (UnitKind kind : UnitKind.values()) {
            if (kind.research == r) return kind;
        }
        return UnitKind.MILITIA;
    }

    private static Component gray(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GRAY);
    }

    /** Una línea de costo: en rojo si no alcanza. */
    private static void cost(List<Component> lines, String resource, int needed, int owned) {
        if (needed <= 0) return;
        lines.add(Component.literal(resource + ": " + needed + " (tienes " + owned + ")")
                .withStyle(owned >= needed ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private static List<Component> costs(String title, int wood, int stone, int food) {
        Network.Sync s = Network.latest;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(title).withStyle(ChatFormatting.GOLD));
        cost(lines, "Madera", wood, s.wood());
        cost(lines, "Piedra", stone, s.stone());
        cost(lines, "Comida", food, s.food());
        return lines;
    }

    private static boolean affords(int wood, int stone, int food) {
        Network.Sync s = Network.latest;
        return s.wood() >= wood && s.stone() >= stone && s.food() >= food;
    }

    private static void missing(List<Component> lines, Research r) {
        if (!TroopNet.research.has(r)) {
            lines.add(Component.literal("Bloqueado: investiga " + r.label + " en el Laboratorio")
                    .withStyle(ChatFormatting.RED));
        }
    }

    private List<Component> buildingCard(BuildingType type) {
        List<Component> lines = costs(name(type), type.wood, type.stone, 0);
        if (type.template != null) lines.add(gray("Ocupa " + type.size + "x" + type.size + " módulos"));
        missing(lines, type.requires());
        return lines;
    }

    private List<Component> unitCard(UnitKind kind) {
        List<Component> lines = costs(kind.label, kind.wood, kind.stone, kind.food);
        missing(lines, kind.research);
        return lines;
    }

    private List<Component> researchCard(Research r) {
        List<Component> lines = TroopNet.research.has(r)
                ? new ArrayList<>(List.of(Component.literal(r.label).withStyle(ChatFormatting.GOLD),
                        Component.literal("Investigada").withStyle(ChatFormatting.GREEN)))
                : costs(r.label, r.wood, r.stone, r.food);
        lines.add(gray(unlocks(r)));
        if (!TroopNet.research.has(r)) {
            lines.add(gray("Duración: " + r.seconds + " s"));
            if (!TroopNet.research.has(r.requires)) {
                lines.add(Component.literal("Antes investiga " + r.requires.label).withStyle(ChatFormatting.RED));
            }
        }
        return lines;
    }

    private List<Component> upgradeCard() {
        Network.Info info = selection();
        if (info == null) return List.of();
        if (info.level() >= BuildingType.MAX_LEVEL) return List.of(Component.literal("Nivel máximo"));
        return costs("Mejorar a nivel " + (info.level() + 1), upgradeWood(info), upgradeStone(info), 0);
    }

    private static int upgradeWood(Network.Info info) {
        BuildingType type = info.buildingType();
        return (type == BuildingType.TOWN_HALL ? 100 : type.wood) * info.level();
    }

    private static int upgradeStone(Network.Info info) {
        BuildingType type = info.buildingType();
        return (type == BuildingType.TOWN_HALL ? 100 : type.stone) * info.level();
    }

    private static int repairCost(Network.Info info) {
        int damage = info.maxHealth() - info.health() + info.maxDefense() - info.defense();
        return damage / 4 + (info.infected() ? 50 : 0);
    }

    private List<Component> repairCard() {
        Network.Info info = selection();
        if (info == null) return List.of();
        int price = repairCost(info);
        return costs("Reparar", price, price, 0);
    }

    /** Texto de lo que abre una investigación: la unidad y, si lo tiene, su edificio propio. */
    private static String unlocks(Research r) {
        UnitKind kind = unitOf(r);
        return "Desbloquea: " + kind.label
                + (kind.building.requires() == r ? " y el edificio " + kind.building.label : "");
    }

    /** Muestra la pestaña activa y marca lo elegido, bloqueado o sin recursos. */
    private void updateToolbar() {
        boolean shown = !mapMode;
        for (Category c : Category.values()) {
            tabs[c.ordinal()].visible = shown;
            tabs[c.ordinal()].chosen = c == category;
        }
        tools.forEach((type, button) -> {
            button.visible = shown && category.types.contains(type);
            button.locked = !TroopNet.research.has(type.requires());
            button.active = !button.locked;
            button.poor = !affords(type.wood, type.stone, 0);
            button.chosen = selected == type;
        });
        selectButton.visible = depositButton.visible = shown;
        selectButton.chosen = selected == null;
    }

    private void drawCard(GuiGraphics graphics, int mouseX, int mouseY) {
        for (UiButton button : buttons) {
            if (!button.contains(mouseX, mouseY)) continue;
            List<Component> lines = button.card.get();
            if (!lines.isEmpty()) graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
    }

    private Network.Info selection() {
        if (!hasSelection) return null;
        return Network.buildings.stream()
                .filter(i -> i.cx() == selectedX && i.cz() == selectedZ)
                .findFirst().orElse(null);
    }

    private Network.Info buildingAt(BlockPos pos) {
        Network.Sync s = Network.latest;
        if (!s.founded()) return null;
        int cx = Math.floorDiv(pos.getX() - s.origin().getX(), BuildingType.CELL);
        int cz = Math.floorDiv(pos.getZ() - s.origin().getZ(), BuildingType.CELL);
        return Network.buildings.stream().filter(i -> {
            int size = i.buildingType().size;
            return cx >= i.cx() && cx < i.cx() + size && cz >= i.cz() && cz < i.cz() + size;
        }).findFirst().orElse(null);
    }

    private BlockPos cornerOf(Network.Info info) {
        return Network.latest.origin().offset(info.cx() * BuildingType.CELL, 0, info.cz() * BuildingType.CELL);
    }

    private void act(BuildingType action) {
        Network.Info info = selection();
        if (info == null) return;
        BlockPos center = cornerOf(info).offset(BuildingType.CELL / 2, 0, BuildingType.CELL / 2);
        PacketDistributor.sendToServer(new Network.Place(action.ordinal(), center));
    }

    private boolean overPanel(double mouseX, double mouseY) {
        return selection() != null && mouseX >= width - PANEL_W - 4
                && mouseY >= PANEL_Y && mouseY <= PANEL_Y + PANEL_H;
    }

    private void moveCamera() {
        camera.setPos(x, y, z);
        camera.setYRot(yaw);
        camera.setXRot(PITCH);
        camera.xo = camera.xOld = x;
        camera.yo = camera.yOld = y;
        camera.zo = camera.zOld = z;
        camera.yRotO = yaw;
        camera.xRotO = PITCH;
    }

    private boolean down(int key) {
        return InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key);
    }

    private void update() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastFrame) / 1.0e9);
        lastFrame = now;

        double forward = (down(GLFW.GLFW_KEY_W) ? 1 : 0) - (down(GLFW.GLFW_KEY_S) ? 1 : 0);
        double right = (down(GLFW.GLFW_KEY_D) ? 1 : 0) - (down(GLFW.GLFW_KEY_A) ? 1 : 0);
        yaw += (float) (((down(GLFW.GLFW_KEY_E) ? 1 : 0) - (down(GLFW.GLFW_KEY_Q) ? 1 : 0)) * 90 * dt);
        if (mapMode) { // norte arriba
            mapX += right * 300 / mapScale * dt;
            mapZ -= forward * 300 / mapScale * dt;
            return;
        }
        double rad = Math.toRadians(yaw);
        x += (-Math.sin(rad) * forward - Math.cos(rad) * right) * 20 * dt;
        z += (Math.cos(rad) * forward - Math.sin(rad) * right) * 20 * dt;
        moveCamera();
    }

    /** Lanza un rayo desde la cámara a través del cursor. */
    private BlockPos pick(int mouseX, int mouseY) {
        Vec3 from = minecraft.gameRenderer.getMainCamera().getPosition();
        Vec3 look = Vec3.directionFromRotation(PITCH, yaw);
        Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(look);
        double tan = Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2);
        double aspect = (double) width / height;
        double nx = 2.0 * mouseX / width - 1;
        double ny = 1 - 2.0 * mouseY / height;
        Vec3 dir = look.add(side.scale(nx * tan * aspect)).add(up.scale(ny * tan)).normalize();
        BlockHitResult hit = minecraft.level.clip(new ClipContext(from, from.add(dir.scale(300)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, camera));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        update();
        MapView.scan(minecraft);
        troops.retainAll(TroopNet.units.stream().map(TroopNet.Unit::id).toList());
        updateToolbar();
        if (mapMode) {
            renderMap(graphics, mouseX, mouseY, partialTick);
            return;
        }
        boolean overButton = buttons.stream().anyMatch(b -> b.contains(mouseX, mouseY));
        hovered = mouseY < height - BAR_H - 14 && !overButton && !overPanel(mouseX, mouseY)
                ? pick(mouseX, mouseY) : null;
        Network.Info info = selection();
        updateUnitButtons(info);
        upgradeButton.visible = info != null && !info.buildingType().isCustom();
        repairButton.visible = info != null;
        gateButton.visible = info != null && info.buildingType() == BuildingType.GATE;
        if (info != null) {
            upgradeButton.active = info.complete() && !info.infected() && info.level() < BuildingType.MAX_LEVEL;
            repairButton.active = info.complete() && (info.infected()
                    || info.health() < info.maxHealth() || info.defense() < info.maxDefense());
            upgradeButton.poor = info.level() < BuildingType.MAX_LEVEL
                    && !affords(upgradeWood(info), upgradeStone(info), 0);
            repairButton.poor = !affords(repairCost(info), repairCost(info), 0);
            drawPanel(graphics, info);
        }
        graphics.fill(0, height - BAR_H, width, height, 0xC0101218);
        graphics.fill(0, height - BAR_H, width, height - BAR_H + 1, 0xFF4A5160);
        super.render(graphics, mouseX, mouseY, partialTick);
        drawTroops(graphics);
        drawBox(graphics, mouseX, mouseY);
        drawCard(graphics, mouseX, mouseY);

        Network.Sync s = Network.latest;
        graphics.drawString(font, "Madera " + s.wood() + "  Piedra " + s.stone() + "  Comida " + s.food()
                + "  Oro " + s.gold() + "  Civiles " + s.civils() + "/" + s.housing(), 6, 6, 0xFFFFFF);
        String hint = selected == null
                ? "Clic en un edificio para seleccionarlo"
                : name(selected) + ": " + selected.wood + " madera, " + selected.stone + " piedra";
        graphics.drawString(font, hint, 6, height - BAR_H - 11, 0xFFFF55);
        Network.Power power = Network.power;
        boolean short_ = power.energy() == 0 && power.demand() > power.generation();
        graphics.drawString(font, "FE " + power.energy() + "/" + power.capacity() + "  consumo "
                + power.demand() + " FE/t" + (short_ ? "  APAGÓN" : ""), 6, 18, short_ ? 0xFF5555 : 0x55FFFF);
    }

    /** Junto al panel: las unidades del edificio, o las investigaciones si es el Laboratorio. */
    private void updateUnitButtons(Network.Info info) {
        boolean ready = info != null && info.complete() && !info.infected();
        TroopNet.Progress done = TroopNet.research;
        int row = PANEL_Y;
        for (UnitKind kind : UnitKind.values()) {
            UiButton b = recruitButtons[kind.ordinal()];
            b.visible = info != null && info.buildingType() == kind.building;
            if (!b.visible) continue;
            b.locked = !done.has(kind.research);
            b.poor = !affords(kind.wood, kind.stone, kind.food);
            b.active = ready && !b.locked;
            b.note = b.locked ? "Falta " + kind.research.label
                    : kind.wood + "M " + kind.stone + "P " + kind.food + "C";
            b.setY(row);
            row += 26;
        }
        for (Research r : Research.values()) {
            UiButton b = studyButtons[r.ordinal()];
            b.visible = info != null && info.buildingType() == BuildingType.LABORATORY;
            if (!b.visible) continue;
            boolean running = done.current() == r.ordinal();
            b.done = done.has(r);
            b.locked = !b.done && !done.has(r.requires);
            b.poor = !b.done && !running && !affords(r.wood, r.stone, r.food);
            b.active = ready && done.current() < 0 && !b.done && !b.locked;
            b.progress = running ? (float) done.seconds() / r.seconds : -1;
            b.setMessage(Component.literal(b.done ? r.label + " \u2714"
                    : running ? r.label + " " + done.seconds() + "/" + r.seconds + " s" : r.label));
            b.setY(row);
            row += 22;
        }
    }

    private void renderMap(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        MapView.draw(graphics, width, height, mapX, mapZ, mapScale);
        upgradeButton.visible = repairButton.visible = gateButton.visible = false;
        updateUnitButtons(null);
        Network.Sync s = Network.latest;
        if (s.founded()) {
            for (Network.Info i : Network.buildings) {
                BlockPos c = cornerOf(i);
                int side = i.buildingType().size * BuildingType.CELL;
                graphics.fill(screenX(c.getX()), screenY(c.getZ()), screenX(c.getX() + side),
                        screenY(c.getZ() + side), i.infected() ? 0xA055FF55 : 0xA0DDDDDD);
            }
        }
        int px = screenX(minecraft.player.getX()), py = screenY(minecraft.player.getZ());
        graphics.fill(px - 2, py - 2, px + 3, py + 3, 0xFFFFFF00);
        drawTroops(graphics);
        drawBox(graphics, mouseX, mouseY);
        graphics.drawString(font, "Mapa - tropas: " + troops.size() + "/" + TroopNet.units.size()
                + "  (clic der. mover, Ctrl atacar, Shift encadenar)", 6, 6, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private int screenX(double worldX) {
        return (int) Math.round(width / 2.0 + (worldX - mapX) * mapScale);
    }

    private int screenY(double worldZ) {
        return (int) Math.round(height / 2.0 + (worldZ - mapZ) * mapScale);
    }

    /** Posición en pantalla de un punto del mundo, en mapa o en 3D; null si queda detrás. */
    private int[] project(double wx, double wy, double wz) {
        if (mapMode) return new int[] {screenX(wx), screenY(wz)};
        Vec3 rel = new Vec3(wx, wy, wz).subtract(minecraft.gameRenderer.getMainCamera().getPosition());
        Vec3 look = Vec3.directionFromRotation(PITCH, yaw);
        Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(look);
        double depth = rel.dot(look);
        if (depth <= 0) return null;
        double tan = Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2);
        double nx = rel.dot(side) / (depth * tan * width / height);
        double ny = rel.dot(up) / (depth * tan);
        return new int[] {(int) ((nx + 1) / 2 * width), (int) ((1 - ny) / 2 * height)};
    }

    private void drawTroops(GuiGraphics graphics) {
        for (TroopNet.Unit u : TroopNet.units) {
            int[] p = project(u.x(), u.y() + 1, u.z());
            if (p == null) continue;
            int color = troops.contains(u.id()) ? 0xFF55FF55 : 0xFF3399FF;
            graphics.fill(p[0] - 2, p[1] - 2, p[0] + 3, p[1] + 3, color);
        }
    }

    private void drawBox(GuiGraphics graphics, int mouseX, int mouseY) {
        if (boxX >= 0) {
            graphics.fill((int) Math.min(boxX, mouseX), (int) Math.min(boxY, mouseY),
                    (int) Math.max(boxX, mouseX), (int) Math.max(boxY, mouseY), 0x4055FF55);
        }
    }

    private boolean orderTroops(double mouseX, double mouseY) {
        int x, z;
        if (mapMode) {
            x = (int) Math.floor(mapX + (mouseX - width / 2.0) / mapScale);
            z = (int) Math.floor(mapZ + (mouseY - height / 2.0) / mapScale);
        } else {
            if (hovered == null) return false;
            x = hovered.getX();
            z = hovered.getZ();
        }
        PacketDistributor.sendToServer(new TroopNet.Order(List.copyOf(troops), x, z,
                hasControlDown(), hasShiftDown()));
        return true;
    }

    private void selectBox(double mouseX, double mouseY) {
        if (!hasShiftDown()) troops.clear();
        double x0 = Math.min(boxX, mouseX) - 3, x1 = Math.max(boxX, mouseX) + 3;
        double y0 = Math.min(boxY, mouseY) - 3, y1 = Math.max(boxY, mouseY) + 3;
        for (TroopNet.Unit u : TroopNet.units) {
            int[] p = project(u.x(), u.y() + 1, u.z());
            if (p != null && p[0] >= x0 && p[0] <= x1 && p[1] >= y0 && p[1] <= y1) troops.add(u.id());
        }
    }

    private void drawPanel(GuiGraphics graphics, Network.Info info) {
        int x0 = width - PANEL_W - 4;
        graphics.fill(x0, PANEL_Y, x0 + PANEL_W, PANEL_Y + PANEL_H, 0xC0101010);
        String state = info.health() <= 0 ? "En ruinas" : info.infected() ? "Infectado"
                : info.complete() ? "Activo" : "En obra";
        graphics.drawString(font, info.buildingType().label + " - nivel " + info.level(),
                x0 + 6, PANEL_Y + 6, 0xFFFFFF);
        graphics.drawString(font, "Estado: " + state, x0 + 6, PANEL_Y + 18,
                info.infected() ? 0x55FF55 : 0xCCCCCC);
        drawBar(graphics, x0 + 6, PANEL_Y + 32, "Defensa", info.defense(), info.maxDefense(), 0xFF3399FF);
        drawBar(graphics, x0 + 6, PANEL_Y + 54, "Vida", info.health(), info.maxHealth(), 0xFFDD3333);
    }

    private void drawBar(GuiGraphics graphics, int x0, int y0, String label, int value, int max, int color) {
        graphics.drawString(font, label + " " + value + "/" + max, x0, y0, 0xFFFFFF);
        int full = PANEL_W - 12;
        graphics.fill(x0, y0 + 11, x0 + full, y0 + 16, 0xFF444444);
        graphics.fill(x0, y0 + 11, x0 + full * value / Math.max(1, max), y0 + 16, color);
    }

    /** Sin desenfoque ni oscurecido: queremos ver el mundo. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    private static BlockPos groundOf(BlockPos pos) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level.getBlockState(pos).canBeReplaced() ? pos.below() : pos;
    }

    /** Esquina noroeste del módulo que contiene la posición. */
    private BlockPos snap(BlockPos pos) {
        Network.Sync s = Network.latest;
        if (!s.founded()) return groundOf(pos);
        int cell = BuildingType.CELL;
        BlockPos o = s.origin();
        return o.offset(Math.floorDiv(pos.getX() - o.getX(), cell) * cell, 0,
                Math.floorDiv(pos.getZ() - o.getZ(), cell) * cell);
    }

    /** Trazado en L: primero en X y luego en Z. */
    private List<BlockPos> path(BlockPos from, BlockPos to) {
        int cell = BuildingType.CELL;
        List<BlockPos> cells = new ArrayList<>();
        BlockPos p = snap(from);
        BlockPos end = snap(to);
        cells.add(p);
        while (p.getX() != end.getX() && cells.size() < 40) {
            p = p.offset(Integer.signum(end.getX() - p.getX()) * cell, 0, 0);
            cells.add(p);
        }
        while (p.getZ() != end.getZ() && cells.size() < 40) {
            p = p.offset(0, 0, Integer.signum(end.getZ() - p.getZ()) * cell);
            cells.add(p);
        }
        return cells;
    }

    /** Recuadros en el suelo: verde en el seleccionado, blanco al construir. */
    void renderPreview(RenderLevelStageEvent event) {
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        if (mapMode) {
            pose.popPose();
            return;
        }
        if (selected != null && Network.latest.founded()) { // zona con electricidad: celeste
            BlockPos o = Network.latest.origin();
            for (int[] c : Network.power.covered()) {
                outline(pose, lines, o.offset(c[0] * BuildingType.CELL, 0, c[1] * BuildingType.CELL),
                        BuildingType.CELL, -0.2, 0.2F, 0.8F, 1.0F, 0.5F);
            }
        }
        if (selected != null && hovered != null) { // vista previa de construcción: blanco
            int side = selected.size * BuildingType.CELL;
            List<BlockPos> corners = dragStart != null && Network.latest.founded()
                    ? path(dragStart, hovered) : List.of(snap(hovered));
            for (BlockPos c : corners) {
                boolean lit = selected.isPole() || powered(c, selected.size);
                outline(pose, lines, c, side, 0, 1.0F, lit ? 1.0F : 0.2F, lit ? 1.0F : 0.2F, 1.0F);
            }
        }
        Network.Info under = selected == null && hovered != null ? buildingAt(hovered) : null;
        if (under != null) { // bajo el cursor: verde tenue
            outline(pose, lines, cornerOf(under), under.buildingType().size * BuildingType.CELL,
                    0, 0.2F, 1.0F, 0.2F, 0.4F);
        }
        Network.Info chosen = selection();
        if (chosen != null) { // seleccionado: recuadro verde, con varias líneas para que se vea grueso
            int side = chosen.buildingType().size * BuildingType.CELL;
            for (int i = 0; i < 4; i++) {
                outline(pose, lines, cornerOf(chosen), side, i * 0.08, 0.1F, 1.0F, 0.1F, 1.0F);
            }
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    /** Rectángulo horizontal apoyado sobre el suelo; grow lo ensancha. */
    private boolean powered(BlockPos corner, int size) {
        Network.Sync s = Network.latest;
        if (!s.founded()) return true;
        int cx = Math.floorDiv(corner.getX() - s.origin().getX(), BuildingType.CELL);
        int cz = Math.floorDiv(corner.getZ() - s.origin().getZ(), BuildingType.CELL);
        for (int x = cx; x < cx + size; x++) {
            for (int z = cz; z < cz + size; z++) {
                int px = x, pz = z;
                if (Network.power.covered().stream().noneMatch(c -> c[0] == px && c[1] == pz)) return false;
            }
        }
        return true;
    }

    private void outline(PoseStack pose, VertexConsumer lines, BlockPos corner, int side, double grow,
                         float r, float g, float b, float alpha) {
        double y0 = corner.getY() + 1.05;
        AABB flat = new AABB(corner.getX() - grow, y0, corner.getZ() - grow,
                corner.getX() + side + grow, y0, corner.getZ() + side + grow);
        LevelRenderer.renderLineBox(pose, lines, flat, r, g, b, alpha);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            setFocused(null);
            return true;
        }
        if (button == 1 && !troops.isEmpty() && selected == null) return orderTroops(mouseX, mouseY);
        if (mapMode) {
            if (button == 0) {
                boxX = mouseX;
                boxY = mouseY;
            } else if (button == 1) {
                troops.clear();
            }
            return true;
        }
        if (button == 1) { // soltar herramienta y selección
            troops.clear();
            selected = null;
            hasSelection = false;
            dragStart = null;
            return true;
        }
        if (button != 0 || hovered == null || overPanel(mouseX, mouseY)) return false;
        if (selected == null) {
            boxX = mouseX;
            boxY = mouseY;
            Network.Info info = buildingAt(hovered);
            hasSelection = info != null;
            if (info != null) {
                selectedX = info.cx();
                selectedZ = info.cz();
            }
        } else if (selected.isDragged()) {
            dragStart = hovered;
        } else {
            PacketDistributor.sendToServer(new Network.Place(selected.ordinal(), hovered));
            if (selected == BuildingType.TOWN_HALL) selected = null;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && boxX >= 0) {
            selectBox(mouseX, mouseY);
            if (!troops.isEmpty()) hasSelection = false;
            boxX = -1;
            return true;
        }
        if (button == 0 && dragStart != null && selected != null) {
            if (hovered != null && Network.latest.founded()) {
                for (BlockPos c : path(dragStart, hovered)) {
                    BlockPos center = c.offset(BuildingType.CELL / 2, 0, BuildingType.CELL / 2);
                    PacketDistributor.sendToServer(new Network.Place(selected.ordinal(), center));
                }
            }
            dragStart = null;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mapMode) {
            if (scrollY > 0 && mapScale >= 2.0) { // acercar del todo vuelve a la vista 3D
                mapMode = false;
                x = mapX;
                z = mapZ - 25;
            } else {
                mapScale = Math.max(0.125, Math.min(2.0, mapScale * (scrollY > 0 ? 1.25 : 0.8)));
            }
            return true;
        }
        if (scrollY < 0 && y - Vec3.directionFromRotation(PITCH, yaw).y * 2 >= minecraft.player.getY() + 100) {
            mapMode = true;
            mapX = x;
            mapZ = z + 25;
            mapScale = 1.5;
            selected = null;
            hasSelection = false;
            dragStart = null;
            return true;
        }
        Vec3 step = Vec3.directionFromRotation(PITCH, yaw).scale(scrollY * 2);
        double newY = y + step.y;
        if (newY > minecraft.player.getY() + 6 && newY < minecraft.player.getY() + 100) {
            x += step.x;
            y = newY;
            z += step.z;
        }
        return true;
    }

    @Override
    public void removed() {
        minecraft.setCameraEntity(minecraft.player);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
