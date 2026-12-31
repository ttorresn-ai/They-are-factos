package com.ejemplo.rtscolony.army;

import com.ejemplo.rtscolony.RtsColony;
import com.ejemplo.rtscolony.UnitKind;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

public final class SoldierRenderer extends MobRenderer<SoldierEntity, SoldierModel> {
    private final Map<UnitKind, SoldierModel> models = new EnumMap<>(UnitKind.class);

    public SoldierRenderer(EntityRendererProvider.Context context) {
        super(context, new SoldierModel(context.bakeLayer(SoldierModels.layer(UnitKind.MILITIA)),
                SoldierModel.Body.HUMAN), 0.5F);
        for (UnitKind kind : UnitKind.values()) {
            models.put(kind, new SoldierModel(context.bakeLayer(SoldierModels.layer(kind)), SoldierModels.body(kind)));
        }
        addLayer(new ItemInHandLayer<SoldierEntity, SoldierModel>(this, context.getItemInHandRenderer()) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, SoldierEntity soldier,
                               float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (getParentModel().holdsItems()) {
                    super.render(pose, buffers, light, soldier, swing, amount, partial, age, yaw, pitch);
                }
            }
        });
    }

    @Override
    public void render(SoldierEntity soldier, float yaw, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        model = models.get(soldier.kind());
        super.render(soldier, yaw, partial, pose, buffers, light);
    }

    @Override
    protected void scale(SoldierEntity soldier, PoseStack pose, float partialTick) {
        float s = soldier.kind() == UnitKind.COLOSSUS ? 1.7F : soldier.kind() == UnitKind.WALKER ? 1.3F : 1;
        pose.scale(s, s, s);
    }

    @Override
    public ResourceLocation getTextureLocation(SoldierEntity soldier) {
        return ResourceLocation.fromNamespaceAndPath(RtsColony.MODID,
                "textures/entity/tropas/" + soldier.kind().name().toLowerCase(java.util.Locale.ROOT) + ".png");
    }
}
