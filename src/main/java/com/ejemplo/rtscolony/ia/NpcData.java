package com.ejemplo.rtscolony.ia;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Solo los Civiles que el jugador elige tienen personalidad y memoria; se guardan con el mundo. */
public class NpcData extends SavedData {
    public static final int MAX_NPCS = 6;
    private static final int MEMORY = 12; // mensajes (6 idas y vueltas)

    public static final class Npc {
        public final UUID id;
        public final String role, name;
        public String trait = "";
        public final List<AiClient.Message> memory = new ArrayList<>();

        Npc(UUID id, String role, String name) {
            this.id = id;
            this.role = role;
            this.name = name;
        }

        public void remember(String said, String answered) {
            memory.add(new AiClient.Message("user", said));
            memory.add(new AiClient.Message("assistant", answered));
            while (memory.size() > MEMORY) memory.remove(0);
        }
    }

    public final Map<UUID, Npc> npcs = new LinkedHashMap<>();

    public static NpcData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(NpcData::new, NpcData::load), "rtscolony_npcs");
    }

    public Npc byName(String name) {
        return npcs.values().stream().filter(n -> n.name.equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public Npc create(UUID id, String role, String name) {
        Npc npc = new Npc(id, role, name);
        npcs.put(id, npc);
        setDirty();
        return npc;
    }

    public void remove(UUID id) {
        if (npcs.remove(id) != null) setDirty();
    }

    private static NpcData load(CompoundTag tag, HolderLookup.Provider registries) {
        NpcData data = new NpcData();
        for (Tag t : tag.getList("npcs", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            Npc npc = new Npc(e.getUUID("id"), e.getString("role"), e.getString("name"));
            npc.trait = e.getString("trait");
            for (Tag m : e.getList("memory", Tag.TAG_COMPOUND)) {
                CompoundTag msg = (CompoundTag) m;
                npc.memory.add(new AiClient.Message(msg.getString("role"), msg.getString("content")));
            }
            data.npcs.put(npc.id, npc);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Npc npc : npcs.values()) {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", npc.id);
            e.putString("role", npc.role);
            e.putString("name", npc.name);
            e.putString("trait", npc.trait);
            ListTag memory = new ListTag();
            for (AiClient.Message m : npc.memory) {
                CompoundTag msg = new CompoundTag();
                msg.putString("role", m.role());
                msg.putString("content", m.content());
                memory.add(msg);
            }
            e.put("memory", memory);
            list.add(e);
        }
        tag.put("npcs", list);
        return tag;
    }
}
