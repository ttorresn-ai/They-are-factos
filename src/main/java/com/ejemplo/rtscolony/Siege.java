package com.ejemplo.rtscolony;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Como en They Are Billions: el zombi marcha al Ayuntamiento y solo golpea otros edificios si se le interponen
 * o si lo dejan atascado.
 */
public final class Siege extends Goal {
    private static final double SIGHT = 24, REACH = 2.5, STEP = 20;
    private static final int DAMAGE = 3;

    private final Mob mob;
    private Colony.Site target;
    private int ticks;
    private double lastX, lastZ;
    private boolean stuck;
    private int attempt;
    private boolean direct;
    private double wayX, wayZ;

    public Siege(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide && e.getEntity() instanceof Mob m && !(m instanceof StructureAnchorEntity)
                    && (m instanceof Zombie || m.getType().is(StructureAnchorEntity.HORDE))
                    && m.goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof Siege)) {
                m.goalSelector.addGoal(3, new Siege(m)); // después del cuerpo a cuerpo
            }
        });
    }

    private static List<Colony.Site> sites(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD ? Colony.get(level).sites() : List.of();
    }

    private static Colony.Site hall(List<Colony.Site> sites) {
        return sites.stream().filter(s -> s.townHall() && s.standing()).findFirst().orElse(null);
    }

    private boolean busy() {
        var t = mob.getTarget();
        return t != null && t.isAlive() && !(t instanceof StructureAnchorEntity);
    }

    @Override
    public boolean canUse() {
        if (busy() || !(mob.level() instanceof ServerLevel level)) return false;
        if ((mob.tickCount + mob.getId()) % 20 != 0) return false; // reparte el costo entre la horda
        List<Colony.Site> sites = sites(level);
        if (hall(sites) == null) return false;
        BlockPos here = mob.blockPosition();
        if (Nests.isAttacking(mob)) return true; // oleadas y ataques de nidos
        if (noiseGoal(level) != null) return true; // de camino al ruido: golpea lo que le corte el paso
        // En la Frontera, estar cerca de la ciudad no basta: solo entran las hordas que vienen a atacar.
        if (FronteraHorde.isFrontera(level) && !inHorde(level)) return false;
        return sites.stream().anyMatch(s -> s.distanceSqr(here) <= SIGHT * SIGHT);
    }

    /** De una horda de Hordes Overhaul. */
    private boolean inHorde(ServerLevel level) {
        return mob.getPersistentData().contains("SomakeHordeMember");
    }

    private BlockPos noiseGoal(ServerLevel level) {
        return Nests.isAttacking(mob) ? null : FronteraNoise.goalOf(mob, level.getGameTime());
    }

    /** Hacia el ruido: FronteraNoise mueve al zombi; aquí solo rompe lo que lo tiene atascado. */
    private void pushThrough(ServerLevel level, List<Colony.Site> sites) {
        if (ticks % 120 == 1 && ticks > 1) {
            stuck = Math.hypot(mob.getX() - lastX, mob.getZ() - lastZ) < 1;
            lastX = mob.getX();
            lastZ = mob.getZ();
        }
        if (!stuck) return;
        BlockPos here = mob.blockPosition();
        for (Colony.Site s : sites) {
            if (!s.standing() || s.distanceSqr(here) > REACH * REACH) continue;
            BlockPos point = s.closest(here);
            mob.getLookControl().setLookAt(point.getX(), point.getY() + 1, point.getZ());
            mob.swing(InteractionHand.MAIN_HAND);
            Colony.get(level).damage(level, s.center(), DAMAGE);
            mob.getPersistentData().putLong("rtsGolpe", level.getGameTime());
            return;
        }
    }

    @Override
    public boolean canContinueToUse() {
        return !busy() && mob.level() instanceof ServerLevel level && hall(sites(level)) != null
                && (!FronteraHorde.isFrontera(level) || Nests.isAttacking(mob) || inHorde(level)
                        || noiseGoal(level) != null);
    }

    @Override
    public void start() {
        ticks = 0;
        stuck = false;
        direct = false;
        target = null;
        lastX = mob.getX();
        lastZ = mob.getZ();
    }

    @Override
    public void stop() {
        if (!(mob.level() instanceof ServerLevel level) || noiseGoal(level) == null) mob.getNavigation().stop();
        target = null;
    }

    /** Hay que dar la orden de movimiento en cada tick. */
    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    /** Recta hacia el punto, sin A*. Una casilla con otra altura no se pisa. */
    private void slide(ServerLevel level) {
        double dx = wayX - mob.getX(), dz = wayZ - mob.getZ(), len = Math.hypot(dx, dz);
        if (len < 0.3) return;
        if (Plano.blocked(level, mob.getX() + dx / len * 0.7, mob.getZ() + dz / len * 0.7)) return;
        mob.getMoveControl().setWantedPosition(wayX, mob.getY(), wayZ, 1.0);
    }

    @Override
    public void tick() {
        if (!(mob.level() instanceof ServerLevel level)) return;
        if (direct) slide(level);
        if (ticks++ % 40 != 0) return;
        List<Colony.Site> sites = sites(level);
        Colony.Site hall = hall(sites);
        if (hall == null) return;
        if (noiseGoal(level) != null) {
            direct = false;
            pushThrough(level, sites);
            return;
        }
        BlockPos here = mob.blockPosition();
        if (ticks % 120 == 1 && ticks > 1) {
            stuck = target == null && Math.hypot(mob.getX() - lastX, mob.getZ() - lastZ) < 1;
            lastX = mob.getX();
            lastZ = mob.getZ();
        }
        BlockPos goal = hall.closest(here);
        if (FronteraHorde.isFrontera(level) && hall.distanceSqr(here) > REACH * REACH) {
            var way = FronteraPaths.step(level, mob.getX(), mob.getZ(), goal.getX(), goal.getZ());
            if (way.waiting()) return;
            direct = false;
            if (!way.sealed() && !stuck) { // hay camino rodeando: no golpea nada de paso
                target = null;
                mob.getNavigation().stop();
                wayX = way.x();
                wayZ = way.z();
                direct = true;
                return;
            }
        }
        direct = false;
        target = blocking(sites, hall, here);
        if (target != null) {
            BlockPos point = target.closest(here);
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(point.getX(), point.getY() + 1, point.getZ());
            mob.swing(InteractionHand.MAIN_HAND);
            Colony.get(level).damage(level, target.center(), DAMAGE);
            mob.getPersistentData().putLong("rtsGolpe", level.getGameTime());
            return;
        }
        walk(hall.closest(here));
    }

    /** El edificio que hay que golpear ahora, o null para seguir caminando. */
    private Colony.Site blocking(List<Colony.Site> sites, Colony.Site hall, BlockPos here) {
        if (hall.distanceSqr(here) <= REACH * REACH) return hall;
        BlockPos goal = hall.closest(here);
        double dx = goal.getX() - here.getX(), dz = goal.getZ() - here.getZ();
        double far = Math.max(1, Math.hypot(dx, dz));
        for (Colony.Site s : sites) {
            if (!s.standing() || s.townHall() || s.distanceSqr(here) > REACH * REACH) continue;
            if (stuck) return s;
            for (int d = 1; d <= 3; d++) {
                BlockPos ahead = new BlockPos((int) Math.floor(here.getX() + dx / far * d), s.from().getY() + 1,
                        (int) Math.floor(here.getZ() + dz / far * d));
                if (s.within(ahead, 0)) return s;
            }
        }
        return null;
    }

    /**
     * Por tramos cortos. Si ya camina hacia ese rumbo no recalcula, y prueba un solo rumbo por vez:
     * cada búsqueda de camino fallida es cara.
     */
    private void walk(BlockPos goal) {
        double dx = goal.getX() - mob.getX(), dz = goal.getZ() - mob.getZ();
        double step = Math.min(STEP, Math.hypot(dx, dz)), base = Math.atan2(dz, dx);
        double[] turns = {0, 0.8, -0.8, 1.6, -1.6};
        double x = mob.getX() + Math.cos(base) * step, z = mob.getZ() + Math.sin(base) * step;
        BlockPos current = mob.getNavigation().getTargetPos();
        if (!mob.getNavigation().isDone() && current != null && !stuck
                && Math.hypot(current.getX() - x, current.getZ() - z) < 8) return;
        double angle = base + turns[attempt];
        boolean found = mob.getNavigation().moveTo(mob.getX() + Math.cos(angle) * step, mob.getY(),
                mob.getZ() + Math.sin(angle) * step, 1.0);
        attempt = found && !stuck ? 0 : (attempt + 1) % turns.length;
    }
}
