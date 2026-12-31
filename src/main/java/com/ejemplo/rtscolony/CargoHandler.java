package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Muelle de un depósito, para embudos de Create. En un depósito remoto solo se puede sacar (cargar
 * el tren); en uno conectado al Ayuntamiento solo se puede meter (descargarlo). Un hueco por recurso.
 */
public record CargoHandler(ServerLevel level, BlockPos pos) implements IItemHandler {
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
        return Economy.Resource.values().length;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        int n = Math.min(64, colony().cargoStored(pos, slot));
        return n <= 0 ? ItemStack.EMPTY : sample(slot).copyWithCount(n);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        int n = Math.min(Math.min(amount, 64), colony().cargoStored(pos, slot));
        if (n <= 0) return ItemStack.EMPTY;
        if (!simulate) colony().cargoTake(pos, slot, n);
        return sample(slot).copyWithCount(n);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
        int n = colony().cargoAdd(pos, slot, stack.getCount(), simulate);
        return n <= 0 ? stack : stack.copyWithCount(stack.getCount() - n);
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return stack.is(sample(slot).getItem());
    }
}
