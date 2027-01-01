package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Parte de mundo del Modo Historia procedimental (T33). Guarda el estado puro de {@link Historia}
 * en su propio SavedData ({@code rtscolony_historia}, compatible con partidas anteriores que
 * empiezan con el registro vacío), observa la crónica de la colonia y aplica avisos, recompensas y
 * entradas de "Crónica viva". Sin llamadas a la API ni bloqueos: una comprobación por segundo.
 */
public final class HistoriaMundo extends SavedData {
    private static final String TAG = "rtscolony_historia";
    private final Historia.Registro registro = new Historia.Registro();
    private final SyncGate.PerPlayer<Network.MisionesSync> misionesEnviadas = new SyncGate.PerPlayer<>();

    public static HistoriaMundo get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HistoriaMundo::new, HistoriaMundo::load), TAG);
    }

    private static HistoriaMundo load(CompoundTag tag, HolderLookup.Provider registries) {
        HistoriaMundo mundo = new HistoriaMundo();
        List<String> lines = new ArrayList<>();
        tag.getList("state", Tag.TAG_STRING).forEach(t -> lines.add(t.getAsString()));
        mundo.registro.load(lines);
        return mundo;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag state = new ListTag();
        registro.save().forEach(line -> state.add(net.minecraft.nbt.StringTag.valueOf(line)));
        tag.put("state", state);
        return tag;
    }

    /** Registro puro para el comando y la futura interfaz de misiones (T34). */
    public Historia.Registro registro() {
        return registro;
    }

    public void tick(ServerLevel level) {
        if (level.getGameTime() % 20 != 0) return; // una comprobación por segundo
        Colony colony = Colony.get(level);
        Historia.Estado estado = colony.historiaSnapshot();
        if (estado.fundada()) {
            List<Historia.Aviso> avisos = registro.paso(estado, colony.cronicaEntradas(), level.getSeed());
            if (!avisos.isEmpty()) {
                for (Historia.Aviso a : avisos) {
                    switch (a.tipo()) {
                        case NARRATIVA -> {
                            say(level, a.texto(), ChatFormatting.GRAY);
                            colony.log(level, a.texto());
                        }
                        case ARCO_COMPLETADO -> {
                            say(level, a.texto(), ChatFormatting.GOLD);
                            colony.log(level, a.texto());
                        }
                        case MISION_FALLIDA -> {
                            say(level, a.texto(), ChatFormatting.GRAY);
                            colony.log(level, a.texto());
                        }
                        case NUEVA_MISION -> {
                            say(level, a.texto(), ChatFormatting.GOLD);
                            colony.log(level, Historia.PREFIJO_NARRATIVA + a.texto());
                        }
                        case MISION_COMPLETADA -> {
                            String extra = a.recompensa() == null ? "" : colony.addLoot(a.recompensa());
                            if (extra.startsWith(". ")) extra = extra.substring(2);
                            String text = a.texto() + (extra.isBlank() ? "" : " " + extra);
                            say(level, text, ChatFormatting.GREEN);
                            colony.log(level, Historia.PREFIJO_NARRATIVA + text);
                        }
                    }
                }
                setDirty();
            }
        }
        sincronizarVista(level, estado);
    }

    /** Envía la vista de Misiones y Modo Historia a cada jugador solo cuando cambia (T34). */
    private void sincronizarVista(ServerLevel level, Historia.Estado estado) {
        Network.MisionesSync packet = new Network.MisionesSync(Misiones.vista(registro, estado));
        List<ServerPlayer> players = level.players();
        List<UUID> online = new ArrayList<>(players.size());
        for (ServerPlayer player : players) {
            online.add(player.getUUID());
            if (misionesEnviadas.shouldSend(player.getUUID(), packet)) {
                PacketDistributor.sendToPlayer(player, packet);
            }
        }
        misionesEnviadas.retain(online);
    }

    private static void say(ServerLevel level, String text, ChatFormatting color) {
        Component message = Component.literal(text).withStyle(color);
        for (ServerPlayer p : level.players()) p.displayClientMessage(message, false);
    }
}
