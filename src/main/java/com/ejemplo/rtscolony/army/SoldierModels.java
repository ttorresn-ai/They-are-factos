package com.ejemplo.rtscolony.army;

// Generado por tools/modelos.py: no editar a mano.
import com.ejemplo.rtscolony.RtsColony;
import com.ejemplo.rtscolony.UnitKind;
import java.util.Locale;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class SoldierModels {
    public static ModelLayerLocation layer(UnitKind kind) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(RtsColony.MODID,
                "tropa_" + kind.name().toLowerCase(Locale.ROOT)), "main");
    }

    static SoldierModel.Body body(UnitKind kind) {
        return switch (kind) {
            case DOG -> SoldierModel.Body.DOG;
            case BOMB_DOG -> SoldierModel.Body.DOG;
            case DRONE -> SoldierModel.Body.DRONE;
            case SENTRY -> SoldierModel.Body.SENTRY;
            case WALKER -> SoldierModel.Body.WALKER;
            default -> SoldierModel.Body.HUMAN;
        };
    }

    public static void register(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(layer(UnitKind.MILITIA), SoldierModels::militia);
        event.registerLayerDefinition(layer(UnitKind.SPEARMAN), SoldierModels::spearman);
        event.registerLayerDefinition(layer(UnitKind.ARCHER), SoldierModels::archer);
        event.registerLayerDefinition(layer(UnitKind.CROSSBOW), SoldierModels::crossbow);
        event.registerLayerDefinition(layer(UnitKind.SHIELD), SoldierModels::shield);
        event.registerLayerDefinition(layer(UnitKind.RIFLE), SoldierModels::rifle);
        event.registerLayerDefinition(layer(UnitKind.SHOTGUN), SoldierModels::shotgun);
        event.registerLayerDefinition(layer(UnitKind.SNIPER), SoldierModels::sniper);
        event.registerLayerDefinition(layer(UnitKind.GRENADIER), SoldierModels::grenadier);
        event.registerLayerDefinition(layer(UnitKind.FLAMER), SoldierModels::flamer);
        event.registerLayerDefinition(layer(UnitKind.MEDIC), SoldierModels::medic);
        event.registerLayerDefinition(layer(UnitKind.TESLA), SoldierModels::tesla);
        event.registerLayerDefinition(layer(UnitKind.COLOSSUS), SoldierModels::colossus);
        event.registerLayerDefinition(layer(UnitKind.SCOUT), SoldierModels::scout);
        event.registerLayerDefinition(layer(UnitKind.RANGER), SoldierModels::ranger);
        event.registerLayerDefinition(layer(UnitKind.BERSERKER), SoldierModels::berserker);
        event.registerLayerDefinition(layer(UnitKind.HALBERDIER), SoldierModels::halberdier);
        event.registerLayerDefinition(layer(UnitKind.DRUMMER), SoldierModels::drummer);
        event.registerLayerDefinition(layer(UnitKind.ROCKET), SoldierModels::rocket);
        event.registerLayerDefinition(layer(UnitKind.MORTAR), SoldierModels::mortar);
        event.registerLayerDefinition(layer(UnitKind.CRYO), SoldierModels::cryo);
        event.registerLayerDefinition(layer(UnitKind.ACID), SoldierModels::acid);
        event.registerLayerDefinition(layer(UnitKind.GAUSS), SoldierModels::gauss);
        event.registerLayerDefinition(layer(UnitKind.MARSHAL), SoldierModels::marshal);
        event.registerLayerDefinition(layer(UnitKind.ASSAULT), SoldierModels::assault);
        event.registerLayerDefinition(layer(UnitKind.GUNNER), SoldierModels::gunner);
        event.registerLayerDefinition(layer(UnitKind.CARABINERO), SoldierModels::carabinero);
        event.registerLayerDefinition(layer(UnitKind.CAZADOR), SoldierModels::cazador);
        event.registerLayerDefinition(layer(UnitKind.DRIVER), SoldierModels::driver);
        event.registerLayerDefinition(layer(UnitKind.ENGINEER), SoldierModels::engineer);
        event.registerLayerDefinition(layer(UnitKind.DOG), SoldierModels::dog);
        event.registerLayerDefinition(layer(UnitKind.BOMB_DOG), SoldierModels::bomb_dog);
        event.registerLayerDefinition(layer(UnitKind.DRONE), SoldierModels::drone);
        event.registerLayerDefinition(layer(UnitKind.SENTRY), SoldierModels::sentry);
        event.registerLayerDefinition(layer(UnitKind.WALKER), SoldierModels::walker);
    }

    private static LayerDefinition militia() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(30, 43).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(32, 16).addBox(-5F, -9F, -5F, 10, 2, 10)
                .texOffs(8, 43).addBox(-4F, -8F, -8F, 8, 1, 3), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(80, 16).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(36, 43).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(120, 36).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 43).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(72, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(76, 16).addBox(2F, 0F, -3F, 1, 9, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(82, 0).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(104, 28).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(62, 43).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(96, 36).addBox(-2F, 8F, -1F, 2, 2, 3)
                .texOffs(106, 36).addBox(-4F, 7F, -2F, 6, 4, 1)
                .texOffs(56, 0).addBox(-2F, 8F, -14F, 1, 2, 12)
                .texOffs(82, 43).addBox(-2F, 9F, -15F, 1, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(98, 0).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 36).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(72, 43).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(42, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 36).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(52, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 36).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition spearman() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(58, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(74, 71).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(64, 44).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(0, 77).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(34, 29).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(0, 71).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(16, 44).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(36, 44).addBox(3F, -6F, -5F, 2, 4, 8), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(96, 44).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 56).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(80, 71).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(58, 71).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(66, 71).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(56, 44).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(60, 44).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(0, 29).addBox(-5F, 0F, -3.5F, 10, 8, 7)
                .texOffs(24, 71).addBox(-1F, 1F, -4F, 2, 5, 1)
                .texOffs(96, 64).addBox(-4F, 8F, -3F, 8, 1, 6)
                .texOffs(22, 77).addBox(-5F, 0F, -4F, 10, 1, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(74, 29).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 56).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(104, 56).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(106, 71).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(0, 0).addBox(-2F, 8F, -18F, 1, 1, 28)
                .texOffs(42, 71).addBox(-3F, 7F, -20F, 3, 3, 2)
                .texOffs(30, 71).addBox(-2F, 8F, -25F, 1, 1, 5)
                .texOffs(52, 71).addBox(-2F, 7F, -17F, 1, 3, 2), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(90, 29).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 56).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 64).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(116, 71).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(106, 29).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(86, 71).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 64).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 56).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 64).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 44).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(96, 71).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 64).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 56).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 64).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition archer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(34, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(86, 49).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(78, 17).addBox(-5F, -9F, -4F, 10, 2, 9)
                .texOffs(0, 30).addBox(-5F, -7F, 2F, 10, 8, 3)
                .texOffs(104, 0).addBox(-5F, -7F, -4F, 1, 7, 6)
                .texOffs(0, 17).addBox(4F, -7F, -4F, 1, 7, 6), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(34, 30).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(58, 30).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(92, 49).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(64, 49).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(72, 49).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(26, 30).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(30, 30).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(90, 0).addBox(0F, -3F, 2F, 4, 11, 3)
                .texOffs(80, 49).addBox(1F, -6F, 3F, 2, 3, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(14, 17).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(86, 30).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(50, 41).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(118, 49).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(30, 17).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(106, 30).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(66, 41).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(0, 56).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(36, 41).addBox(0F, 9F, -3F, 1, 2, 6)
                .texOffs(40, 49).addBox(0F, 8F, -8F, 1, 1, 5)
                .texOffs(52, 49).addBox(0F, 8F, 3F, 1, 1, 5)
                .texOffs(10, 56).addBox(0F, 7F, -9F, 1, 1, 1)
                .texOffs(14, 56).addBox(0F, 7F, 8F, 1, 1, 1)
                .texOffs(0, 0).addBox(0F, 6F, -8F, 1, 1, 16), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(46, 17).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(98, 49).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(82, 41).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(102, 41).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(62, 17).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(108, 49).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(0, 49).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(18, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(20, 49).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition crossbow() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(50, 43).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(48, 16).addBox(-5F, -9F, -5F, 10, 2, 10)
                .texOffs(22, 43).addBox(-4F, -8F, -8F, 8, 1, 3), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(100, 16).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(56, 43).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(6, 43).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(14, 43).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(88, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(92, 16).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(90, 0).addBox(0F, -3F, 2F, 4, 11, 3)
                .texOffs(44, 43).addBox(1F, -6F, 3F, 2, 3, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 8, 7)
                .texOffs(0, 43).addBox(-1F, 1F, -4F, 2, 5, 1)
                .texOffs(96, 36).addBox(-4F, 8F, -3F, 8, 1, 6)
                .texOffs(0, 49).addBox(-5F, 0F, -4F, 10, 1, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(112, 0).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(104, 28).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(108, 43).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(104, 0).addBox(-2F, 6F, -3F, 2, 11, 2)
                .texOffs(82, 43).addBox(-7F, 14F, -3F, 12, 2, 1)
                .texOffs(22, 49).addBox(-7F, 12F, -3F, 12, 1, 1)
                .texOffs(96, 16).addBox(-1F, 12F, -4F, 1, 8, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 36).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(118, 43).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(62, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 36).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(72, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 36).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition shield() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(122, 58).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(28, 29).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(62, 65).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 16).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(38, 58).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(104, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(0, 29).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(62, 58).addBox(-6F, -6F, -2F, 1, 3, 3)
                .texOffs(70, 58).addBox(5F, -6F, -2F, 1, 3, 3)
                .texOffs(78, 58).addBox(4F, -4F, -6F, 1, 1, 4)
                .texOffs(20, 58).addBox(-4F, -7F, -6.5F, 8, 6, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(16, 41).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(40, 41).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(0, 65).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(106, 58).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(114, 58).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(20, 29).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(24, 29).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(88, 58).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(94, 58).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(100, 58).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(26, 65).addBox(-4F, 1F, -4.5F, 3, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(68, 41).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(26, 50).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(42, 65).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(60, 29).addBox(-4F, -3F, -3F, 6, 3, 6)
                .texOffs(108, 29).addBox(-5F, -1F, -3F, 2, 3, 6)
                .texOffs(90, 0).addBox(-2F, 8F, -10F, 1, 2, 12)
                .texOffs(34, 65).addBox(-3F, 8F, -2F, 3, 2, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(56, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(88, 41).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(42, 50).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(52, 65).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(84, 29).addBox(-2F, -3F, -3F, 6, 3, 6)
                .texOffs(0, 41).addBox(3F, -1F, -3F, 2, 3, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(72, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(6, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(58, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(108, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(78, 50).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(18, 50).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(88, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(16, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(98, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 58).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition rifle() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(90, 56).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(52, 29).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(28, 62).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 16).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(96, 49).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(0, 29).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(20, 29).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(120, 49).addBox(-6F, -6F, -2F, 1, 3, 3)
                .texOffs(0, 56).addBox(5F, -6F, -2F, 1, 3, 3)
                .texOffs(22, 56).addBox(4F, -4F, -6F, 1, 1, 4), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(84, 29).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 41).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(96, 56).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(74, 56).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(82, 56).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(44, 29).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(48, 29).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(32, 56).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(38, 56).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(44, 56).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(0, 62).addBox(-4F, 1F, -4.5F, 3, 2, 1)
                .texOffs(40, 16).addBox(-4F, 1F, 2F, 8, 9, 4)
                .texOffs(8, 56).addBox(-3F, 4F, 6F, 6, 5, 1)
                .texOffs(50, 56).addBox(-4F, 0F, 2F, 8, 1, 4)
                .texOffs(40, 29).addBox(3F, -9F, 4F, 1, 10, 1)
                .texOffs(50, 62).addBox(3F, -10F, 4F, 1, 1, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(64, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 41).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(112, 41).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(8, 62).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(80, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 41).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 49).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(18, 62).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(96, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(102, 56).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 49).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 49).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(104, 41).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(112, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(112, 56).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 49).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 49).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition shotgun() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(0, 65).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(28, 29).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(78, 65).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 16).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(20, 58).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(104, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(0, 29).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(44, 58).addBox(-6F, -6F, -2F, 1, 3, 3)
                .texOffs(52, 58).addBox(5F, -6F, -2F, 1, 3, 3)
                .texOffs(60, 58).addBox(4F, -4F, -6F, 1, 1, 4)
                .texOffs(32, 65).addBox(-4F, -6F, -6F, 8, 2, 1)
                .texOffs(70, 58).addBox(-3F, -3F, -6F, 6, 3, 2)
                .texOffs(120, 58).addBox(-1F, -2F, -8F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(16, 41).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(40, 41).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(6, 65).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(104, 58).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(112, 58).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(20, 29).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(24, 29).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(86, 58).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(92, 58).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(98, 58).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(50, 65).addBox(-4F, 1F, -4.5F, 3, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(68, 41).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(26, 50).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(58, 65).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(60, 29).addBox(-4F, -3F, -3F, 6, 3, 6)
                .texOffs(108, 29).addBox(-5F, -1F, -3F, 2, 3, 6), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(56, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(88, 41).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(42, 50).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(68, 65).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(84, 29).addBox(-2F, -3F, -3F, 6, 3, 6)
                .texOffs(0, 41).addBox(3F, -1F, -3F, 2, 3, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(72, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(12, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(58, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(108, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(78, 50).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(18, 50).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(88, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(22, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(98, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 58).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition sniper() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(8, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(8, 55).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(64, 18).addBox(-5F, -9F, -4F, 10, 2, 9)
                .texOffs(102, 18).addBox(-5F, -7F, 2F, 10, 8, 3)
                .texOffs(96, 0).addBox(-5F, -7F, -4F, 1, 7, 6)
                .texOffs(110, 0).addBox(4F, -7F, -4F, 1, 7, 6)
                .texOffs(40, 55).addBox(-4F, -6F, -6F, 8, 2, 1)
                .texOffs(60, 48).addBox(-5F, -10F, -4F, 2, 2, 4)
                .texOffs(72, 48).addBox(-3F, -10F, -1F, 2, 2, 4)
                .texOffs(84, 48).addBox(-1F, -10F, -4F, 2, 2, 4)
                .texOffs(96, 48).addBox(1F, -10F, -1F, 2, 2, 4)
                .texOffs(108, 48).addBox(3F, -10F, -4F, 2, 2, 4), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(40, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(8, 30).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(32, 30).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(14, 55).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(120, 48).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 55).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 30).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(4, 30).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(80, 0).addBox(-5F, -1F, 3F, 2, 12, 2)
                .texOffs(64, 0).addBox(-3F, -1F, 3F, 2, 14, 2)
                .texOffs(0, 0).addBox(-1F, -1F, 3F, 2, 16, 2)
                .texOffs(88, 0).addBox(1F, -1F, 3F, 2, 12, 2)
                .texOffs(72, 0).addBox(3F, -1F, 3F, 2, 14, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(60, 30).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(62, 40).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(58, 55).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(18, 40).addBox(-4F, -3F, -3F, 5, 2, 6), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 18).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(80, 30).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(78, 40).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(68, 55).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(40, 40).addBox(-1F, -3F, -3F, 5, 2, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(32, 18).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(20, 55).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(94, 40).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(100, 30).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 48).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(48, 18).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(30, 55).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(20, 48).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 40).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(40, 48).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition grenadier() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(122, 56).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(56, 29).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(54, 62).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 16).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(96, 49).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(104, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(0, 29).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(120, 49).addBox(-6F, -6F, -2F, 1, 3, 3)
                .texOffs(0, 56).addBox(5F, -6F, -2F, 1, 3, 3)
                .texOffs(8, 56).addBox(4F, -4F, -6F, 1, 1, 4), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(88, 29).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 41).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(0, 62).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(88, 56).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(96, 56).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(48, 29).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(52, 29).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(18, 56).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(24, 56).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(30, 56).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(26, 62).addBox(-4F, 1F, -4.5F, 3, 2, 1)
                .texOffs(20, 29).addBox(-5F, 1F, 2F, 10, 7, 4)
                .texOffs(104, 56).addBox(-4F, 4F, 6F, 8, 3, 1)
                .texOffs(36, 56).addBox(-5F, 0F, 2F, 10, 1, 4)
                .texOffs(64, 56).addBox(-4F, 0F, -5F, 2, 3, 2)
                .texOffs(72, 56).addBox(-1F, 0F, -5F, 2, 3, 2)
                .texOffs(80, 56).addBox(2F, 0F, -5F, 2, 3, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 41).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(112, 41).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(34, 62).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(56, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 41).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 49).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(44, 62).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(72, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(6, 62).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 49).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 49).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(104, 41).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(88, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(16, 62).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 49).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 49).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition flamer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(112, 45).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(0, 28).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(40, 52).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(88, 0).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(20, 45).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(64, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(84, 16).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(44, 45).addBox(-3F, -3F, -6F, 6, 3, 2)
                .texOffs(88, 45).addBox(-1F, -2F, -8F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(32, 28).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(56, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(118, 45).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(72, 45).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(80, 45).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(116, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(120, 16).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, 3F, 4, 10, 4)
                .texOffs(72, 0).addBox(1F, 0F, 3F, 4, 10, 4)
                .texOffs(96, 45).addBox(-4F, -2F, 4F, 2, 2, 2)
                .texOffs(104, 45).addBox(2F, -2F, 4F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(84, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(36, 37).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(20, 52).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(104, 16).addBox(-2F, 7F, -2F, 3, 9, 3)
                .texOffs(60, 45).addBox(-2F, 16F, -2F, 3, 2, 3), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(104, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(52, 37).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(30, 52).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(0, 52).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(68, 37).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 37).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(88, 37).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(48, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(10, 52).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(108, 37).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(18, 37).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 45).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition medic() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(30, 43).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(16, 16).addBox(-5F, -9F, -5F, 10, 2, 10)
                .texOffs(0, 43).addBox(-4F, -8F, -8F, 8, 1, 3)
                .texOffs(22, 43).addBox(-1F, -11F, -1F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(64, 16).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(88, 16).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(36, 43).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(104, 36).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(112, 36).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(56, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(60, 16).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-4F, 1F, 2F, 8, 9, 4)
                .texOffs(66, 36).addBox(-3F, 4F, 6F, 6, 5, 1)
                .texOffs(80, 36).addBox(-4F, 0F, 2F, 8, 1, 4)
                .texOffs(60, 36).addBox(-1F, 2F, -3.5F, 2, 6, 1)
                .texOffs(62, 43).addBox(-3F, 4F, -3.6F, 6, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(80, 0).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(0, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(76, 28).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(76, 43).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(96, 0).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(20, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(92, 28).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(86, 43).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(112, 0).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(42, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(108, 28).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(40, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 36).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(52, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(20, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(58, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(40, 36).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition tesla() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(108, 45).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(0, 28).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(58, 52).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(88, 0).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(40, 45).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(64, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(84, 16).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(20, 52).addBox(-4F, -6F, -6F, 8, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(32, 28).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(56, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(114, 45).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(76, 45).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(84, 45).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(116, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(120, 16).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, 3F, 4, 10, 4)
                .texOffs(72, 0).addBox(1F, 0F, 3F, 4, 10, 4)
                .texOffs(92, 45).addBox(-4F, -2F, 4F, 2, 2, 2)
                .texOffs(100, 45).addBox(2F, -2F, 4F, 2, 2, 2)
                .texOffs(36, 37).addBox(-1F, -6F, 4F, 2, 6, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(84, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(44, 37).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(38, 52).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(104, 16).addBox(-2F, 7F, -2F, 3, 9, 3)
                .texOffs(64, 45).addBox(-2F, 16F, -2F, 3, 2, 3), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(104, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(60, 37).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(48, 52).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(0, 52).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(76, 37).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 37).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(96, 37).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(48, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(10, 52).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(0, 45).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(18, 37).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(20, 45).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition colossus() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(36, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(8, 76).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(0, 43).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(60, 76).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 18).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(84, 69).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(32, 31).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(52, 31).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(72, 31).addBox(-1F, -12F, -4F, 2, 3, 8), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(68, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(22, 52).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(46, 52).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(14, 76).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(114, 69).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 76).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(92, 31).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(96, 31).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(92, 0).addBox(-5F, 0F, -3.5F, 10, 8, 7)
                .texOffs(108, 69).addBox(-1F, 1F, -4F, 2, 5, 1)
                .texOffs(20, 69).addBox(-4F, 8F, -3F, 8, 1, 6)
                .texOffs(82, 76).addBox(-5F, 0F, -4F, 10, 1, 1)
                .texOffs(0, 0).addBox(-6F, 1F, 2F, 12, 12, 6)
                .texOffs(0, 52).addBox(-5F, 4F, 8F, 10, 8, 1)
                .texOffs(48, 69).addBox(-6F, 0F, 2F, 12, 1, 6), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(88, 18).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(74, 52).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(36, 61).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(40, 76).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(32, 43).addBox(-4F, -3F, -3F, 6, 3, 6)
                .texOffs(80, 43).addBox(-5F, -1F, -3F, 2, 3, 6)
                .texOffs(40, 18).addBox(-4F, 5F, -3F, 6, 7, 6), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(104, 18).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(94, 52).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(52, 61).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(50, 76).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(56, 43).addBox(-2F, -3F, -3F, 6, 3, 6)
                .texOffs(96, 43).addBox(3F, -1F, -3F, 2, 3, 6)
                .texOffs(64, 18).addBox(-2F, 5F, -3F, 6, 7, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 31).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(20, 76).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(68, 61).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 61).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(88, 61).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(16, 31).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(30, 76).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(108, 61).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(18, 61).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 69).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition scout() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(34, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(98, 47).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(64, 17).addBox(-5F, -9F, -4F, 10, 2, 9)
                .texOffs(102, 17).addBox(-5F, -7F, 2F, 10, 8, 3)
                .texOffs(90, 0).addBox(-5F, -7F, -4F, 1, 7, 6)
                .texOffs(104, 0).addBox(4F, -7F, -4F, 1, 7, 6), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(26, 29).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(50, 29).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(104, 47).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(64, 47).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(72, 47).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 29).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(4, 29).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(8, 29).addBox(-3F, 1F, 2F, 6, 6, 3)
                .texOffs(10, 54).addBox(-2F, 4F, 5F, 4, 2, 1)
                .texOffs(80, 47).addBox(-3F, 0F, 2F, 6, 1, 3), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 17).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(78, 29).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(50, 39).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(20, 54).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 17).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(98, 29).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(66, 39).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(30, 54).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(36, 39).addBox(0F, 9F, -3F, 1, 2, 6)
                .texOffs(40, 47).addBox(0F, 8F, -8F, 1, 1, 5)
                .texOffs(52, 47).addBox(0F, 8F, 3F, 1, 1, 5)
                .texOffs(40, 54).addBox(0F, 7F, -9F, 1, 1, 1)
                .texOffs(44, 54).addBox(0F, 7F, 8F, 1, 1, 1)
                .texOffs(0, 0).addBox(0F, 6F, -8F, 1, 1, 16), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(32, 17).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(110, 47).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(82, 39).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 39).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(102, 39).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(48, 17).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(0, 54).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(0, 47).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(18, 39).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(20, 47).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition ranger() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(34, 60).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(0, 18).addBox(-7F, -8F, -7F, 14, 1, 14)
                .texOffs(16, 33).addBox(-4F, -12F, -4F, 8, 4, 8)
                .texOffs(48, 33).addBox(-5F, -9F, -5F, 10, 1, 10), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(96, 33).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 45).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(40, 60).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(12, 60).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(20, 60).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(88, 33).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(92, 33).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 18).addBox(0F, -3F, 2F, 4, 11, 3)
                .texOffs(28, 60).addBox(1F, -6F, 3F, 2, 3, 1)
                .texOffs(0, 0).addBox(-5F, 0F, 3F, 10, 17, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(70, 18).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 45).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 53).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(66, 60).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(86, 18).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 45).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(16, 53).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(76, 60).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(104, 45).addBox(0F, 9F, -3F, 1, 2, 6)
                .texOffs(112, 53).addBox(0F, 8F, -8F, 1, 1, 5)
                .texOffs(0, 60).addBox(0F, 8F, 3F, 1, 1, 5)
                .texOffs(86, 60).addBox(0F, 7F, -9F, 1, 1, 1)
                .texOffs(90, 60).addBox(0F, 7F, 8F, 1, 1, 1)
                .texOffs(22, 0).addBox(0F, 6F, -8F, 1, 1, 16), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(102, 18).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(46, 60).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(32, 53).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 45).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(52, 53).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 33).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(56, 60).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(72, 53).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 45).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(92, 53).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition berserker() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(0, 52).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(48, 16).addBox(-5F, -10F, -3F, 10, 3, 8)
                .texOffs(104, 37).addBox(-4F, -2F, -6F, 8, 6, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(80, 28).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 37).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(6, 52).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(112, 45).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(120, 45).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(84, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(88, 16).addBox(2F, 0F, -3F, 1, 9, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(112, 0).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 37).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 45).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(44, 52).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(0, 28).addBox(-4F, -3F, -3F, 6, 3, 6)
                .texOffs(48, 28).addBox(-5F, -1F, -3F, 2, 3, 6)
                .texOffs(56, 0).addBox(-2F, 8F, -10F, 1, 1, 13)
                .texOffs(92, 16).addBox(-2F, 3F, -11F, 1, 6, 4)
                .texOffs(32, 52).addBox(-2F, 2F, -10F, 1, 1, 2), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 37).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(16, 45).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(54, 52).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(24, 28).addBox(-2F, -3F, -3F, 6, 3, 6)
                .texOffs(64, 28).addBox(3F, -1F, -3F, 2, 3, 6)
                .texOffs(84, 0).addBox(0F, 8F, -10F, 1, 1, 13)
                .texOffs(102, 16).addBox(0F, 3F, -11F, 1, 6, 4)
                .texOffs(38, 52).addBox(0F, 2F, -10F, 1, 1, 2), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(12, 52).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(32, 45).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 37).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(52, 45).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(22, 52).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(72, 45).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 37).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(92, 45).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition halberdier() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(50, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(64, 76).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(94, 40).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(0, 83).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(34, 25).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(14, 76).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(16, 40).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(36, 40).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(56, 40).addBox(-1F, -12F, -4F, 2, 3, 8), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(82, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(80, 52).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 61).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(70, 76).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(44, 76).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(52, 76).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(76, 40).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(80, 40).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(0, 25).addBox(-5F, 0F, -3.5F, 10, 8, 7)
                .texOffs(38, 76).addBox(-1F, 1F, -4F, 2, 5, 1)
                .texOffs(96, 69).addBox(-4F, 8F, -3F, 8, 1, 6)
                .texOffs(22, 83).addBox(-5F, 0F, -4F, 10, 1, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(74, 25).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 61).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(104, 61).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(102, 76).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(0, 52).addBox(-4F, -3F, -3F, 6, 3, 6)
                .texOffs(48, 52).addBox(-5F, -1F, -3F, 2, 3, 6)
                .texOffs(0, 0).addBox(-2F, 8F, -21F, 1, 1, 24)
                .texOffs(84, 40).addBox(-2F, 3F, -22F, 1, 6, 4)
                .texOffs(96, 76).addBox(-2F, 2F, -21F, 1, 1, 2)
                .texOffs(0, 76).addBox(-2F, 8F, -27F, 1, 1, 6)
                .texOffs(60, 76).addBox(-2F, 9F, -21F, 1, 3, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(90, 25).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 61).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 69).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(112, 76).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(24, 52).addBox(-2F, -3F, -3F, 6, 3, 6)
                .texOffs(64, 52).addBox(3F, -1F, -3F, 2, 3, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(106, 25).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(76, 76).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 69).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 61).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 69).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 40).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(86, 76).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 69).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 61).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 69).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition drummer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(86, 47).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(56, 0).addBox(-7F, -8F, -7F, 14, 1, 14)
                .texOffs(48, 16).addBox(-4F, -12F, -4F, 8, 4, 8)
                .texOffs(80, 16).addBox(-5F, -9F, -5F, 10, 1, 10), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(38, 28).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(62, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(92, 47).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(70, 47).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(78, 47).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(30, 28).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(34, 28).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(0, 28).addBox(-5F, 6F, -8F, 10, 6, 5)
                .texOffs(40, 47).addBox(-5F, 5F, -8F, 10, 1, 5), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(112, 0).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(90, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(56, 39).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(118, 47).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(0, 39).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(72, 39).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(0, 54).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(98, 47).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(88, 39).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(20, 39).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(108, 39).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(108, 47).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(0, 47).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(38, 39).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(20, 47).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition rocket() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(50, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(78, 65).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(48, 38).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(20, 71).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 25).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(0, 65).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(0, 38).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(20, 38).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(110, 65).addBox(-4F, -6F, -6F, 8, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(82, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(80, 38).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 50).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(84, 65).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(62, 65).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(70, 65).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(40, 38).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(44, 38).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(40, 25).addBox(-4F, 1F, 2F, 8, 9, 4)
                .texOffs(24, 65).addBox(-3F, 4F, 6F, 6, 5, 1)
                .texOffs(38, 65).addBox(-4F, 0F, 2F, 8, 1, 4)
                .texOffs(0, 0).addBox(-10F, -5F, -10F, 5, 5, 20)
                .texOffs(104, 50).addBox(-10F, -5F, -13F, 5, 5, 3), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(64, 25).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 50).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 58).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(0, 71).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(80, 25).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 50).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(16, 58).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(10, 71).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(96, 25).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(90, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(32, 58).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(52, 58).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(112, 25).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(100, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(72, 58).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(92, 58).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition mortar() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(8, 61).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(32, 36).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(60, 61).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(80, 0).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(96, 54).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(64, 24).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(84, 24).addBox(3F, -6F, -5F, 2, 4, 8), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(64, 36).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(88, 36).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(14, 61).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(120, 54).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 61).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(104, 24).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(108, 24).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(0, 0).addBox(-3F, -8F, 2F, 6, 18, 6)
                .texOffs(0, 36).addBox(-4F, -10F, 1F, 8, 2, 8)
                .texOffs(76, 46).addBox(-6F, 10F, 3F, 12, 2, 6), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(0, 46).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(112, 46).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(40, 61).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 24).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(20, 46).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 54).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(50, 61).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(32, 24).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(20, 61).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 54).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(40, 46).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 54).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(48, 24).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(30, 61).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 54).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(58, 46).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 54).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition cryo() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(112, 45).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(0, 28).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(40, 52).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(88, 0).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(20, 45).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(64, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(84, 16).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(44, 45).addBox(-3F, -3F, -6F, 6, 3, 2)
                .texOffs(88, 45).addBox(-1F, -2F, -8F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(32, 28).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(56, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(118, 45).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(72, 45).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(80, 45).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(116, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(120, 16).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, 3F, 4, 10, 4)
                .texOffs(72, 0).addBox(1F, 0F, 3F, 4, 10, 4)
                .texOffs(96, 45).addBox(-4F, -2F, 4F, 2, 2, 2)
                .texOffs(104, 45).addBox(2F, -2F, 4F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(84, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(36, 37).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(20, 52).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(104, 16).addBox(-2F, 7F, -2F, 3, 9, 3)
                .texOffs(60, 45).addBox(-2F, 16F, -2F, 3, 2, 3), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(104, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(52, 37).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(30, 52).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(0, 52).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(68, 37).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 37).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(88, 37).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(48, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(10, 52).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(108, 37).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(18, 37).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 45).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition acid() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(88, 47).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(76, 16).addBox(-5F, -9F, -4F, 10, 2, 9)
                .texOffs(0, 28).addBox(-5F, -7F, 2F, 10, 8, 3)
                .texOffs(88, 0).addBox(-5F, -7F, -4F, 1, 7, 6)
                .texOffs(102, 0).addBox(4F, -7F, -4F, 1, 7, 6)
                .texOffs(20, 47).addBox(-3F, -3F, -6F, 6, 3, 2)
                .texOffs(64, 47).addBox(-1F, -2F, -8F, 2, 2, 2)
                .texOffs(0, 54).addBox(-4F, -6F, -6F, 8, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(34, 28).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(58, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(94, 47).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(48, 47).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(56, 47).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(26, 28).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(30, 28).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, 3F, 4, 10, 4)
                .texOffs(72, 0).addBox(1F, 0F, 3F, 4, 10, 4)
                .texOffs(72, 47).addBox(-4F, -2F, 4F, 2, 2, 2)
                .texOffs(80, 47).addBox(2F, -2F, 4F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(86, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(36, 39).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(18, 54).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(64, 16).addBox(-2F, 7F, -2F, 3, 9, 3)
                .texOffs(36, 47).addBox(-2F, 16F, -2F, 3, 2, 3), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(106, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(52, 39).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(28, 54).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(100, 47).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(68, 39).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 39).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(88, 39).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(48, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(110, 47).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(108, 39).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(18, 39).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 47).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition gauss() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(16, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(102, 57).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(8, 32).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(48, 64).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(72, 0).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(24, 57).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(88, 19).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(108, 19).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(10, 64).addBox(-4F, -6F, -6F, 8, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(48, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(40, 32).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(64, 32).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(108, 57).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(86, 57).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(94, 57).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 32).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(4, 32).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(0, 19).addBox(-4F, 1F, 2F, 8, 9, 4)
                .texOffs(48, 57).addBox(-3F, 4F, 6F, 6, 5, 1)
                .texOffs(62, 57).addBox(-4F, 0F, 2F, 8, 1, 4), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(24, 19).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(92, 32).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(80, 42).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(28, 64).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(0, 0).addBox(-2F, 5F, -2F, 4, 15, 4)
                .texOffs(56, 42).addBox(-3F, 20F, -3F, 6, 2, 6)
                .texOffs(80, 50).addBox(-3F, 9F, -3F, 6, 1, 6)
                .texOffs(104, 50).addBox(-3F, 13F, -3F, 6, 1, 6)
                .texOffs(0, 57).addBox(-3F, 17F, -3F, 6, 1, 6), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(40, 19).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(0, 42).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(96, 42).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(38, 64).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(56, 19).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(114, 57).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(0, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(20, 42).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(20, 50).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(72, 19).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(0, 64).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(40, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(38, 42).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(60, 50).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition marshal() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(30, 43).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(32, 16).addBox(-5F, -9F, -5F, 10, 2, 10)
                .texOffs(8, 43).addBox(-4F, -8F, -8F, 8, 1, 3), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(80, 16).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(36, 43).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(114, 36).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 43).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(72, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(76, 16).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(96, 36).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(102, 36).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(108, 36).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(62, 43).addBox(-4F, 1F, -4.5F, 3, 2, 1)
                .texOffs(70, 43).addBox(-3F, 1F, -5F, 2, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(112, 28).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(76, 43).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(106, 0).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 36).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(86, 43).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(42, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 36).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(104, 28).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(52, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 36).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition assault() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(82, 65).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(48, 29).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(34, 70).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 16).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(40, 58).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(0, 29).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(20, 29).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(64, 58).addBox(-6F, -6F, -2F, 1, 3, 3)
                .texOffs(72, 58).addBox(5F, -6F, -2F, 1, 3, 3)
                .texOffs(94, 58).addBox(4F, -4F, -6F, 1, 1, 4)
                .texOffs(114, 65).addBox(-1F, -10F, -6F, 2, 2, 1)
                .texOffs(104, 58).addBox(-3F, -11F, -7F, 2, 2, 3)
                .texOffs(114, 58).addBox(1F, -11F, -7F, 2, 2, 3)
                .texOffs(120, 65).addBox(-3F, -11F, -8F, 2, 2, 1)
                .texOffs(0, 70).addBox(1F, -11F, -8F, 2, 2, 1)
                .texOffs(0, 65).addBox(-3F, -3F, -6F, 6, 3, 2)
                .texOffs(74, 65).addBox(-1F, -2F, -8F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(32, 41).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(56, 41).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(88, 65).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(58, 65).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(66, 65).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(40, 29).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(44, 29).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(16, 65).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(22, 65).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(28, 65).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(6, 70).addBox(-4F, 1F, -4.5F, 3, 2, 1)
                .texOffs(40, 16).addBox(-4F, 1F, 2F, 8, 9, 4)
                .texOffs(80, 58).addBox(-3F, 4F, 6F, 6, 5, 1)
                .texOffs(34, 65).addBox(-4F, 0F, 2F, 8, 1, 4), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(64, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(84, 41).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(44, 50).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(14, 70).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(80, 29).addBox(-4F, -3F, -3F, 6, 3, 6)
                .texOffs(0, 41).addBox(-5F, -1F, -3F, 2, 3, 6), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(80, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(104, 41).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(60, 50).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(24, 70).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(104, 29).addBox(-2F, -3F, -3F, 6, 3, 6)
                .texOffs(16, 41).addBox(3F, -1F, -3F, 2, 3, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(96, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(94, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(76, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(96, 50).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(36, 50).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(112, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(104, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(0, 58).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(18, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(20, 58).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition gunner() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(68, 65).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(28, 29).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(0, 70).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 16).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(40, 58).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(104, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(0, 29).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(64, 58).addBox(-6F, -6F, -2F, 1, 3, 3)
                .texOffs(72, 58).addBox(5F, -6F, -2F, 1, 3, 3)
                .texOffs(110, 58).addBox(4F, -4F, -6F, 1, 1, 4), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(16, 41).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(40, 41).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(74, 65).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(12, 65).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(20, 65).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(20, 29).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(24, 29).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(120, 58).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(0, 65).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(6, 65).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(100, 65).addBox(-4F, 1F, -4.5F, 3, 2, 1)
                .texOffs(28, 65).addBox(-5F, 0F, -4.5F, 1, 3, 1)
                .texOffs(32, 65).addBox(-4F, 1F, -4.5F, 1, 3, 1)
                .texOffs(36, 65).addBox(-3F, 1F, -4.5F, 1, 3, 1)
                .texOffs(40, 65).addBox(-2F, 2F, -4.5F, 1, 3, 1)
                .texOffs(44, 65).addBox(-1F, 2F, -4.5F, 1, 3, 1)
                .texOffs(48, 65).addBox(0F, 3F, -4.5F, 1, 3, 1)
                .texOffs(52, 65).addBox(1F, 3F, -4.5F, 1, 3, 1)
                .texOffs(56, 65).addBox(2F, 4F, -4.5F, 1, 3, 1)
                .texOffs(60, 65).addBox(3F, 4F, -4.5F, 1, 3, 1)
                .texOffs(64, 65).addBox(4F, 5F, -4.5F, 1, 3, 1)
                .texOffs(90, 0).addBox(-5F, 1F, 2F, 10, 11, 5)
                .texOffs(26, 50).addBox(-4F, 4F, 7F, 8, 7, 1)
                .texOffs(80, 58).addBox(-5F, 0F, 2F, 10, 1, 5), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(68, 41).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(44, 50).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(108, 65).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(60, 29).addBox(-4F, -3F, -3F, 6, 3, 6)
                .texOffs(108, 29).addBox(-5F, -1F, -3F, 2, 3, 6), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(56, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(88, 41).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(60, 50).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(118, 65).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(84, 29).addBox(-2F, -3F, -3F, 6, 3, 6)
                .texOffs(0, 41).addBox(3F, -1F, -3F, 2, 3, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(72, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(80, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(76, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(108, 41).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(96, 50).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(18, 50).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(88, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(90, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(0, 58).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(0, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(20, 58).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition carabinero() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(50, 65).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(50, 29).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(0, 70).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(0, 16).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(60, 58).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(104, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(0, 29).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(84, 58).addBox(-6F, -6F, -2F, 1, 3, 3)
                .texOffs(92, 58).addBox(5F, -6F, -2F, 1, 3, 3)
                .texOffs(100, 58).addBox(4F, -4F, -6F, 1, 1, 4)
                .texOffs(22, 70).addBox(-1F, -11F, -5F, 2, 1, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(56, 41).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(80, 41).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(56, 65).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(34, 65).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(42, 65).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(42, 29).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(46, 29).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(110, 58).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(116, 58).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(122, 58).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(82, 65).addBox(-4F, 1F, -4.5F, 3, 2, 1)
                .texOffs(20, 29).addBox(-4F, 1F, 2F, 7, 8, 4)
                .texOffs(0, 65).addBox(-3F, 4F, 6F, 5, 4, 1)
                .texOffs(12, 65).addBox(-4F, 0F, 2F, 7, 1, 4)
                .texOffs(90, 65).addBox(-3F, 1F, -5F, 2, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(108, 41).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(64, 50).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(96, 65).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(82, 29).addBox(-4F, -3F, -3F, 6, 3, 6)
                .texOffs(24, 41).addBox(-5F, -1F, -3F, 2, 3, 6), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(56, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(0, 50).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(80, 50).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(106, 65).addBox(-1F, 9F, -3F, 4, 1, 1)
                .texOffs(0, 41).addBox(-2F, -3F, -3F, 6, 3, 6)
                .texOffs(40, 41).addBox(3F, -1F, -3F, 2, 3, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(72, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(62, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(96, 50).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(20, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 58).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(56, 50).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(88, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(72, 65).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(20, 58).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(38, 50).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(40, 58).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static LayerDefinition cazador() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(44, 58).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(0, 16).addBox(-7F, -8F, -7F, 14, 1, 14)
                .texOffs(16, 31).addBox(-4F, -12F, -4F, 8, 4, 8)
                .texOffs(48, 31).addBox(-5F, -9F, -5F, 10, 1, 10)
                .texOffs(76, 58).addBox(-4F, -6F, -6F, 8, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(96, 31).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 43).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(50, 58).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(22, 58).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(30, 58).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(88, 31).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(92, 31).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(108, 51).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(114, 51).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(120, 51).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(94, 58).addBox(-4F, 1F, -4.5F, 3, 2, 1)
                .texOffs(56, 16).addBox(-4F, 1F, 2F, 7, 9, 4)
                .texOffs(96, 51).addBox(-3F, 4F, 6F, 5, 5, 1)
                .texOffs(0, 58).addBox(-4F, 0F, 2F, 7, 1, 4)
                .texOffs(38, 58).addBox(2F, 1F, -5F, 2, 3, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(78, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 43).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(112, 43).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(102, 58).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(94, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 43).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 51).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(112, 58).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(110, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(56, 58).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 51).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 43).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 51).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(104, 43).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 31).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(66, 58).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 51).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 43).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 51).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition driver() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(30, 43).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(32, 16).addBox(-5F, -9F, -5F, 10, 2, 10)
                .texOffs(8, 43).addBox(-4F, -8F, -8F, 8, 1, 3)
                .texOffs(62, 43).addBox(-4F, -6F, -6F, 8, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(80, 16).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(0, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(36, 43).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(114, 36).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(0, 43).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(72, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(76, 16).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 0F, -3.5F, 10, 9, 7)
                .texOffs(96, 36).addBox(-4F, 4F, -4.5F, 2, 4, 1)
                .texOffs(102, 36).addBox(-1F, 4F, -4.5F, 2, 4, 1)
                .texOffs(108, 36).addBox(2F, 4F, -4.5F, 2, 4, 1)
                .texOffs(80, 43).addBox(-4F, 1F, -4.5F, 3, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(28, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(112, 28).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(88, 43).addBox(-3F, 9F, -3F, 4, 1, 1), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(106, 0).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(48, 28).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(0, 36).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(98, 43).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(42, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(16, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(68, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(36, 36).addBox(-2F, 11F, -4F, 4, 1, 6)
                .texOffs(104, 28).addBox(-3F, 1F, -1F, 1, 5, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(52, 43).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(56, 36).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(86, 28).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(76, 36).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition engineer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -8F, -4F, 8, 8, 8)
                .texOffs(46, 53).addBox(-1F, -4F, -5F, 2, 2, 1)
                .texOffs(22, 28).addBox(-4F, -10F, -4F, 8, 1, 8)
                .texOffs(0, 59).addBox(-5F, -6F, -5F, 10, 1, 1)
                .texOffs(86, 0).addBox(-5F, -9F, -5F, 10, 3, 10)
                .texOffs(94, 46).addBox(-5F, -6F, 3F, 10, 4, 2)
                .texOffs(64, 16).addBox(-5F, -6F, -5F, 2, 4, 8)
                .texOffs(84, 16).addBox(3F, -6F, -5F, 2, 4, 8)
                .texOffs(78, 53).addBox(-4F, -6F, -6F, 8, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4F, 0F, -2F, 8, 12, 4)
                .texOffs(54, 28).addBox(-3F, -1F, -3F, 6, 2, 6)
                .texOffs(78, 28).addBox(-4F, 9F, -3F, 8, 2, 6)
                .texOffs(52, 53).addBox(-1F, 9F, -4F, 2, 2, 1)
                .texOffs(30, 53).addBox(-4F, 11F, -3F, 3, 3, 1)
                .texOffs(38, 53).addBox(1F, 11F, -3F, 3, 3, 1)
                .texOffs(104, 16).addBox(-3F, 0F, -3F, 1, 9, 1)
                .texOffs(108, 16).addBox(2F, 0F, -3F, 1, 9, 1)
                .texOffs(56, 0).addBox(-5F, 1F, 2F, 10, 10, 5)
                .texOffs(60, 46).addBox(-4F, 4F, 7F, 8, 6, 1)
                .texOffs(0, 53).addBox(-5F, 0F, 2F, 10, 1, 5)
                .texOffs(56, 38).addBox(3F, -6F, 4F, 1, 7, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-3F, -2F, -2F, 4, 8, 4)
                .texOffs(106, 28).addBox(-3F, 5F, -3F, 4, 2, 6)
                .texOffs(60, 38).addBox(-3F, 7F, -2F, 4, 3, 4)
                .texOffs(96, 53).addBox(-3F, 9F, -3F, 4, 1, 1)
                .texOffs(0, 28).addBox(-2F, 9F, -4F, 3, 2, 8)
                .texOffs(78, 46).addBox(-3F, 8F, -7F, 5, 4, 3), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-1F, -2F, -2F, 4, 8, 4)
                .texOffs(0, 38).addBox(-1F, 5F, -3F, 4, 2, 6)
                .texOffs(76, 38).addBox(-1F, 7F, -2F, 4, 3, 4)
                .texOffs(106, 53).addBox(-1F, 9F, -3F, 4, 1, 1), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(58, 53).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(92, 38).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(20, 38).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(0, 46).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(48, 16).addBox(-2F, 0F, -2F, 4, 8, 4)
                .texOffs(68, 53).addBox(-2F, 4F, -3F, 4, 2, 1)
                .texOffs(20, 46).addBox(-2F, 7F, -3F, 4, 1, 6)
                .texOffs(38, 38).addBox(-2F, 8F, -3F, 4, 3, 5)
                .texOffs(40, 46).addBox(-2F, 11F, -4F, 4, 1, 6), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition dog() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(78, 0).addBox(-3F, -3F, -5F, 6, 6, 6)
                .texOffs(98, 21).addBox(-2F, 0F, -9F, 4, 3, 4)
                .texOffs(22, 39).addBox(-1F, 0F, -10F, 2, 2, 1)
                .texOffs(26, 32).addBox(-3F, -6F, -2F, 2, 3, 2)
                .texOffs(34, 32).addBox(1F, -6F, -2F, 2, 3, 2)
                .texOffs(28, 39).addBox(-2F, -2F, -6F, 1, 1, 1)
                .texOffs(32, 39).addBox(1F, -2F, -6F, 1, 1, 1)
                .texOffs(42, 32).addBox(-2F, 3F, -8F, 4, 1, 4)
                .texOffs(36, 39).addBox(-2F, 2F, -8F, 1, 1, 1)
                .texOffs(40, 39).addBox(1F, 2F, -8F, 1, 1, 1)
                .texOffs(0, 32).addBox(-4F, 2F, -3F, 8, 2, 5), PartPose.offset(0, 11, -8));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, 9F, -7F, 8, 7, 14)
                .texOffs(44, 0).addBox(-3F, 16F, -6F, 6, 1, 11)
                .texOffs(30, 21).addBox(-1F, 8F, 7F, 2, 2, 8)
                .texOffs(0, 21).addBox(-5F, 9F, -6F, 10, 6, 5)
                .texOffs(58, 32).addBox(-4F, 8F, -7F, 8, 2, 3)
                .texOffs(14, 39).addBox(-1F, 7F, 14F, 2, 2, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(50, 21).addBox(-1F, 0F, -1F, 3, 7, 3)
                .texOffs(80, 32).addBox(-1F, 7F, -2F, 3, 1, 4), PartPose.offset(-3, 16, -5));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(62, 21).addBox(-1F, 0F, -1F, 3, 7, 3)
                .texOffs(94, 32).addBox(-1F, 7F, -2F, 3, 1, 4), PartPose.offset(2, 16, -5));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(74, 21).addBox(-1F, 0F, -1F, 3, 7, 3)
                .texOffs(108, 32).addBox(-1F, 7F, -2F, 3, 1, 4), PartPose.offset(-3, 16, 5));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(86, 21).addBox(-1F, 0F, -1F, 3, 7, 3)
                .texOffs(0, 39).addBox(-1F, 7F, -2F, 3, 1, 4), PartPose.offset(2, 16, 5));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition bomb_dog() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 21).addBox(-3F, -3F, -5F, 6, 6, 6)
                .texOffs(0, 33).addBox(-2F, 0F, -9F, 4, 3, 4)
                .texOffs(16, 40).addBox(-1F, 0F, -10F, 2, 2, 1)
                .texOffs(16, 33).addBox(-3F, -6F, -2F, 2, 3, 2)
                .texOffs(24, 33).addBox(1F, -6F, -2F, 2, 3, 2)
                .texOffs(22, 40).addBox(-2F, -2F, -6F, 1, 1, 1)
                .texOffs(26, 40).addBox(1F, -2F, -6F, 1, 1, 1)
                .texOffs(32, 33).addBox(-2F, 3F, -8F, 4, 1, 4)
                .texOffs(30, 40).addBox(-2F, 2F, -8F, 1, 1, 1)
                .texOffs(34, 40).addBox(1F, 2F, -8F, 1, 1, 1), PartPose.offset(0, 11, -8));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, 9F, -7F, 8, 7, 14)
                .texOffs(80, 0).addBox(-3F, 16F, -6F, 6, 1, 11)
                .texOffs(54, 21).addBox(-1F, 8F, 7F, 2, 2, 8)
                .texOffs(24, 21).addBox(-5F, 9F, -6F, 10, 6, 5)
                .texOffs(48, 33).addBox(-4F, 8F, -7F, 8, 2, 3)
                .texOffs(8, 40).addBox(-1F, 7F, 14F, 2, 2, 2)
                .texOffs(44, 0).addBox(-5F, 5F, -4F, 10, 5, 8)
                .texOffs(0, 40).addBox(-1F, 2F, -1F, 2, 3, 2), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(74, 21).addBox(-1F, 0F, -1F, 3, 7, 3)
                .texOffs(70, 33).addBox(-1F, 7F, -2F, 3, 1, 4), PartPose.offset(-3, 16, -5));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(86, 21).addBox(-1F, 0F, -1F, 3, 7, 3)
                .texOffs(84, 33).addBox(-1F, 7F, -2F, 3, 1, 4), PartPose.offset(2, 16, -5));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(98, 21).addBox(-1F, 0F, -1F, 3, 7, 3)
                .texOffs(98, 33).addBox(-1F, 7F, -2F, 3, 1, 4), PartPose.offset(-3, 16, 5));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(110, 21).addBox(-1F, 0F, -1F, 3, 7, 3)
                .texOffs(112, 33).addBox(-1F, 7F, -2F, 3, 1, 4), PartPose.offset(2, 16, 5));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition drone() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(24, 27).addBox(-2F, 6F, -6F, 4, 4, 4)
                .texOffs(56, 35).addBox(-1F, 7F, -7F, 2, 2, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-5F, 2F, -5F, 10, 4, 10)
                .texOffs(0, 27).addBox(-3F, 6F, -3F, 6, 2, 6)
                .texOffs(0, 35).addBox(-13F, 3F, -1F, 26, 1, 2)
                .texOffs(0, 0).addBox(-1F, 3F, -13F, 2, 1, 26)
                .texOffs(96, 0).addBox(-4F, 0F, -4F, 8, 2, 8)
                .texOffs(40, 27).addBox(-1F, -4F, 2F, 1, 4, 1)
                .texOffs(56, 38).addBox(-1F, -5F, 2F, 1, 1, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(62, 35).addBox(-6F, 0F, -1F, 12, 1, 2)
                .texOffs(44, 27).addBox(-1F, 0F, -1F, 2, 3, 2), PartPose.offset(-12, 1, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(90, 35).addBox(-6F, 0F, -1F, 12, 1, 2)
                .texOffs(52, 27).addBox(-1F, 0F, -1F, 2, 3, 2), PartPose.offset(12, 1, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 38).addBox(-6F, 0F, -1F, 12, 1, 2)
                .texOffs(60, 27).addBox(-1F, 0F, -1F, 2, 3, 2), PartPose.offset(0, 1, 12));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(28, 38).addBox(-6F, 0F, -1F, 12, 1, 2)
                .texOffs(68, 27).addBox(-1F, 0F, -1F, 2, 3, 2), PartPose.offset(0, 1, -12));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition sentry() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(36, 0).addBox(-5F, -4F, -5F, 10, 8, 10)
                .texOffs(0, 18).addBox(-3F, -2F, -14F, 2, 2, 9)
                .texOffs(22, 18).addBox(1F, -2F, -14F, 2, 2, 9)
                .texOffs(72, 18).addBox(-2F, -6F, -1F, 4, 2, 4)
                .texOffs(16, 29).addBox(-1F, -3F, -6F, 2, 2, 1)
                .texOffs(76, 0).addBox(-7F, -3F, -3F, 2, 6, 7)
                .texOffs(94, 0).addBox(5F, -3F, -3F, 2, 6, 7)
                .texOffs(0, 29).addBox(-3F, -2F, -16F, 2, 2, 2)
                .texOffs(8, 29).addBox(1F, -2F, -16F, 2, 2, 2), PartPose.offset(0, 10, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(112, 0).addBox(-2F, 14F, -2F, 4, 8, 4)
                .texOffs(88, 18).addBox(-8F, 22F, -1F, 16, 2, 2)
                .texOffs(0, 0).addBox(-1F, 22F, -8F, 2, 2, 16)
                .texOffs(44, 18).addBox(-9F, 21F, -2F, 3, 3, 4)
                .texOffs(58, 18).addBox(6F, 21F, -2F, 3, 3, 4), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static LayerDefinition walker() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-4F, -6F, -4F, 8, 5, 8)
                .texOffs(54, 48).addBox(-3F, -5F, -5F, 6, 2, 1)
                .texOffs(26, 48).addBox(3F, -11F, 2F, 1, 5, 1)
                .texOffs(68, 48).addBox(3F, -12F, 2F, 1, 1, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8F, -2F, -6F, 16, 12, 12)
                .texOffs(32, 24).addBox(-6F, 10F, -4F, 12, 3, 8)
                .texOffs(92, 0).addBox(-10F, 0F, -3F, 2, 7, 6)
                .texOffs(108, 0).addBox(8F, 0F, -3F, 2, 7, 6)
                .texOffs(56, 0).addBox(9F, 1F, -16F, 4, 4, 14)
                .texOffs(0, 48).addBox(-6F, 1F, -7F, 12, 6, 1)
                .texOffs(72, 48).addBox(-4F, 2F, -8F, 8, 1, 1)
                .texOffs(30, 48).addBox(-5F, -5F, 2F, 3, 3, 3)
                .texOffs(42, 48).addBox(2F, -5F, 2F, 3, 3, 3)
                .texOffs(94, 37).addBox(8F, 0F, -18F, 6, 6, 2)
                .texOffs(72, 24).addBox(-11F, -2F, -4F, 3, 3, 8), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(30, 37).addBox(-3F, 0F, -2F, 4, 6, 4)
                .texOffs(62, 37).addBox(-3F, 5F, 0F, 4, 5, 4)
                .texOffs(94, 24).addBox(-4F, 10F, -4F, 6, 2, 9), PartPose.offset(-5, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(46, 37).addBox(-1F, 0F, -2F, 4, 6, 4)
                .texOffs(78, 37).addBox(-1F, 5F, 0F, 4, 5, 4)
                .texOffs(0, 37).addBox(-2F, 10F, -4F, 6, 2, 9), PartPose.offset(5, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }
}
