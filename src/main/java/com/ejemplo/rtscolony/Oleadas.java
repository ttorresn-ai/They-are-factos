package com.ejemplo.rtscolony;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Oleadas al estilo They Are Billions: aviso, un frente y miles de puntos que marchan al Ayuntamiento. */
public final class Oleadas extends SavedData {
    static final String TAG = "rtscolony_oleada"; // marca de las entidades de una oleada
    private static final int DISTANCE = 160; // bloques desde el Ayuntamiento (menos que el rango activo, 192)
    private static final String[] SIDES = {"este", "sur", "oeste", "norte"};

    private long next = -1;
    private int number, pending, side;
    private boolean warned;

    static Oleadas get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Oleadas::new, Oleadas::load), "rtscolony_oleadas");
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            ServerLevel level = e.getServer().overworld();
            if (level.getGameTime() % 20 == 0 && FronteraHorde.isFrontera(level)
                    && level.getDifficulty() != Difficulty.PEACEFUL) {
                get(level).second(level);
            }
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("oleada").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("cantidad", IntegerArgumentType.integer(1, 20000)).executes(c -> {
                            ServerLevel level = c.getSource().getServer().overworld();
                            if (!FronteraHorde.isFrontera(level) || hall(level) == null) {
                                c.getSource().sendFailure(Component.literal(
                                        "Hace falta un mundo Frontera con Ayuntamiento"));
                                return 0;
                            }
                            Oleadas o = get(level);
                            o.side = level.getRandom().nextInt(4);
                            o.pending = IntegerArgumentType.getInteger(c, "cantidad");
                            o.setDirty();
                            o.announce(level, "¡Oleada de prueba desde el " + SIDES[o.side] + "!");
                            return 1;
                        }))));
    }

    static BlockPos hall(ServerLevel level) {
        for (Colony.Site s : Colony.get(level).sites()) {
            if (s.townHall() && s.standing()) return s.center();
        }
        return null;
    }

    private void second(ServerLevel level) {
        BlockPos hall = hall(level);
        if (hall == null) return;
        long now = level.getGameTime();
        if (next < 0) {
            next = now + OleadaPlan.FIRST;
            side = level.getRandom().nextInt(4);
            setDirty();
        }
        if (!warned && now >= next - OleadaPlan.WARNING) {
            warned = true;
            announce(level, "Oleada " + (number + 1) + " en 2 minutos desde el " + SIDES[side]);
            setDirty();
        }
        if (now >= next) {
            number++;
            pending += OleadaPlan.size(number);
            announce(level, "¡Oleada " + number + " desde el " + SIDES[side] + "!");
            next = now + OleadaPlan.EVERY;
            warned = false;
            setDirty();
        }
        if (pending > 0) {
            int batch = Math.min(pending, OleadaPlan.PER_SECOND);
            pending -= FronteraDots.get(level).addWave(level, hall, side * Math.PI / 2, DISTANCE, batch);
            // El frente de la siguiente se elige cuando ésta ya entró, para no cambiar de lado a la mitad.
            if (pending <= 0) side = level.getRandom().nextInt(4);
            setDirty();
        }
    }

    private void announce(ServerLevel level, String text) {
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.RED), false);
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.5F, 0.8F);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("next", next);
        tag.putInt("number", number);
        tag.putInt("pending", pending);
        tag.putInt("side", side);
        tag.putBoolean("warned", warned);
        return tag;
    }

    private static Oleadas load(CompoundTag tag, HolderLookup.Provider registries) {
        Oleadas o = new Oleadas();
        o.next = tag.getLong("next");
        o.number = tag.getInt("number");
        o.pending = tag.getInt("pending");
        o.side = tag.getInt("side");
        o.warned = tag.getBoolean("warned");
        return o;
    }
}
