package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Censo del ejército, colas de entrenamiento y puntos de reunión. Se guarda dentro de la colonia. */
final class Garrison {
    static final int MAX_QUEUE = 5;

    /** Edificio, por su celda noroeste. */
    record Site(int cx, int cz) {}

    static final class Job {
        final UnitKind kind;
        final UUID owner;
        int left;

        Job(UnitKind kind, UUID owner, int left) {
            this.kind = kind;
            this.owner = owner;
            this.left = left;
        }
    }

    /** Tropas vivas, incluidas las que están en zonas sin cargar. */
    final Map<UUID, UnitKind> roster = new HashMap<>();
    final Map<Site, List<Job>> queues = new LinkedHashMap<>();
    final Map<Site, BlockPos> rally = new HashMap<>();

    /** Plazas ocupadas, contando lo que está en cola. */
    int used() {
        int total = 0;
        for (UnitKind kind : roster.values()) total += kind.supply();
        for (List<Job> queue : queues.values()) {
            for (Job job : queue) total += job.kind.supply();
        }
        return total;
    }

    int upkeep() {
        return roster.values().stream().mapToInt(UnitKind::upkeep).sum();
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag units = new ListTag();
        roster.forEach((id, kind) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            e.putString("kind", kind.name());
            units.add(e);
        });
        tag.put("roster", units);
        ListTag jobs = new ListTag();
        queues.forEach((site, queue) -> queue.forEach(job -> {
            CompoundTag e = new CompoundTag();
            e.putInt("x", site.cx());
            e.putInt("z", site.cz());
            e.putString("kind", job.kind.name());
            e.putUUID("owner", job.owner);
            e.putInt("left", job.left);
            jobs.add(e);
        }));
        tag.put("jobs", jobs);
        ListTag points = new ListTag();
        rally.forEach((site, pos) -> {
            CompoundTag e = new CompoundTag();
            e.putInt("x", site.cx());
            e.putInt("z", site.cz());
            e.putLong("pos", pos.asLong());
            points.add(e);
        });
        tag.put("rally", points);
        return tag;
    }

    void load(CompoundTag tag) {
        for (Tag t : tag.getList("roster", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            roster.put(e.getUUID("id"), UnitKind.valueOf(e.getString("kind")));
        }
        for (Tag t : tag.getList("jobs", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            queues.computeIfAbsent(new Site(e.getInt("x"), e.getInt("z")), s -> new ArrayList<>())
                    .add(new Job(UnitKind.valueOf(e.getString("kind")), e.getUUID("owner"), e.getInt("left")));
        }
        for (Tag t : tag.getList("rally", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            rally.put(new Site(e.getInt("x"), e.getInt("z")), BlockPos.of(e.getLong("pos")));
        }
    }
}
