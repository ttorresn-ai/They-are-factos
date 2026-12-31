package com.ejemplo.rtscolony.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Lleva FronteraField al generador de ruido. Con climate=false da la densidad del terreno; con true, un valor
 * de "humedad" por zona para que la fuente de biomas multi_noise elija el bioma.
 * La semilla sale del ruido rtscolony:frontera_semilla, que el juego siembra con la semilla del mundo antes
 * de generar el primer chunk.
 */
public record FronteraDensity(DensityFunction.NoiseHolder noise, boolean climate) implements DensityFunction {
    public static final MapCodec<FronteraDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(FronteraDensity::noise),
            Codec.BOOL.fieldOf("climate").forGetter(FronteraDensity::climate)
    ).apply(i, FronteraDensity::new));
    private static final KeyDispatchDataCodec<FronteraDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    public static long seedOf(double a, double b, double c) {
        return Double.doubleToLongBits(a) * 31 * 31 + Double.doubleToLongBits(b) * 31 + Double.doubleToLongBits(c);
    }

    public static long seedOf(NormalNoise n) {
        return seedOf(n.getValue(0.5, 0, 0.5), n.getValue(17.3, 0, -4.1), n.getValue(-9.7, 0, 23.9));
    }

    /** Última columna calculada por hilo: el generador pide todas las alturas de una columna seguidas. */
    private static final class Cache {
        final long[] keys = new long[1024];
        final long[] seeds = new long[1024];
        final FronteraField.Column[] values = new FronteraField.Column[1024];
    }

    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

    private FronteraField.Column column(int x, int z) {
        long seed = seedOf(noise.getValue(0.5, 0, 0.5), noise.getValue(17.3, 0, -4.1), noise.getValue(-9.7, 0, 23.9));
        long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        int slot = (x & 31) | ((z & 31) << 5);
        Cache cache = CACHE.get();
        if (cache.values[slot] == null || cache.keys[slot] != key || cache.seeds[slot] != seed) {
            cache.values[slot] = new FronteraField(seed).column(x, z);
            cache.keys[slot] = key;
            cache.seeds[slot] = seed;
        }
        return cache.values[slot];
    }

    @Override
    public double compute(FunctionContext context) {
        FronteraField.Column c = column(context.blockX(), context.blockZ());
        if (climate) {
            return switch (c.zone()) {
                case WATER, SHORE -> -0.6;
                case WOODS -> 0.4;
                case THICKET -> 0.8;
                default -> 0.0;
            };
        }
        return Math.max(-1, Math.min(1, c.height() - context.blockY()));
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new FronteraDensity(visitor.visitNoise(noise), climate));
    }

    @Override
    public double minValue() {
        return -1;
    }

    @Override
    public double maxValue() {
        return 1;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
