package com.ejemplo.rtscolony.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import com.ejemplo.rtscolony.AvisosCombate;
import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.MapaIconos;
import com.ejemplo.rtscolony.Misiones;
import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.Research;
import com.ejemplo.rtscolony.ResearchEffects;
import com.ejemplo.rtscolony.RtsDraw;
import com.ejemplo.rtscolony.RuinKind;
import com.ejemplo.rtscolony.RadarNet;
import com.ejemplo.rtscolony.RuinNet;
import com.ejemplo.rtscolony.Ruins;
import com.ejemplo.rtscolony.TroopNet;
import com.ejemplo.rtscolony.UnitKind;
import com.ejemplo.rtscolony.ai.AiNet;
import com.ejemplo.rtscolony.sbw.SwBridge;
import com.ejemplo.rtscolony.sbw.SwNet;
import com.ejemplo.rtscolony.sbw.SwProduct;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import java.util.HashSet;
import java.util.IdentityHashMap;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.monster.Enemy;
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
    private static final int PANEL_W = 150, PANEL_H = 192, PANEL_Y = 40;
    private Component hudHover; // recurso bajo el ratón
    static int hudBottom = 36; // hasta dónde llega el texto de arriba
    private int listTop = PANEL_Y; // las listas empiezan bajo los avisos
    private UiButton smallerButton, biggerButton;
    private BuildingType previewType;
    private BlockPos previewCell;
    private long previewAt;
    private List<String> preview = List.of();

    /** Herramienta de construcción; null = modo selección. */
    private BuildingType selected = Network.latest.founded() ? null : BuildingType.TOWN_HALL;
    /** Celda (noroeste) del edificio seleccionado. */
    private int selectedX, selectedZ;
    private boolean hasSelection;
    private BlockPos wild; // esquina de la estructura abandonada elegida; null = ninguna
    private UiButton upgradeButton, repairButton, gateButton, demolishButton;
    private BlockPos doomed; // módulo pendiente de confirmar la demolición
    private long doomedAt;
    private final UiButton[] cargoButtons = new UiButton[3];
    private BlockPos hovered;
    private BlockPos dragStart;

    private final Set<UUID> troops = new HashSet<>();
    private final Set<UUID> liveUnits = new HashSet<>();
    private static final List<Set<UUID>> groups = java.util.stream.IntStream.range(0, 10)
            .<Set<UUID>>mapToObj(i -> new HashSet<>()).toList(); // Ctrl+1..9
    private static final String[] POSTURES = {"Agresiva", "Defensiva", "Alto el fuego"};
    private static final String[] FORMATIONS = {"Bloque", "Línea", "Columna", "Dispersa", "Cuña", "Círculo", "Táctica"};
    private static int formation = 6; // Táctica: posiciones según el tipo de unidad
    private BlockPos formStart;       // clic derecho mantenido: inicio de la línea del frente
    private UiButton postureButton, formationButton, rearguardButton, siteButton, controlButton, ordersButton;

    // ---------- Rueda de órdenes ----------
    private static final String[] WHEEL = {"Atacar", "Patrullar", "Mantener", "Detener", "Formar posiciones",
            "Alto el fuego", "Defensiva", "Agresiva"};
    private static final Item[] WHEEL_ICONS = {Items.IRON_SWORD, Items.COMPASS, Items.SHIELD, Items.BARRIER,
            Items.WHITE_BANNER, Items.FEATHER, Items.IRON_CHESTPLATE, Items.BLAZE_POWDER};
    private static final int WHEEL_R = 56;
    private boolean wheelOpen, wheelByKey;
    private int wheelX, wheelY, lastMouseX, lastMouseY;
    private double wheelAimX, wheelAimY; // adónde apuntaba el cursor al abrirla
    private BlockPos wheelTarget;
    private static final long DIVE = 1200; // ms del acercamiento antes de tomar el control
    private UUID diveId;
    private long diveStart;
    private double diveX, diveZ, diveScale;
    private int armedOrder = TroopNet.MOVE; // P o C: el próximo clic es patrullar o atacar
    private UUID lastClicked;
    private int targetDot; // último punto mandado a atacar, para marcarlo
    private int clicks, lastGroup;
    private long clickedAt, groupAt, dismissAt;
    private final UiButton[] recruitButtons = new UiButton[UnitKind.values().length];
    private final UiButton[] studyButtons = new UiButton[Research.values().length];
    private final UiButton[] productButtons = new UiButton[SwProduct.values().length];
    private UiButton moreButton;   // pasa de página las listas largas
    private int page;
    private boolean pageHas;       // hay un edificio al que corresponde la página
    private int pageCx, pageCz;
    private final Map<BuildingType, UiButton> tools = new EnumMap<>(BuildingType.class);
    private final UiButton[] tabs = new UiButton[Category.values().length];
    private final List<UiButton> buttons = new ArrayList<>(); // todos, para fichas y clics
    private UiButton selectButton, depositButton, misionesButton;
    private String shownMisiones = "";
    private final UiButton[] planButtons = new UiButton[8];
    private int selectedPlan;
    private Category category = Category.CITY;

    private static final int BAR_H = 40, SLOT = 20;

    // ---------- Cachés de dibujo (T22): iconos, textos y proyección ----------
    private static final int HUD_STATS = 7;
    private static final int RES_COUNT = com.ejemplo.rtscolony.Economy.Resource.values().length;
    private static ItemStack[] buildingStacks, unitStacks, ruinStacks, wheelStacks, resourceStacks;
    private static String[] unitLockedNote, unitCostNote;
    private final String[] hudText = new String[HUD_STATS];
    private final int[] hudColor = new int[HUD_STATS];
    private final int[] hudTextWidth = new int[HUD_STATS];
    private final int[] hudStatX = new int[HUD_STATS], hudStatY = new int[HUD_STATS];
    private final int[] hudSnap = new int[17], hudLast = new int[17];
    private boolean hudValid;
    private final String[] resAmount = new String[RES_COUNT], resDelta = new String[RES_COUNT];
    private final int[] resAmountWidth = new int[RES_COUNT], resTextWidth = new int[RES_COUNT];
    private final int[] resSlotX = new int[RES_COUNT], resSlotY = new int[RES_COUNT];
    private final int[] resLastStock = new int[RES_COUNT], resLastNet = new int[RES_COUNT];
    private boolean resValid;

    private RadarNet.State radarCacheState;
    private final Map<RadarNet.Contact, RadarText> radarTexts = new IdentityHashMap<>();
    private final List<RadarRow> radarRows = new ArrayList<>();
    private int radarRowCount;
    private record RadarText(String title, List<net.minecraft.util.FormattedCharSequence> detail) {}
    private static final class RadarRow {
        int top, bottom, contactIndex;
        RadarNet.Contact contact;
        RadarText text;
    }

    private boolean projValid;
    private int projWidth, projHeight;
    private float projYaw = Float.NaN;
    private double projFov = Double.NaN, projTan;
    private double projCamX, projCamY, projCamZ;
    private double projLookX, projLookY, projLookZ;
    private double projSideX, projSideY, projSideZ;
    private double projUpX, projUpY, projUpZ;
    private final int[] projScratch = new int[2];

    private final List<UiButton> unitButtons = new ArrayList<>();
    private final int[] studyShownState, studyShownSeconds;
    private int shownPosture = -1, shownFormation = -1, shownSiteWood = Integer.MIN_VALUE, shownSiteStone;
    private int shownRearguard = -1;
    private int shownGate = -1, shownDemolish = -1, shownMorePage = -1, shownMorePages = -1;
    private final int[] cargoLastWhat = new int[3], cargoLastLimit = new int[3], cargoLastSent = new int[3];
    private boolean cargoValid;
    private String speechText;
    private int speechWidth = -1, speechWidest;
    private List<String> speechLines = List.of();

    private enum Category {
        CITY("Ciudad", BuildingType.CLEAR, BuildingType.DEMOLISH, BuildingType.TOWN_HALL, BuildingType.ROAD, BuildingType.CROSSWALK, BuildingType.TENT, BuildingType.HOUSE,
                BuildingType.APARTMENTS, BuildingType.PARK, BuildingType.GREENHOUSE),
        PRODUCTION("Producción", BuildingType.SAWMILL, BuildingType.QUARRY, BuildingType.MINE, BuildingType.FARM,
                BuildingType.HUNTER, BuildingType.FISHERY, BuildingType.DEPOSIT),
        INDUSTRY("Industria", BuildingType.WOOD_WORKSHOP, BuildingType.STONE_WORKSHOP, BuildingType.FOUNDRY,
                BuildingType.MARKET, BuildingType.BANK, BuildingType.SHOP, BuildingType.NETHER_PORTAL),
        SERVICES("Servicios", BuildingType.SCHOOL, BuildingType.HOSPITAL,
                BuildingType.POLICE, BuildingType.SHELTER, BuildingType.FIRE, BuildingType.WATER, BuildingType.GAS),
        MILITARY("Militar", BuildingType.PLANNING, BuildingType.BARRACKS, BuildingType.LABORATORY, BuildingType.RIFLE_RANGE,
                BuildingType.ARMORY, BuildingType.SNIPER_POST, BuildingType.TESLA_LAB, BuildingType.TITAN_FORGE, BuildingType.KENNEL, BuildingType.WORKSHOP),
        DEFENSE("Defensa", BuildingType.WALL, BuildingType.GATE, BuildingType.TOWER, BuildingType.BALLISTA,
                BuildingType.RADAR, BuildingType.BUNKER, BuildingType.MG_NEST, BuildingType.MISSILE_SILO, BuildingType.AIRSHIP_DOCK,
                BuildingType.TESLA_SPIRE),
        ENERGY("Energía", BuildingType.PLANT, BuildingType.MILL, BuildingType.COAL_PLANT, BuildingType.POLE_WOOD, BuildingType.POLE_CONCRETE,
                BuildingType.PYLON),
        WARFARE("Guerra", BuildingType.WAR_LAB, BuildingType.ARSENAL, BuildingType.GARAGE,
                BuildingType.TANK_FACTORY, BuildingType.ARTILLERY_PARK, BuildingType.AIR_DEFENSE,
                BuildingType.HELIPAD, BuildingType.AIRPORT, BuildingType.RUNWAY, BuildingType.NAVAL_YARD),
        TRANSPORT("Trenes", BuildingType.RAIL, BuildingType.STATION, BuildingType.TUNNEL,
                BuildingType.MOUTH, BuildingType.MOUNTAIN,
                BuildingType.LOCOMOTIVE, BuildingType.TENDER, BuildingType.CAR_PASSENGER,
                BuildingType.CAR_CARGO, BuildingType.CAR_TANK, BuildingType.CAR_ARMORED, BuildingType.CAR_TURRET,
                BuildingType.CAR_MISSILE),
        PLANS("Planos"); // los botones salen de los planos guardados

        final String label;
        final List<BuildingType> types;

        Category(String label, BuildingType... types) {
            this.label = label;
            this.types = List.of(types);
        }
    }

    private static Item icon(BuildingType type) {
        return switch (type) {
            case CLEAR -> Items.IRON_SHOVEL;
            case RAIL -> Items.RAIL;
            case STATION -> Items.BELL;
            case TUNNEL -> Items.STONE_BRICKS;
            case MOUTH -> Items.STONE_BRICK_STAIRS;
            case MOUNTAIN -> Items.STONE;
            case ROAD -> Items.GRAY_CONCRETE;
            case CROSSWALK -> Items.WHITE_CARPET;
            case TOWN_HALL -> Items.BELL;
            case HOUSE -> Items.OAK_DOOR;
            case APARTMENTS -> Items.BRICKS;
            case PARK -> Items.OAK_SAPLING;
            case MARKET -> Items.EMERALD;
            case NETHER_PORTAL -> Items.OBSIDIAN;
            case SHOP -> Items.CLOCK;
            case GREENHOUSE -> Items.GLASS;
            case SCHOOL -> Items.BOOK;
            case HOSPITAL -> Items.GOLDEN_APPLE;
            case DEPOSIT -> Items.BARREL;
            case POLICE -> Items.BLUE_BANNER;
            case SHELTER -> Items.IRON_DOOR;
            case FIRE -> Items.RED_BANNER;
            case WATER -> Items.WATER_BUCKET;
            case GAS -> Items.LAVA_BUCKET;
            case BARRACKS -> Items.IRON_SWORD;
            case PLANNING -> Items.FILLED_MAP;
            case LABORATORY -> Items.BREWING_STAND;
            case RIFLE_RANGE -> Items.TARGET;
            case ARMORY -> Items.ANVIL;
            case SNIPER_POST -> Items.SPYGLASS;
            case DESIGN_SMALL, DESIGN_BIG -> Items.PAPER;
            case WALL -> Items.STONE_BRICK_WALL;
            case GATE -> Items.IRON_DOOR;
            case TOWER -> Items.LADDER;
            case RADAR -> Items.COMPASS;
            case PLANT -> Items.REDSTONE_BLOCK;
            case POLE_WOOD -> Items.OAK_FENCE;
            case POLE_CONCRETE -> Items.END_ROD;
            case PYLON -> Items.LIGHTNING_ROD;
            case UPGRADE -> Items.EXPERIENCE_BOTTLE;
            case REPAIR -> Items.IRON_PICKAXE;
            case TOGGLE -> Items.LEVER;
            case TENT -> Items.WHITE_WOOL;
            case SAWMILL -> Items.STONE_AXE;
            case QUARRY -> Items.STONECUTTER;
            case MINE -> Items.DIAMOND_PICKAXE;
            case FARM -> Items.WHEAT;
            case HUNTER -> Items.LEATHER;
            case FISHERY -> Items.FISHING_ROD;
            case WOOD_WORKSHOP -> Items.CRAFTING_TABLE;
            case STONE_WORKSHOP -> Items.CHISELED_STONE_BRICKS;
            case FOUNDRY -> Items.BLAST_FURNACE;
            case BANK -> Items.GOLD_INGOT;
            case MILL -> Items.FEATHER;
            case COAL_PLANT -> Items.COAL;
            case BALLISTA -> Items.ARROW;
            case DEMOLISH -> Items.TNT;
            case WAR_LAB -> Items.END_CRYSTAL;
            case ARSENAL -> Items.CROSSBOW;
            case GARAGE -> Items.MINECART;
            case TANK_FACTORY -> Items.NETHERITE_INGOT;
            case ARTILLERY_PARK -> Items.FIRE_CHARGE;
            case AIR_DEFENSE -> Items.SPECTRAL_ARROW;
            case HELIPAD -> Items.FEATHER;
            case AIRPORT -> Items.ELYTRA;
            case RUNWAY -> Items.BLACK_CONCRETE;
            case NAVAL_YARD -> Items.OAK_BOAT;
            case LOCOMOTIVE -> Items.FURNACE_MINECART;
            case TENDER -> Items.COAL_BLOCK;
            case CAR_PASSENGER -> Items.MINECART;
            case CAR_CARGO -> Items.CHEST_MINECART;
            case CAR_TANK -> Items.COPPER_BLOCK;
            case CAR_ARMORED -> Items.IRON_BLOCK;
            case TESLA_LAB -> Items.LIGHTNING_ROD;
            case TITAN_FORGE -> Items.ANVIL;
            case KENNEL -> Items.BONE;
            case WORKSHOP -> Items.PISTON;
            case MG_NEST, CAR_TURRET -> Items.DISPENSER;
            case MISSILE_SILO, CAR_MISSILE -> Items.FIREWORK_ROCKET;
            case AIRSHIP_DOCK -> Items.PHANTOM_MEMBRANE;
            case TESLA_SPIRE -> Items.END_ROD;
            case BUNKER -> Items.SHIELD;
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
            case GRENADIER -> Items.FIREWORK_STAR;
            case FLAMER -> Items.BLAZE_ROD;
            case MEDIC -> Items.GLISTERING_MELON_SLICE;
            case TESLA -> Items.LIGHTNING_ROD;
            case COLOSSUS -> Items.MACE;
            case SCOUT -> Items.LEATHER_BOOTS;
            case RANGER -> Items.SPECTRAL_ARROW;
            case BERSERKER -> Items.IRON_AXE;
            case HALBERDIER -> Items.DIAMOND_AXE;
            case DRUMMER -> Items.NOTE_BLOCK;
            case ROCKET -> Items.FIREWORK_ROCKET;
            case MORTAR -> Items.CAULDRON;
            case CRYO -> Items.SNOWBALL;
            case ACID -> Items.SLIME_BALL;
            case GAUSS -> Items.END_ROD;
            case DOG -> Items.BONE;
            case BOMB_DOG -> Items.TNT;
            case ENGINEER -> Items.IRON_PICKAXE;
            case DRONE -> Items.PHANTOM_MEMBRANE;
            case SENTRY -> Items.DISPENSER;
            case WALKER -> Items.PISTON;
            case MARSHAL -> Items.IRON_INGOT;
            case ASSAULT -> Items.IRON_NUGGET;
            case GUNNER -> Items.CHAIN;
            case CARABINERO -> Items.IRON_CHESTPLATE;
            case CAZADOR -> Items.TIPPED_ARROW;
            case DRIVER -> Items.SADDLE;
        };
    }

    private static ItemStack buildingStack(BuildingType type) {
        if (buildingStacks == null) buildingStacks = new ItemStack[BuildingType.values().length];
        ItemStack stack = buildingStacks[type.ordinal()];
        if (stack == null) {
            stack = new ItemStack(iconOf(type));
            buildingStacks[type.ordinal()] = stack;
        }
        return stack;
    }

    private static ItemStack unitStack(UnitKind kind) {
        if (unitStacks == null) unitStacks = new ItemStack[UnitKind.values().length];
        ItemStack stack = unitStacks[kind.ordinal()];
        if (stack == null) {
            stack = new ItemStack(icon(kind));
            unitStacks[kind.ordinal()] = stack;
        }
        return stack;
    }

    private static ItemStack ruinStack(RuinKind kind) {
        if (ruinStacks == null) ruinStacks = new ItemStack[RuinKind.values().length];
        ItemStack stack = ruinStacks[kind.ordinal()];
        if (stack == null) {
            stack = new ItemStack(icon(kind));
            ruinStacks[kind.ordinal()] = stack;
        }
        return stack;
    }

    private static ItemStack wheelStack(int index) {
        if (wheelStacks == null) wheelStacks = new ItemStack[WHEEL_ICONS.length];
        ItemStack stack = wheelStacks[index];
        if (stack == null) {
            stack = new ItemStack(WHEEL_ICONS[index]);
            wheelStacks[index] = stack;
        }
        return stack;
    }

    private static ItemStack resourceStack(com.ejemplo.rtscolony.Economy.Resource resource) {
        if (resourceStacks == null) resourceStacks = new ItemStack[RES_COUNT];
        ItemStack stack = resourceStacks[resource.ordinal()];
        if (stack == null) {
            stack = new ItemStack(ResourceIcons.item(resource));
            resourceStacks[resource.ordinal()] = stack;
        }
        return stack;
    }

    private static String unitNote(UnitKind kind, boolean locked) {
        if (unitLockedNote == null) {
            unitLockedNote = new String[UnitKind.values().length];
            unitCostNote = new String[UnitKind.values().length];
        }
        if (locked) {
            String note = unitLockedNote[kind.ordinal()];
            if (note == null) {
                note = "Falta " + kind.research.label;
                unitLockedNote[kind.ordinal()] = note;
            }
            return note;
        }
        String note = unitCostNote[kind.ordinal()];
        if (note == null) {
            note = kind.wood + "M " + kind.stone + "P " + kind.food + "C";
            unitCostNote[kind.ordinal()] = note;
        }
        return note;
    }

    private static String name(BuildingType type) {
        return switch (type) {
            case CLEAR -> "Limpiar terreno";
            case TOWN_HALL -> "Ayuntamiento";
            case PLANNING -> "Sala de mando";
            case APARTMENTS -> "Apartamentos";
            case GREENHOUSE -> "Invernadero";
            case GAS -> "Gasolinera";
            case LABORATORY -> "Laboratorio";
            case CROSSWALK -> "Paso peatonal";
            case POLE_WOOD -> "Poste de madera";
            case POLE_CONCRETE -> "Poste de concreto";
            case PYLON -> "Torre de alta tensión";
            case LOCOMOTIVE -> "Locomotora Steampunk";
            case TENDER -> "Ténder carbonero";
            case CAR_PASSENGER -> "Vagón de pasajeros";
            case CAR_CARGO -> "Vagón de carga";
            case CAR_TANK -> "Vagón cisterna";
            case CAR_ARMORED -> "Vagón blindado";
            case CAR_TURRET -> "Vagón ametrallador";
            case CAR_MISSILE -> "Vagón lanzamisiles";
            case MG_NEST -> "Nido de ametralladoras";
            case NETHER_PORTAL -> "Portal al Nether";
            case SHOP -> "Bazar de la colonia";
            case MISSILE_SILO -> "Silo de misiles";
            case AIRSHIP_DOCK -> "Muelle de dirigibles";
            case TESLA_SPIRE -> "Aguja Tesla de éter";
            default -> type.label;
        };
    }
    private boolean mapMode;
    private long nextWatch;
    private static final double CLOSE_ZOOM = 48; // altura de cámara desde la que se ven los zombis de verdad
    private double mapX, mapZ, mapScale = 1.0; // píxeles de interfaz por bloque
    private double boxX = -1, boxY; // inicio del recuadro de selección

    public RtsScreen() {
        super(Component.literal("RTS"));
        int research = Research.values().length;
        studyShownState = new int[research];
        studyShownSeconds = new int[research];
        java.util.Arrays.fill(studyShownState, -1);
        java.util.Arrays.fill(studyShownSeconds, -2);
    }

    @Override
    protected void init() {
        UiScale.apply(minecraft);
        width = minecraft.getWindow().getGuiScaledWidth();
        height = minecraft.getWindow().getGuiScaledHeight();
        if (camera == null) {
            // Marker: no tiene cabeza, daño ni altura de ojos; la vista sigue exactamente su giro.
            camera = new Marker(EntityType.MARKER, minecraft.level);
            x = minecraft.player.getX();
            y = minecraft.player.getY() + 45;
            z = minecraft.player.getZ() - 25;
            lastFrame = System.nanoTime();
            moveCamera();
            minecraft.setCameraEntity(camera);
        }
        // Al volver del tutorial la cámara ya existe: hay que recuperarla.
        minecraft.setCameraEntity(camera);
        lastFrame = System.nanoTime();
        buttons.clear();
        tools.clear();
        List<Category> shownTabs = new ArrayList<>(List.of(Category.values()));
        if (!SwBridge.available()) shownTabs.remove(Category.WARFARE);
        for (Category c : Category.values()) {
            int w = Math.min(54, (width - 80) / shownTabs.size());
            int left = (width - w * shownTabs.size()) / 2;
            tabs[c.ordinal()] = add(new UiButton(left + Math.max(0, shownTabs.indexOf(c)) * w,
                    height - BAR_H + 2, w - 2, 13, c.label, ItemStack.EMPTY, () -> category = c));
            for (int i = 0; i < c.types.size(); i++) {
                BuildingType type = c.types.get(i);
                int start = (width - c.types.size() * (SLOT + 2)) / 2;
                UiButton button = add(new UiButton(start + i * (SLOT + 2), height - SLOT - 2, SLOT, SLOT,
                        name(type), new ItemStack(icon(type)), () -> {
                    selected = type;
                    hasSelection = false;
            wild = null;
                }));
                button.card = () -> buildingCard(type);
                tools.put(type, button);
            }
        }
        for (int i = 0; i < planButtons.length; i++) {
            int slot = i;
            planButtons[i] = add(new UiButton((width - 8 * (SLOT + 2)) / 2 + i * (SLOT + 2), height - SLOT - 2,
                    SLOT, SLOT, "Plano", new ItemStack(Items.PAPER), () -> {
                if (slot >= AiNet.plans.size()) return;
                AiNet.PlanInfo p = AiNet.plans.get(slot);
                selectedPlan = p.id();
                selected = p.size() == 2 ? BuildingType.DESIGN_BIG : BuildingType.DESIGN_SMALL;
                hasSelection = false;
            wild = null;
            }));
            planButtons[i].card = () -> {
                if (slot >= AiNet.plans.size()) return List.of();
                AiNet.PlanInfo p = AiNet.plans.get(slot);
                List<Component> lines = costs(p.name(), p.wood(), p.stone(), 0);
                lines.add(gray("Ocupa " + p.size() + "x" + p.size() + " módulos"));
                return lines;
            };
        }
        selectButton = add(new UiButton(6, height - SLOT - 2, SLOT, SLOT, "Seleccionar",
                new ItemStack(Items.SPECTRAL_ARROW), () -> selected = null));
        selectButton.card = () -> List.of(Component.literal("Seleccionar"),
                gray("Clic en un edificio o arrastra sobre tus tropas"));
        depositButton = add(new UiButton(width - SLOT - 6, height - SLOT - 2, SLOT, SLOT, "Depositar",
                new ItemStack(Items.CHEST),
                () -> PacketDistributor.sendToServer(new Network.Place(-1, BlockPos.ZERO))));
        depositButton.card = () -> List.of(Component.literal("Depositar"),
                gray("Pasa tus materiales a la colonia (requiere Depósito)"));

        smallerButton = add(new UiButton(6, height - BAR_H + 2, 14, 13, "-", ItemStack.EMPTY, () -> resizeUi(-1)));
        biggerButton = add(new UiButton(22, height - BAR_H + 2, 14, 13, "+", ItemStack.EMPTY, () -> resizeUi(1)));
        smallerButton.card = biggerButton.card = () -> List.of(Component.literal("Tamaño de la interfaz"),
                gray("También con las teclas + y -"));
        UiButton help = add(new UiButton(width - 20, height - BAR_H + 2, 14, 13, "?", ItemStack.EMPTY,
                () -> minecraft.setScreen(new AyudaScreen(this))));
        help.card = () -> List.of(Component.literal("Ayuda y primeros pasos (F2)"),
                gray("Controles, bucle de juego y objetivos iniciales"));
        misionesButton = add(new UiButton(width - 40, height - BAR_H + 2, 18, 13, "M", ItemStack.EMPTY,
                () -> minecraft.setScreen(new MisionesScreen(this))));
        misionesButton.card = () -> {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal(Misiones.TITULO + " (M)"));
            for (String line : Misiones.resumenLineas(Network.misiones)) lines.add(gray(line));
            return lines;
        };
        int panelX = width - PANEL_W - 4;
        postureButton = add(new UiButton(4, height - BAR_H - 30, 120, 16, "Postura", ItemStack.EMPTY,
                this::cyclePosture));
        postureButton.card = () -> List.of(Component.literal("Postura (V)"),
                gray("Agresiva persigue; defensiva dispara al paso; alto el fuego solo ataca lo que ordenes"));
        formationButton = add(new UiButton(126, height - BAR_H - 30, 120, 16, "Formación", ItemStack.EMPTY,
                this::cycleFormation));
        formationButton.card = () -> List.of(Component.literal("Formación (F)"),
                gray("Las elegidas se reordenan al momento y marchan así"));
        rearguardButton = add(new UiButton(436, height - BAR_H - 30, 116, 16, "Retaguardia: No", ItemStack.EMPTY,
                this::toggleRearguard));
        rearguardButton.card = () -> List.of(Component.literal("Retaguardia (G)"),
                gray("Mantiene el puesto atrincherado sin perseguir ni maniobrar; en formación va detrás"));
        controlButton = add(new UiButton(248, height - BAR_H - 30, 90, 16, "Controlar (U)", ItemStack.EMPTY,
                this::startDive));
        ordersButton = add(new UiButton(342, height - BAR_H - 30, 90, 16, "Órdenes (R)", ItemStack.EMPTY,
                () -> openWheel(false)));
        ordersButton.card = () -> List.of(Component.literal("Rueda de órdenes"),
                gray("Mantén R apuntando a un punto y suelta sobre la orden"));
        controlButton.card = () -> List.of(Component.literal("Controlar"),
                gray("Toma su cuerpo, equipo y habilidades"));
        siteButton = add(new UiButton(panelX + 4, PANEL_Y + 66, 142, 16, "Reparar", ItemStack.EMPTY, () -> {
            Wild w = wildSelection();
            if (w != null) PacketDistributor.sendToServer(new RuinNet.Repair(w.from().getX(), w.from().getZ()));
        }));
        upgradeButton = add(new UiButton(panelX + 4, PANEL_Y + PANEL_H - 38, 70, 16, "Mejorar",
                new ItemStack(icon(BuildingType.UPGRADE)), () -> act(BuildingType.UPGRADE)));
        upgradeButton.card = this::upgradeCard;
        repairButton = add(new UiButton(panelX + 76, PANEL_Y + PANEL_H - 38, 70, 16, "Reparar",
                new ItemStack(icon(BuildingType.REPAIR)), () -> act(BuildingType.REPAIR)));
        repairButton.card = this::repairCard;
        demolishButton = add(new UiButton(panelX + 4, PANEL_Y + PANEL_H - 20, 142, 16, "Demoler",
                new ItemStack(Items.TNT), () -> {
            Network.Info info = selection();
            if (info != null && confirmed(cornerOf(info))) act(BuildingType.DEMOLISH);
        }));
        demolishButton.card = () -> List.of(Component.literal("Demoler"),
                gray("Pide un segundo clic. Recuperas el 40% de lo gastado"));
        gateButton = add(new UiButton(panelX + 4, PANEL_Y + PANEL_H - 56, 142, 16, "Abrir / Cerrar",
                new ItemStack(icon(BuildingType.TOGGLE)), () -> act(BuildingType.TOGGLE)));
        Item[] cargoIcons = {Items.HOPPER, Items.PAPER, Items.CLOCK};
        for (int i = 0; i < cargoButtons.length; i++) {
            int what = i;
            cargoButtons[i] = add(new UiButton(panelX - 146, PANEL_Y + i * 26, 142, 24, "Carga",
                    new ItemStack(cargoIcons[i]), () -> PacketDistributor.sendToServer(
                            new Network.SetCargo(selectedX, selectedZ, what))));
            cargoButtons[i].card = () -> List.of(Component.literal("Carga del muelle"),
                    gray("Elige qué sale y cuánto; Reiniciar repite el envío"));
        }
        for (UnitKind kind : UnitKind.values()) {
            UiButton button = add(new UiButton(panelX - 146, PANEL_Y, 142, 22, kind.label,
                    new ItemStack(icon(kind)), () -> PacketDistributor.sendToServer(
                            new TroopNet.Recruit(selectedX, selectedZ, kind.ordinal()))));
            button.card = () -> unitCard(kind);
            recruitButtons[kind.ordinal()] = button;
        }
        for (Research r : Research.values()) {
            UiButton button = add(new UiButton(panelX - 146, PANEL_Y, 142, 21, r.label,
                    new ItemStack(researchIcon(r)),
                    () -> PacketDistributor.sendToServer(new TroopNet.Study(r.ordinal()))));
            button.card = () -> researchCard(r);
            studyButtons[r.ordinal()] = button;
        }
        moreButton = add(new UiButton(panelX - 146, PANEL_Y, 142, 22, "Más", new ItemStack(Items.ARROW),
                () -> page++));
        for (SwProduct p : SwProduct.values()) {
            UiButton button = add(new UiButton(panelX - 146, PANEL_Y, 142, 22, p.label, swIcon(p),
                    () -> PacketDistributor.sendToServer(new SwNet.Produce(selectedX, selectedZ, p.ordinal()))));
            button.card = () -> productCard(p);
            productButtons[p.ordinal()] = button;
        }
    }

    private void resizeUi(int step) {
        UiScale.change(minecraft, step);
        boxX = -1;
        dragStart = null;
        rebuildWidgets();
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        if (diveId == null && (typed == '+' || typed == '-')) {
            resizeUi(typed == '+' ? 1 : -1);
            return true;
        }
        return super.charTyped(typed, modifiers);
    }

    private UiButton add(UiButton button) {
        buttons.add(button);
        return addRenderableWidget(button);
    }

    private static Item researchIcon(Research r) {
        if (r == Research.CAMPAIGN_LOGISTICS) return Items.COMPASS;
        if (r == Research.IMPROVED_POWDER) return Items.GUNPOWDER;
        if (r.lab() != BuildingType.LABORATORY) return Items.WRITABLE_BOOK;
        if (r.ordinal() >= Research.FORTIFICATIONS.ordinal()) {
            for (BuildingType t : BuildingType.values()) {
                if (t.requires() == r) return icon(t);
            }
        }
        return icon(unitOf(r));
    }

    private static UnitKind unitOf(Research r) {
        if (r == Research.GUNPOWDER) return UnitKind.MARSHAL;
        for (UnitKind kind : UnitKind.values()) {
            if (kind.research == r) return kind;
        }
        return UnitKind.MILITIA;
    }

    /** El icono propio del objeto de Superb Warfare; los vehículos usan uno genérico. */
    private static ItemStack swIcon(SwProduct p) {
        if (!p.isVehicle()) {
            var item = BuiltInRegistries.ITEM.getOptional(
                    ResourceLocation.fromNamespaceAndPath(SwBridge.MODID, p.id));
            if (item.isPresent()) return new ItemStack(item.get());
            return new ItemStack(Items.CHEST);
        }
        return new ItemStack(icon(p.building));
    }

    private static List<Component> swCosts(String title, int[] cost) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(title).withStyle(ChatFormatting.GOLD));
        for (var r : com.ejemplo.rtscolony.Economy.Resource.values()) {
            cost(lines, r, cost[r.ordinal()], Network.econ.stock()[r.ordinal()]);
        }
        return lines;
    }

    private static boolean swAffords(int[] cost) {
        for (int i = 0; i < cost.length; i++) {
            if (Network.econ.stock()[i] < cost[i]) return false;
        }
        return true;
    }

    private List<Component> productCard(SwProduct p) {
        List<Component> lines = swCosts(p.count > 1 ? p.count + " x " + p.label : p.label, p.cost());
        if (p.isVehicle()) lines.add(gray("Fabricación: " + p.seconds + " s"));
        if (p.level > 1) lines.add(gray("Edificio nivel " + p.level));
        if (p.runway > 0) lines.add(gray("Pista recta: " + p.runway + " tramos"));
        if (p.research != null && !TroopNet.research.has(p.research)) {
            lines.add(Component.literal("Bloqueado: investiga " + p.research.label)
                    .withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    private static Component gray(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GRAY);
    }

    /** Una línea de costo con icono: en rojo si no alcanza. */
    private static void cost(List<Component> lines, com.ejemplo.rtscolony.Economy.Resource r, int needed, int owned) {
        if (needed <= 0) return;
        lines.add(ResourceIcons.glyph(r).append(Component.literal(" " + needed + " " + r.label + " (tienes " + owned + ")")
                .withStyle(style -> style.withFont(net.minecraft.network.chat.Style.DEFAULT_FONT)
                        .applyFormat(owned >= needed ? ChatFormatting.GREEN : ChatFormatting.RED))));
    }

    private static List<Component> costs(String title, int wood, int stone, int food) {
        Network.Sync s = Network.latest;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(title).withStyle(ChatFormatting.GOLD));
        cost(lines, com.ejemplo.rtscolony.Economy.Resource.WOOD, wood, s.wood());
        cost(lines, com.ejemplo.rtscolony.Economy.Resource.STONE, stone, s.stone());
        cost(lines, com.ejemplo.rtscolony.Economy.Resource.FOOD, food, s.food());
        return lines;
    }

    private static boolean affords(int wood, int stone, int food) {
        Network.Sync s = Network.latest;
        return s.wood() >= wood && s.stone() >= stone && s.food() >= food;
    }

    private static void missing(List<Component> lines, Research r) {
        if (!TroopNet.research.has(r)) {
            lines.add(Component.literal("Bloqueado: investiga " + r.label + " en el " + r.lab().label)
                    .withStyle(ChatFormatting.RED));
        }
    }

    private List<Component> buildingCard(BuildingType type) {
        List<Component> lines = costs(name(type), type.wood, type.stone, 0);
        if (type.template != null) lines.add(gray("Ocupa " + type.size + "x" + type.size + " módulos"));
        missing(lines, type.requires());
        int[] extra = com.ejemplo.rtscolony.Economy.extraCost(type);
        for (var r : com.ejemplo.rtscolony.Economy.Resource.values()) {
            cost(lines, r, extra[r.ordinal()], Network.econ.stock()[r.ordinal()]);
        }
        int jobs = com.ejemplo.rtscolony.Economy.jobs(type), upkeep = com.ejemplo.rtscolony.Economy.upkeep(type);
        if (jobs + upkeep > 0) lines.add(gray("Obreros: " + jobs + "  Gasto: " + upkeep + " oro/día"));
        if (type.housing > 0) {
            lines.add(gray("Impuestos: hasta " + com.ejemplo.rtscolony.Economy.tax(type, 1, type.housing)
                    + " oro/día (" + type.housing + " hab.)"));
        }
        if (!help(type).isEmpty()) lines.add(gray(help(type)));
        if (type == BuildingType.CLEAR) {
            lines.add(gray("Gratis. Quita árboles y casas; no montañas ni bosques densos"));
        }
        return lines;
    }

    private static String help(BuildingType type) {
        return switch (type) {
            case SAWMILL -> "Madera según los árboles cercanos";
            case QUARRY -> "Piedra; rinde más junto a roca";
            case MINE -> "Extrae las menas cercanas";
            case FARM -> "Comida según la tierra libre";
            case HUNTER -> "Comida de los bosques";
            case RAIL -> "Vía de Create; arrastra. Las curvas se ponen a mano";
            case DEMOLISH -> "Dos clics. Recuperas el 40% de lo gastado";
            case STATION -> "Andén sobre un tramo recto de vía";
            case TUNNEL -> "Subterráneo; para salir usa la Boca";
            case MOUTH -> "Rampa a la superficie: en el extremo de un túnel";
            case MOUNTAIN -> "Perfora montañas a ras del suelo; arrastra";
            case LOCOMOTIVE -> "Locomotora Steampunk con chimenea humeante; sobre vía recta";
            case TENDER -> "Vagón de carbón y agua para acompañar la locomotora";
            case CAR_PASSENGER -> "Vagón salón victoriano iluminado y amueblado";
            case CAR_CARGO -> "Vagón logístico con bóveda e interfaz de carga Create";
            case CAR_TANK -> "Vagón cisterna de cobre y latón con tanques";
            case CAR_ARMORED -> "Vagón escolta blindado con plataforma defensiva";
            case SHELTER -> "Aísla a los heridos y detiene la incubación";
            case SCHOOL -> "+20% investigación global por nivel (máx. +60%) con obreros";
            case HOSPITAL -> "Cura y evita 10% de bajas por nivel; acelera civiles heridos";
            case TOWN_HALL -> "Proclama doctrina y decretos cívicos; centro de la colonia";
            case RADAR -> "Capta y avisa hordas lejanas con antelación; marca objetivos para los silos";
            case PLANNING -> "Sede del comandante: tropas y murallas";
            case POLE_WOOD, POLE_CONCRETE -> "Cabe sobre una calle: clic en el tramo";
            case FISHERY -> "Comida del agua cercana";
            case WOOD_WORKSHOP -> "+20% madera y comida; permite nivel 2";
            case STONE_WORKSHOP -> "+20% piedra; permite nivel 3";
            case FOUNDRY -> "+30% en minas";
            case MARKET -> "+25% impuestos por nivel (máx. 100%)";
            case NETHER_PORTAL -> "Expediciones al Nether: gastan comida; pon un embudo en su boca de salida o usa /nether";
            case SHOP -> "Tienda física: stock diario de recursos y piezas de Create; usa /rtscolony tienda junto al Bazar";
            case BANK -> "+150 oro/día por nivel, interés sobre reservas y préstamos";
            case DEPOSIT -> "+1000 de almacén por nivel. Sin calle al Ayuntamiento es remoto";
            case PLANT -> "+120 FE/t por nivel; quema carbón para +60 FE/t por nivel y circuitos esenciales";
            case BUNKER -> "Guarnición reforzada (8 plazas) y 40-60% menos daño según nivel";
            case MILL -> "+30 FE/t por nivel";
            case COAL_PLANT -> "+200 FE/t; quema 5 carbón por ciclo";
            case BALLISTA -> "Dispara sola a los enemigos";
            case MG_NEST -> "Ráfagas automáticas a corta distancia";
            case MISSILE_SILO -> "Misiles contra grupos lejanos; gasta hierro y carbón";
            case AIRSHIP_DOCK -> "Bombardeo aéreo en hilera; gasta hierro y carbón";
            case TESLA_SPIRE -> "Rayos encadenados que arrasan a su alrededor";
            case CAR_TURRET -> "Vagón con torreta automática";
            case CAR_MISSILE -> "Vagón lanzacohetes; gasta hierro y carbón";
            case WAR_LAB -> "Investigaciones de Superb Warfare. Pide un Laboratorio activo";
            case ARSENAL -> "Cajas de munición y equipo. Pide un Lab. de guerra";
            case GARAGE -> "Vehículos ligeros";
            case TANK_FACTORY -> "Blindados y carros de combate";
            case ARTILLERY_PARK -> "Morteros, cañones y artillería";
            case AIR_DEFENSE -> "Torretas y antiaéreos";
            case HELIPAD -> "Helicópteros y drones";
            case AIRPORT -> "Aviones; necesita pista recta a su lado";
            case RUNWAY -> "Arrastra una recta que toque el Aeropuerto";
            case GAS -> SwBridge.available() ? "Surtidores que recargan vehículos cercanos con FE de la red" : "";
            case NAVAL_YARD -> "Lanchas; colócalo a menos de 20 bloques del agua";
            default -> "";
        };
    }

    /** Antes de construir muestra cuánto rendiría ahí, como en TAB. */
    private void updatePreview() {
        Network.Sync s = Network.latest;
        if (selected == null || !com.ejemplo.rtscolony.Economy.isProducer(selected) || hovered == null || !s.founded()) {
            preview = List.of();
            previewType = null;
            return;
        }
        BlockPos cell = snap(hovered);
        long now = System.currentTimeMillis();
        if (selected == previewType && cell.equals(previewCell) && now - previewAt < 1000) return;
        previewType = selected;
        previewCell = cell;
        previewAt = now;
        int size = BuildingType.CELL;
        int cx = Math.floorDiv(cell.getX() - s.origin().getX(), size);
        int cz = Math.floorDiv(cell.getZ() - s.origin().getZ(), size);
        int r = com.ejemplo.rtscolony.Economy.radius(selected, 1);
        int[] total = new int[com.ejemplo.rtscolony.Economy.Terrain.values().length];
        for (int x = cx - r; x < cx + selected.size + r; x++) {
            for (int z = cz - r; z < cz + selected.size + r; z++) {
                if (x >= cx && x < cx + selected.size && z >= cz && z < cz + selected.size) continue;
                if (taken(x, z, selected)) continue;
                int[] count = com.ejemplo.rtscolony.TerrainSurvey.scan(minecraft.level,
                        s.origin().offset(x * size, 0, z * size));
                if (count != null) for (int i = 0; i < total.length; i++) total[i] += count[i];
            }
        }
        int[] out = com.ejemplo.rtscolony.Economy.baseOutput(selected, total);
        List<String> lines = new ArrayList<>();
        for (var res : com.ejemplo.rtscolony.Economy.Resource.values()) {
            if (out[res.ordinal()] > 0) lines.add("+" + out[res.ordinal()] + " " + res.label);
        }
        preview = lines.isEmpty() ? List.of("Sin recursos aquí") : lines;
    }

    /** ¿El módulo ya está ocupado o lo explota otro edificio del mismo tipo? */
    private boolean taken(int x, int z, BuildingType type) {
        for (Network.Info i : Network.buildings) {
            int r = i.buildingType() == type ? com.ejemplo.rtscolony.Economy.radius(type, i.level()) : 0;
            int size = i.buildingType().size;
            if (x >= i.cx() - r && x < i.cx() + size + r && z >= i.cz() - r && z < i.cz() + size + r) return true;
        }
        return false;
    }

    private List<Component> unitCard(UnitKind kind) {
        List<Component> lines = costs(kind.label, kind.wood, kind.stone, kind.food);
        lines.add(gray("Plazas " + kind.supply() + "  Mantenimiento " + kind.upkeep() + " oro/día"));
        lines.add(gray("Entrenamiento " + kind.trainSeconds() + " s"));
        missing(lines, kind.research);
        return lines;
    }

    private List<Component> researchCard(Research r) {
        List<Component> lines = TroopNet.research.has(r)
                ? new ArrayList<>(List.of(Component.literal(r.label).withStyle(ChatFormatting.GOLD),
                        Component.literal("Investigada").withStyle(ChatFormatting.GREEN)))
                : swCosts(r.label, r.cost());
        lines.add(gray(unlocks(r)));
        if (!TroopNet.research.has(r)) {
            lines.add(gray("Duración: " + r.seconds + " s"));
            if (r.labLevel > 1) lines.add(gray("Laboratorio de nivel " + r.labLevel));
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
        List<Component> lines = costs("Mejorar a nivel " + (info.level() + 1), upgradeWood(info), upgradeStone(info), upgradeFood(info));
        BuildingType needs = com.ejemplo.rtscolony.Economy.upgradeNeeds(info.buildingType(), info.level() + 1);
        if (needs != null) lines.add(gray("Requiere " + needs.label + " activa"));
        BuildingType home = info.buildingType();
        int spend = com.ejemplo.rtscolony.Economy.upkeep(home);
        if (spend > 0) lines.add(gray("Gasto: " + spend * info.level() + " -> " + spend * (info.level() + 1) + " oro/día"));
        if (home.housing > 0) {
            int next = info.level() + 1;
            lines.add(gray("Impuestos máx.: "
                    + com.ejemplo.rtscolony.Economy.tax(home, info.level(), home.housing * info.level()) + " -> "
                    + com.ejemplo.rtscolony.Economy.tax(home, next, home.housing * next) + " oro"));
        }
        return lines;
    }

    private static int upgradeWood(Network.Info info) {
        BuildingType type = info.buildingType();
        return (type == BuildingType.TOWN_HALL ? 100 : type.wood) * info.level();
    }

    private static int upgradeFood(Network.Info info) {
        return com.ejemplo.rtscolony.Economy.extraCost(info.buildingType())[
                com.ejemplo.rtscolony.Economy.Resource.FOOD.ordinal()] * info.level();
    }

    private static int upgradeStone(Network.Info info) {
        BuildingType type = info.buildingType();
        return (type == BuildingType.TOWN_HALL ? 100 : type.stone) * info.level();
    }

    private static int repairCost(Network.Info info) {
        int damage = info.maxHealth() - info.health() + info.maxDefense() - info.defense();
        return com.ejemplo.rtscolony.Reparacion.precio(damage, info.infected(), info.biomass());
    }

    private List<Component> repairCard() {
        Network.Info info = selection();
        if (info == null) return List.of();
        int price = repairCost(info);
        return costs("Reparar", price, price, 0);
    }

    /** Texto de lo que abre una investigación: la unidad y, si lo tiene, su edificio propio. */
    private static String unlocks(Research r) {
        if (r.lab() == BuildingType.WAR_LAB) {
            List<String> names = java.util.Arrays.stream(SwProduct.values())
                    .filter(p -> p.research == r && p.isVehicle()).map(p -> p.label).toList();
            names = new ArrayList<>(names);
            for (UnitKind k : UnitKind.values()) {
                if (k.research == r) names.add(k.label);
            }
            return names.isEmpty() ? "Desbloquea equipo" : "Desbloquea: " + String.join(", ", names);
        }
        List<String> names = java.util.Arrays.stream(UnitKind.values())
                .filter(k -> k.research == r).map(k -> k.label).toList();
        BuildingType building = java.util.Arrays.stream(BuildingType.values())
                .filter(t -> t.requires() == r).findFirst().orElse(null);
        if (names.isEmpty()) {
            String buildings = java.util.Arrays.stream(BuildingType.values()).filter(t -> t.requires() == r)
                    .map(t -> t.label).collect(java.util.stream.Collectors.joining(", "));
            String effect = ResearchEffects.description(r);
            if (buildings.isEmpty()) return effect == null ? "Desbloquea equipo" : effect;
            return "Desbloquea: " + buildings + (effect == null ? "" : ". " + effect);
        }
        return "Desbloquea: " + String.join(", ", names)
                + (building == null ? "" : " y el edificio " + building.label);
    }

    /** Muestra la pestaña activa y marca lo elegido, bloqueado o sin recursos. */
    private void updateToolbar() {
        boolean shown = !mapMode;
        for (Category c : Category.values()) {
            tabs[c.ordinal()].visible = shown && (c != Category.WARFARE || SwBridge.available());
            tabs[c.ordinal()].chosen = c == category;
        }
        tools.forEach((type, button) -> {
            button.visible = shown && category.types.contains(type);
            button.locked = !TroopNet.research.has(type.requires());
            button.active = !button.locked;
            button.poor = !affords(type.wood, type.stone,
                    com.ejemplo.rtscolony.Economy.extraCost(type)[com.ejemplo.rtscolony.Economy.Resource.FOOD.ordinal()]);
            button.chosen = selected == type;
        });
        for (int i = 0; i < planButtons.length; i++) {
            UiButton button = planButtons[i];
            button.visible = shown && category == Category.PLANS && i < AiNet.plans.size();
            if (!button.visible) continue;
            AiNet.PlanInfo p = AiNet.plans.get(i);
            button.poor = !affords(p.wood(), p.stone(), 0);
            button.chosen = selected != null && selected.isDesign() && selectedPlan == p.id();
        }
        selectButton.visible = depositButton.visible = shown;
        smallerButton.visible = biggerButton.visible = true;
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
        for (Network.Info info : Network.buildings) {
            if (info.cx() == selectedX && info.cz() == selectedZ) return info;
        }
        return null;
    }

    private Network.Info buildingAt(BlockPos pos) {
        Network.Sync s = Network.latest;
        if (!s.founded()) return null;
        int cx = Math.floorDiv(pos.getX() - s.origin().getX(), BuildingType.CELL);
        int cz = Math.floorDiv(pos.getZ() - s.origin().getZ(), BuildingType.CELL);
        for (Network.Info info : Network.buildings) {
            int size = info.buildingType().size;
            if (cx >= info.cx() && cx < info.cx() + size && cz >= info.cz() && cz < info.cz() + size) return info;
        }
        return null;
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

    private boolean armed(BlockPos cell) {
        return cell.equals(doomed) && System.currentTimeMillis() - doomedAt < 3000;
    }

    /** El primer clic marca el objetivo; el segundo, en menos de 3 s, confirma. */
    private boolean confirmed(BlockPos cell) {
        if (armed(cell)) {
            doomed = null;
            return true;
        }
        doomed = cell;
        doomedAt = System.currentTimeMillis();
        return false;
    }

    // ---------- Estructuras abandonadas ----------
    /** Una ruina de fuera de la ciudad o un edificio de CityWorld, con lo que muestra el panel. */
    private record Wild(BlockPos from, int side, int height, String name, String state, int life, String hint,
            int wood, int stone) {}

    private static Wild wild(RuinNet.Site s) {
        return new Wild(new BlockPos(s.x(), s.y(), s.z()), s.side(), s.height(), s.name(),
                s.wood() > 0 ? "Purgado" : "Infestado", s.life(),
                s.wood() > 0 ? "" : "Acerca tropas para purgar", s.wood(), s.stone());
    }

    private static Wild wild(RuinNet.Mark m) {
        String state = m.state() == Ruins.INFECTED ? "Infestado"
                : m.state() == Ruins.SURVIVORS ? m.people() + " sobrevivientes"
                : m.state() == Ruins.EMPTY ? "Vacío" : m.state() == Ruins.OWNED ? "De la colonia" : "Sin explorar";
        String hint = m.state() == Ruins.INFECTED ? "Clic derecho: asaltar"
                : m.state() == Ruins.SURVIVORS ? "Envía tropas a rescatar"
                : m.state() == Ruins.EMPTY ? "C y clic: demoler"
                : m.state() == Ruins.OWNED ? "" : "Envía tropas a explorar";
        boolean empty = m.state() == Ruins.EMPTY;
        return new Wild(new BlockPos(m.x() * Ruins.SIDE, m.y(), m.z() * Ruins.SIDE), Ruins.SIDE, m.height(),
                RuinKind.values()[m.kind()].label, state, m.life(), hint,
                empty ? Ruins.repairWood(m.height()) : 0, empty ? Ruins.repairStone(m.height()) : 0);
    }

    private BlockPos wildCorner(BlockPos at) {
        int wx = at.getX(), wz = at.getZ();
        for (RuinNet.Site s : RuinNet.sites) {
            if (wx >= s.x() && wx < s.x() + s.side() && wz >= s.z() && wz < s.z() + s.side()) {
                return new BlockPos(s.x(), s.y(), s.z());
            }
        }
        for (RuinNet.Mark m : RuinNet.marks) {
            int fromX = m.x() * Ruins.SIDE, fromZ = m.z() * Ruins.SIDE;
            if (wx >= fromX && wx < fromX + Ruins.SIDE && wz >= fromZ && wz < fromZ + Ruins.SIDE) {
                return new BlockPos(fromX, m.y(), fromZ);
            }
        }
        return null;
    }

    private Wild wildSelection() {
        if (wild == null || selected != null) return null;
        for (RuinNet.Site s : RuinNet.sites) {
            if (s.x() == wild.getX() && s.y() == wild.getY() && s.z() == wild.getZ()) return wild(s);
        }
        for (RuinNet.Mark m : RuinNet.marks) {
            if (m.x() * Ruins.SIDE == wild.getX() && m.y() == wild.getY()
                    && m.z() * Ruins.SIDE == wild.getZ()) return wild(m);
        }
        return null;
    }

    private void drawWildPanel(GuiGraphics graphics, Wild w) {
        int x0 = width - PANEL_W - 4;
        Steam.panel(graphics, x0, PANEL_Y, x0 + PANEL_W, PANEL_Y + 90);
        graphics.drawString(font, w.name(), x0 + 9, PANEL_Y + 6, Steam.TITLE);
        graphics.drawString(font, "Abandonado: " + w.state(), x0 + 6, PANEL_Y + 18, 0xCCCCCC);
        if (w.life() > 0) drawBar(graphics, x0 + 6, PANEL_Y + 32, "Vida", w.life(), 100, 0xFFDD3333);
        graphics.drawString(font, w.hint(), x0 + 6, PANEL_Y + (w.wood() > 0 ? 50 : 74), 0xFFFF55);
    }

    private boolean overPanel(double mouseX, double mouseY) {
        if (radarVisible() && mouseX >= width - RADAR_W - 4 && mouseY >= PANEL_Y && mouseY <= radarBottom) return true;
        if (wildSelection() != null && mouseX >= width - PANEL_W - 4
                && mouseY >= PANEL_Y && mouseY <= PANEL_Y + 90) return true;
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

    /** Se llama antes de dibujar el mundo, para que imagen y marcadores usen la misma posición. */
    void update() {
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

    /** Espacio: lleva la cámara al edificio atacado. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (diveId != null) return key != GLFW.GLFW_KEY_ESCAPE || super.keyPressed(key, scan, modifiers);
        if (wheelOpen && key == GLFW.GLFW_KEY_ESCAPE) {
            wheelOpen = false;
            return true;
        }
        if (key == GLFW.GLFW_KEY_F2) {
            minecraft.setScreen(new AyudaScreen(this));
            return true;
        }
        if (key == GLFW.GLFW_KEY_M) {
            minecraft.setScreen(new MisionesScreen(this));
            return true;
        }
        Vec3 target = CityAlert.target();
        if (key == GLFW.GLFW_KEY_SPACE && target != null && !mapMode) {
            lookAt(target);
            return true;
        }
        if (troopKey(key)) return true;
        return super.keyPressed(key, scan, modifiers);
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
        hudHover = null;
        MapView.scan(minecraft);
        if (System.currentTimeMillis() >= nextWatch) { // avisa qué se está mirando
            nextWatch = System.currentTimeMillis() + 250;
            PacketDistributor.sendToServer(new com.ejemplo.rtscolony.FronteraDots.Watch(
                    (int) (x - Math.sin(Math.toRadians(yaw)) * (y - minecraft.player.getY()) * 0.55),
                    (int) (z + Math.cos(Math.toRadians(yaw)) * (y - minecraft.player.getY()) * 0.55),
                    !mapMode && y - minecraft.player.getY() <= CLOSE_ZOOM));
        }
        if (diveId != null) {
            renderDive(graphics);
            return;
        }
        if (!troops.isEmpty()) {
            liveUnits.clear();
            for (TroopNet.Unit unit : TroopNet.units) liveUnits.add(unit.id());
            troops.retainAll(liveUnits);
        }
        updateToolbar();
        if (misionesButton != null) {
            String etiqueta = Misiones.etiquetaBoton(Network.misiones);
            if (!etiqueta.equals(shownMisiones)) {
                shownMisiones = etiqueta;
                misionesButton.setText(etiqueta);
            }
        }
        controlButton.visible = troops.size() == 1;
        ordersButton.visible = !troops.isEmpty();
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        if (troops.isEmpty()) wheelOpen = false;
        postureButton.visible = !troops.isEmpty();
        formationButton.visible = !troops.isEmpty();
        rearguardButton.visible = !troops.isEmpty();
        int actualPosture = posture();
        if (actualPosture != shownPosture) {
            shownPosture = actualPosture;
            postureButton.setText("Postura: " + POSTURES[actualPosture]);
        }
        if (formation != shownFormation) {
            shownFormation = formation;
            formationButton.setText("Formación: " + FORMATIONS[formation]);
        }
        int actualRearguard = rearguard() ? 1 : 0;
        if (actualRearguard != shownRearguard) {
            shownRearguard = actualRearguard;
            rearguardButton.setText("Retaguardia: " + (actualRearguard == 1 ? "Sí" : "No"));
        }
        Wild repairable = selection() == null ? wildSelection() : null;
        siteButton.visible = !mapMode && repairable != null && repairable.wood() > 0;
        if (siteButton.visible) {
            int wood = repairable.wood(), stone = repairable.stone();
            if (wood != shownSiteWood || stone != shownSiteStone) {
                shownSiteWood = wood;
                shownSiteStone = stone;
                siteButton.setText("Reparar: " + wood + " mad, " + stone + " pie");
            }
        }
        if (mapMode) {
            renderMap(graphics, mouseX, mouseY, partialTick);
            return;
        }
        boolean overButton = false;
        for (UiButton button : buttons) {
            if (button.contains(mouseX, mouseY)) {
                overButton = true;
                break;
            }
        }
        hovered = mouseY < height - BAR_H - 14 && !overButton && !overPanel(mouseX, mouseY)
                ? pick(mouseX, mouseY) : null;
        Network.Info info = selection();
        updateUnitButtons(info);
        upgradeButton.visible = info != null;
        repairButton.visible = info != null;
        boolean stoppable = info != null && com.ejemplo.rtscolony.Economy.jobs(info.buildingType()) > 0;
        gateButton.visible = stoppable || info != null && info.buildingType() == BuildingType.GATE;
        if (gateButton.visible) {
            int gateState = !stoppable ? 0 : info.paused() ? 1 : 2;
            if (gateState != shownGate) {
                shownGate = gateState;
                gateButton.setText(gateState == 0 ? "Abrir / Cerrar" : gateState == 1 ? "Reanudar" : "Detener");
            }
        } else {
            shownGate = -1;
        }
        demolishButton.visible = info != null;
        if (info != null) {
            int demolishState = armed(cornerOf(info)) ? 1 : 0;
            if (demolishState != shownDemolish) {
                shownDemolish = demolishState;
                demolishButton.setText(demolishState == 1 ? "¿Seguro? Otro clic" : "Demoler");
            }
        } else {
            shownDemolish = -1;
        }
        if (info != null) {
            upgradeButton.active = info.complete() && !info.infected() && info.level() < BuildingType.MAX_LEVEL
                    && !info.buildingType().isDesign();
            repairButton.active = info.complete() && (info.infected()
                    || info.health() < info.maxHealth() || info.defense() < info.maxDefense());
            upgradeButton.poor = info.level() < BuildingType.MAX_LEVEL
                    && !affords(upgradeWood(info), upgradeStone(info), upgradeFood(info));
            repairButton.poor = !affords(repairCost(info), repairCost(info), 0);
            drawPanel(graphics, info);
        }
        Entity aimed = troops.isEmpty() || selected != null ? null : enemyAt(mouseX, mouseY);
        if (aimed != null || !troops.isEmpty() && selected == null && dotAt(mouseX, mouseY) >= 0) graphics.drawCenteredString(font, "[ Atacar ]", mouseX, mouseY - 12, 0xFFFF4040);
        Wild abandoned = info == null ? wildSelection() : null;
        if (abandoned != null) drawWildPanel(graphics, abandoned);
        graphics.fill(0, height - BAR_H, width, height, 0xE01A120B);
        Steam.pipe(graphics, 0, width, height - BAR_H - 2);
        drawRuins(graphics, mouseX, mouseY);
        drawHud(graphics, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
        drawCompass(graphics, 180 - yaw);
        drawTroops(graphics);
        if (info != null) drawQueue(graphics, info);
        drawSpeech(graphics);
        drawBox(graphics, mouseX, mouseY);
        if (radarVisible()) drawRadar(graphics, mouseX, mouseY);
        drawCard(graphics, mouseX, mouseY);

        updatePreview();
        for (int i = 0; i < preview.size() && hovered != null; i++) {
            graphics.drawString(font, preview.get(i), mouseX + 12, mouseY - 4 + i * 10, 0x55FF55);
        }
        String hint = selected == null
                ? "Clic en un edificio para seleccionarlo"
                : selected == BuildingType.CLEAR ? "Clic o arrastra para limpiar y recoger recursos"
                : selected.isDesign() ? "Clic en un lote para construir el plano"
                : selected == BuildingType.DEMOLISH ? (hovered != null && armed(snapDoomed(hovered))
                        ? "Otro clic para DEMOLER" : "Clic en un edificio, poste, calle o vía")
                : name(selected) + ": " + selected.wood + " madera, " + selected.stone + " piedra";
        graphics.drawString(font, troops.isEmpty() ? hint : troopHint(), 6, height - BAR_H - 11, 0xFFFF55);
        if (category == Category.PLANS && AiNet.plans.isEmpty()) {
            graphics.drawCenteredString(font, "Sin planos: pulsa J y pide uno", width / 2, height - 16, 0xAAAAAA);
        }
        drawWheel(graphics, mouseX, mouseY);
        if (hudHover != null) graphics.renderTooltip(font, hudHover, mouseX, mouseY);
    }

    /** Recursos y estado en el menor número de líneas posible, sobre un fondo que solo cubre el texto. */
    private void drawHud(GuiGraphics graphics, int mouseX, int mouseY) {
        Network.Econ econ = Network.econ;
        Network.Power power = Network.power;
        var army = TroopNet.army;
        int pop = econ.population(), housing = Network.latest.housing(), jobs = econ.jobs();
        int energy = power.energy(), capacity = power.capacity(), demand = power.demand(), generation = power.generation();
        int used = army.used(), limit = army.limit(), upkeep = army.upkeep(), troopCount = troops.size();
        int gold = econ.stock()[3], income = econ.income(), expenses = econ.expenses();
        int daySeconds = econ.daySeconds();
        int[] snap = hudSnap;
        snap[0] = pop; snap[1] = housing; snap[2] = jobs; snap[3] = econ.cap(); snap[4] = econ.seconds();
        snap[5] = income; snap[6] = expenses; snap[7] = daySeconds; snap[8] = gold;
        snap[9] = energy; snap[10] = capacity; snap[11] = demand; snap[12] = generation;
        snap[13] = used; snap[14] = limit; snap[15] = upkeep; snap[16] = troopCount;
        boolean changed = !hudValid;
        if (!changed) {
            for (int i = 0; i < snap.length; i++) {
                if (snap[i] != hudLast[i]) {
                    changed = true;
                    break;
                }
            }
        }
        if (changed) {
            hudValid = true;
            System.arraycopy(snap, 0, hudLast, 0, snap.length);
            hudText[0] = "Pob. " + pop + "/" + housing;
            hudColor[0] = 0xAAFFAA;
            hudText[1] = "Empleos " + jobs;
            hudColor[1] = jobs > pop ? 0xFFAA55 : 0xAAFFAA;
            hudText[2] = "Tope " + econ.cap();
            hudColor[2] = 0xAAAAAA;
            hudText[3] = "Ciclo " + econ.seconds() + " s";
            hudColor[3] = 0xAAAAAA;
            hudText[4] = "Día +" + income + "/-" + expenses + " oro (" + RtsDraw.clock(daySeconds) + ")";
            hudColor[4] = gold + income < expenses ? 0xFF7777 : 0xFFD24A;
            boolean blackout = energy == 0 && demand > generation;
            hudText[5] = "FE " + energy + "/" + capacity + " (-" + demand + "/t)" + (blackout ? " APAGÓN" : "");
            hudColor[5] = blackout ? 0xFF5555 : 0x55FFFF;
            hudText[6] = "Ejército " + used + "/" + limit + " (" + upkeep + " oro/día)"
                    + (troopCount == 0 ? "" : " Elegidas " + troopCount);
            hudColor[6] = used >= limit ? 0xFFAA55 : 0xFFFFFF;
            for (int i = 0; i < HUD_STATS; i++) hudTextWidth[i] = font.width(hudText[i]);
        }

        // Fila de recursos: icono, cantidad y balance; el nombre sale al pasar el ratón.
        var resources = com.ejemplo.rtscolony.Economy.Resource.values();
        int col = 4, row = 3, right = 0;
        for (int i = 0; i < resources.length; i++) {
            var res = resources[i];
            int stock = econ.stock()[i], net = econ.net()[i];
            if (!resValid || stock != resLastStock[i] || net != resLastNet[i]) {
                resLastStock[i] = stock;
                resLastNet[i] = net;
                String amount = stock >= 900_000 ? "∞" : String.valueOf(stock);
                String delta = net == 0 ? "" : (net > 0 ? " +" : " ") + net;
                resAmount[i] = amount;
                resDelta[i] = delta;
                resAmountWidth[i] = font.width(amount);
                resTextWidth[i] = font.width(amount + delta);
            }
            int w = 15 + resTextWidth[i];
            if (col > 4 && col + w > width - 4) {
                col = 4;
                row += 15;
            }
            resSlotX[i] = col;
            resSlotY[i] = row;
            right = Math.max(right, col + w);
            col += w + 8;
        }
        resValid = true;
        row += 16;
        col = 4;
        for (int i = 0; i < HUD_STATS; i++) {
            int w = hudTextWidth[i];
            if (col > 4 && col + w > width - 4) {
                col = 4;
                row += 10;
            }
            hudStatX[i] = col;
            hudStatY[i] = row;
            right = Math.max(right, col + w);
            col += w + 9;
        }
        hudBottom = row + 11;
        Steam.frame(graphics, -2, -2, right + 7, hudBottom + 1, Steam.BRASS, Steam.BRASS_DARK, 0xD0241A12);
        Steam.rivet(graphics, right + 1, hudBottom - 4);
        for (int i = 0; i < HUD_STATS; i++) {
            graphics.drawString(font, hudText[i], hudStatX[i], hudStatY[i], hudColor[i]);
        }
        for (int i = 0; i < resources.length; i++) {
            var res = resources[i];
            int x = resSlotX[i], y = resSlotY[i];
            int stock = econ.stock()[i], net = econ.net()[i];
            boolean full = res != com.ejemplo.rtscolony.Economy.Resource.GOLD && stock >= econ.cap()
                    && stock < 900_000;
            graphics.renderItem(resourceStack(res), x, y - 1);
            graphics.drawString(font, resAmount[i], x + 15, y + 4, full ? 0xFFD24A : 0xFFFFFF);
            if (net != 0) {
                graphics.drawString(font, resDelta[i], x + 15 + resAmountWidth[i], y + 4,
                        net > 0 ? 0x77DD77 : 0xFF7777);
            }
            if (mouseX >= x && mouseX < x + 15 + resTextWidth[i] && mouseY >= y - 1 && mouseY < y + 15) {
                hudHover = Component.literal(res.label + ": "
                        + (stock >= 900_000 ? "ilimitado" : stock + (full ? " (almacén lleno)" : "")));
            }
        }
    }

    /** Junto al panel: las unidades del edificio, o las investigaciones si es el Laboratorio. */
    private static int[] cargoOf(Network.Info info) {
        if (info == null || info.buildingType() != BuildingType.DEPOSIT) return null;
        for (int[] d : Network.cargo) {
            if (d[0] == info.cx() && d[1] == info.cz()) return d;
        }
        return null;
    }

    private void updateUnitButtons(Network.Info info) {
        boolean ready = info != null && info.complete() && !info.infected();
        TroopNet.Progress done = TroopNet.research;
        listTop = Math.max(PANEL_Y, hudBottom + CityAlert.height() + 3);
        int[] depot = cargoOf(info);
        boolean remoteCargo = depot != null && depot[2] == 1; // solo los remotos cargan trenes
        for (int i = 0; i < cargoButtons.length; i++) {
            UiButton b = cargoButtons[i];
            b.visible = remoteCargo;
            if (!b.visible) continue;
            b.setY(listTop + i * 26);
            b.active = ready;
            if (i == 0) {
                if (!cargoValid || cargoLastWhat[0] != depot[3]) {
                    cargoLastWhat[0] = depot[3];
                    b.setText("Sale: " + (depot[3] < 0 ? "Todo"
                            : com.ejemplo.rtscolony.Economy.Resource.values()[depot[3]].label));
                }
            } else if (i == 1) {
                if (!cargoValid || cargoLastLimit[1] != depot[4] || cargoLastSent[1] != depot[5]) {
                    cargoLastLimit[1] = depot[4];
                    cargoLastSent[1] = depot[5];
                    b.setText("Cant.: " + (depot[4] == 0 ? "Sin límite" : depot[5] + "/" + depot[4]));
                }
            } else {
                b.setText("Reiniciar");
            }
        }
        cargoValid = remoteCargo;
        for (UnitKind kind : UnitKind.values()) {
            UiButton b = recruitButtons[kind.ordinal()];
            b.visible = info != null && info.buildingType() == kind.building && !kind.retired();
            if (!b.visible) continue;
            b.locked = !done.has(kind.research);
            b.poor = !affords(kind.wood, kind.stone, kind.food);
            b.active = ready && !b.locked;
            b.note = unitNote(kind, b.locked);
        }
        for (Research r : Research.values()) {
            UiButton b = studyButtons[r.ordinal()];
            int ri = r.ordinal();
            b.visible = info != null && info.buildingType() == r.lab() && !r.reserved();
            if (!b.visible) continue;
            boolean running = done.current() == ri;
            b.done = done.has(r);
            b.locked = !b.done && !done.has(r.requires);
            b.poor = !b.done && !running && !swAffords(r.cost());
            b.active = ready && done.current() < 0 && !b.done && !b.locked && info.level() >= r.labLevel;
            b.progress = running ? (float) done.seconds() / r.seconds : -1;
            int state = (b.done ? 1 : 0) | (running ? 2 : 0);
            int seconds = running ? done.seconds() : -1;
            if (studyShownState[ri] != state || studyShownSeconds[ri] != seconds) {
                studyShownState[ri] = state;
                studyShownSeconds[ri] = seconds;
                b.setText(b.done ? r.label + " \u2714"
                        : running ? r.label + " " + done.seconds() + "/" + r.seconds + " s" : r.label);
            }
        }
        // Las listas de Superb Warfare: hasta dos columnas a la izquierda del panel y, si no caben, páginas.
        List<UiButton> list = unitButtons;
        list.clear();
        for (UnitKind kind : UnitKind.values()) {
            if (recruitButtons[kind.ordinal()].visible) list.add(recruitButtons[kind.ordinal()]);
        }
        for (Research r : Research.values()) {
            UiButton b = studyButtons[r.ordinal()];
            if (b.visible) list.add(b);
        }
        for (SwProduct p : SwProduct.values()) {
            UiButton b = productButtons[p.ordinal()];
            b.visible = info != null && info.buildingType() == p.building;
            if (!b.visible) continue;
            b.locked = p.research != null && !done.has(p.research);
            b.poor = !swAffords(p.cost());
            b.active = ready && !b.locked && info.level() >= p.level;
            list.add(b);
        }
        if (info == null) {
            if (pageHas) {
                pageHas = false;
                page = 0;
            }
        } else if (!pageHas || pageCx != info.cx() || pageCz != info.cz()) {
            pageHas = true;
            pageCx = info.cx();
            pageCz = info.cz();
            page = 0;
        }
        int rows = Math.max(2, (height - BAR_H - 14 - listTop) / 23);
        int columns = Math.max(1, Math.min(2, (width - PANEL_W - 4) / 146));
        int room = rows * columns;
        boolean paged = list.size() > room;
        int perPage = paged ? room - 1 : room; // el último hueco es para "Más"
        int pages = Math.max(1, (list.size() + perPage - 1) / perPage);
        page %= pages;
        for (int i = 0; i < list.size(); i++) {
            UiButton b = list.get(i);
            b.visible = i / perPage == page;
            if (b.visible) column(b, i % perPage, rows);
        }
        moreButton.visible = paged;
        if (paged) {
            column(moreButton, perPage, rows);
            if (shownMorePage != page || shownMorePages != pages) {
                shownMorePage = page;
                shownMorePages = pages;
                moreButton.setText("Más (" + (page + 1) + "/" + pages + ")");
            }
        }
    }

    private void column(UiButton b, int slot, int rows) {
        b.setX(width - PANEL_W - 4 - 146 * (slot / rows + 1));
        b.setY(listTop + 23 * (slot % rows));
    }

    private void renderMap(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        hudBottom = 36; // en el mapa el texto de arriba ocupa tres líneas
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
        drawRuins(graphics, mouseX, mouseY);
        drawRadarMap(graphics);
        if (s.founded()) drawBuildingIcons(graphics);
        int px = screenX(minecraft.player.getX()), py = screenY(minecraft.player.getZ());
        graphics.fill(px - 2, py - 2, px + 3, py + 3, 0xFFFFFF00);
        for (Entity e : minecraft.level.entitiesForRendering()) { // enemigos a la vista
            if (!(e instanceof Enemy) || !e.isAlive()) continue;
            int ex = screenX(e.getX()), ey = screenY(e.getZ());
            graphics.fill(ex - 2, ey - 2, ex + 2, ey + 2, 0xFFFF3030);
        }
        drawTroops(graphics);
        drawBox(graphics, mouseX, mouseY);
        graphics.drawString(font, "Mapa - tropas: " + troops.size() + "/" + TroopNet.units.size()
                + "  (clic der. mover, Ctrl atacar/demoler, Shift encadenar)", 6, 6, 0xFFFFFF);
        graphics.drawString(font, armyText(), 6, 16, 0xFFFFFF);
        if (!troops.isEmpty()) graphics.drawString(font, troopHint(), 6, 26, 0xFFFF55);
        drawSpeech(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        drawCompass(graphics, 0); // en el mapa el norte siempre está arriba
        if (radarVisible()) drawRadar(graphics, mouseX, mouseY);
        drawCard(graphics, mouseX, mouseY);
        drawWheel(graphics, mouseX, mouseY);
        if (hudHover != null) graphics.renderTooltip(font, hudHover, mouseX, mouseY);
    }

    /** Brújula. north = grados en pantalla, en sentido horario desde arriba, hacia donde queda el norte. */
    private void drawCompass(GuiGraphics graphics, float north) {
        int cx = width - PANEL_W - 30, cy = height - BAR_H - 34, r = 18;
        Steam.disc(graphics, cx, cy, r + 2, 0xFF000000);
        Steam.disc(graphics, cx, cy, r, 0xE01A120B);
        String[] points = {"N", "E", "S", "O"};
        for (int i = 0; i < points.length; i++) {
            double a = Math.toRadians(north + i * 90);
            graphics.drawCenteredString(font, points[i], cx + (int) Math.round(Math.sin(a) * (r - 5)),
                    cy - (int) Math.round(Math.cos(a) * (r - 5)) - 4, i == 0 ? 0xFFFF5555 : 0xFFDDDDDD);
        }
        graphics.pose().pushPose();
        graphics.pose().translate(cx, cy, 0);
        graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(north));
        graphics.fill(-1, -8, 1, 0, 0xFFFF4040); // punta norte
        graphics.fill(-1, 0, 1, 8, 0xFFBBBBBB);
        graphics.pose().popPose();
    }

    /** En el mapa, un icono sobre cada edificio con su barra de vida (defensa + vida). */
    private void drawBuildingIcons(GuiGraphics graphics) {
        float scale = MapaIconos.escalaIcono(mapScale);
        int size = MapaIconos.tamanoIcono(mapScale);
        for (Network.Info info : Network.buildings) {
            BuildingType type = info.buildingType();
            int max = info.maxHealth() + info.maxDefense();
            int now = info.health() + info.defense();
            // Murallas y puertas son muchas: solo se marcan si están dañadas o infectadas.
            if (type.isDefensive() && now >= max && !info.infected()) continue;
            BlockPos c = cornerOf(info);
            double half = type.size * BuildingType.CELL / 2.0;
            int x = screenX(c.getX() + half) - size / 2, y = screenY(c.getZ() + half) - size / 2 - 1;
            if (x < -size || y < -size || x > width || y > height) continue;

            // Marco de categoría (o verde de infección) sobre placa oscura: se distingue a simple vista.
            graphics.fill(x - 3, y - 3, x + size + 3, y + size + 3, 0xFF000000);
            graphics.fill(x - 2, y - 2, x + size + 2, y + size + 2, MapaIconos.marco(type, info.infected()));
            graphics.fill(x, y, x + size, y + size, MapaIconos.fondoIcono(info.infected()));
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.renderItem(buildingStack(type), 0, 0);
            graphics.pose().popPose();

            float life = max <= 0 ? 0 : Math.max(0, Math.min(1, now / (float) max));
            int color = life > 0.6F ? 0xFF40E040 : life > 0.3F ? 0xFFFFC020 : 0xFFFF3030;
            graphics.fill(x - 1, y + size + 2, x + size + 1, y + size + 4, 0xFF000000);
            graphics.fill(x - 1, y + size + 2, x - 1 + Math.round((size + 2) * life), y + size + 4, color);
        }
        // Los objetos 3D escriben profundidad: se limpia para que tropas, botones y fichas queden encima.
        graphics.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX); // 256 = GL_DEPTH_BUFFER_BIT
    }

    private static Item iconOf(BuildingType type) {
        return switch (type) {
            case TOWN_HALL -> Items.BELL;
            case HOUSE -> Items.OAK_DOOR;
            case APARTMENTS -> Items.RED_BED;
            case TENT -> Items.WHITE_WOOL;
            case SCHOOL -> Items.BOOK;
            case HOSPITAL -> Items.GOLDEN_APPLE;
            case DEPOSIT -> Items.CHEST;
            case PARK -> Items.OAK_SAPLING;
            case MARKET -> Items.EMERALD;
            case NETHER_PORTAL -> Items.OBSIDIAN;
            case SHOP -> Items.CLOCK;
            case GREENHOUSE -> Items.WHEAT_SEEDS;
            case WATER -> Items.WATER_BUCKET;
            case GAS -> Items.LAVA_BUCKET;
            case TOWER -> Items.SCAFFOLDING;
            case POLICE -> Items.SHIELD;
            case BARRACKS -> Items.IRON_SWORD;
            case FIRE -> Items.FLINT_AND_STEEL;
            case LABORATORY -> Items.BREWING_STAND;
            case WAR_LAB -> Items.COMPARATOR;
            case RIFLE_RANGE -> Items.TARGET;
            case ARMORY -> Items.IRON_CHESTPLATE;
            case ARSENAL -> Items.GUNPOWDER;
            case SNIPER_POST -> Items.SPYGLASS;
            case WALL -> Items.STONE_BRICKS;
            case GATE -> Items.IRON_BARS;
            case PLANT -> Items.REDSTONE_BLOCK;
            case COAL_PLANT -> Items.COAL;
            case MILL -> Items.FEATHER;
            case POLE_WOOD -> Items.OAK_FENCE;
            case POLE_CONCRETE -> Items.END_ROD;
            case PYLON -> Items.LIGHTNING_ROD;
            case SAWMILL -> Items.IRON_AXE;
            case QUARRY -> Items.STONE_PICKAXE;
            case MINE -> Items.IRON_PICKAXE;
            case FARM -> Items.WHEAT;
            case HUNTER -> Items.BOW;
            case FISHERY -> Items.FISHING_ROD;
            case WOOD_WORKSHOP -> Items.CRAFTING_TABLE;
            case STONE_WORKSHOP -> Items.STONECUTTER;
            case FOUNDRY -> Items.BLAST_FURNACE;
            case BANK -> Items.GOLD_INGOT;
            case BALLISTA -> Items.CROSSBOW;
            case GARAGE -> Items.MINECART;
            case TANK_FACTORY -> Items.IRON_BLOCK;
            case ARTILLERY_PARK -> Items.TNT;
            case AIR_DEFENSE -> Items.SPECTRAL_ARROW;
            case HELIPAD -> Items.FEATHER;
            case AIRPORT -> Items.ELYTRA;
            case RUNWAY -> Items.BLACK_CONCRETE;
            case NAVAL_YARD -> Items.OAK_BOAT;
            case PLANNING -> Items.MAP;
            case TESLA_LAB -> Items.AMETHYST_SHARD;
            case TITAN_FORGE -> Items.ANVIL;
            case KENNEL -> Items.BONE;
            case WORKSHOP -> Items.PISTON;
            case SHELTER -> Items.CAMPFIRE;
            case RADAR -> Items.COMPASS;
            case MG_NEST -> Items.DISPENSER;
            case MISSILE_SILO -> Items.FIREWORK_ROCKET;
            case AIRSHIP_DOCK -> Items.PHANTOM_MEMBRANE;
            case TESLA_SPIRE -> Items.AMETHYST_CLUSTER;
            case BUNKER -> Items.SHIELD;
            default -> Items.BRICKS;
        };
    }

    private int screenX(double worldX) {
        return RtsDraw.mapScreenX(worldX, mapX, mapScale, width);
    }

    private int screenY(double worldZ) {
        return RtsDraw.mapScreenY(worldZ, mapZ, mapScale, height);
    }

    /** Recalcula la base de cámara solo si cambió la vista (posición, giro, FOV o tamaño). */
    private void ensureProjection() {
        int w = width, h = height;
        double fov = minecraft.options.fov().get();
        Vec3 cam = minecraft.gameRenderer.getMainCamera().getPosition();
        if (projValid && projWidth == w && projHeight == h && projFov == fov && projYaw == yaw
                && projCamX == cam.x && projCamY == cam.y && projCamZ == cam.z) return;
        projValid = true;
        projWidth = w;
        projHeight = h;
        projYaw = yaw;
        projFov = fov;
        projCamX = cam.x;
        projCamY = cam.y;
        projCamZ = cam.z;
        projTan = Math.tan(Math.toRadians(fov) / 2);
        Vec3 look = Vec3.directionFromRotation(PITCH, yaw);
        Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(look);
        projLookX = look.x; projLookY = look.y; projLookZ = look.z;
        projSideX = side.x; projSideY = side.y; projSideZ = side.z;
        projUpX = up.x; projUpY = up.y; projUpZ = up.z;
    }

    /** Igual que project pero escribe en out; evita asignar Vec3 e int[] por punto. */
    private boolean projectInto(double wx, double wy, double wz, int[] out) {
        if (mapMode) {
            out[0] = screenX(wx);
            out[1] = screenY(wz);
            return true;
        }
        ensureProjection();
        return RtsDraw.project(wx, wy, wz, projCamX, projCamY, projCamZ,
                projLookX, projLookY, projLookZ, projSideX, projSideY, projSideZ,
                projUpX, projUpY, projUpZ, projTan, width, height, out);
    }

    /** Posición en pantalla de un punto del mundo, en mapa o en 3D; null si queda detrás. */
    private int[] project(double wx, double wy, double wz) {
        int[] out = new int[2];
        return projectInto(wx, wy, wz, out) ? out : null;
    }

    /** Profundidad del punto en el eje de la cámara (sin asignar Vec3). */
    private double depthOf(double wx, double wy, double wz) {
        ensureProjection();
        return (wx - projCamX) * projLookX + (wy - projCamY) * projLookY + (wz - projCamZ) * projLookZ;
    }

    /** Gris: sin explorar o vacío; celeste: sobrevivientes; rojo: infestado. */
    private static float[] color(int state) {
        return MapaIconos.colorEstadoRuin(state);
    }

    private static Item icon(RuinKind kind) {
        return switch (kind) {
            case HOSPITAL -> Items.GOLDEN_APPLE;
            case STORE -> Items.EMERALD;
            case FACTORY -> Items.IRON_INGOT;
            case WAREHOUSE -> Items.BARREL;
            case OFFICE -> Items.PAPER;
            case HOUSE -> Items.OAK_DOOR;
            case FARM -> Items.WHEAT;
            case CIVIC -> Items.BOOK;
            case MILITARY -> Items.SHIELD;
            case OTHER -> Items.BRICKS;
            case EMERGENCY -> Items.WATER_BUCKET;
            case POLICE -> Items.IRON_SWORD;
            case GAS -> Items.BLAZE_POWDER;
        };
    }

    private int[] iconAt(RuinNet.Mark m) {
        return projectInto(m.x() * Ruins.SIDE + 8, m.y() + 2 + m.height(), m.z() * Ruins.SIDE + 8, projScratch)
                ? projScratch : null;
    }

    private RuinNet.Mark ruinIcon(double mouseX, double mouseY) {
        for (RuinNet.Mark m : RuinNet.marks) {
            int[] at = iconAt(m);
            if (at != null && Math.abs(mouseX - at[0]) <= 10 && Math.abs(mouseY - at[1]) <= 10) return m;
        }
        return null;
    }

    /** Icono sobre cada edificio; el nombre sale al pasar el cursor o si hay algo que atender. */
    private void drawRuins(GuiGraphics graphics, int mouseX, int mouseY) {
        for (RuinNet.Mark m : RuinNet.marks) {
            int[] at = iconAt(m);
            if (at == null || at[0] < 8 || at[0] > width - 8 || at[1] < 24 || at[1] > height - BAR_H - 8) continue;
            RuinKind kind = RuinKind.values()[m.kind()];
            graphics.fill(at[0] - 11, at[1] - 11, at[0] + 11, at[1] + 11, 0xFF000000);
            graphics.fill(at[0] - 10, at[1] - 10, at[0] + 10, at[1] + 10, MapaIconos.marcoRuin(m.state()));
            graphics.fill(at[0] - 8, at[1] - 8, at[0] + 8, at[1] + 8, MapaIconos.FONDO);
            graphics.renderItem(ruinStack(kind), at[0] - 8, at[1] - 8);
            boolean over = Math.abs(mouseX - at[0]) <= 10 && Math.abs(mouseY - at[1]) <= 10;
            String status = !over ? null : m.state() == Ruins.INFECTED ? "Infestado " + m.life() + "%"
                    : m.state() == Ruins.SURVIVORS ? m.people() + " sobrevivientes"
                    : m.state() == Ruins.EMPTY && m.life() > 0 ? "Demoliendo " + m.life() + "%"
                    : m.state() == Ruins.EMPTY ? "Vacío" : "Sin explorar";
            if (m.life() > 0) { // barra de vida
                graphics.fill(at[0] - 14, at[1] - 16, at[0] + 14, at[1] - 12, 0xFF000000);
                graphics.fill(at[0] - 13, at[1] - 15, at[0] - 13 + 26 * m.life() / 100, at[1] - 13, 0xFFE03030);
            }
            if (status == null) continue;
            String text = kind.label + " - " + status + " (peligro " + m.danger() + "%)";
            int tw = font.width(text);
            graphics.fill(at[0] - tw / 2 - 3, at[1] + 8, at[0] + tw / 2 + 3, at[1] + 21, MapaIconos.FONDO_ETIQUETA);
            graphics.drawCenteredString(font, text, at[0], at[1] + 12, MapaIconos.textoRuin(m.state()));
        }
    }

    // ---------- Radar ----------

    private static final int RADAR_W = 142, SCOPE = 28;
    private int radarBottom;
    private String radarHeader;
    private int radarHeaderRange = Integer.MIN_VALUE, radarHeaderScouts = Integer.MIN_VALUE;

    /** Comparte la esquina derecha con las fichas: se oculta si hay una abierta. */
    private boolean radarVisible() {
        return RadarNet.state.online() && (mapMode || selection() == null && wildSelection() == null);
    }

    private static int radarColor(RadarNet.Contact c) {
        if (c.kind() == RadarNet.SUMINISTROS) return 0xFFFFD24A;
        return c.kind() == RadarNet.CIVILS ? 0xFF55DDFF : c.incoming() ? 0xFFFF4040 : 0xFFFFAA33;
    }

    private static String radarTitle(RadarNet.Contact c) {
        double dx = c.x() - RadarNet.state.x(), dz = c.z() - RadarNet.state.z();
        String where = RtsDraw.radarDirection(dx, dz);
        if (c.kind() == RadarNet.SUMINISTROS) {
            return "Suministros " + where + " " + Math.round(Math.hypot(dx, dz)) + " m";
        }
        return (c.kind() == RadarNet.CIVILS ? "Civiles " : c.incoming() ? "¡Horda! " : "Horda ")
                + where + " " + Math.round(Math.hypot(dx, dz)) + " m"
                + (c.eta() < 0 ? "" : "  " + RtsDraw.clock(c.eta()));
    }

    private RadarText radarText(RadarNet.State radar, RadarNet.Contact c) {
        if (radar != radarCacheState) {
            radarCacheState = radar;
            radarTexts.clear();
        }
        RadarText cached = radarTexts.get(c);
        if (cached == null) {
            cached = new RadarText(radarTitle(c), font.split(Component.literal(radarDetail(c)), RADAR_W - 8));
            radarTexts.put(c, cached);
        }
        return cached;
    }

    private static String radarDetail(RadarNet.Contact c) {
        if (c.kind() == RadarNet.SUMINISTROS) {
            return c.count() <= 0 ? "Caja caída sin guardianes" : "Caja caída · " + c.count() + " guardianes";
        }
        if (c.count() < 0) {
            return RadarNet.state.scouts() == 0 ? "¿Cuántos? Contrata Exploradores"
                    : "Explorando... " + c.progress() + "%";
        }
        if (c.kind() == RadarNet.CIVILS) return c.count() + " personas";
        StringBuilder text = new StringBuilder(c.count() + " infectados");
        for (int i = 0; i < c.parts().size(); i++) {
            RadarNet.Part p = c.parts().get(i);
            String name = p.literal() ? p.name() : Component.translatable(p.name()).getString();
            text.append(i == 0 ? ": " : ", ").append(c.estimated() ? "~" : "").append(p.amount()).append(' ').append(name);
        }
        return text.toString();
    }

    private void drawRadar(GuiGraphics graphics, int mouseX, int mouseY) {
        RadarNet.State radar = RadarNet.state;
        int left = width - RADAR_W - 4, limit = height - BAR_H - 16;
        int cx = left + RADAR_W / 2, cy = PANEL_Y + SCOPE + 14;
        // La altura del fondo se calcula antes de pintar.
        int y = cy + SCOPE + 6;
        radarRowCount = 0;
        int index = 0;
        for (RadarNet.Contact c : radar.contacts()) {
            RadarText cached = radarText(radar, c);
            int lines = cached.detail().size();
            if (y + 11 + lines * 9 > limit) break;
            RadarRow row;
            if (radarRowCount < radarRows.size()) row = radarRows.get(radarRowCount);
            else {
                row = new RadarRow();
                radarRows.add(row);
            }
            row.top = y;
            row.bottom = y + 11 + lines * 9;
            row.contact = c;
            row.text = cached;
            row.contactIndex = index;
            radarRowCount++;
            y += 13 + lines * 9;
            index++;
        }
        radarBottom = Math.max(y, cy + SCOPE + 16);
        Steam.panel(graphics, left, PANEL_Y, left + RADAR_W, radarBottom + 4);
        if (radarHeaderRange != radar.range() || radarHeaderScouts != radar.scouts()) {
            radarHeaderRange = radar.range();
            radarHeaderScouts = radar.scouts();
            radarHeader = "Radar " + radar.range() + " m, expl. " + radar.scouts();
        }
        graphics.drawCenteredString(font, radarHeader, cx, PANEL_Y + 4, Steam.TITLE);
        Steam.disc(graphics, cx, cy, SCOPE + 4, Steam.OUTLINE); // esfera redonda, norte arriba
        Steam.disc(graphics, cx, cy, SCOPE + 3, Steam.BRASS);
        Steam.disc(graphics, cx, cy, SCOPE + 1, Steam.BRASS_DARK);
        Steam.disc(graphics, cx, cy, SCOPE, 0xFF12200F);
        graphics.fill(cx - SCOPE, cy, cx + SCOPE + 1, cy + 1, 0xFF13502A);
        graphics.fill(cx, cy - SCOPE, cx + 1, cy + SCOPE + 1, 0xFF13502A);
        double sweep = (System.currentTimeMillis() % 3000) / 3000.0 * Math.PI * 2;
        for (int i = 2; i < SCOPE; i++) {
            int sx = cx + (int) (Math.cos(sweep) * i), sy = cy + (int) (Math.sin(sweep) * i);
            graphics.fill(sx, sy, sx + 1, sy + 1, 0xFF33CC66);
        }
        for (RadarNet.Contact c : radar.contacts()) {
            double dx = (c.x() - radar.x()) / (double) radar.range(), dz = (c.z() - radar.z()) / (double) radar.range();
            double far = Math.max(1, Math.hypot(dx, dz));
            int px = cx + (int) (dx / far * SCOPE), py = cy + (int) (dz / far * SCOPE);
            graphics.fill(px - 2, py - 2, px + 2, py + 2, radarColor(c));
        }
        if (radar.contacts().isEmpty()) {
            graphics.drawCenteredString(font, "Sin contactos", cx, cy + SCOPE + 6, 0xAAAAAA);
        }
        for (int r = 0; r < radarRowCount; r++) {
            RadarRow row = radarRows.get(r);
            RadarNet.Contact c = row.contact;
            if (mouseX >= left && mouseY >= row.top && mouseY < row.bottom) {
                graphics.fill(left, row.top - 1, left + RADAR_W, row.bottom, 0x30FFFFFF);
            }
            graphics.drawString(font, row.text.title(), left + 4, row.top, radarColor(c));
            var lines = row.text.detail();
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawString(font, lines.get(i), left + 4, row.top + 10 + i * 9, 0xDDDDDD);
            }
        }
    }

    /** Clic en un contacto: abre el mapa sobre él para mandar tropas. */
    private boolean radarClick(double mouseX, double mouseY) {
        if (!radarVisible() || mouseX < width - RADAR_W - 4) return false;
        for (int i = 0; i < radarRowCount; i++) {
            RadarRow row = radarRows.get(i);
            if (mouseY < row.top || mouseY >= row.bottom || row.contactIndex >= RadarNet.state.contacts().size()) continue;
            RadarNet.Contact c = RadarNet.state.contacts().get(row.contactIndex);
            mapMode = true;
            mapX = c.x();
            mapZ = c.z();
            mapScale = 0.5;
            selected = null;
            return true;
        }
        return mouseY >= PANEL_Y && mouseY <= radarBottom;
    }

    private void drawRadarMap(GuiGraphics graphics) {
        RadarNet.State radar = RadarNet.state;
        if (!radar.online()) return;
        for (RadarNet.Contact c : radar.contacts()) {
            int px = screenX(c.x()), py = screenY(c.z());
            graphics.fill(px - 4, py - 4, px + 5, py + 5, radarColor(c));
            graphics.fill(px - 2, py - 2, px + 3, py + 3, 0xFF101218);
            graphics.drawCenteredString(font, radarText(radar, c).title(), px, py + 7, radarColor(c));
        }
    }

    /** En un solo lote: fuera de él, cada fill va a la GPU por separado. */
    @SuppressWarnings("deprecation")
    private void drawTroops(GuiGraphics graphics) {
        graphics.drawManaged(() -> drawTroopsBatch(graphics));
    }

    private void drawTroopsBatch(GuiGraphics graphics) {
        int[] dots = com.ejemplo.rtscolony.FronteraDots.seen;
        int hover = troops.isEmpty() ? -1 : dotAt(lastMouseX, lastMouseY);
        int[] p = projScratch;
        for (int i = 0; i + 3 < dots.length; i += 4) {
            if (!projectInto(dots[i] + 0.5, minecraft.player.getY() + 1, dots[i + 1] + 0.5, p)) continue;
            int r = dots[i + 2] >>> 24;
            graphics.fill(p[0] - r, p[1] - r, p[0] + r, p[1] + r, 0xFF000000 | dots[i + 2] & 0xFFFFFF);
            boolean target = dots[i + 3] == targetDot && !troops.isEmpty();
            if (target || i == hover) { // elegido: recuadro blanco; bajo el cursor: rojo
                graphics.renderOutline(p[0] - r - 2, p[1] - r - 2, r * 2 + 4, r * 2 + 4,
                        target ? 0xFFFFFFFF : 0xFFFF3030);
            }
        }
        if (!mapMode) { // los zombis que sí son entidades: recuadro de cerca, punto de lejos
            boolean far = y - minecraft.player.getY() > CLOSE_ZOOM;
            for (Entity e : minecraft.level.entitiesForRendering()) {
                if (!(e instanceof Enemy) || !e.isAlive()) continue;
                if (!projectInto(e.getX(), e.getY() + 1, e.getZ(), p)) continue;
                if (far) {
                    graphics.fill(p[0] - 2, p[1] - 2, p[0] + 2, p[1] + 2, 0xFFE03030);
                } else {
                    int half = markerHalf(e.getX(), e.getY() + 1, e.getZ(), Math.max(1.4, e.getBbHeight()));
                    graphics.renderOutline(p[0] - half, p[1] - half, half * 2, half * 2, 0xFFFF3030);
                }
            }
        }
        drawRoutes(graphics); // debajo de los recuadros de las unidades
        for (TroopNet.Unit u : TroopNet.units) {
            if (!projectInto(u.x(), u.y() + 1, u.z(), p)) continue;
            boolean chosen = troops.contains(u.id());
            UnitKind kind = UnitKind.values()[u.kind()];
            int half = markerHalf(u.x(), u.y() + 1, u.z(), kind.marker());
            int x0 = p[0] - half, y0 = p[1] - half, side = half * 2;
            int color = ROLE_COLORS[kind.role()];
            if (u.stance() == 6) color = color & 0xFFFFFF | 0x80000000; // virtual (lejana): tenue
            graphics.renderOutline(x0, y0, side, side, color);
            if (chosen) { // elegida: borde doble y esquinas blancas
                graphics.renderOutline(x0 - 1, y0 - 1, side + 2, side + 2, color);
                int c = Math.max(3, side / 4);
                for (int k = 0; k < 2; k++) {
                    int cx = k == 0 ? x0 - 2 : x0 + side + 2 - c;
                    graphics.fill(cx, y0 - 2, cx + c, y0 - 1, 0xFFFFFFFF);
                    graphics.fill(cx, y0 + side + 1, cx + c, y0 + side + 2, 0xFFFFFFFF);
                    int cy = k == 0 ? y0 - 2 : y0 + side + 2 - c;
                    graphics.fill(x0 - 2, cy, x0 - 1, cy + c, 0xFFFFFFFF);
                    graphics.fill(x0 + side + 1, cy, x0 + side + 2, cy + c, 0xFFFFFFFF);
                }
            }
            if (chosen || u.health() < u.maxHealth()) { // barra de vida, encima del recuadro
                float life = Math.max(0, Math.min(1, u.health() / Math.max(1, u.maxHealth())));
                graphics.fill(x0, y0 - 6, x0 + side, y0 - 3, 0xFF000000);
                graphics.fill(x0 + 1, y0 - 5, x0 + 1 + Math.round((side - 2) * life), y0 - 4,
                        life > 0.6F ? 0xFF55DD55 : life > 0.3F ? 0xFFFFCC33 : 0xFFDD3333);
            }
        }
    }

    /** Mover, atacar y patrullar. */
    private static final int[] ROUTE_COLORS = {0xC055FF55, 0xD0FF4040, 0xC040C8FF};
    private static final int MAX_ROUTES = 48; // con más elegidas, las líneas se tapan entre sí

    private void drawRoutes(GuiGraphics graphics) {
        if (troops.isEmpty()) return;
        int drawn = 0;
        for (TroopNet.Unit u : TroopNet.units) {
            if (!troops.contains(u.id()) || u.route().isEmpty()) continue;
            if (++drawn > MAX_ROUTES) break;
            double x = u.x(), y = u.y(), z = u.z();
            var route = u.route();
            for (int i = com.ejemplo.rtscolony.Rutas.primero(x, z, route); i < route.size(); i++) {
                var step = route.get(i);
                int color = ROUTE_COLORS[Math.max(0, Math.min(2, step.tipo()))];
                drawLeg(graphics, x, y, z, step.x(), step.y(), step.z(), color);
                x = step.x();
                y = step.y();
                z = step.z();
                int[] end = step.nodo() ? null : project(x, y + 0.2, z);
                if (end != null) { // marca de cada destino ordenado
                    graphics.fill(end[0] - 3, end[1] - 3, end[0] + 4, end[1] + 4, 0xFF000000);
                    graphics.fill(end[0] - 2, end[1] - 2, end[0] + 3, end[1] + 3, color | 0xFF000000);
                }
            }
        }
    }

    /** Tramo troceado para que siga el relieve y no desaparezca entero si un extremo queda tras la cámara. */
    private void drawLeg(GuiGraphics graphics, double x0, double y0, double z0, double x1, double y1, double z1,
            int color) {
        int parts = mapMode ? 1 : Math.max(1, Math.min(48, (int) Math.ceil(Math.hypot(x1 - x0, z1 - z0) / 3)));
        int[] a = new int[2], b = new int[2];
        boolean seen = projectInto(x0, y0 + 0.2, z0, a);
        for (int i = 1; i <= parts; i++) {
            double t = (double) i / parts;
            double x = x0 + (x1 - x0) * t, z = z0 + (z1 - z0) * t, y = y0 + (y1 - y0) * t;
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            if (i < parts && minecraft.level.hasChunk(bx >> 4, bz >> 4)) {
                // Nunca por debajo del suelo; bajo techo o en túnel se respeta la altura de los extremos.
                double ground = minecraft.level.getHeight(
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                if (ground - y < 6) y = Math.max(y, ground);
            }
            boolean visible = projectInto(x, y + 0.2, z, b);
            if (seen && visible) drawLine(graphics, a[0], a[1], b[0], b[1], color);
            int[] swap = a;
            a = b;
            b = swap;
            seen = visible;
        }
    }

    private void drawLine(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        if (Math.max(x0, x1) < 0 || Math.min(x0, x1) > width || Math.max(y0, y1) < 0 || Math.min(y0, y1) > height) return;
        int length = (int) Math.round(Math.hypot(x1 - x0, y1 - y0));
        if (length < 1) return;
        graphics.pose().pushPose();
        graphics.pose().translate(x0, y0, 0);
        graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float) Math.atan2(y1 - y0, x1 - x0)));
        graphics.fill(0, -1, length, 1, color);
        graphics.pose().popPose();
    }

    /** Tanque, cuerpo a cuerpo, línea de fuego, distancia y apoyo. */
    private static final int[] ROLE_COLORS = {0xFF4FA3FF, 0xFFFFD23F, 0xFFFF8A2A, 0xFF5BE05B, 0xFFE06CFF};

    /** Medio lado en pantalla de un recuadro de tantos bloques a esa distancia de la cámara. */
    private int markerHalf(double wx, double wy, double wz, double blocks) {
        double perBlock = mapScale;
        if (!mapMode) {
            ensureProjection();
            double depth = depthOf(wx, wy, wz);
            perBlock = height / (2 * projTan * Math.max(1, depth));
        }
        return RtsDraw.markerHalf(blocks, perBlock);
    }

    private void drawBox(GuiGraphics graphics, int mouseX, int mouseY) {
        if (boxX >= 0) {
            graphics.fill((int) Math.min(boxX, mouseX), (int) Math.min(boxY, mouseY),
                    (int) Math.max(boxX, mouseX), (int) Math.max(boxY, mouseY), 0x4055FF55);
        }
    }

    /** Posición en FronteraDots.seen del punto bajo el cursor, o -1. */
    private int dotAt(double mouseX, double mouseY) {
        int[] dots = com.ejemplo.rtscolony.FronteraDots.seen;
        int best = -1;
        double near = Double.MAX_VALUE;
        int[] p = projScratch;
        for (int i = 0; i + 3 < dots.length; i += 4) {
            if (!projectInto(dots[i] + 0.5, minecraft.player.getY() + 1, dots[i + 1] + 0.5, p)) continue;
            double reach = (dots[i + 2] >>> 24) + 4; // su tamaño y un poco de margen
            double d = (p[0] - mouseX) * (p[0] - mouseX) + (p[1] - mouseY) * (p[1] - mouseY);
            if (d <= reach * reach && d < near) {
                near = d;
                best = i;
            }
        }
        return best;
    }

    /** Ataca al enemigo bajo el cursor, sea entidad o punto. */
    private boolean focusAt(double mouseX, double mouseY) {
        Entity enemy = enemyAt(mouseX, mouseY);
        int dot = enemy == null ? dotAt(mouseX, mouseY) : -1;
        if (enemy != null) {
            targetDot = 0;
            Formaciones.forget(troops);
            PacketDistributor.sendToServer(new TroopNet.Focus(List.copyOf(troops), enemy.getId(), hasShiftDown()));
        } else if (dot >= 0) {
            targetDot = com.ejemplo.rtscolony.FronteraDots.seen[dot + 3];
            Formaciones.forget(troops);
            PacketDistributor.sendToServer(new TroopNet.FocusDot(List.copyOf(troops), targetDot, hasShiftDown()));
        } else {
            return false;
        }
        armedOrder = TroopNet.MOVE;
        speak(UnitVoice.ATTACK);
        return true;
    }

    private boolean orderTroops(double mouseX, double mouseY) {
        // Antes que el suelo: un enemigo bajo el cursor es el blanco.
        if (armedOrder != TroopNet.PATROL && ruinIcon(mouseX, mouseY) == null && focusAt(mouseX, mouseY)) return true;
        targetDot = 0;
        int x, z;
        if (mapMode) {
            x = (int) Math.floor(mapX + (mouseX - width / 2.0) / mapScale);
            z = (int) Math.floor(mapZ + (mouseY - height / 2.0) / mapScale);
        } else {
            if (hovered == null) return false;
            x = hovered.getX();
            z = hovered.getZ();
        }
        RuinNet.Mark ruin = ruinIcon(mouseX, mouseY); // el icono vale como blanco
        if (ruin != null) {
            x = ruin.x() * Ruins.SIDE + 8;
            z = ruin.z() * Ruins.SIDE + 8;
        }
        int mode = armedOrder != TroopNet.MOVE ? armedOrder : hasControlDown() ? TroopNet.ATTACK : TroopNet.MOVE;
        armedOrder = TroopNet.MOVE;
        double[] from = Formaciones.center(troops);
        if (from != null && ruin == null) {
            Formaciones.ordered(troops, x + 0.5, z + 0.5, x + 0.5 - from[0], z + 0.5 - from[1], formation, 0,
                    ROLE_COLORS);
        }
        PacketDistributor.sendToServer(new TroopNet.Order(List.copyOf(troops), x, z, mode, hasShiftDown(),
                formation, Float.NaN, 0));
        speak(mode == TroopNet.ATTACK || ruin != null ? UnitVoice.ATTACK : UnitVoice.MOVE);
        return true;
    }

    /** Enemigo bajo el cursor, el más cercano a él. */
    private Entity enemyAt(double mouseX, double mouseY) {
        Entity best = null;
        double near = 16 * 16;
        int[] p = projScratch;
        for (Entity e : minecraft.level.entitiesForRendering()) {
            if (!(e instanceof Enemy) || !e.isAlive()) continue;
            if (!projectInto(e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), p)) continue;
            double d = (p[0] - mouseX) * (p[0] - mouseX) + (p[1] - mouseY) * (p[1] - mouseY);
            if (d <= near) {
                near = d;
                best = e;
            }
        }
        return best;
    }

    /** {x, z, mira x, mira z, frente} del arrastre actual; null si fue un clic corto. */
    private double[] dragLine() {
        double[] from = Formaciones.center(troops);
        if (formStart == null || hovered == null || from == null
                || Math.hypot(hovered.getX() - formStart.getX(), hovered.getZ() - formStart.getZ()) < 3) return null;
        return com.ejemplo.rtscolony.Ordenes.arrastre(formStart.getX() + 0.5, formStart.getZ() + 0.5,
                hovered.getX() + 0.5, hovered.getZ() + 0.5, from[0], from[1]);
    }

    /** Recuadros al cambiar de formación en el sitio; mismo criterio de frente que Army.reform. */
    private void previewReform() {
        double[] c = Formaciones.center(troops);
        if (c == null || minecraft.player == null || troops.size() < 2) return;
        var look = net.minecraft.world.phys.Vec3.directionFromRotation(0, minecraft.player.getYRot());
        double fx = look.x, fz = look.z, near = 48 * 48;
        for (Entity e : minecraft.level.entitiesForRendering()) {
            if (!(e instanceof Enemy) || !e.isAlive()) continue;
            double dx = e.getX() - c[0], dz = e.getZ() - c[1];
            if (dx * dx + dz * dz < near) {
                near = dx * dx + dz * dz;
                fx = dx;
                fz = dz;
            }
        }
        Formaciones.ordered(troops, c[0], c[1], fx, fz, formation, 0, ROLE_COLORS);
    }

    private void cycleFormation() {
        formation = (formation + 1) % FORMATIONS.length;
        previewReform();
        PacketDistributor.sendToServer(new TroopNet.Reform(List.copyOf(troops), formation));
    }

    /** Acerca el mapa a la unidad elegida y, al llegar, toma su control. */
    private void startDive() {
        TroopNet.Unit unit = null;
        for (TroopNet.Unit candidate : TroopNet.units) {
            if (troops.contains(candidate.id())) {
                unit = candidate;
                break;
            }
        }
        if (unit == null || troops.size() != 1) return;
        if (!mapMode) {
            mapMode = true;
            mapX = x;
            mapZ = z + 25;
            mapScale = 1.5;
        }
        buttons.forEach(b -> b.visible = false);
        selected = null;
        diveId = unit.id();
        diveX = mapX;
        diveZ = mapZ;
        diveScale = mapScale;
        diveStart = System.currentTimeMillis();
        ControlClient.sound(net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, 1.6F);
    }

    private void renderDive(GuiGraphics graphics) {
        TroopNet.Unit unit = null;
        for (TroopNet.Unit candidate : TroopNet.units) {
            if (candidate.id().equals(diveId)) {
                unit = candidate;
                break;
            }
        }
        if (unit == null) { // cayó mientras nos acercábamos
            diveId = null;
            return;
        }
        double t = Math.min(1, (System.currentTimeMillis() - diveStart) / (double) DIVE);
        double pan = 1 - Math.pow(1 - t, 3);
        mapX = diveX + (unit.x() - diveX) * pan;
        mapZ = diveZ + (unit.z() - diveZ) * pan;
        mapScale = diveScale * Math.pow(16 / diveScale, t * t);
        MapView.draw(graphics, width, height, mapX, mapZ, mapScale);
        graphics.fill(width / 2 - 3, height / 2 - 3, width / 2 + 3, height / 2 + 3, 0xFF55FF55);
        int alpha = (int) (255 * Math.max(0, t - 0.5) * 2);
        graphics.fill(0, 0, width, height, alpha << 24);
        if (t >= 1) {
            PacketDistributor.sendToServer(new TroopNet.Possess(diveId));
            diveId = null;
            onClose();
        }
    }

    /** La postura de la primera tropa elegida. */
    private int posture() {
        for (TroopNet.Unit unit : TroopNet.units) {
            if (troops.contains(unit.id())) return unit.posture();
        }
        return 1;
    }

    private void cyclePosture() {
        PacketDistributor.sendToServer(new TroopNet.SetPosture(List.copyOf(troops), (posture() + 1) % POSTURES.length));
    }

    /** Retaguardia de la primera tropa elegida. */
    private boolean rearguard() {
        for (TroopNet.Unit unit : TroopNet.units) {
            if (troops.contains(unit.id())) return unit.rearguard();
        }
        return false;
    }

    private void toggleRearguard() {
        PacketDistributor.sendToServer(new TroopNet.SetRearguard(List.copyOf(troops), !rearguard()));
    }

    /** Responde la primera de las tropas elegidas. */
    private void speak(int event) {
        for (TroopNet.Unit u : TroopNet.units) {
            if (!troops.contains(u.id())) continue;
            UnitVoice.say(UnitKind.values()[u.kind()], event, u.id());
            return;
        }
    }

    private void selectBox(double mouseX, double mouseY) {
        if (Math.abs(mouseX - boxX) < 4 && Math.abs(mouseY - boxY) < 4) {
            selectClick(mouseX, mouseY);
            return;
        }
        if (!hasShiftDown()) troops.clear();
        double x0 = Math.min(boxX, mouseX) - 3, x1 = Math.max(boxX, mouseX) + 3;
        double y0 = Math.min(boxY, mouseY) - 3, y1 = Math.max(boxY, mouseY) + 3;
        boolean found = false;
        int[] p = projScratch;
        for (TroopNet.Unit u : TroopNet.units) {
            if (projectInto(u.x(), u.y() + 1, u.z(), p)
                    && p[0] >= x0 && p[0] <= x1 && p[1] >= y0 && p[1] <= y1) {
                troops.add(u.id());
                found = true;
            }
        }
        if (found) speak(UnitVoice.SELECT);
    }

    private TroopNet.Unit unitAt(double mouseX, double mouseY) {
        TroopNet.Unit best = null;
        double near = Double.MAX_VALUE;
        int[] p = projScratch;
        for (TroopNet.Unit u : TroopNet.units) {
            if (!projectInto(u.x(), u.y() + 1, u.z(), p)) continue;
            double reach = Math.max(8, markerHalf(u.x(), u.y() + 1, u.z(), UnitKind.values()[u.kind()].marker()));
            if (Math.abs(p[0] - mouseX) > reach || Math.abs(p[1] - mouseY) > reach) continue;
            double d = (p[0] - mouseX) * (p[0] - mouseX) + (p[1] - mouseY) * (p[1] - mouseY);
            if (d < near) {
                near = d;
                best = u;
            }
        }
        return best;
    }

    /** Un clic elige una; dos, todas las de su tipo en pantalla; insistir la harta. */
    private void selectClick(double mouseX, double mouseY) {
        TroopNet.Unit unit = unitAt(mouseX, mouseY);
        if (unit == null) {
            if (!hasShiftDown()) troops.clear();
            return;
        }
        long now = System.currentTimeMillis();
        boolean again = unit.id().equals(lastClicked);
        boolean twice = again && now - clickedAt < 350;
        clicks = again && now - clickedAt < 1500 ? clicks + 1 : 1;
        lastClicked = unit.id();
        clickedAt = now;
        if (twice && clicks == 2) {
            for (TroopNet.Unit u : TroopNet.units) {
                int[] p = project(u.x(), u.y() + 1, u.z());
                if (u.kind() == unit.kind() && p != null && p[0] >= 0 && p[0] < width && p[1] >= 0 && p[1] < height) {
                    troops.add(u.id());
                }
            }
            return;
        }
        if (hasShiftDown()) {
            if (!troops.remove(unit.id())) troops.add(unit.id());
        } else {
            troops.clear();
            troops.add(unit.id());
        }
        if (troops.contains(unit.id())) {
            UnitVoice.say(UnitKind.values()[unit.kind()], clicks >= 4 ? UnitVoice.PISSED : UnitVoice.SELECT, unit.id());
        }
    }

    private void openWheel(boolean byKey) {
        if (troops.isEmpty()) return;
        wheelOpen = true;
        wheelByKey = byKey;
        wheelAimX = lastMouseX;
        wheelAimY = lastMouseY;
        wheelTarget = hovered;
        int margin = WHEEL_R + 24;
        wheelX = byKey ? Math.max(margin, Math.min(width - margin, lastMouseX)) : width / 2;
        wheelY = byKey ? Math.max(margin, Math.min(height - margin - 14, lastMouseY)) : height / 2;
        boxX = -1;
        dragStart = null;
        selected = null;
    }

    /** Sector bajo el cursor, o -1 en el centro o lejos de la rueda. */
    private int wheelSector(double mouseX, double mouseY) {
        double dx = mouseX - wheelX, dy = mouseY - wheelY, far = Math.hypot(dx, dy);
        if (far < 20 || far > WHEEL_R + 40) return -1;
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dy)) / 45), WHEEL.length);
    }

    private void wheelAction(int sector) {
        wheelOpen = false;
        if (troops.isEmpty()) return;
        List<UUID> ids = List.copyOf(troops);
        switch (sector) {
            case 0, 1 -> {
                armedOrder = sector == 0 ? TroopNet.ATTACK : TroopNet.PATROL;
                if (wheelByKey) { // con la tecla se ordena sobre lo que se apuntaba
                    hovered = wheelTarget;
                    orderTroops(wheelAimX, wheelAimY);
                }
            }
            case 2, 3 -> {
                armedOrder = TroopNet.MOVE;
                Formaciones.forget(troops);
                PacketDistributor.sendToServer(new TroopNet.Command(ids, sector == 2 ? TroopNet.HOLD : TroopNet.STOP));
                speak(sector == 2 ? UnitVoice.HOLD : UnitVoice.RETREAT);
            }
            case 4 -> {
                formation = 6;
                previewReform();
                PacketDistributor.sendToServer(new TroopNet.Reform(ids, formation));
                speak(UnitVoice.MOVE);
            }
            // Posturas: 0 agresiva, 1 defensiva, 2 alto el fuego
            default -> PacketDistributor.sendToServer(new TroopNet.SetPosture(ids, 7 - sector));
        }
    }

    private void drawWheel(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!wheelOpen) return;
        int sector = wheelSector(mouseX, mouseY);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300); // por encima de botones e iconos
        Steam.disc(graphics, wheelX, wheelY, WHEEL_R + 20, 0xC0140C06);
        Steam.disc(graphics, wheelX, wheelY, 18, Steam.BRASS);
        Steam.disc(graphics, wheelX, wheelY, 15, Steam.LEATHER);
        for (int i = 0; i < WHEEL.length; i++) {
            double angle = Math.toRadians(i * 45);
            int cx = wheelX + (int) Math.round(Math.sin(angle) * WHEEL_R);
            int cy = wheelY - (int) Math.round(Math.cos(angle) * WHEEL_R);
            boolean over = i == sector;
            int half = over ? 14 : 12;
            Steam.frame(graphics, cx - half, cy - half, cx + half, cy + half, over ? Steam.BRASS_LIGHT : Steam.BRASS,
                    Steam.BRASS_DARK, over ? Steam.LEATHER_CHOSEN : Steam.LEATHER);
            graphics.renderItem(wheelStack(i), cx - 8, cy - 8);
        }
        String text = sector < 0 ? "Elige una orden" : WHEEL[sector];
        int w = font.width(text) / 2 + 6, ty = wheelY + WHEEL_R + 22;
        Steam.frame(graphics, wheelX - w, ty - 3, wheelX + w, ty + 12, Steam.BRASS, Steam.BRASS_DARK, Steam.LEATHER);
        graphics.drawCenteredString(font, text, wheelX, ty, Steam.TITLE);
        graphics.pose().popPose();
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_R && wheelOpen && wheelByKey) {
            int sector = wheelSector(lastMouseX, lastMouseY);
            if (sector >= 0) wheelAction(sector); // si no, queda abierta para elegir con un clic
            return true;
        }
        return super.keyReleased(key, scan, modifiers);
    }

    /** Teclas de las tropas: grupos, detener, mantener, patrullar, atacar y licenciar. */
    private boolean troopKey(int key) {
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
            int n = key - GLFW.GLFW_KEY_0;
            Set<UUID> group = groups.get(n);
            if (hasControlDown() || hasShiftDown()) {
                if (hasControlDown()) group.clear();
                group.addAll(troops);
                return true;
            }
            troops.clear();
            for (TroopNet.Unit unit : TroopNet.units) {
                if (group.contains(unit.id())) troops.add(unit.id());
            }
            if (troops.isEmpty()) return true;
            hasSelection = false;
            wild = null;
            selected = null;
            long now = System.currentTimeMillis();
            if (n == lastGroup && now - groupAt < 400) centerOnTroops();
            else speak(UnitVoice.SELECT);
            lastGroup = n;
            groupAt = now;
            return true;
        }
        if (troops.isEmpty()) return false;
        if (key == GLFW.GLFW_KEY_R) {
            if (!wheelOpen) openWheel(true); // la tecla se repite mientras se mantiene
            return true;
        }
        if (key == GLFW.GLFW_KEY_V) {
            cyclePosture();
            return true;
        }
        if (key == GLFW.GLFW_KEY_U) {
            startDive();
            return true;
        }
        if (key == GLFW.GLFW_KEY_F) {
            cycleFormation();
            return true;
        }
        if (key == GLFW.GLFW_KEY_G) {
            toggleRearguard();
            return true;
        }
        if (key == GLFW.GLFW_KEY_X || key == GLFW.GLFW_KEY_Z) {
            armedOrder = TroopNet.MOVE;
            PacketDistributor.sendToServer(new TroopNet.Command(List.copyOf(troops),
                    key == GLFW.GLFW_KEY_X ? TroopNet.STOP : TroopNet.HOLD));
            speak(key == GLFW.GLFW_KEY_X ? UnitVoice.RETREAT : UnitVoice.HOLD);
        } else if (key == GLFW.GLFW_KEY_B || key == GLFW.GLFW_KEY_N) {
            armedOrder = TroopNet.MOVE;
            PacketDistributor.sendToServer(new TroopNet.Command(List.copyOf(troops),
                    key == GLFW.GLFW_KEY_B ? TroopNet.BOARD : TroopNet.RESUPPLY));
            if (key == GLFW.GLFW_KEY_B) speak(UnitVoice.MOVE);
        } else if (key == GLFW.GLFW_KEY_P || key == GLFW.GLFW_KEY_C) {
            armedOrder = key == GLFW.GLFW_KEY_P ? TroopNet.PATROL : TroopNet.ATTACK;
            selected = null;
        } else if (key == GLFW.GLFW_KEY_DELETE) {
            long now = System.currentTimeMillis();
            if (now - dismissAt < 3000) {
                PacketDistributor.sendToServer(new TroopNet.Command(List.copyOf(troops), TroopNet.DISMISS));
                troops.clear();
                dismissAt = 0;
            } else {
                dismissAt = now;
            }
        } else {
            return false;
        }
        return true;
    }

    private void centerOnTroops() {
        double cx = 0, cy = 0, cz = 0;
        int n = 0;
        for (TroopNet.Unit u : TroopNet.units) {
            if (!troops.contains(u.id())) continue;
            cx += u.x();
            cy += u.y();
            cz += u.z();
            n++;
        }
        if (n > 0) lookAt(new Vec3(cx / n, cy / n, cz / n));
    }

    private void lookAt(Vec3 target) {
        if (mapMode) {
            mapX = target.x;
            mapZ = target.z;
            return;
        }
        double back = (y - target.y) / Math.tan(Math.toRadians(PITCH));
        x = target.x + Math.sin(Math.toRadians(yaw)) * back;
        z = target.z - Math.cos(Math.toRadians(yaw)) * back;
        moveCamera();
    }

    private static boolean recruits(Network.Info info) {
        if (info == null) return false;
        BuildingType building = info.buildingType();
        for (UnitKind kind : UnitKind.values()) {
            if (kind.building == building) return true;
        }
        return false;
    }

    private TroopNet.Training trainingAt(Network.Info info) {
        for (TroopNet.Training training : TroopNet.army.queues()) {
            if (training.cx() == info.cx() && training.cz() == info.cz()) return training;
        }
        return null;
    }

    /** Hueco de la cola bajo el cursor, o -1. */
    private int queueSlot(double mouseX, double mouseY) {
        Network.Info info = selection();
        if (info == null || trainingAt(info) == null) return -1;
        int left = width - PANEL_W - 4 + 6, top = PANEL_Y + 98;
        if (mouseY < top || mouseY >= top + 18 || mouseX < left) return -1;
        int slot = (int) (mouseX - left) / 20;
        return slot < trainingAt(info).kinds().size() ? slot : -1;
    }

    private void drawQueue(GuiGraphics graphics, Network.Info info) {
        if (!recruits(info)) return;
        int x0 = width - PANEL_W - 4 + 6;
        TroopNet.Training t = trainingAt(info);
        if (t == null) {
            graphics.drawString(font, "Cola vacía", x0, PANEL_Y + 76, 0xAAAAAA);
        } else {
            graphics.drawString(font, UnitKind.values()[t.kinds().get(0)].label + " " + t.seconds() + " s",
                    x0, PANEL_Y + 76, 0xFFD24A);
            graphics.drawString(font, "Clic para cancelar", x0, PANEL_Y + 87, 0xAAAAAA);
            for (int i = 0; i < t.kinds().size(); i++) {
                graphics.fill(x0 + i * 20, PANEL_Y + 98, x0 + i * 20 + 18, PANEL_Y + 116, Steam.BRASS_DARK);
                graphics.fill(x0 + i * 20 + 1, PANEL_Y + 99, x0 + i * 20 + 17, PANEL_Y + 115, Steam.OUTLINE);
                graphics.renderItem(unitStack(UnitKind.values()[t.kinds().get(i)]),
                        x0 + i * 20 + 1, PANEL_Y + 99);
            }
        }
        graphics.drawString(font, "Clic der.: reunión", x0, PANEL_Y + 122, 0xAAAAAA);
        for (TroopNet.Rally r : TroopNet.army.rallies()) {
            if (r.cx() != info.cx() || r.cz() != info.cz()) continue;
            int[] p = projScratch;
            if (!projectInto(r.x() + 0.5, Network.latest.origin().getY() + 1, r.z() + 0.5, p)) continue;
            graphics.fill(p[0], p[1] - 10, p[0] + 1, p[1] + 1, 0xFFFFFFFF);
            graphics.fill(p[0] + 1, p[1] - 10, p[0] + 8, p[1] - 5, 0xFFFFD24A);
        }
    }

    /** Línea del ejército bajo los recursos. */
    private String armyText() {
        var army = TroopNet.army;
        return "Ejército " + army.used() + "/" + army.limit() + "  Mantenimiento " + army.upkeep() + " oro/día"
                + (troops.isEmpty() ? "" : "  Elegidas " + troops.size());
    }

    private String troopHint() {
        if (System.currentTimeMillis() - dismissAt < 3000) return "Supr otra vez para LICENCIAR";
        if (armedOrder == TroopNet.PATROL) return "Patrullar: clic en el destino";
        if (armedOrder == TroopNet.ATTACK) return "Atacar: clic en el destino";
        return "R órdenes  F formación  G retaguardia  V postura  X/Z detener/mantener  P patrullar (Mayús puntos)  C atacar";
    }

    /** Frase de quien habla, sobre su cabeza (arriba en el centro si no se la ve), en varias líneas si es larga. */
    private void drawSpeech(GuiGraphics graphics) {
        if (System.currentTimeMillis() > UnitVoice.until || UnitVoice.text.isBlank()) return;
        int[] at = null;
        for (TroopNet.Unit u : TroopNet.units) {
            if (u.id().equals(UnitVoice.speaker)) at = project(u.x(), u.y() + 2.6, u.z());
        }
        int columns = AvisosCombate.columnasSubtitulo(width);
        if (columns != speechWidth || !UnitVoice.text.equals(speechText)) {
            speechText = UnitVoice.text;
            speechWidth = columns;
            speechLines = AvisosCombate.envolver(speechText, columns);
            int widest = 0;
            for (String line : speechLines) widest = Math.max(widest, font.width(line));
            speechWidest = widest;
        }
        List<String> lines = speechLines;
        int lineH = 10;
        int widest = speechWidest;
        int tx = at == null ? width / 2 : Math.max(widest / 2 + 4, Math.min(width - widest / 2 - 4, at[0]));
        int ty = at == null ? hudBottom + 4 : Math.max(hudBottom + 4,
                Math.min(height - BAR_H - 24 - (lines.size() - 1) * lineH, at[1] - 10));
        Steam.frame(graphics, tx - widest / 2 - 5, ty - 3, tx + widest / 2 + 5, ty + lines.size() * lineH + 1,
                Steam.BRASS, Steam.BRASS_DARK, Steam.LEATHER);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawCenteredString(font, lines.get(i), tx, ty + i * lineH, UnitVoice.color);
        }
    }

    boolean mapOpen() {
        return mapMode;
    }

    private void drawPanel(GuiGraphics graphics, Network.Info info) {
        int x0 = width - PANEL_W - 4;
        Steam.panel(graphics, x0, PANEL_Y, x0 + PANEL_W, PANEL_Y + PANEL_H);
        graphics.fill(x0 + 8, PANEL_Y + 28, x0 + PANEL_W - 8, PANEL_Y + 29, Steam.BRASS_DARK);
        String state = info.health() <= 0 ? "En ruinas" : info.infected() ? "Infectado"
                : info.paused() ? "Detenido" : info.complete() ? "Activo" : "En obra";
        graphics.drawString(font, info.buildingType().label + " - nivel " + info.level(),
                x0 + 9, PANEL_Y + 6, Steam.TITLE);
        graphics.drawString(font, "Estado: " + state, x0 + 6, PANEL_Y + 18,
                info.infected() ? 0x55FF55 : 0xCCCCCC);
        if (info.maxDefense() > 0) drawBar(graphics, x0 + 6, PANEL_Y + 32, "Defensa", info.defense(), info.maxDefense(), 0xFF3399FF);
        drawBar(graphics, x0 + 6, PANEL_Y + 54, "Vida", info.health(), info.maxHealth(), 0xFFDD3333);
        int line = PANEL_Y + 76;
        int jobs = com.ejemplo.rtscolony.Economy.jobs(info.buildingType());
        if (jobs > 0) {
            graphics.drawString(font, "Obreros requeridos: " + jobs + (info.paused() ? " (libres)" : ""),
                    x0 + 6, line, info.paused() ? 0x999999 : 0xAAFFAA);
            line += 12;
        }
        for (int[] order : SwNet.orders) {
            if (order[0] != info.cx() || order[1] != info.cz()) continue;
            graphics.drawString(font, "Fabrica: " + SwProduct.values()[order[2]].label, x0 + 6, line, 0xFFD24A);
            graphics.drawString(font, order[3] > 0 ? "Faltan " + order[3] + " s" : "Esperando sitio libre",
                    x0 + 6, line + 10, 0xFFD24A);
            line += 22;
        }
        int[] depot = cargoOf(info);
        if (depot != null) {
            graphics.drawString(font, depot[2] == 1 ? "Remoto: carga trenes" : "Conectado: recibe",
                    x0 + 6, line, depot[2] == 1 ? 0xFFAA33 : 0x55FF55);
            line += 10;
            if (depot[2] != 1) {
                graphics.drawString(font, "Redstone: entrega", x0 + 6, line, 0x999999);
                line += 10;
            }
            int shown = 0;
            for (var r : com.ejemplo.rtscolony.Economy.Resource.values()) {
                int n = depot[6 + r.ordinal()];
                int y = line + shown / 2 * 13;
                if (depot[2] != 1 || n == 0 || y > PANEL_Y + PANEL_H - 80) continue;
                int x = x0 + 6 + shown % 2 * (PANEL_W / 2 - 6);
                graphics.renderItem(resourceStack(r), x, y - 2);
                graphics.drawString(font, String.valueOf(n), x + 18, y + 2, 0xCCCCCC);
                shown++;
            }
            line += (shown + 1) / 2 * 13;
        }
        for (Network.Yield y : Network.econ.yields()) {
            if (recruits(info)) break; // ahí va la cola de entrenamiento
            if (y.cx() != info.cx() || y.cz() != info.cz()) continue;
            for (String text : y.text().split("\n")) {
                if (line > PANEL_Y + PANEL_H - 80) break;
                graphics.drawString(font, text, x0 + 6, line, 0x55FF55);
                line += 10;
            }
        }
    }

    private void drawBar(GuiGraphics graphics, int x0, int y0, String label, int value, int max, int color) {
        graphics.drawString(font, label + " " + value + "/" + max, x0, y0, 0xFFFFFF);
        Steam.gauge(graphics, x0, y0 + 10, PANEL_W - 12, 7, (float) value / Math.max(1, max), color);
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

    /** Un edificio se confirma como un todo, aunque los dos clics caigan en módulos distintos. */
    private BlockPos snapDoomed(BlockPos pos) {
        Network.Info info = buildingAt(pos);
        return info != null ? cornerOf(info) : snap(pos);
    }

    /** Trazado en L: primero en X y luego en Z. */
    private List<BlockPos> path(BlockPos from, BlockPos to) {
        int cell = BuildingType.CELL;
        List<BlockPos> cells = new ArrayList<>();
        BlockPos p = snap(from);
        BlockPos end = snap(to);
        if (selected == BuildingType.CLEAR) { // rectángulo completo, hasta 36 módulos
            for (int x = Math.min(p.getX(), end.getX()); x <= Math.max(p.getX(), end.getX()); x += cell) {
                for (int z = Math.min(p.getZ(), end.getZ()); z <= Math.max(p.getZ(), end.getZ()); z += cell) {
                    if (cells.size() < 36) cells.add(new BlockPos(x, p.getY(), z));
                }
            }
            return cells;
        }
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
        if (!mapMode && (selected == BuildingType.TUNNEL || selected == BuildingType.MOUTH
                || selected == BuildingType.MOUNTAIN) && Network.latest.founded()) xray(pose, cam); // antes de las líneas
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        if (mapMode) {
            pose.popPose();
            return;
        }
        double[] line = dragLine();
        if (line == null) Formaciones.clearPreview();
        else Formaciones.preview(troops, Math.floor(line[0]) + 0.5, Math.floor(line[1]) + 0.5, line[2], line[3],
                formation, (int) line[4], ROLE_COLORS);
        Formaciones.render(pose, lines, troops);
        for (RuinNet.Site site : RuinNet.sites) { // ruinas de fuera de la ciudad
            AABB box = new AABB(site.x() + 0.5, site.y() + 1.05, site.z() + 0.5,
                    site.x() + site.side() - 0.5, site.y() + 1 + site.height(), site.z() + site.side() - 0.5);
            boolean over = hovered != null && hovered.getX() >= site.x() && hovered.getX() < site.x() + site.side()
                    && hovered.getZ() >= site.z() && hovered.getZ() < site.z() + site.side();
            LevelRenderer.renderLineBox(pose, lines, box, 1.0F, 0.15F, 0.1F, over ? 1.0F : 0.5F);
        }
        Wild pickedWild = wildSelection();
        if (pickedWild != null) { // recuadro blanco: la elegida
            BlockPos wildFrom = pickedWild.from();
            LevelRenderer.renderLineBox(pose, lines, new AABB(wildFrom.getX(), wildFrom.getY() + 1.05, wildFrom.getZ(),
                    wildFrom.getX() + pickedWild.side(), wildFrom.getY() + 1.5 + pickedWild.height(), wildFrom.getZ() + pickedWild.side()),
                    1.0F, 1.0F, 1.0F, 1.0F);
        }
        for (RuinNet.Mark m : RuinNet.marks) { // edificios de CityWorld
            float[] c = color(m.state());
            AABB box = new AABB(m.x() * Ruins.SIDE + 0.5, m.y() + 1.05, m.z() * Ruins.SIDE + 0.5,
                    (m.x() + 1) * Ruins.SIDE - 0.5, m.y() + 1 + m.height(), (m.z() + 1) * Ruins.SIDE - 0.5);
            LevelRenderer.renderLineBox(pose, lines, box, c[0], c[1], c[2], m.state() == Ruins.EMPTY ? 0.35F : 1.0F);
            if (hovered != null && hovered.getX() >> 4 == m.x() && hovered.getZ() >> 4 == m.z()) { // bajo el cursor
                LevelRenderer.renderLineBox(pose, lines, box.inflate(0.25), c[0], c[1], c[2], 1.0F);
            }
        }
        if (selected != null && Network.latest.founded()) { // zona con electricidad: celeste
            BlockPos o = Network.latest.origin();
            for (int[] c : Network.power.covered()) {
                outline(pose, lines, o.offset(c[0] * BuildingType.CELL, 0, c[1] * BuildingType.CELL),
                        BuildingType.CELL, -0.2, 0.2F, 0.8F, 1.0F, 0.5F);
            }
        }
        if (selected == BuildingType.DEMOLISH && hovered != null) { // lo que va a caer: rojo
            Network.Info target = buildingAt(hovered);
            int side = (target == null ? 1 : target.buildingType().size) * BuildingType.CELL;
            for (int i = 0; i < 3; i++) {
                outline(pose, lines, snapDoomed(hovered), side, i * 0.08, 1.0F, 0.15F, 0.1F, 1.0F);
            }
        } else if (selected != null && hovered != null) { // vista previa de construcción: blanco
            int side = selected.size * BuildingType.CELL;
            List<BlockPos> corners = dragStart != null && Network.latest.founded()
                    ? path(dragStart, hovered) : List.of(snap(hovered));
            for (BlockPos c : corners) {
                boolean lit = selected.isPole() || selected == BuildingType.CLEAR || selected.isTransit()
                        || selected == BuildingType.RUNWAY || powered(c, selected.size);
                outline(pose, lines, c, side, 0, 1.0F, lit ? 1.0F : 0.2F, lit ? 1.0F : 0.2F, 1.0F);
            }
        }
        if (selected != null && hovered != null && Network.latest.founded()
                && com.ejemplo.rtscolony.Economy.isProducer(selected)) { // área que explotará: amarillo
            int r = com.ejemplo.rtscolony.Economy.radius(selected, 1) * BuildingType.CELL;
            outline(pose, lines, snap(hovered).offset(-r, 0, -r), selected.size * BuildingType.CELL + 2 * r,
                    0, 1.0F, 0.85F, 0.2F, 1.0F);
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

    /** Vista de rayos X: un velo atenúa el terreno y los túneles se dibujan a través de él. */
    private void xray(PoseStack pose, Vec3 cam) {
        BlockPos o = Network.latest.origin();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder quads = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f m = pose.last().pose();
        float y = o.getY() + 1.1F, x = (float) cam.x, z = (float) cam.z;
        quad(quads, m, x - 400, z - 400, x + 400, z + 400, y, 0.05F, 0.08F, 0.16F, 0.7F);
        for (int[] c : Network.tunnels) {
            float x0 = o.getX() + c[0] * BuildingType.CELL, z0 = o.getZ() + c[1] * BuildingType.CELL;
            quad(quads, m, x0 + 1, z0 + 1, x0 + 14, z0 + 14, o.getY() + c[2], 1.0F, 0.75F, 0.2F, 0.85F);
        }
        BufferUploader.drawWithShader(quads.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static void quad(BufferBuilder b, Matrix4f m, float x0, float z0, float x1, float z1, float y,
                             float red, float green, float blue, float alpha) {
        b.addVertex(m, x0, y, z0).setColor(red, green, blue, alpha);
        b.addVertex(m, x0, y, z1).setColor(red, green, blue, alpha);
        b.addVertex(m, x1, y, z1).setColor(red, green, blue, alpha);
        b.addVertex(m, x1, y, z0).setColor(red, green, blue, alpha);
    }

    /** Rectángulo horizontal apoyado sobre el suelo; grow lo ensancha. */
    private boolean powered(BlockPos corner, int size) {
        Network.Sync s = Network.latest;
        if (!s.founded()) return true;
        int cx = Math.floorDiv(corner.getX() - s.origin().getX(), BuildingType.CELL);
        int cz = Math.floorDiv(corner.getZ() - s.origin().getZ(), BuildingType.CELL);
        List<int[]> covered = Network.power.covered();
        for (int x = cx; x < cx + size; x++) {
            for (int z = cz; z < cz + size; z++) {
                boolean found = false;
                for (int[] c : covered) {
                    if (c[0] == x && c[1] == z) {
                        found = true;
                        break;
                    }
                }
                if (!found) return false;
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
        if (diveId != null) return true;
        if (wheelOpen) {
            int sector = button == 0 ? wheelSector(mouseX, mouseY) : -1;
            if (sector >= 0) wheelAction(sector);
            else wheelOpen = false;
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            setFocused(null);
            return true;
        }
        if (button == 0 && radarClick(mouseX, mouseY)) return true;
        if (armedOrder != TroopNet.MOVE && !troops.isEmpty()) {
            if (button == 0) return orderTroops(mouseX, mouseY);
            armedOrder = TroopNet.MOVE; // clic derecho cancela
            return true;
        }
        if (button == 1 && !troops.isEmpty() && selected == null) {
            // Sobre un enemigo o en el mapa la orden sale al pulsar; en el suelo, al soltar (se puede arrastrar).
            if (mapMode || hovered == null || enemyAt(mouseX, mouseY) != null || dotAt(mouseX, mouseY) >= 0
                    || ruinIcon(mouseX, mouseY) != null) return orderTroops(mouseX, mouseY);
            formStart = hovered;
            return true;
        }
        // Clic izquierdo sobre un enemigo con tropas elegidas: atacarlo.
        if (button == 0 && !troops.isEmpty() && selected == null && unitAt(mouseX, mouseY) == null
                && focusAt(mouseX, mouseY)) {
            return true;
        }
        int slot = queueSlot(mouseX, mouseY);
        if (button == 0 && slot >= 0) {
            PacketDistributor.sendToServer(new TroopNet.Cancel(selectedX, selectedZ, slot));
            return true;
        }
        if (button == 1 && !mapMode && selected == null && hovered != null && recruits(selection())) {
            PacketDistributor.sendToServer(new TroopNet.SetRally(selectedX, selectedZ, hovered.getX(), hovered.getZ()));
            return true;
        }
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
            wild = null;
            dragStart = null;
            return true;
        }
        if (button != 0 || hovered == null || overPanel(mouseX, mouseY)) return false;
        if (selected == null) {
            RuinNet.Mark icon = troops.isEmpty() ? ruinIcon(mouseX, mouseY) : null;
            if (icon != null) {
                hasSelection = false;
                wild = new BlockPos(icon.x() * Ruins.SIDE, icon.y(), icon.z() * Ruins.SIDE);
                return true;
            }
            boxX = mouseX;
            boxY = mouseY;
            Network.Info info = buildingAt(hovered);
            hasSelection = info != null;
            wild = info == null ? wildCorner(hovered) : null;
            if (info != null) {
                selectedX = info.cx();
                selectedZ = info.cz();
                SelectionSounds.play(info.buildingType());
            }
        } else if (selected.isDragged() && (selected != BuildingType.CLEAR || Network.latest.founded())) {
            dragStart = hovered;
        } else if (selected == BuildingType.DEMOLISH) {
            if (confirmed(snapDoomed(hovered))) {
                PacketDistributor.sendToServer(new Network.Place(selected.ordinal(), hovered));
            }
        } else if (selected.isDesign()) {
            PacketDistributor.sendToServer(new AiNet.PlacePlan(selectedPlan, hovered));
        } else {
            PacketDistributor.sendToServer(new Network.Place(selected.ordinal(), hovered));
            if (selected == BuildingType.TOWN_HALL) selected = null;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 1 && formStart != null) {
            double[] line = dragLine();
            formStart = null;
            Formaciones.clearPreview();
            if (troops.isEmpty()) return true;
            if (line == null) return orderTroops(mouseX, mouseY); // clic corto: orden normal
            int x = (int) Math.floor(line[0]), z = (int) Math.floor(line[1]), frente = (int) line[4];
            int mode = armedOrder != TroopNet.MOVE ? armedOrder : hasControlDown() ? TroopNet.ATTACK : TroopNet.MOVE;
            float yaw = (float) Math.toDegrees(Math.atan2(-line[2], line[3]));
            Formaciones.ordered(troops, x + 0.5, z + 0.5, line[2], line[3], formation, frente, ROLE_COLORS);
            PacketDistributor.sendToServer(new TroopNet.Order(List.copyOf(troops), x, z, mode, hasShiftDown(),
                    formation, yaw, frente));
            targetDot = 0;
            speak(mode == TroopNet.ATTACK ? UnitVoice.ATTACK : UnitVoice.MOVE);
            return true;
        }
        if (button == 0 && boxX >= 0) {
            selectBox(mouseX, mouseY);
            if (!troops.isEmpty()) {
                hasSelection = false;
                wild = null;
            }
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
        if (diveId != null) return true;
        wheelOpen = false;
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
            wild = null;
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
        UiScale.restore(minecraft);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
