package com.ejemplo.rtscolony.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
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
    private static final int SEA = 63, CONTOUR = 8; // nivel del mar y bloques entre curvas de nivel
    /** Colores (ya en formato ABGR) y alturas, 16x16 por chunk. */
    private record Tile(int[] colors, int[] heights) {}
    private static final Map<Long, Tile> CHUNKS = new HashMap<>();
    private static DynamicTexture texture;
    private static long nextScan, nextPaint;

    static void clear() {
        CHUNKS.clear();
    }

    /** Recorre los chunks cargados alrededor del jugador, como mucho una vez por segundo. */
    static void scan(Minecraft mc) {
        if (System.currentTimeMillis() < nextScan) return;
        nextScan = System.currentTimeMillis() + 1000;
        int radius = mc.options.getEffectiveRenderDistance();
        ChunkPos center = mc.player.chunkPosition();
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
                        colors[z * 16 + x] = 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF;
                    }
                }
                CHUNKS.put(ChunkPos.asLong(cx, cz), new Tile(colors, heights));
            }
        }
    }

    /**
     * Color con relieve: la luz viene del noroeste (laderas claras u oscuras), lo alto se aclara,
     * lo hondo se oscurece y una línea marca cada curva de nivel.
     */
    private static int pixel(int x, int z, int step) {
        Tile tile = CHUNKS.get(ChunkPos.asLong(x >> 4, z >> 4));
        if (tile == null) return 0xFF181818;
        int i = (z & 15) * 16 + (x & 15), h = tile.heights()[i];
        int before = height(x - step, z - step, h);
        double slope = (h - before) / (double) step;
        double light = 1 + Math.max(-0.4, Math.min(0.35, slope * 0.25))
                + Math.max(-0.2, Math.min(0.3, (h - SEA) * 0.006));
        int level = Math.floorDiv(h, CONTOUR);
        if (level > Math.floorDiv(height(x - step, z, h), CONTOUR)
                || level > Math.floorDiv(height(x, z - step, h), CONTOUR)) {
            light *= 0.7;
        }
        int color = tile.colors()[i], out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            out |= Math.min(255, (int) ((color >> shift & 0xFF) * light)) << shift;
        }
        return out;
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
        if (System.currentTimeMillis() >= nextPaint) {
            nextPaint = System.currentTimeMillis() + 50;
            NativeImage image = texture.getPixels();
            double blocks = side / scale / SIZE; // bloques por píxel de la textura
            int step = Math.max(1, (int) Math.round(blocks)); // distancia al vecino con el que se compara
            for (int px = 0; px < SIZE; px++) {
                int bx = (int) Math.floor(centerX + (px - SIZE / 2) * blocks);
                for (int pz = 0; pz < SIZE; pz++) {
                    int bz = (int) Math.floor(centerZ + (pz - SIZE / 2) * blocks);
                    image.setPixelRGBA(px, pz, pixel(bx, bz, step));
                }
            }
            texture.upload();
        }
        int s = (int) side;
        graphics.blit(ID, (width - s) / 2, (height - s) / 2, s, s, 0, 0, SIZE, SIZE, SIZE, SIZE);
    }
}
