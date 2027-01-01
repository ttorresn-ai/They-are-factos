package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.CivilEntity;
import com.ejemplo.rtscolony.CivilProfile;
import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.RtsColony;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = RtsColony.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private static final KeyMapping OPEN = new KeyMapping("key.rtscolony.open",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.rtscolony");

    private static final KeyMapping TALK = new KeyMapping("key.rtscolony.ia",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.rtscolony");

    private static final KeyMapping LIFE = new KeyMapping("key.rtscolony.vida",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.rtscolony");

    private static final KeyMapping VOICE = new KeyMapping("key.rtscolony.voz",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.rtscolony");

    private static final KeyMapping COMBAT = new KeyMapping("key.rtscolony.combate",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.rtscolony");

    private static final KeyMapping AYUDA = new KeyMapping("key.rtscolony.ayuda",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F2, "key.categories.rtscolony");

    private static final KeyMapping MISIONES = new KeyMapping("key.rtscolony.misiones",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "key.categories.rtscolony");

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.register(TALK);
        event.register(VOICE);
        event.register(COMBAT);
        event.register(OPEN);
        event.register(LIFE);
        event.register(AYUDA);
        event.register(MISIONES);
        event.register(ControlClient.KEY);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RtsColony.CIVIL.get(), CivilRenderer::new);
        event.registerEntityRenderer(RtsColony.SOLDIER.get(), com.ejemplo.rtscolony.army.SoldierRenderer::new);
        event.registerEntityRenderer(RtsColony.ANCHOR.get(), NoopRenderer::new); // solo la barra
        event.registerEntityRenderer(RtsColony.RUIN_TARGET.get(), NoopRenderer::new);
        event.registerEntityRenderer(RtsColony.INFESTED_TARGET.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CivilModel.LAYER, CivilModel::createLayer);
        com.ejemplo.rtscolony.army.SoldierModels.register(event);
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            Network.reset();
            MapView.clear();
            CityLife.reset();
            CityAlert.reset();
            UnitVoice.reset();
            CombatRender.reset();
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            while (LIFE.consumeClick()) CityLife.enabled = !CityLife.enabled;
            CityAlert.tick();
            UnitVoice.tickAvisos();
            while (COMBAT.consumeClick()) {
                CombatRender.enabled = !CombatRender.enabled;
                CombatRender.reset();
            }
            CombatRender.tick();
            CityLife.tick();
            TutorialScreen.offerOnce(mc);
            while (OPEN.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new RtsScreen());
            }
            while (AYUDA.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new AyudaScreen(null));
            }
            while (MISIONES.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new MisionesScreen(null));
            }
            while (VOICE.consumeClick()) {
                if (mc.player == null || mc.screen != null) continue;
                // Sin NPC apuntado se manda -1: termina la conversación en curso.
                int id = mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                        ? hit.getEntity().getId() : -1;
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                        new com.ejemplo.rtscolony.ai.AiNet.Listen(id));
            }
            while (TALK.consumeClick()) {
                if (mc.player == null || mc.screen != null) continue;
                var target = mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                        ? hit.getEntity() : null;
                boolean npc = target instanceof CivilEntity
                        || target instanceof net.minecraft.world.entity.npc.Villager
                        || target instanceof net.minecraft.world.entity.OwnableEntity;
                if (npc) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                            new com.ejemplo.rtscolony.ai.AiNet.SetRole(target.getId(), "?", ""));
                }
                mc.setScreen(new AiScreen(npc ? target.getId() : -1,
                        npc ? target.getName().getString() : ""));
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Pre e) -> {
            if (Minecraft.getInstance().screen instanceof RtsScreen screen) screen.update();
        });
        NeoForge.EVENT_BUS.addListener(EmpireMusic::select);
        ControlClient.register();
        com.ejemplo.rtscolony.CombatFx.client = CombatRender::accept;
        NeoForge.EVENT_BUS.addListener(CombatRender::render);
        NeoForge.EVENT_BUS.addListener(CombatRender::camera);
        NeoForge.EVENT_BUS.addListener(PowerLines::render);
        NeoForge.EVENT_BUS.addListener(CityRender::render);
        NeoForge.EVENT_BUS.addListener(CityAlert::render);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderGuiEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && !mc.options.hideGui) {
                CityAlert.draw(e.getGuiGraphics(), false, false);
                UnitVoice.drawOverlay(e.getGuiGraphics(), mc.getWindow().getGuiScaledWidth(),
                        mc.getWindow().getGuiScaledHeight());
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderTooltipEvent.Color e) -> {
            var screen = net.minecraft.client.Minecraft.getInstance().screen;
            if (!(screen instanceof RtsScreen)) return;
            e.setBackground(0xF8241A12);
            e.setBorderStart(Steam.BRASS_LIGHT);
            e.setBorderEnd(Steam.BRASS_DARK);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Render.Post e) -> {
            if (e.getScreen() instanceof RtsScreen screen) {
                CityAlert.draw(e.getGuiGraphics(), true, !screen.mapOpen());
            }
        });
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                    && Minecraft.getInstance().screen instanceof RtsScreen screen) {
                screen.renderPreview(e);
            }
        });
    }

    private static final class CivilRenderer extends HumanoidMobRenderer<CivilEntity, CivilModel> {
        CivilRenderer(EntityRendererProvider.Context context) {
            super(context, new CivilModel(context.bakeLayer(CivilModel.LAYER)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(CivilEntity civil) {
            CivilProfile profile = civil.profile();
            int tone = Math.floorMod(profile.name().hashCode(), 2);
            return ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "textures/entity/civil/"
                    + profile.trade().name().toLowerCase(Locale.ROOT) + (profile.female() ? "_f" : "_m") + tone + ".png");
        }
    }

    /** Una tropa terminó de entrenarse. */
    public static void unitReady(int kind) {
        UnitVoice.say(com.ejemplo.rtscolony.UnitKind.values()[kind], UnitVoice.READY, null);
    }
}
