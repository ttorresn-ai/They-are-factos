package com.ejemplo.rtscolony.client;

/** Generado por tools/civiles.py. No editar a mano. */
final class CivilParts {
    record Part(String name, String bone, int u, int v, int x, int y, int z, int w, int h, int d, float grow,
                int pivotY, int pivotZ, float tilt) {}

    static final int TEXTURE_SIZE = 128;

    static final Part[] ALL = {
            new Part("casco", "head", 64, 25, -4, -9, -4, 8, 3, 8, 0.55F, 0, 0, 0F),
            new Part("lampara", "head", 122, 11, -1, -9, -6, 2, 2, 1, 0.1F, 0, 0, 0F),
            new Part("gafas", "head", 58, 54, -4, -7, -5, 8, 2, 1, 0.1F, 0, 0, 0F),
            new Part("gorra", "head", 0, 43, -4, -9, -4, 8, 2, 8, 0.35F, 0, 0, 0F),
            new Part("ala_paja", "head", 64, 0, -6, -8, -6, 12, 1, 12, 0F, 0, 0, 0F),
            new Part("copa_paja", "head", 96, 25, -4, -11, -4, 8, 3, 8, 0.1F, 0, 0, 0F),
            new Part("capucha", "head", 64, 13, -4, -9, -4, 8, 3, 9, 0.6F, 0, 0, 0F),
            new Part("cofia", "head", 52, 47, -3, -10, -3, 6, 2, 5, 0.15F, 0, 0, 0F),
            new Part("ala_copa", "head", 0, 32, -5, -9, -5, 10, 1, 10, 0F, 0, 0, 0F),
            new Part("copa_alta", "head", 98, 13, -3, -14, -3, 6, 5, 6, 0.2F, 0, 0, 0F),
            new Part("lentes", "head", 76, 54, -4, -5, -5, 8, 2, 1, 0.05F, 0, 0, 0F),
            new Part("melena", "head", 40, 32, -4, -7, 3, 8, 9, 2, 0.15F, 0, 0, 0F),
            new Part("mochila", "body", 60, 36, -3, 1, 2, 6, 8, 3, 0.1F, 0, 0, 0F),
            new Part("manta", "body", 98, 47, -4, -1, 2, 8, 3, 3, 0.2F, 0, 0, 0F),
            new Part("delantal", "body", 78, 36, -4, 5, -3, 8, 10, 1, 0.05F, 0, 0, 0F),
            new Part("aljaba", "body", 112, 0, -1, -2, 2, 3, 11, 2, 0.1F, 0, 0, 0F),
            new Part("bolso", "body", 32, 52, 3, 8, -3, 3, 4, 2, 0.2F, 0, 0, 0F),
            new Part("libro", "body", 32, 43, -6, 8, -2, 2, 5, 4, 0.1F, 0, 0, 0F),
            new Part("bufanda", "body", 74, 47, -4, 0, -2, 8, 3, 4, 0.6F, 0, 0, 0F),
            new Part("catalejo", "body", 44, 43, 4, 9, -2, 2, 6, 2, 0.1F, 0, 0, 0F),
            new Part("pecho", "body", 0, 53, -4, 0, 0, 8, 4, 2, -0.02F, 1, -2, -0.42F),
            new Part("banda", "body", 122, 0, -4, 1, -3, 2, 10, 1, -0.05F, 0, 0, 0F),
            new Part("medallon", "body", 122, 14, -1, 5, -4, 2, 2, 1, 0.1F, 0, 0, 0F),
            new Part("gorra_mando", "head", 96, 36, -4, -11, -4, 8, 3, 8, 0.45F, 0, 0, 0F),
            new Part("visera", "head", 58, 57, -4, -8, -6, 8, 1, 2, 0.1F, 0, 0, 0F),
            new Part("insignia", "head", 122, 17, -1, -10, -6, 2, 2, 1, 0.05F, 0, 0, 0F),
            new Part("hombrera_i", "left_arm", 98, 53, -1, -3, -2, 4, 2, 4, 0.35F, 0, 0, 0F),
            new Part("hombrera_d", "right_arm", 42, 54, -3, -3, -2, 4, 2, 4, 0.35F, 0, 0, 0F),
            new Part("medallas", "body", 52, 43, 1, 2, -3, 3, 2, 1, -0.1F, 0, 0, 0F)
    };

    /** Accesorios de cada oficio, en el orden de CivilProfile.Trade. "melena" y "pecho" van aparte. */
    static final String[][] WORN = {
            {"casco", "lampara", "mochila"},
            {"gafas", "gorra", "delantal"},
            {"ala_paja", "copa_paja", "delantal"},
            {"capucha", "aljaba", "manta"},
            {"cofia", "bolso"},
            {"ala_copa", "copa_alta", "bolso"},
            {"lentes", "libro"},
            {"gorra", "bufanda", "catalejo", "mochila"},
            {"ala_copa", "copa_alta", "banda", "medallon"},
            {"gorra_mando", "visera", "insignia", "hombrera_i", "hombrera_d", "medallas"}
    };

    private CivilParts() {}
}
