package com.ejemplo.rtscolony;

import java.util.Comparator;
import java.util.List;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveThroughVillageGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RemoveBlockGoal;
import net.minecraft.world.phys.Vec3;

/**
 * IA por niveles (idea de Hordes Overhaul): solo los zombis más cercanos a algo propio buscan objetivos.
 * El resto sigue marchando y golpeando edificios, pero sin escanear.
 */
final class HordeLod {
    private HordeLod() {}

    private record Ranked(Mob mob, double distance) {}

    static void apply(List<Mob> horde, List<Vec3> anchors, int budget) {
        List<Ranked> ranked = horde.stream().map(m -> new Ranked(m, nearest(m, anchors)))
                .sorted(Comparator.comparingDouble(Ranked::distance)).toList();
        for (int i = 0; i < ranked.size(); i++) {
            Mob mob = ranked.get(i).mob();
            // Adornos de la IA vanilla que cuestan CPU y en una horda no aportan.
            mob.goalSelector.removeAllGoals(g -> g instanceof LookAtPlayerGoal || g instanceof RandomLookAroundGoal
                    || g instanceof MoveThroughVillageGoal || g instanceof RemoveBlockGoal);
            // Si le acaban de pegar, siempre puede responder.
            if (i < budget || mob.getLastHurtByMob() != null) {
                mob.targetSelector.enableControlFlag(Goal.Flag.TARGET);
            } else {
                mob.targetSelector.disableControlFlag(Goal.Flag.TARGET);
            }
        }
    }

    private static double nearest(Mob mob, List<Vec3> anchors) {
        double best = Double.MAX_VALUE;
        for (Vec3 a : anchors) best = Math.min(best, mob.distanceToSqr(a));
        return best;
    }
}
