package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.CivilEntity;
import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.RtsColony;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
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

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.register(OPEN);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RtsColony.CIVIL.get(), CivilRenderer::new);
        event.registerEntityRenderer(RtsColony.ANCHOR.get(), NoopRenderer::new); // solo la barra
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            Network.reset();
            MapView.clear();
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            while (OPEN.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new RtsScreen());
            }
        });
        NeoForge.EVENT_BUS.addListener(PowerLines::render);
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                    && Minecraft.getInstance().screen instanceof RtsScreen screen) {
                screen.renderPreview(e);
            }
        });
    }

    private static final class CivilRenderer
            extends HumanoidMobRenderer<CivilEntity, HumanoidModel<CivilEntity>> {
        private static final ResourceLocation TEXTURE =
                ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

        CivilRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(CivilEntity entity) {
            return TEXTURE;
        }
    }
}
