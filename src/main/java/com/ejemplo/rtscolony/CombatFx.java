package com.ejemplo.rtscolony;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** El servidor avisa de lo que pasa en combate; cada cliente lo dibuja (ver client/CombatRender). */
public final class CombatFx {
    public enum Kind {
        HIT_INFECTED, HIT_ALLY, DEATH_INFECTED, SHOT, BOLT, STRUCTURE_HIT, INFECTED, COLLAPSE, ORDER_MOVE, ORDER_ATTACK, EXPLOSION, MISSILE, BOMB, ARC,
        BAJA_ALIADA, HORDA, VICTORIA, RECARGA, FIRMA // al final para conservar los ordinales anteriores
    }

    /** from: origen (o el punto); to: destino; data: estado de bloque para los escombros. */
    public record Fx(Kind kind, Vec3 from, Vec3 to, int data) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "combat"));
        static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.kind.ordinal());
                    buf.writeVec3(p.from);
                    buf.writeVec3(p.to);
                    buf.writeVarInt(p.data);
                },
                buf -> new Fx(Kind.values()[Math.floorMod(buf.readVarInt(), Kind.values().length)],
                        buf.readVec3(), buf.readVec3(), buf.readVarInt()));

        @Override
        public Type<Fx> type() {
            return TYPE;
        }
    }

    /** Lo pone el cliente; en un servidor dedicado no hace nada. */
    public static Consumer<Fx> client = fx -> {};

    private static final double REACH = 256;
    private static final int PER_TICK = 40; // en una horda grande se descartan los sobrantes
    private static long tick = -1;
    private static int sent;

    private CombatFx() {}

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Fx.TYPE, Fx.CODEC, (p, context) -> context.enqueueWork(() -> client.accept(p)));
    }

    public static void send(ServerLevel level, Kind kind, Vec3 from, Vec3 to, int data) {
        if (level.getGameTime() != tick) {
            tick = level.getGameTime();
            sent = 0;
        }
        if (sent >= PER_TICK) return;
        sent++;
        Fx fx = new Fx(kind, from, to, data);
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - from.x, dz = player.getZ() - from.z;
            double tx = player.getX() - to.x, tz = player.getZ() - to.z; // misiles: basta ver el destino
            if (Math.min(dx * dx + dz * dz, tx * tx + tz * tz) < REACH * REACH) {
                PacketDistributor.sendToPlayer(player, fx);
            }
        }
    }

    public static void send(ServerLevel level, Kind kind, Vec3 at) {
        send(level, kind, at, at, 0);
    }

    static void send(ServerLevel level, Kind kind, BlockPos at, int data) {
        Vec3 p = Vec3.atCenterOf(at);
        send(level, kind, p, p, data);
    }

    private static boolean troop(net.minecraft.world.entity.Entity e) {
        return e instanceof com.ejemplo.rtscolony.army.SoldierEntity;
    }

    static void damaged(LivingDamageEvent.Post e) {
        LivingEntity target = e.getEntity();
        if (!(target.level() instanceof ServerLevel level) || e.getNewDamage() <= 0
                || e.getSource().is(DamageTypeTags.IS_FIRE)) return; // el fuego ya se ve solo
        boolean infected = target instanceof Enemy;
        if (!infected && !(target instanceof CivilEntity) && !troop(target)) return;
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
        var attacker = e.getSource().getEntity();
        send(level, infected ? Kind.HIT_INFECTED : Kind.HIT_ALLY, at, attacker == null ? at : attacker.getEyePosition(), 0);
        // Arma de fuego de una tropa: fogonazo y trazadora. Las flechas ya se ven volar.
        if (infected && attacker instanceof com.ejemplo.rtscolony.army.SoldierEntity shooter
                && shooter.kind().attack == UnitKind.Attack.GUN) {
            send(level, Kind.SHOT, shooter.getEyePosition().add(shooter.getLookAngle().scale(0.8)).add(0, -0.25, 0), at, shooter.kind().ordinal());
        }
    }

    static void died(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        if (e.getEntity() instanceof Enemy) {
            send(level, Kind.DEATH_INFECTED, e.getEntity().position().add(0, 0.9, 0));
        } else if (e.getEntity() instanceof com.ejemplo.rtscolony.army.SoldierEntity soldier) {
            Vec3 at = soldier.position().add(0, 1.2, 0);
            send(level, Kind.BAJA_ALIADA, at, at, soldier.kind().ordinal()); // data: tipo de tropa para la voz de baja
        }
    }
}
