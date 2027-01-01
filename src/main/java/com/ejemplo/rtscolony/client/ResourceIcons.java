package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.Economy;
import com.ejemplo.rtscolony.RtsColony;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Icono de cada recurso: como objeto (HUD y paneles) y como letra de fuente (tooltips). */
final class ResourceIcons {
    private ResourceIcons() {}

    /** Ver assets/rtscolony/font/recursos.json: un carácter por recurso, en el orden del enum. */
    private static final ResourceLocation FONT =
            ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "recursos");

    static Item item(Economy.Resource r) {
        return switch (r) {
            case WOOD -> Items.OAK_LOG;
            case STONE -> Items.COBBLESTONE;
            case FOOD -> Items.BREAD;
            case GOLD -> Items.GOLD_INGOT;
            case IRON -> Items.IRON_INGOT;
            case COAL -> Items.COAL;
            case COPPER -> Items.COPPER_INGOT;
            case DIAMOND -> Items.DIAMOND;
        };
    }

    static MutableComponent glyph(Economy.Resource r) {
        String c = String.valueOf((char) (0xE001 + r.ordinal()));
        return Component.literal(c).withStyle(s -> s.withFont(FONT).withColor(0xFFFFFF));
    }
}
