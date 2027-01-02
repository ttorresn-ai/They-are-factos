package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Muelle de un depósito, para embudos de Create. Un hueco por recurso.
 * Remoto: solo se saca (cargar el tren). Conectado al Ayuntamiento: se mete (descargarlo);
 * con señal de redstone en el muelle, en cambio, entrega de la ciudad por encima de la reserva.
 * Acepta equivalentes por etiqueta y bloques compactados (valen 9).
 */
public record CargoHandler(ServerLevel level, BlockPos pos) implements IItemHandler {
    private static final int RESOURCES = Economy.Resource.values().length;

    private static ItemStack sample(int slot) {
        return new ItemStack(switch (Economy.Resource.values()[slot]) {
            case WOOD -> Items.OAK_LOG;
            case STONE -> Items.COBBLESTONE;
            case FOOD -> Items.BREAD;
            case GOLD -> Items.GOLD_INGOT;
            case IRON -> Items.IRON_INGOT;
            case COAL -> Items.COAL;
            case COPPER -> Items.COPPER_INGOT;
            case DIAMOND -> Items.DIAMOND;
        });
    }

    private Colony colony() {
        return Colony.get(level.getServer().overworld());
    }

    @Override
    public int getSlots() {
        return RESOURCES + Industria.Producto.values().length;
    }

    private boolean powered() {
        return level.hasNeighborSignal(pos);
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (slot >= RESOURCES) return ItemStack.EMPTY; // los productos solo entran
        int n = Math.min(64, colony().cargoStored(pos, slot, powered()));
        return n <= 0 ? ItemStack.EMPTY : sample(slot).copyWithCount(n);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot >= RESOURCES) return ItemStack.EMPTY;
        int n = Math.min(Math.min(amount, 64), colony().cargoStored(pos, slot, powered()));
        if (n <= 0) return ItemStack.EMPTY;
        if (!simulate) colony().cargoTake(pos, slot, n);
        return sample(slot).copyWithCount(n);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot >= RESOURCES) {
            if (!isItemValid(slot, stack) || powered()) return stack;
            int n = colony().industryAdd(pos, Industria.Producto.values()[slot - RESOURCES], stack.getCount(), simulate);
            return n <= 0 ? stack : stack.copyWithCount(stack.getCount() - n);
        }
        int value = value(slot, stack);
        if (value == 0 || powered()) return stack; // entregando no recibe: evita bucles
        int fits = colony().cargoAdd(pos, slot, stack.getCount() * value, true) / value;
        if (fits <= 0) return stack;
        if (!simulate) colony().cargoAdd(pos, slot, fits * value, false);
        return stack.copyWithCount(stack.getCount() - fits);
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (slot >= RESOURCES) {
            return Industria.active(level) && stack.is(Industria.stack(Industria.Producto.values()[slot - RESOURCES]).getItem());
        }
        return value(slot, stack) > 0;
    }

    /** Cuántas unidades del recurso vale un objeto: 0 si no sirve, 9 si es un bloque compactado. */
    private static int value(int slot, ItemStack s) {
        if (s.isEmpty()) return 0;
        return switch (Economy.Resource.values()[slot]) {
            case WOOD -> s.is(ItemTags.LOGS) ? 1 : 0;
            case STONE -> s.is(Tags.Items.COBBLESTONES) || s.is(Tags.Items.STONES) ? 1 : 0;
            case FOOD -> s.is(Tags.Items.FOODS_BREAD) || s.is(Tags.Items.FOODS_COOKED_MEAT)
                    || s.is(Tags.Items.FOODS_COOKED_FISH) || s.is(Items.BAKED_POTATO) ? 1 : 0;
            case GOLD -> s.is(Tags.Items.INGOTS_GOLD) ? 1 : s.is(Tags.Items.STORAGE_BLOCKS_GOLD) ? 9 : 0;
            case IRON -> s.is(Tags.Items.INGOTS_IRON) ? 1 : s.is(Tags.Items.STORAGE_BLOCKS_IRON) ? 9 : 0;
            case COAL -> s.is(ItemTags.COALS) ? 1 : s.is(Tags.Items.STORAGE_BLOCKS_COAL) ? 9 : 0;
            case COPPER -> s.is(Tags.Items.INGOTS_COPPER) ? 1 : s.is(Tags.Items.STORAGE_BLOCKS_COPPER) ? 9 : 0;
            case DIAMOND -> s.is(Tags.Items.GEMS_DIAMOND) ? 1 : s.is(Tags.Items.STORAGE_BLOCKS_DIAMOND) ? 9 : 0;
        };
    }
}
