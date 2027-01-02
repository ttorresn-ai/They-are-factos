package com.ejemplo.rtscolony;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Se entrega una sola vez a cada jugador al entrar en un mundo Frontera. */
final class PackInicial {
    private PackInicial() {}

    private static final String DONE = "rtscolony_pack_inicial";

    private record Entry(String id, int count) {}

    private static final Entry[] CREATE = {
        new Entry("create:water_wheel", 4), new Entry("create:shaft", 32), new Entry("create:cogwheel", 16),
        new Entry("create:large_cogwheel", 8), new Entry("create:andesite_casing", 8),
        new Entry("create:belt_connector", 8), new Entry("create:andesite_funnel", 8),
        new Entry("create:mechanical_mixer", 1), new Entry("create:basin", 2),
        new Entry("create:mechanical_press", 1), new Entry("create:crushing_wheel", 2),
        new Entry("create:blaze_burner", 1), new Entry("create:wrench", 1),
        new Entry("rtscolony:extractor", 2), new Entry("rtscolony:muelle", 1),
    };

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer player) || !FronteraHorde.starterPack()
                    || !FronteraHorde.isFrontera(player.server.overworld())) return;
            // PERSISTED_NBT_TAG sobrevive a la muerte: no se repite al reaparecer.
            CompoundTag root = player.getPersistentData();
            CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
            if (kept.getBoolean(DONE)) return;
            kept.putBoolean(DONE, true);
            root.put(Player.PERSISTED_NBT_TAG, kept);
            give(player);
            player.sendSystemMessage(Component.literal("Recibiste el pack inicial: revisa tu inventario."));
        });
    }

    private static void give(ServerPlayer player) {
        add(player, new ItemStack(Items.IRON_HELMET));
        add(player, new ItemStack(Items.IRON_CHESTPLATE));
        add(player, new ItemStack(Items.IRON_LEGGINGS));
        add(player, new ItemStack(Items.IRON_BOOTS));
        add(player, new ItemStack(Items.IRON_SWORD));
        add(player, new ItemStack(Items.BREAD, 64));
        add(player, new ItemStack(Items.COOKED_BEEF, 32));
        add(player, new ItemStack(Items.COAL, 32));
        if (ModList.get().isLoaded("tacz")) {
            com.ejemplo.rtscolony.army.PackArmas.items().forEach(s -> add(player, s));
        }
        if (!ModList.get().isLoaded("create")) return;
        for (Entry entry : CREATE) {
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(entry.id()))
                    .ifPresent(item -> add(player, new ItemStack(item, entry.count())));
        }
    }

    /** Lo que no quepa cae a los pies. */
    private static void add(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false);
    }
}
