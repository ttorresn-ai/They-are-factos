package com.ejemplo.rtscolony.client;

/** Generado por tools/civiles.py. No editar a mano. */
final class CivilParts {
    record Part(String name, String bone, int u, int v, int x, int y, int z, int w, int h, int d, float grow,
                int pivotY, int pivotZ, float tilt) {}

    static final int TEXTURE_SIZE = 128;

    static final Part[] ALL = {
            new Part("casco", "head", 0, 32, -4, -9, -4, 8, 3, 8, 0.55F, 0, 0, 0F),
            new Part("lampara", "head", 112, 22, -1, -9, -6, 2, 2, 1, 0.1F, 0, 0, 0F),
            new Part("gafas", "head", 50, 66, -4, -7, -5, 8, 2, 1, 0.1F, 0, 0, 0F),
            new Part("gorra", "head", 32, 43, -4, -9, -4, 8, 2, 8, 0.35F, 0, 0, 0F),
            new Part("ala_paja", "head", 64, 14, -6, -8, -6, 12, 1, 12, 0F, 0, 0, 0F),
            new Part("copa_paja", "head", 32, 32, -4, -11, -4, 8, 3, 8, 0.1F, 0, 0, 0F),
            new Part("capucha", "head", 64, 27, -4, -9, -4, 8, 3, 9, 0.6F, 0, 0, 0F),
            new Part("cofia", "head", 0, 54, -3, -10, -3, 6, 2, 5, 0.15F, 0, 0, 0F),
            new Part("ala_copa", "head", 64, 39, -5, -9, -5, 10, 1, 10, 0F, 0, 0, 0F),
            new Part("copa_alta", "head", 98, 27, -3, -14, -3, 6, 5, 6, 0.2F, 0, 0, 0F),
            new Part("lentes", "head", 0, 67, -4, -5, -5, 8, 2, 1, 0.05F, 0, 0, 0F),
            new Part("melena", "head", 64, 0, -4, -7, 3, 8, 12, 2, 0.2F, 0, 0, 0F),
            new Part("mechon_i", "head", 84, 0, 3, -6, -4, 1, 10, 3, 0.2F, 0, 0, 0F),
            new Part("mechon_d", "head", 92, 0, -4, -6, -4, 1, 10, 3, 0.2F, 0, 0, 0F),
            new Part("cadera", "body", 32, 53, -5, 9, -2, 10, 4, 4, 0.3F, 0, 0, 0F),
            new Part("falda", "body", 64, 50, -5, 12, -2, 10, 5, 4, 0.5F, 0, 0, 0F),
            new Part("barba", "head", 114, 65, -3, -2, -5, 6, 2, 1, 0.05F, 0, 0, 0F),
            new Part("hombros", "body", 0, 61, -5, 0, -2, 10, 2, 4, 0.12F, 0, 0, 0F),
            new Part("mochila", "body", 110, 0, -3, 1, 2, 6, 8, 3, 0.1F, 0, 0, 0F),
            new Part("manta", "body", 28, 61, -4, -1, 2, 8, 3, 3, 0.2F, 0, 0, 0F),
            new Part("delantal", "body", 104, 38, -4, 5, -3, 8, 10, 1, 0.05F, 0, 0, 0F),
            new Part("aljaba", "body", 100, 0, -1, -2, 2, 3, 11, 2, 0.1F, 0, 0, 0F),
            new Part("bolso", "body", 118, 19, 3, 8, -3, 3, 4, 2, 0.2F, 0, 0, 0F),
            new Part("libro", "body", 104, 49, -6, 8, -2, 2, 5, 4, 0.1F, 0, 0, 0F),
            new Part("bufanda", "body", 92, 58, -4, 0, -2, 8, 3, 4, 0.6F, 0, 0, 0F),
            new Part("catalejo", "body", 118, 11, 4, 9, -2, 2, 6, 2, 0.1F, 0, 0, 0F),
            new Part("pecho", "body", 60, 59, -4, 0, 0, 8, 4, 3, 0.45F, 1, -3, -0.5F),
            new Part("banda", "body", 112, 11, -4, 1, -3, 2, 10, 1, -0.05F, 0, 0, 0F),
            new Part("medallon", "body", 122, 25, -1, 5, -4, 2, 2, 1, 0.1F, 0, 0, 0F),
            new Part("gorra_mando", "head", 0, 43, -4, -11, -4, 8, 3, 8, 0.45F, 0, 0, 0F),
            new Part("visera", "head", 18, 67, -4, -8, -6, 8, 1, 2, 0.1F, 0, 0, 0F),
            new Part("insignia", "head", 122, 28, -1, -10, -6, 2, 2, 1, 0.05F, 0, 0, 0F),
            new Part("hombrera_i", "left_arm", 82, 65, -1, -3, -2, 4, 2, 4, 0.35F, 0, 0, 0F),
            new Part("hombrera_d", "right_arm", 98, 65, -3, -3, -2, 4, 2, 4, 0.35F, 0, 0, 0F),
            new Part("medallas", "body", 116, 49, 1, 2, -3, 3, 2, 1, -0.1F, 0, 0, 0F)
    };

    static final String[] FEMALE = {"melena", "mechon_i", "mechon_d", "pecho", "cadera", "falda"};
    static final String[] MALE = {"barba", "hombros"};
    /** Escalas: torso x, torso z, brazo x, brazo z. */
    static final float[] FEMALE_BUILD = {0.86F, 0.94F, 0.72F, 0.78F};
    static final float[] MALE_BUILD = {1.14F, 1.1F, 1.24F, 1.18F};

    /** Accesorios de cada oficio, en el orden de CivilProfile.Trade. Los de cada sexo van aparte. */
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
            {"gorra_mando", "visera", "insignia", "hombrera_i", "hombrera_d", "medallas"},
            {"gorra", "delantal", "manta"},
            {"cofia", "delantal", "bolso"},
            {"capucha", "delantal", "mochila"},
            {"gorra", "gafas", "catalejo"},
            {"lentes", "libro", "bufanda"},
            {"copa_paja", "bufanda", "bolso"}
    };

    private CivilParts() {}
}
