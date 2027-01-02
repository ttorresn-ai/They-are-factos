package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/** Boca de salida del Portal: un hueco por objeto, solo para sacar (embudos de Create, tolvas). */
record NetherOutput(ServerLevel level, BlockPos pos) implements IItemHandler {
    private Colony colony() {
        return Colony.get(level.getServer().overworld());
    }

    private ItemStack stack(int slot, int amount) {
        String id = Nether.ITEMS[slot];
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        if (item == Items.AIR) return ItemStack.EMPTY;
        int n = Math.min(amount, colony().netherStored(pos, id));
        if (n <= 0) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        stack.setCount(Math.min(n, stack.getMaxStackSize()));
        return stack;
    }

    @Override
    public int getSlots() {
        return Nether.ITEMS.length;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return stack(slot, 64);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack out = stack(slot, amount);
        if (!simulate && !out.isEmpty()) colony().netherTake(Nether.ITEMS[slot], out.getCount());
        return out;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return stack;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return false;
    }
}
