package com.ejemplo.rtscolony.army;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Todas las tropas usan las siete piezas humanoides; aquí se animan las que no son personas. */
public class SoldierModel extends HumanoidModel<SoldierEntity> {
    public enum Body { HUMAN, DOG, DRONE, SENTRY, WALKER }

    private final Body shape;

    public SoldierModel(ModelPart root, Body shape) {
        super(root);
        this.shape = shape;
    }

    public boolean holdsItems() {
        return shape == Body.HUMAN;
    }

    @Override
    public void setupAnim(SoldierEntity e, float swing, float amount, float age, float yaw, float pitch) {
        if (shape == Body.HUMAN) {
            super.setupAnim(e, swing, amount, age, yaw, pitch);
            AttackAnimations.human(this, e.kind(), e.sinceAttack(age), age, e.aimAmount(age), amount, e.reloadAmount(age));
            return;
        }
        head.z = shape == Body.DOG ? -8 : 0;
        body.z = 0;
        float step = Mth.cos(swing * 0.66F) * 1.2F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = shape == Body.DRONE ? 0 : pitch * Mth.DEG_TO_RAD;
        switch (shape) {
            case DOG -> { // los brazos son las patas delanteras
                rightArm.xRot = step;
                leftArm.xRot = -step;
                rightLeg.xRot = -step;
                leftLeg.xRot = step;
            }
            case WALKER -> {
                rightLeg.xRot = step * 0.6F;
                leftLeg.xRot = -step * 0.6F;
            }
            case DRONE -> {
                float bob = Mth.sin(age * 0.15F) * 1.5F;
                body.y = bob;
                head.y = bob;
                // las hélices cuelgan de brazos y piernas: giran sobre su eje
                for (ModelPart rotor : new ModelPart[] {rightArm, leftArm, rightLeg, leftLeg}) {
                    rotor.yRot = age * 1.9F;
                }
            }
            default -> {}
        }
        AttackAnimations.machine(this, shape, e.sinceAttack(age));
    }
}
