package com.ejemplo.rtscolony.ai;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Planos guardados y NPC con personalidad del mundo. */
public class AiData extends SavedData {
    public static final int MAX_DESIGNS = 64;

    /** size: módulos por lado (1 o 2). */
    public record Plan(int id, String name, int size, int wood, int stone, CompoundTag structure) {}

    public final List<Plan> plans = new ArrayList<>();
    public final Set<UUID> advisors = new HashSet<>();

    public static AiData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(AiData::new, AiData::load), "rtscolony_ia");
    }

    public Plan plan(int id) {
        return plans.stream().filter(p -> p.id() == id).findFirst().orElse(null);
    }

    private static AiData load(CompoundTag tag, HolderLookup.Provider registries) {
        AiData data = new AiData();
        for (Tag t : tag.getList("plans", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            data.plans.add(new Plan(e.getInt("id"), e.getString("name"), e.getInt("size"),
                    e.getInt("wood"), e.getInt("stone"), e.getCompound("structure")));
        }
        for (Tag t : tag.getList("advisors", Tag.TAG_COMPOUND)) {
            data.advisors.add(((CompoundTag) t).getUUID("id"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Plan p : plans) {
            CompoundTag e = new CompoundTag();
            e.putInt("id", p.id());
            e.putString("name", p.name());
            e.putInt("size", p.size());
            e.putInt("wood", p.wood());
            e.putInt("stone", p.stone());
            e.put("structure", p.structure());
            list.add(e);
        }
        tag.put("plans", list);
        ListTag ids = new ListTag();
        for (UUID id : advisors) {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            ids.add(e);
        }
        tag.put("advisors", ids);
        return tag;
    }
}
