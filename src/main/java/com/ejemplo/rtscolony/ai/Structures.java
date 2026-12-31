package com.ejemplo.rtscolony.ai;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Plano de la IA en el mismo formato NBT que las estructuras del mod. */
public final class Structures {
    private static final int DATA_VERSION = 3955; // 1.21.1

    private Structures() {}

    static CompoundTag write(DesignSpec.Design design) {
        String[][][] b = design.blocks();
        Map<String, Integer> index = new HashMap<>();
        ListTag palette = new ListTag();
        ListTag blocks = new ListTag();
        for (int x = 0; x < design.side(); x++) {
            for (int y = 0; y < design.height(); y++) {
                for (int z = 0; z < design.side(); z++) {
                    String name = b[x][y][z] == null ? "air" : b[x][y][z];
                    CompoundTag state = state(b, x, y, z, name);
                    int id = index.computeIfAbsent(state.toString(), key -> {
                        palette.add(state);
                        return palette.size() - 1;
                    });
                    CompoundTag block = new CompoundTag();
                    block.put("pos", ints(x, y, z));
                    block.putInt("state", id);
                    blocks.add(block);
                }
            }
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", DATA_VERSION);
        tag.put("size", ints(design.side(), design.height(), design.side()));
        tag.put("palette", palette);
        tag.put("blocks", blocks);
        tag.put("entities", new ListTag());
        return tag;
    }

    /** Paneles, rejas y vallas se conectan a sus vecinos, porque se colocan sin actualizar formas. */
    private static CompoundTag state(String[][][] b, int x, int y, int z, String name) {
        CompoundTag state = new CompoundTag();
        state.putString("Name", "minecraft:" + name);
        CompoundTag props = new CompoundTag();
        if (name.endsWith("_pane") || name.equals("iron_bars") || name.endsWith("_fence")) {
            int[][] sides = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};
            String[] names = {"north", "south", "east", "west"};
            for (int i = 0; i < 4; i++) {
                int nx = x + sides[i][0], nz = z + sides[i][1];
                boolean joined = nx >= 0 && nz >= 0 && nx < b.length && nz < b.length && b[nx][y][nz] != null
                        && !b[nx][y][nz].equals("air") && !DesignSpec.isLamp(b[nx][y][nz]);
                props.putString(names[i], String.valueOf(joined));
            }
        } else if (name.endsWith("_leaves")) {
            props.putString("persistent", "true");
        } else if (name.equals("end_rod")) {
            props.putString("facing", "up");
        }
        if (!props.isEmpty()) state.put("Properties", props);
        return state;
    }

    private static ListTag ints(int x, int y, int z) {
        ListTag list = new ListTag();
        list.add(IntTag.valueOf(x));
        list.add(IntTag.valueOf(y));
        list.add(IntTag.valueOf(z));
        return list;
    }

    /** name: "diseno_ID" o "diseno_ID_inf". */
    public static StructureTemplate template(ServerLevel level, String name) {
        boolean infected = name.endsWith("_inf");
        int id = Integer.parseInt(name.split("_")[1]);
        AiData.Plan plan = AiData.get(level).plan(id);
        if (plan == null) throw new IllegalStateException("Falta el plano " + id);
        CompoundTag tag = plan.structure();
        if (infected) {
            tag = tag.copy();
            Random random = new Random(id);
            ListTag palette = tag.getList("palette", 10);
            int web = palette.size();
            CompoundTag cobweb = new CompoundTag();
            cobweb.putString("Name", "minecraft:cobweb");
            palette.add(cobweb);
            CompoundTag sculk = new CompoundTag();
            sculk.putString("Name", "minecraft:sculk");
            palette.add(sculk);
            for (var entry : tag.getList("blocks", 10)) {
                CompoundTag block = (CompoundTag) entry;
                String current = palette.getCompound(block.getInt("state")).getString("Name");
                if (current.equals("minecraft:air") || random.nextInt(5) != 0) continue;
                block.putInt("state", current.contains("glass") ? web : web + 1);
            }
        }
        StructureTemplate template = new StructureTemplate();
        template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
        return template;
    }
}
