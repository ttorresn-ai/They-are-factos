package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Entrada de FE de la planta: solo recibe, y todo va al almacén de la colonia. */
public record PowerIntake(ServerLevel level, BlockPos pos) implements IEnergyStorage {
    private Colony colony() {
        return Colony.get(level.getServer().overworld());
    }

    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        return colony().receiveEnergy(pos, amount, simulate);
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return colony().energyStored();
    }

    @Override
    public int getMaxEnergyStored() {
        return colony().energyCapacity();
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }
}
