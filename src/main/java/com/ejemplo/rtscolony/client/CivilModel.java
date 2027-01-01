package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.CivilEntity;
import com.ejemplo.rtscolony.CivilProfile;
import com.ejemplo.rtscolony.Gesture;
import com.ejemplo.rtscolony.RtsColony;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;

/** Humanoide con todos los accesorios; en cada civil solo se ven los de su oficio. */
final class CivilModel extends HumanoidModel<CivilEntity> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "civil"), "main");

    private final Map<String, ModelPart> accessories = new HashMap<>();

    CivilModel(ModelPart root) {
        super(root);
        for (CivilParts.Part p : CivilParts.ALL) {
            accessories.put(p.name(), root.getChild(p.bone()).getChild(p.name()));
        }
    }

    static LayerDefinition createLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        for (CivilParts.Part p : CivilParts.ALL) {
            mesh.getRoot().getChild(p.bone()).addOrReplaceChild(p.name(), CubeListBuilder.create()
                    .texOffs(p.u(), p.v())
                    .addBox(p.x(), p.y(), p.z(), p.w(), p.h(), p.d(), new CubeDeformation(p.grow())),
                    PartPose.offsetAndRotation(0, p.pivotY(), p.pivotZ(), p.tilt(), 0, 0));
        }
        return LayerDefinition.create(mesh, CivilParts.TEXTURE_SIZE, CivilParts.TEXTURE_SIZE);
    }

    @Override
    public void setupAnim(CivilEntity civil, float limbSwing, float limbSwingAmount, float age,
                          float headYaw, float headPitch) {
        super.setupAnim(civil, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        Gesture.Pose pose = civil.gesturePose(age);
        if (pose != null) apply(pose);
        CivilProfile profile = civil.profile();
        List<String> worn = List.of(CivilParts.WORN[profile.trade().ordinal()]);
        List<String> own = List.of(profile.female() ? CivilParts.FEMALE : CivilParts.MALE);
        accessories.forEach((name, part) -> part.visible = own.contains(name)
                || worn.contains(name) && !(profile.female() && name.equals("delantal")));
        // El modelo se comparte entre civiles: la complexión se fija siempre, para ambos sexos.
        float[] build = profile.female() ? CivilParts.FEMALE_BUILD : CivilParts.MALE_BUILD;
        body.xScale = build[0];
        body.zScale = build[1];
        rightArm.xScale = leftArm.xScale = build[2];
        rightArm.zScale = leftArm.zScale = build[3];
    }

    private void apply(Gesture.Pose p) {
        float w = p.weight();
        head.xRot += w * p.headX();
        head.yRot += w * p.headY();
        head.zRot = w * p.headZ();
        hat.copyFrom(head);
        blend(rightArm, w, p.rightX(), p.rightY(), p.rightZ());
        blend(leftArm, w, p.leftX(), p.leftY(), p.leftZ());
    }

    private static void blend(ModelPart arm, float w, float x, float y, float z) {
        arm.xRot += w * (x - arm.xRot);
        arm.yRot += w * (y - arm.yRot);
        arm.zRot += w * (z - arm.zRot);
    }
}
