package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.MapRelief;
import com.ejemplo.rtscolony.MapRepaint;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Mapa cenital del terreno explorado. Vive en memoria: se borra al salir del mundo. */
final class MapView {
    private static final int SIZE = 256;
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("rtscolony", "mapa");
    /** Colores (ya en formato ABGR) y alturas, 16x16 por chunk. */
    private record Tile(int[] colors, int[] heights) {}

    /** Mapa de chunks sin boxeo de Long en cada consulta del relieve (clave = ChunkPos.asLong). */
    private static final class TileMap {
        private long[] keys = new long[256];
        private Tile[] values = new Tile[256];
        private int size;

        private static int slot(long key, int mask) {
            long h = key * 0x9E3779B97F4A7C15L;
            h ^= h >>> 32;
            return (int) h & mask;
        }

        Tile get(long key) {
            int mask = keys.length - 1;
            int i = slot(key, mask);
            while (values[i] != null) {
                if (keys[i] == key) return values[i];
                i = (i + 1) & mask;
            }
            return null;
        }

        void put(long key, Tile value) {
            if ((size + 1) * 10 > keys.length * 7) resize();
            int mask = keys.length - 1;
            int i = slot(key, mask);
            while (values[i] != null) {
                if (keys[i] == key) {
                    values[i] = value;
                    return;
                }
                i = (i + 1) & mask;
            }
            keys[i] = key;
            values[i] = value;
            size++;
        }

        private void resize() {
            long[] oldKeys = keys;
            Tile[] oldValues = values;
            keys = new long[oldKeys.length * 2];
            values = new Tile[oldValues.length * 2];
            size = 0;
            for (int i = 0; i < oldValues.length; i++) {
                if (oldValues[i] != null) put(oldKeys[i], oldValues[i]);
            }
        }

        void clear() {
            Arrays.fill(values, null);
            size = 0;
        }
    }

    private static final TileMap CHUNKS = new TileMap();
    private static final MapRepaint REPAINT = new MapRepaint();
    private static DynamicTexture texture;
    private static long nextScan;
    private static final int[] BX = new int[SIZE];
    private static final int[] BZ = new int[SIZE];

    static void clear() {
        CHUNKS.clear();
        REPAINT.invalidate();
    }

    /** Recorre los chunks cargados alrededor del jugador, como mucho una vez por segundo. */
    static void scan(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now < nextScan) return;
        nextScan = now + 1000;
        int radius = mc.options.getEffectiveRenderDistance();
        ChunkPos center = mc.player.chunkPosition();
        boolean changed = false;
        for (int cx = center.x - radius; cx <= center.x + radius; cx++) {
            for (int cz = center.z - radius; cz <= center.z + radius; cz++) {
                LevelChunk chunk = mc.level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                int[] colors = new int[256], heights = new int[256];
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                        pos.set(cx * 16 + x, y, cz * 16 + z);
                        int rgb = chunk.getBlockState(pos).getMapColor(mc.level, pos).col;
                        heights[z * 16 + x] = y;
                        colors[z * 16 + x] = MapRelief.abgr(rgb);
                    }
                }
                long key = ChunkPos.asLong(cx, cz);
                Tile old = CHUNKS.get(key);
                if (old != null && Arrays.equals(old.colors(), colors) && Arrays.equals(old.heights(), heights)) {
                    continue; // el chunk no cambió: no invalida el mapa
                }
                CHUNKS.put(key, new Tile(colors, heights));
                changed = true;
            }
        }
        if (changed) REPAINT.markDirty();
    }

    /**
     * Color con relieve: la luz viene del noroeste (laderas claras u oscuras), lo alto se aclara,
     * lo hondo se oscurece y una línea marca cada curva de nivel.
     */
    private static int pixel(int x, int z, int step) {
        Tile tile = CHUNKS.get(ChunkPos.asLong(x >> 4, z >> 4));
        if (tile == null) return MapRelief.UNKNOWN;
        int i = (z & 15) * 16 + (x & 15), h = tile.heights()[i];
        int before = height(x - step, z - step, h);
        int west = height(x - step, z, h);
        int north = height(x, z - step, h);
        return MapRelief.pixelColor(tile.colors()[i], h, before, west, north, step);
    }

    /** Altura de una columna; si no está explorada, la que se pasa (así no inventa pendientes). */
    private static int height(int x, int z, int unknown) {
        Tile tile = CHUNKS.get(ChunkPos.asLong(x >> 4, z >> 4));
        return tile == null ? unknown : tile.heights()[(z & 15) * 16 + (x & 15)];
    }

    /** Pinta el mapa cubriendo la pantalla; scale = píxeles de interfaz por bloque. */
    static void draw(GuiGraphics graphics, int width, int height, double centerX, double centerZ, double scale) {
        if (texture == null) {
            texture = new DynamicTexture(SIZE, SIZE, false);
            Minecraft.getInstance().getTextureManager().register(ID, texture);
        }
        double side = Math.max(width, height);
        int s = (int) side;
        if (REPAINT.shouldPaint(System.currentTimeMillis(), s, centerX, centerZ, scale)) {
            NativeImage image = texture.getPixels();
            double blocks = side / scale / SIZE; // bloques por píxel de la textura
            int step = MapRelief.blockStep(blocks); // distancia al vecino con el que se compara
            for (int px = 0; px < SIZE; px++) {
                BX[px] = (int) Math.floor(centerX + (px - SIZE / 2) * blocks);
            }
            for (int pz = 0; pz < SIZE; pz++) {
                BZ[pz] = (int) Math.floor(centerZ + (pz - SIZE / 2) * blocks);
            }
            for (int pz = 0; pz < SIZE; pz++) {
                int bz = BZ[pz];
                for (int px = 0; px < SIZE; px++) {
                    image.setPixelRGBA(px, pz, pixel(BX[px], bz, step));
                }
            }
            texture.upload();
        }
        graphics.blit(ID, (width - s) / 2, (height - s) / 2, s, s, 0, 0, SIZE, SIZE, SIZE, SIZE);
    }
}
