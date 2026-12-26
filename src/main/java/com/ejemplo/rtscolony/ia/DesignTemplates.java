package com.ejemplo.rtscolony.ia;

import com.ejemplo.rtscolony.RtsColony;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Guarda un plano como estructura del mundo (generated/rtscolony/structures), sano e infectado. */
public final class DesignTemplates {
    public static void save(ServerLevel level, String id, Blueprint plan) {
        save(level, id, plan, false);
        save(level, id + "_inf", plan, true);
    }

    private static void save(ServerLevel level, String name, Blueprint plan, boolean infected) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, name);
        var manager = level.getStructureManager();
        StructureTemplate template = manager.getOrCreate(id);
        template.load(BuiltInRegistries.BLOCK.asLookup(), toNbt(plan, infected));
        if (!manager.save(id)) throw new IllegalStateException("No se pudo guardar el diseño en el mundo");
    }

    private static CompoundTag toNbt(Blueprint plan, boolean infected) {
        Map<Blueprint.Block, Integer> palette = new LinkedHashMap<>();
        ListTag blocks = new ListTag();
        for (int y = 0; y < plan.height; y++) {
            for (int z = 0; z < plan.side; z++) {
                for (int x = 0; x < plan.side; x++) {
                    Blueprint.Block block = infected ? plan.infected(x, y, z) : plan.get(x, y, z);
                    CompoundTag entry = new CompoundTag();
                    entry.put("pos", ints(x, y, z));
                    entry.putInt("state", palette.computeIfAbsent(block, k -> palette.size()));
                    blocks.add(entry);
                }
            }
        }
        ListTag states = new ListTag();
        for (Blueprint.Block block : palette.keySet()) {
            CompoundTag state = new CompoundTag();
            state.putString("Name", "minecraft:" + block.name());
            if (!block.props().isEmpty()) {
                CompoundTag props = new CompoundTag();
                block.props().forEach(props::putString);
                state.put("Properties", props);
            }
            states.add(state);
        }
        CompoundTag root = new CompoundTag();
        root.put("size", ints(plan.side, plan.height, plan.side));
        root.put("palette", states);
        root.put("blocks", blocks);
        root.put("entities", new ListTag());
        return root;
    }

    private static ListTag ints(int... values) {
        ListTag list = new ListTag();
        for (int v : values) list.add(IntTag.valueOf(v));
        return list;
    }
}
