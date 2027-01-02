package com.ejemplo.rtscolony.army;

import com.ejemplo.rtscolony.UnitKind;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Animación de ataque de cada unidad. t = ticks desde el ataque.
 * Ángulos en radianes: xRot negativo levanta el brazo hacia delante (-1.57 = horizontal).
 * Arcos, ballesta y armas de fuego se animan en ranged(). El dron queda pendiente.
 */
final class AttackAnimations {
    private static final float FORWARD = -Mth.HALF_PI;

    private AttackAnimations() {}

    /** Curva 0 → 1 → 0 durante length ticks. */
    private static float pulse(float t, float length) {
        return t < 0 || t > length ? 0 : Mth.sin(t / length * Mth.PI);
    }

    /** Levantar el arma y golpear: devuelve el ángulo del brazo. */
    private static float chop(float t, float length, float rest) {
        float p = t / length;
        if (p < 0 || p > 1) return rest;
        if (p < 0.45F) return Mth.lerp(p / 0.45F, rest, -2.9F);
        if (p < 0.65F) return Mth.lerp((p - 0.45F) / 0.2F, -2.9F, -0.5F);
        return Mth.lerp((p - 0.65F) / 0.35F, -0.5F, rest);
    }

    /** Apuntado y disparo. aim 0..1 mezcla con la postura que ya tenía (TACZ en armas de fuego). */
    private static void ranged(SoldierModel m, UnitKind kind, float t, float age, float aim, float moving,
                               float reload) {
        ModelPart right = m.rightArm, left = m.leftArm, body = m.body;
        if (aim <= 0 && reload <= 0) return;
        float pitch = m.head.xRot, yaw = m.head.yRot;
        float level = FORWARD + pitch;
        // Parado, adelanta un pie; andando mandan las piernas.
        float stance = 0.2F * aim * Mth.clamp(1 - moving * 4, 0, 1);
        m.rightLeg.xRot += stance;
        m.leftLeg.xRot -= stance;

        if (kind.attack == UnitKind.Attack.GUN) {
            // Parado y apuntando, baja el cuerpo: el francotirador y la ametralladora, más.
            float low = aim * Mth.clamp(1 - moving * 4, 0, 1)
                    * (kind == UnitKind.SNIPER || kind == UnitKind.CAZADOR || kind == UnitKind.GUNNER
                            ? 1 : kind == UnitKind.MARSHAL ? 0 : 0.55F);
            crouch(m, low);
            aimArm(right, aim, level, yaw - 0.1F);
            if (kind != UnitKind.MARSHAL) aimArm(left, aim, level, yaw + 0.6F); // la pistola va a una mano
            float kick = aim * RangedPose.kick(kind.name())
                    * RangedPose.recoil(t, Mth.clamp(kind.cooldown, 3, 14));
            right.xRot -= kick;
            right.z += 4 * kick;
            if (kind != UnitKind.MARSHAL) {
                left.xRot -= 0.7F * kick;
                left.z += 2 * kick;
            }
            body.xRot -= 0.25F * kick;
            if (reload > 0) { // baja el arma y cambia el cargador con la izquierda
                right.xRot = Mth.lerp(reload, right.xRot, -0.75F);
                right.yRot = Mth.lerp(reload, right.yRot, -0.1F);
                left.xRot = Mth.lerp(reload, left.xRot, -0.95F + Mth.sin(age * 0.6F) * 0.2F);
                left.yRot = Mth.lerp(reload, left.yRot, 0.55F);
            }
        } else if (kind == UnitKind.CROSSBOW) {
            aimArm(right, aim, level, yaw - 0.1F);
            aimArm(left, aim, level, yaw + 0.55F);
            float kick = aim * RangedPose.recoil(t, 8);
            right.xRot -= 0.35F * kick;
            right.z += 2 * kick;
            float load = aim * RangedPose.reload(t, kind.cooldown); // baja el arma y monta la cuerda
            right.xRot = Mth.lerp(load, right.xRot, -0.7F);
            left.xRot = Mth.lerp(load, left.xRot, -0.95F);
            left.yRot = Mth.lerp(load, left.yRot, 0.55F);
            left.z += 1.5F * load;
        } else { // arco en la izquierda, la derecha tira de la cuerda
            float turn = 0.35F * aim; // se pone de medio lado
            body.yRot += turn;
            right.x = -5 * Mth.cos(turn);
            right.z = 5 * Mth.sin(turn);
            left.x = 5 * Mth.cos(turn);
            left.z = -5 * Mth.sin(turn);
            float draw = RangedPose.draw(t, kind.cooldown);
            aimArm(left, aim, level, yaw + 0.08F);
            aimArm(right, aim, level - 0.05F, yaw - 0.35F - 0.2F * draw);
            float release = aim * RangedPose.recoil(t, 6);
            right.z += 4 * draw * aim + 1.5F * release;
            left.xRot -= 0.15F * release;
        }
    }

    /** Postura de combate: piernas abiertas y torso agachado. low 0..1. */
    private static void crouch(SoldierModel m, float low) {
        if (low <= 0) return;
        m.rightLeg.xRot += 0.5F * low;
        m.leftLeg.xRot -= 0.5F * low;
        float drop = 1.5F * low; // las piernas abiertas quedan más cortas
        for (ModelPart part : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) {
            part.y += drop;
        }
        m.body.xRot += 0.12F * low;
    }

