package com.ejemplo.rtscolony;

/**
 * Catálogo puro de frases de sabor de los civiles, en español y con tono de Frontera.
 * La selección es determinista con semilla y nunca repite la frase anterior.
 */
public final class CivilCharla {
    public enum Tema { SALUDO, QUEJA, MIEDO_HORDA, ORGULLO, EDIFICIO }

    public record Frase(Tema tema, String texto) {}

    private static final String[][] FRASES = {
            { // SALUDO
                    "Buenos días. Si viene a ayudar, el martillo está donde lo dejé.",
                    "Saludos, forastero. Aquí todavía se saluda antes de disparar.",
                    "¿Trae noticias de fuera o solo polvo en las botas?",
                    "Buenas. Si busca al Alcalde, está donde siempre: contando hasta el último clavo.",
                    "Hola. Cuidado con el barro: debajo hay más chatarra que camino."
            },
            { // QUEJA
                    "La comida escasea y las raciones cada vez parecen más pequeñas.",
                    "Estos turnos no terminan nunca y la herramienta ya pide descanso.",
                    "El polvo se mete en todas partes, hasta en el pan.",
                    "Faltan manos para tanto trabajo y sobran órdenes para pocas manos.",
                    "Si el mantenimiento vuelve a subir, tendremos que pagar con piedras del camino."
            },
            { // MIEDO_HORDA
                    "Anoche oí un cuerno a lo lejos y no pude pegar ojo.",
                    "Si los infectados cruzan el bosque, la muralla del norte tendrá que aguantar.",
                    "No me gusta el silencio cuando cae el sol: siempre anuncia algo malo.",
                    "Dicen que hay un nido más allá de los acantilados; prefiero no comprobarlo.",
                    "Cuando tiemblan las ventanas, ya sé que no es el viento."
            },
            { // ORGULLO
                    "Esta colonia empezó con cuatro tablas y mira cuánto hemos levantado.",
                    "Aunque nos quiten el sueño, nadie nos va a quitar lo que hemos construido.",
                    "El año pasado dormíamos en ruinas; hoy tenemos muralla y nombre propio.",
                    "Cada amanecer que seguimos aquí es una victoria que nadie nos regaló.",
                    "Somos pocos, pero somos tercos: la Frontera no nos va a tragar."
            },
            { // EDIFICIO
                    "La Escuela ya tiene pizarra nueva; los críos aprenden rápido.",
                    "El Hospital no da abasto, pero al menos cura mejor que las vendas viejas.",
                    "El Ayuntamiento necesita más piedra antes de que se caiga el tejado.",
                    "En el Laboratorio huelen a azufre hasta en la calle; buena señal, dicen.",
                    "La Torre del Radar no descansa; ojalá nosotros tuviéramos su aguante."
            }
    };

    private CivilCharla() {}

    /** Copia de las frases de un tema, para consultas y pruebas. */
    public static String[] frases(Tema tema) {
        return FRASES[tema.ordinal()].clone();
    }

    public static int total() {
        int n = 0;
        for (String[] lista : FRASES) n += lista.length;
        return n;
    }

    /** Elige una frase del tema indicado; si coincide con la anterior, toma la siguiente. */
    public static String frase(Tema tema, int seed, String anterior) {
        String[] lista = FRASES[tema.ordinal()];
        int i = Math.floorMod(mezclar(seed), lista.length);
        String texto = lista[i];
        if (texto.equals(anterior)) texto = lista[(i + 1) % lista.length];
        return texto;
    }

    /** Elige tema y frase de forma determinista con la semilla y evita repetir la anterior. */
    public static Frase elegir(int seed, String anterior) {
        Tema[] temas = Tema.values();
        Tema tema = temas[Math.floorMod(mezclar(seed ^ 0x5F356495), temas.length)];
        String texto = frase(tema, seed + tema.ordinal() * 0x3C6EF372, anterior);
        return new Frase(tema, texto);
    }

    public static Frase elegir(int seed) {
        return elegir(seed, null);
    }

    private static int mezclar(int seed) {
        int x = seed * 0x9E3779B9;
        x ^= x >>> 16;
        x *= 0x85EBCA6B;
        x ^= x >>> 13;
        return x;
    }
}
