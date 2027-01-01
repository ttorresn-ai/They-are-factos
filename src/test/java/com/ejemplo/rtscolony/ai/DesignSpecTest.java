package com.ejemplo.rtscolony.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DesignSpecTest {
    @Test
    void parsesValidDesignAndFillsBaseFloor() {
        String json = """
                {"nombre":"Torre Rara","ops":[
                  ["paredes",0,1,0,4,4,4,"stone_bricks"],
                  ["tejado",0,5,0,4,4,"x","deepslate_bricks"],
                  ["bloque",2,1,4,"air"],
                  ["bloque",2,2,4,"air"]
                ]}""";
        DesignSpec.Design d = DesignSpec.parse(json, 5);
        assertEquals("Torre Rara", d.name());
        assertEquals(5, d.side());
        assertEquals("smooth_stone", d.blocks()[0][0][0]);
        assertTrue(d.solid() > 40);
        assertTrue(d.height() > 5);
        assertTrue(d.wood() >= 30 && d.wood() <= 1500);
        assertTrue(d.stone() >= 50 && d.stone() <= 2500);
    }

    @Test
    void unknownBlockFallsBackAndOutOfRangeOpsAreIgnored() {
        String json = """
                {"nombre":"Prueba","ops":[
                  ["llenar",0,1,0,4,3,4,"stone_bricks"],
                  ["bloque",2,2,2,"bedrock"],
                  ["bloque",99,99,99,"bedrock"],
                  ["basura",1,2,3]
                ]}""";
        DesignSpec.Design d = DesignSpec.parse(json, 5);
        assertEquals("stone_bricks", d.blocks()[2][2][2]);
    }

    @Test
    void rejectsEmptyOrTinyDesigns() {
        assertThrows(IllegalArgumentException.class, () -> DesignSpec.parse("sin json", 5));
        assertThrows(IllegalArgumentException.class, () -> DesignSpec.parse("{\"ops\":[]}", 5));
        assertThrows(IllegalArgumentException.class,
                () -> DesignSpec.parse("{\"ops\":[[\"bloque\",0,1,0,\"stone\"]]}", 5));
    }

    @Test
    void sanitizesNameAndCapsLength() {
        String json = "{\"nombre\":\"  Torre\\u0001 con un nombre larguísimo que no cabe  \","
                + "\"ops\":[[\"llenar\",0,1,0,3,4,3,\"stone_bricks\"]]}";
        DesignSpec.Design d = DesignSpec.parse(json, 4);
        assertEquals(28, d.name().length());
        assertTrue(!d.name().contains("\u0001"));
    }
}