    private static void aimArm(ModelPart arm, float aim, float xRot, float yRot) {
        arm.xRot = Mth.lerp(aim, arm.xRot, xRot);
        arm.yRot = Mth.lerp(aim, arm.yRot, yRot);
        arm.zRot = Mth.lerp(aim, arm.zRot, 0);
    }

    static void human(SoldierModel m, UnitKind kind, float t, float age, float aim, float moving, float reload) {
        ModelPart right = m.rightArm, left = m.leftArm, body = m.body;
        boolean fighting = t >= 0 && t < kind.cooldown + 20; // mantiene la postura entre golpes
        switch (kind) {
            case SHIELD -> { // empujón con el escudo y porrazo
                if (fighting) {
                    float p = pulse(t, 8);
                    left.xRot = -1.3F - 0.3F * p;
                    left.yRot = 0.4F;
                    left.z = -4 * p;
                    body.xRot = 0.3F * p;
                }
                if (t >= 8 && t < 18) right.xRot = chop(t - 8, 10, right.xRot);
            }
            case DRIVER -> { // golpe corto de llave
                if (t >= 0 && t < 10) right.xRot = chop(t, 10, right.xRot);
            }
            case MILITIA -> { // tajo cruzado
                if (t >= 0 && t < 10) {
                    right.xRot = chop(t, 10, right.xRot);
                    right.yRot = -0.5F * pulse(t, 10);
                    body.yRot = 0.35F * pulse(t, 10);
                }
            }
            case SPEARMAN -> { // estocada
                if (fighting) {
                    float p = pulse(t, 10);
                    right.xRot = -0.15F; // la lanza ya apunta al frente
                    right.z = 3 - 9 * p;
                    body.yRot = -0.25F + 0.5F * p;
                }
            }
            case BERSERKER -> { // hachazos alternos
                if (t >= 0 && t < 12) {
                    right.xRot = chop(t, 8, right.xRot);
                    left.xRot = chop(t - 4, 8, left.xRot);
                }
            }
            case HALBERDIER, COLOSSUS -> { // golpe a dos manos
                if (t >= 0 && t < 18) {
                    right.xRot = chop(t, 18, right.xRot);
                    left.xRot = chop(t, 18, left.xRot);
                    body.xRot = 0.35F * pulse(t - 8, 10);
                }
            }
            case SCOUT, ARCHER, CROSSBOW, RANGER, RIFLE, SHOTGUN, SNIPER, GRENADIER, MARSHAL, ASSAULT, GUNNER ->
                    ranged(m, kind, t, age, aim, moving, reload);
            case FLAMER, CRYO, ACID -> { // rociar con temblor
                if (fighting) {
                    float shake = t < 8 ? Mth.sin(age * 2.5F) * 0.05F : 0;
                    right.xRot = FORWARD + m.head.xRot + shake;
                    left.xRot = FORWARD + 0.3F;
                    left.yRot = 0.6F;
                }
            }
            case TESLA -> { // descarga
                if (fighting) {
                    right.xRot = FORWARD + m.head.xRot + Mth.sin(age * 4) * 0.2F * pulse(t, 10);
                    left.xRot = -2.6F * pulse(t, 14);
                    left.zRot = -0.3F;
                }
            }
            case GAUSS -> { // apuntar a dos manos y retroceso fuerte
                if (fighting || aim > 0.5F) {
                    float kick = pulse(t, 14);
                    right.xRot = FORWARD + m.head.xRot - 0.6F * kick;
                    left.xRot = FORWARD + m.head.xRot - 0.4F * kick;
                    left.yRot = 0.7F;
                    body.xRot = -0.2F * kick;
                }
            }
            case ROCKET -> { // manos al tubo del hombro y sacudida
                if (fighting || aim > 0.5F) {
                    float kick = pulse(t, 12);
                    right.xRot = -2.2F - 0.3F * kick;
                    left.xRot = -1.9F;
                    left.yRot = 0.7F;
                    body.xRot = -0.18F * kick;
                }
            }
            case MORTAR -> { // agacharse para disparar desde la espalda
                float kick = pulse(t, 20);
                body.xRot = 0.7F * kick;
                m.head.y += 3 * kick;
                right.xRot = Mth.lerp(kick, right.xRot, -0.3F);
                left.xRot = Mth.lerp(kick, left.xRot, -0.3F);
            }
            case DRUMMER -> { // redoble
                if (t >= 0 && t < 40) {
                    right.xRot = -1.0F + Mth.sin(age * 1.2F) * 0.45F;
                    left.xRot = -1.0F - Mth.sin(age * 1.2F) * 0.45F;
                }
            }
            case MEDIC -> { // tender la mano
                if (t >= 0 && t < 20) right.xRot = FORWARD * pulse(t, 20);
            }
            case ENGINEER -> { // martillear
                if (t >= 0 && t < 24) {
                    right.xRot = -1.2F + Mth.sin(t * 1.3F) * 0.6F;
                    body.xRot = 0.2F;
                }
            }
            default -> {}
        }
    }

    static void machine(SoldierModel m, SoldierModel.Body shape, float t) {
        switch (shape) {
            case DOG -> { // embestida y mordisco
                float p = pulse(t, 8);
                m.head.z -= 4 * p;
                m.head.xRot += 0.5F * p;
                m.body.z = -2 * p;
            }
            case SENTRY -> m.head.z = 3 * pulse(t, 6); // retroceso de los cañones
            case WALKER -> {
                m.body.z = 3 * pulse(t, 14);
                m.head.z = 3 * pulse(t, 14);
            }
            default -> {}
        }
    }
}
