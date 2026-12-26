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
    /** Colores ya en formato ABGR, 16x16 por chunk. */
    private static final Map<Long, int[]> CHUNKS = new HashMap<>();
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
                int[] colors = new int[256];
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                        pos.set(cx * 16 + x, y, cz * 16 + z);
                        int rgb = chunk.getBlockState(pos).getMapColor(mc.level, pos).col;
                        colors[z * 16 + x] = 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF;
                    }
                }
                CHUNKS.put(ChunkPos.asLong(cx, cz), colors);
            }
        }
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
            for (int px = 0; px < SIZE; px++) {
                int bx = (int) Math.floor(centerX + (px - SIZE / 2) * blocks);
                for (int pz = 0; pz < SIZE; pz++) {
                    int bz = (int) Math.floor(centerZ + (pz - SIZE / 2) * blocks);
                    int[] colors = CHUNKS.get(ChunkPos.asLong(bx >> 4, bz >> 4));
                    image.setPixelRGBA(px, pz, colors == null ? 0xFF181818 : colors[(bz & 15) * 16 + (bx & 15)]);
                }
            }
            texture.upload();
        }
        int s = (int) side;
        graphics.blit(ID, (width - s) / 2, (height - s) / 2, s, s, 0, 0, SIZE, SIZE, SIZE, SIZE);
    }
}
