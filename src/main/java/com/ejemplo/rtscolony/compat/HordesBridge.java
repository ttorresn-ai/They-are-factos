package com.ejemplo.rtscolony.compat;

import com.ejemplo.rtscolony.Colony;
import com.ejemplo.rtscolony.Siege;
import com.hordesoverhaul.api.ColonyBridge;
import com.hordesoverhaul.api.ColonyBridges;
import com.hordesoverhaul.api.ColonyTarget;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.level.Level;

/**
 * Presenta la ciudad a Hordes Overhaul como "colonia": las hordas marchan hacia ella y atacan sus
 * edificios. Solo se carga si ese mod está instalado.
 */
public final class HordesBridge implements ColonyBridge {
    private static final int MARGIN = 24; // alrededor de la ciudad, también cuenta como colonia

    public static void register() {
        ColonyBridges.register(new HordesBridge());
    }

    private static List<Colony.Site> sites(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD ? Colony.get(level).sites() : List.of();
    }

    /** El edificio en pie más cercano, o null. */
    static Colony.Site nearest(ServerLevel level, BlockPos from) {
        return sites(level).stream().filter(Colony.Site::standing)
                .min(Comparator.comparingDouble(s -> s.distanceSqr(from))).orElse(null);
    }

    private static Colony.Site townHall(ServerLevel level) {
        return sites(level).stream().filter(Colony.Site::townHall).findFirst().orElse(null);
    }

    @Override
    public ColonyTarget nearestColony(ServerLevel level, BlockPos from) {
        Colony.Site hall = townHall(level);
        return hall == null ? null
                : new ColonyTarget("Colonia", (int) (level.getDayTime() / 24000L), hall.center());
    }

    @Override
    public boolean hasAnyColony(ServerLevel level) {
        return townHall(level) != null;
    }

    @Override
    public List<BlockPos> townHalls(ServerLevel level) {
        Colony.Site hall = townHall(level);
        return hall == null ? List.of() : List.of(hall.center());
    }

    @Override
    public int colonyIdAt(ServerLevel level, BlockPos pos) {
        return isInAnyColony(level, pos) ? 0 : -1;
    }

    @Override
    public boolean isInAnyColony(ServerLevel level, BlockPos pos) {
        return sites(level).stream().anyMatch(s -> s.within(pos, MARGIN));
    }

    /** Los bloques de los edificios no se rompen a mano: el daño va a su defensa y su vida. */
    @Override
    public boolean inAnyBuildingBox(ServerLevel level, Mob mob, BlockPos pos) {
        return sites(level).stream().anyMatch(s -> s.within(pos, 0));
    }

    @Override
    public BlockPos squadGoal(ServerLevel level, BlockPos at) {
        Colony.Site site = townHall(level);
        return site == null ? null : site.center();
    }

    @Override
    public BlockPos marchGoal(Mob mob) {
        return mob.level() instanceof ServerLevel level ? squadGoal(level, mob.blockPosition()) : null;
    }

    @Override
    public double nearestAnchorDistance(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level)) return Double.MAX_VALUE;
        Colony.Site site = nearest(level, mob.blockPosition());
        return site == null ? Double.MAX_VALUE : Math.sqrt(site.distanceSqr(mob.blockPosition()));
    }

    @Override
    public void tuneMoveGoals(Mob mob, GoalSelector moves, boolean leader) {
        ensureMoveGoals(mob, moves);
    }

    @Override
    public boolean ensureMoveGoals(Mob mob, GoalSelector moves) {
        if (moves.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof Siege)) return false;
        moves.addGoal(1, new Siege(mob));
        return true;
    }

    @Override
    public boolean wantsGoalReconcile() {
        return true;
    }

    @Override
    public boolean isProtectedGoal(Goal goal) {
        return goal instanceof Siege;
    }

    @Override
    public Goal createIncursionGoal(Mob mob) {
        return new Siege(mob);
    }

    @Override
    public BlockPos nearestIncursionTarget(ServerLevel level, BlockPos from) {
        return squadGoal(level, from);
    }

    @Override
    public boolean mayContinueIncursion(ServerLevel level, BlockPos pos) {
        return sites(level).stream().anyMatch(s -> s.standing() && s.within(pos, 0));
    }
}
