package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Modo Historia procedimental (T33): arcos argumentales, misiones secundarias reactivas, recompensas
 * acotadas y crónica viva en español. Es Java puro, sin Minecraft y sin llamadas a la API en tiempo
 * de ejecución: usa plantillas deterministas enriquecidas con perfiles de consejeros inspirados en
 * la IA ({@code AiService.Persona}). La persistencia en el mundo y los avisos de chat viven en
 * {@link HistoriaMundo} (SavedData {@code rtscolony_historia}).
 */
public final class Historia {
    private Historia() {}

    public static final int MAX_ACTIVAS = 3;
    public static final int MAX_HISTORIAL = 30;
    /** Tope blando de recompensa por misión, en unidades totales de recursos. */
    public static final int MAX_RECOMPENSA = 300;
    /** Días de plazo para las misiones reactivas; 0 = sin plazo en las de arco. */
    public static final int DIAS_LATERALES = 4;
    /** Prefijo de las líneas que escribe la crónica viva; el analizador las ignora. */
    public static final String PREFIJO_NARRATIVA = "Crónica viva — ";
    public static final String TITULO = "Modo Historia de la Frontera";
    private static final int RESOURCES = Economy.Resource.values().length;
    private static final int DIAS_COOLDOWN = 1;

    /** Consejeros que firman los textos; nombres y tono alineados con los roles de la IA. */
    public enum Perfil {
        ALCALDE("Alcalde", "cálido y político; le preocupan la vivienda, la comida y el ánimo de la gente"),
        CORONEL("Coronel", "seco y directo; piensa en defensa, tropas y murallas"),
        INGENIERO("Ingeniero", "práctico y algo gruñón; piensa en electricidad, obras y materiales"),
        CIENTIFICO("Científico", "curioso y entusiasta; le apasionan el Laboratorio y las investigaciones"),
        MEDICO("Médico", "sereno y compasivo; vigila la infección y la salud");

        public final String label, estilo;

        Perfil(String label, String estilo) {
            this.label = label;
            this.estilo = estilo;
        }
    }

    /** Tipos de acontecimiento que la crónica viva sabe reconocer en los textos de {@link Cronica}. */
    public enum Evento {
        FUNDACION, INVESTIGACION, HITO, HORDA, HORDA_CONTENIDA, NIDO, BAJA, DERROTA, DESTRUIDO,
        INFECTADO, APAGON, QUIEBRA, SUMINISTROS, SUERTE, NACIMIENTO, DOCTRINA, DIFICULTAD, OTRO
    }

    private static final Evento[] PRIORIDAD = {
            Evento.DERROTA, Evento.QUIEBRA, Evento.APAGON, Evento.HORDA, Evento.HORDA_CONTENIDA,
            Evento.INFECTADO, Evento.DESTRUIDO, Evento.BAJA, Evento.SUMINISTROS, Evento.HITO,
            Evento.INVESTIGACION, Evento.NACIMIENTO, Evento.FUNDACION, Evento.NIDO, Evento.SUERTE,
            Evento.DOCTRINA, Evento.DIFICULTAD, Evento.OTRO
    };

    /** Objetivo medible de una misión; se evalúa siempre contra una {@link Estado}. */
    public enum Objetivo {
        CASAS("casas terminadas"),
        PRODUCTORES("productores activos"),
        LABORATORIOS("Laboratorios activos"),
        BANCOS("Bancos terminados"),
        HOSPITALES("Hospitales activos"),
        ESCUELAS("Escuelas activas"),
        MURALLAS("tramos de muralla"),
        DEFENSAS("defensas en servicio"),
        PLANTAS("plantas de energía"),
        TROPAS("tropas vivas"),
        POBLACION("habitantes"),
        INVESTIGACIONES("investigaciones completadas"),
        RECURSO("reservas del almacén"),
        SUPERVIVENCIA("días en pie"),
        AYUNTAMIENTO("Ayuntamiento en pie"),
        SIN_INFECCION("infección contenida"),
        SOLVENTE("cuentas al día"),
        SIN_APAGON("luz restablecida"),
        RUINAS("edificios recuperados");

        public final String label;

        Objetivo(String label) {
            this.label = label;
        }
    }

    /** Instantánea pura de la colonia para evaluar misiones y reaccionar sin tocar Minecraft. */
    public record Estado(
            int dia, int[] stock, int poblacion, int tropas, int casas, int productores,
            int laboratorios, int bancos, int hospitales, int escuelas, int murallas,
            int defensas, int plantas, int investigaciones, int infectados, int diasEnPie,
            boolean ayuntamiento, boolean sinPagar, boolean apagon, boolean fundada, int ruinas) {

        /** Mundo sin ciudades: ruinas vale -1 y el arco de la ciudad caída no sale. */
        public Estado(int dia, int[] stock, int poblacion, int tropas, int casas, int productores,
                      int laboratorios, int bancos, int hospitales, int escuelas, int murallas,
                      int defensas, int plantas, int investigaciones, int infectados, int diasEnPie,
                      boolean ayuntamiento, boolean sinPagar, boolean apagon, boolean fundada) {
            this(dia, stock, poblacion, tropas, casas, productores, laboratorios, bancos, hospitales,
                    escuelas, murallas, defensas, plantas, investigaciones, infectados, diasEnPie,
                    ayuntamiento, sinPagar, apagon, fundada, -1);
        }


        public Estado {
            int[] copia = new int[RESOURCES];
            if (stock != null) System.arraycopy(stock, 0, copia, 0, Math.min(RESOURCES, stock.length));
            stock = copia;
            dia = Math.max(1, dia);
            poblacion = Math.max(0, poblacion);
            tropas = Math.max(0, tropas);
            casas = Math.max(0, casas);
            productores = Math.max(0, productores);
            laboratorios = Math.max(0, laboratorios);
            bancos = Math.max(0, bancos);
            hospitales = Math.max(0, hospitales);
            escuelas = Math.max(0, escuelas);
            murallas = Math.max(0, murallas);
            defensas = Math.max(0, defensas);
            plantas = Math.max(0, plantas);
            investigaciones = Math.max(0, investigaciones);
            infectados = Math.max(0, infectados);
            diasEnPie = Math.max(0, diasEnPie);
        }

        @Override
        public int[] stock() {
            return stock.clone();
        }

        public static Estado inicial() {
            return new Estado(1, new int[RESOURCES], 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                    false, false, false, false);
        }
    }

    /** Misión activa o histórica. {@code arco == null} identifica una misión reactiva secundaria. */
    public record Mision(int id, Arco arco, Perfil perfil, String titulo, String descripcion,
                         Objetivo objetivo, int cantidad, Economy.Resource recurso, int[] recompensa,
                         int diaInicio, int diaLimite) {

        public Mision {
            titulo = Cronica.limpiar(titulo);
            descripcion = Cronica.limpiar(descripcion);
            if (perfil == null) perfil = Perfil.ALCALDE;
            if (objetivo == null) objetivo = Objetivo.CASAS;
            cantidad = Math.max(1, cantidad);
            recompensa = normalizarRecompensa(recompensa);
            diaInicio = Math.max(1, diaInicio);
            diaLimite = diaLimite > 0 ? Math.max(diaInicio, diaLimite) : 0;
        }

        @Override
        public int[] recompensa() {
            return recompensa.clone();
        }

        public boolean deArco() {
            return arco != null;
        }

        /** true si el plazo ya venció en el día indicado (las misiones de arco no caducan). */
        public boolean caducada(int diaActual) {
            return diaLimite > 0 && diaActual > diaLimite;
        }
    }

    public record Plantilla(String titulo, String descripcion, Objetivo objetivo, int cantidad,
                            Economy.Resource recurso, int[] recompensa) {
        public Plantilla {
            recompensa = normalizarRecompensa(recompensa);
        }

        @Override
        public int[] recompensa() {
            return recompensa.clone();
        }
    }

    public enum TipoAviso { NARRATIVA, NUEVA_MISION, MISION_COMPLETADA, MISION_FALLIDA, ARCO_COMPLETADO }

    /** Resultado de un paso del motor para que la capa de mundo aplique chat, crónica y recompensas. */
    public record Aviso(TipoAviso tipo, String texto, Mision mision, int[] recompensa) {
        public Aviso {
            recompensa = recompensa == null ? null : normalizarRecompensa(recompensa);
        }

        @Override
        public int[] recompensa() {
            return recompensa == null ? null : recompensa.clone();
        }
    }

    private static int[] recompensa(int wood, int stone, int food, int gold, int iron, int coal,
                                    int copper, int diamond) {
        return new int[] {wood, stone, food, gold, iron, coal, copper, diamond};
    }

    private static int[] normalizarRecompensa(int[] reward) {
        int[] out = new int[RESOURCES];
        if (reward == null) return out;
        for (int i = 0; i < RESOURCES && i < reward.length; i++) out[i] = Math.max(0, reward[i]);
        return out;
    }

    private static Plantilla p(String titulo, String descripcion, Objetivo objetivo, int cantidad,
                               Economy.Resource recurso, int[] recompensa) {
        return new Plantilla(titulo, descripcion, objetivo, cantidad, recurso, recompensa);
    }

    /** Arcos argumentales del modo historia, con capítulos encadenados y recompensas acotadas. */
    public enum Arco {
        RECONSTRUCCION("Raíces de hormigón",
                "La Frontera no regala nada: primero un techo, después una despensa y al final un banco que sostenga la obra.",
                Perfil.ALCALDE, List.of(
                p("Un techo sobre las ruinas", "Levanta una Casa terminada para que lleguen colonos y manos a la obra.",
                        Objetivo.CASAS, 1, null, recompensa(50, 30, 20, 20, 0, 0, 0, 0)),
                p("La despensa no se llena sola", "Pon en marcha al menos dos productores: leñador, cantera, granja, cazador, pescador o mina.",
                        Objetivo.PRODUCTORES, 2, null, recompensa(60, 40, 30, 30, 0, 0, 0, 0)),
                p("Un banco para la obra", "Construye un Banco terminado para que el oro de la colonia no duerma en el colchón.",
                        Objetivo.BANCOS, 1, null, recompensa(40, 40, 20, 80, 10, 0, 0, 0)))),
        CERCO("El cerco de la Frontera",
                "Las hordas no esperan: cada muralla, cada defensa y cada fusil compran tiempo para los tuyos.",
                Perfil.CORONEL, List.of(
                p("Muro antes que lamento", "Levanta dos tramos de muralla terminados alrededor de la colonia.",
                        Objetivo.MURALLAS, 2, null, recompensa(40, 80, 10, 30, 20, 0, 0, 0)),
                p("Acero en el perímetro", "Pon en servicio dos defensas: torres, puestos, nidos, ballestas o antiaéreas.",
                        Objetivo.DEFENSAS, 2, null, recompensa(30, 60, 0, 50, 40, 20, 0, 0)),
                p("Guardia completa", "Recluta y mantén vivas las tropas suficientes para cubrir todos los puestos.",
                        Objetivo.TROPAS, 6, null, recompensa(0, 0, 60, 60, 40, 0, 0, 0)))),
        CHISPA("La chispa del Laboratorio",
                "Sin ciencia solo hay pólvora vieja: el Laboratorio, la Escuela y la investigación abren el futuro.",
                Perfil.CIENTIFICO, List.of(
                p("Luz en el Laboratorio", "Levanta un Laboratorio terminado y sano.",
                        Objetivo.LABORATORIOS, 1, null, recompensa(60, 40, 0, 40, 20, 0, 0, 0)),
                p("La primera fórmula", "Completa una investigación para demostrar que la Frontera también piensa.",
                        Objetivo.INVESTIGACIONES, 1, null, recompensa(30, 30, 0, 60, 20, 0, 10, 0)),
                p("Escuela de campo", "Abre una Escuela terminada para acelerar el trabajo del Laboratorio.",
                        Objetivo.ESCUELAS, 1, null, recompensa(50, 50, 0, 80, 20, 0, 0, 0)))),
        DESPENSA("La despensa de la comarca",
                "Un almacén lleno vale más que una promesa: asegura alimento, hierro y reservas para el invierno.",
                Perfil.INGENIERO, List.of(
                p("Comida en el almacén", "Acumula reservas de comida suficientes para aguantar el próximo cerco.",
                        Objetivo.RECURSO, 120, Economy.Resource.FOOD, recompensa(40, 30, 0, 50, 0, 0, 0, 0)),
                p("Tres fuentes de riqueza", "Ten tres productores activos explotando el terreno de la comarca.",
                        Objetivo.PRODUCTORES, 3, null, recompensa(60, 40, 20, 40, 10, 0, 0, 0)),
                p("Hierro para las obras", "Almacena hierro suficiente para reparar armas y levantar máquinas.",
                        Objetivo.RECURSO, 80, Economy.Resource.IRON, recompensa(30, 30, 40, 60, 0, 20, 10, 0)))),
        CAIDA("Los que cayeron antes",
                "Estas calles fueron una ciudad como la tuya. Cayó desde dentro: recupera lo que dejó y no repitas su final.",
                Perfil.MEDICO, List.of(
                p("La primera puerta", "Ve a la ciudad caída, púrgala o rescata a su gente y recupera un edificio.",
                        Objetivo.RUINAS, 1, null, recompensa(60, 60, 40, 40, 0, 0, 0, 0)),
                p("Barrio recuperado", "Recupera tres edificios: comida, medicinas y armas siguen ahí dentro.",
                        Objetivo.RUINAS, 3, null, recompensa(40, 40, 60, 80, 40, 0, 0, 0)),
                p("Lo que a ellos les faltó", "La ciudad cayó por la infección: ten tu propio Hospital activo.",
                        Objetivo.HOSPITALES, 1, null, recompensa(50, 50, 40, 100, 20, 0, 10, 0))));

        public final String label, premisa;
        public final Perfil perfil;
        private final List<Plantilla> capitulos;

        Arco(String label, String premisa, Perfil perfil, List<Plantilla> capitulos) {
            this.label = label;
            this.premisa = premisa;
            this.perfil = perfil;
            this.capitulos = capitulos;
        }

        public List<Plantilla> capitulos() {
            return Collections.unmodifiableList(capitulos);
        }
    }

    /** Texto legible de una recompensa en el orden de Economy.Resource. */
    public static String recompensaTexto(int[] recompensa) {
        if (recompensa == null) return "ninguna";
        List<String> parts = new ArrayList<>();
        Economy.Resource[] resources = Economy.Resource.values();
        for (int i = 0; i < recompensa.length && i < resources.length; i++) {
            if (recompensa[i] <= 0) continue;
            parts.add("+" + recompensa[i] + " " + resources[i].label.toLowerCase(Locale.ROOT));
        }
        return parts.isEmpty() ? "ninguna" : String.join(", ", parts);
    }

    /** Clasifica un texto de la crónica en uno o varios eventos reconocidos. */
    public static Set<Evento> clasificar(String texto) {
        EnumSet<Evento> out = EnumSet.noneOf(Evento.class);
        if (texto == null || texto.isBlank()) return out;
        String t = texto.toLowerCase(Locale.ROOT);
        if (t.startsWith(PREFIJO_NARRATIVA.toLowerCase(Locale.ROOT))) return out;
        if (t.contains("colonia fundada")) out.add(Evento.FUNDACION);
        if (t.contains("investigación completada")) out.add(Evento.INVESTIGACION);
        if (t.contains("hito desbloqueado")) out.add(Evento.HITO);
        if (t.contains("horda contenida")) out.add(Evento.HORDA_CONTENIDA);
        if (t.contains("horda en marcha") || t.contains("horda atraída")) out.add(Evento.HORDA);
        if (t.contains("nido de infectados destruido") || t.contains("nido exterminado")) out.add(Evento.NIDO);
        if (t.contains("cayó en combate")) out.add(Evento.BAJA);
        if (t.contains("derrota:")) out.add(Evento.DERROTA);
        if (t.startsWith("destruido:") || t.contains("atacaron ")) out.add(Evento.DESTRUIDO);
        if (t.contains("infectado:") || t.contains("brote dentro")) out.add(Evento.INFECTADO);
        if (t.contains("apagón")) out.add(Evento.APAGON);
        if (t.contains("no alcanzó el oro")) out.add(Evento.QUIEBRA);
        if (t.contains("suministros")) out.add(Evento.SUMINISTROS);
        if (t.contains("recuperado:") || t.contains("plano recuperado") || t.contains("biomasa eliminada")
                || t.contains("restaurado:") || t.contains("infección contenido")) out.add(Evento.SUERTE);
        if (t.contains("llegaron ") || t.contains("sobreviviente llegó")) out.add(Evento.NACIMIENTO);
        if (t.contains("doctrina")) out.add(Evento.DOCTRINA);
        if (t.contains("dificultad cambiada")) out.add(Evento.DIFICULTAD);
        if (out.isEmpty()) out.add(Evento.OTRO);
        return out;
    }

    /** Evento dominante de un conjunto clasificado (null y OTRO incluidos). */
    public static Evento principal(Set<Evento> eventos) {
        if (eventos == null || eventos.isEmpty()) return Evento.OTRO;
        for (Evento ev : PRIORIDAD) {
            if (eventos.contains(ev)) return ev;
        }
        return Evento.OTRO;
    }

    public static Perfil perfilPara(Evento evento) {
        if (evento == null) return Perfil.ALCALDE;
        return switch (evento) {
            case HORDA, HORDA_CONTENIDA, BAJA, NIDO, DESTRUIDO -> Perfil.CORONEL;
            case APAGON, SUMINISTROS -> Perfil.INGENIERO;
            case INVESTIGACION -> Perfil.CIENTIFICO;
            case INFECTADO -> Perfil.MEDICO;
            default -> Perfil.ALCALDE;
        };
    }

    private static String[] frases(Evento evento) {
        if (evento == null) return new String[] {"La crónica sigue escribiéndose en la Frontera."};
        return switch (evento) {
            case FUNDACION -> new String[] {
                    "La Frontera tiene un nuevo nombre en el mapa; ahora hay que defenderlo.",
                    "Primer clavo, primera viga: la colonia ya respira y la comarca se entera."};
            case INVESTIGACION -> new String[] {
                    "El Laboratorio da fruto; desde hoy la Frontera se mira distinto.",
                    "Una fórmula más en el cuaderno: la ciencia también gana guerras."};
            case HITO -> new String[] {
                    "La colonia marca un hito y la gente lo celebra con lo que tiene.",
                    "Otro escalón superado; que no se duerma el que vigila."};
            case HORDA -> new String[] {
                    "Polvo al horizonte: la horda avanza y cada minuto cuenta.",
                    "Se oyen tambores de infección; refuerza el perímetro y cuenta las balas."};
            case HORDA_CONTENIDA -> new String[] {
                    "La horda se rompió contra nuestras líneas; hoy la Frontera respira.",
                    "El campo quedó sembrado de silencio: la horda no pasó."};
            case NIDO -> new String[] {
                    "Un nido menos en la comarca; el humo todavía tapa el sol.",
                    "La podredumbre retrocede un paso; no es victoria, es tregua."};
            case BAJA -> new String[] {
                    "Cayó un camarada; su hueco en la línea se nota.",
                    "Una baja más en el parte; alguien tendrá que ocupar ese puesto."};
            case DERROTA -> new String[] {
                    "Lo perdido pesa, pero mientras quede una viga hay colonia.",
                    "El golpe dolió; toca levantar lo caído antes de que mire la horda."};
            case DESTRUIDO -> new String[] {
                    "El golpe se siente en las obras; hay que reconstruir.",
                    "Lo que costó días arder en minutos; manos a la obra otra vez."};
            case INFECTADO -> new String[] {
                    "La infección avanza dentro de los muros: aísla y limpia sin dudar.",
                    "Un edificio enfermó; si no se corta a tiempo, el brote camina."};
            case APAGON -> new String[] {
                    "Las luces se apagan; sin energía la colonia se queda a oscuras.",
                    "El apagón huele a taller parado y a nervios en la calle."};
            case QUIEBRA -> new String[] {
                    "La caja no llega a fin de día; hay que ajustar el gasto o producir más.",
                    "No alcanzó el oro: la producción se arrastra y la moral también."};
            case SUMINISTROS -> new String[] {
                    "Los suministros cambian el ánimo de la calle.",
                    "Una caja de la Frontera vale lo que pesa cuando escasea todo."};
            case SUERTE -> new String[] {
                    "Una buena noticia rompe la rutina; lo recuperado vale doble.",
                    "Hoy la Frontera devolvió algo; guarda ese aliento para la próxima."};
            case NACIMIENTO -> new String[] {
                    "Llegan caras nuevas al Ayuntamiento; hacen falta techos y despensa.",
                    "Más manos para la obra, más bocas para la cena."};
            case DOCTRINA -> new String[] {
                    "La colonia elige un rumbo; ahora toca sostenerlo con hechos.",
                    "Una doctrina nueva ordena prioridades; que no se quede en papel."};
            case DIFICULTAD -> new String[] {
                    "El mundo cambia de pulso; los planes se recalculan.",
                    "La Frontera aprieta distinto; ajusta la defensa y la despensa."};
            default -> new String[] {"La crónica sigue escribiéndose en la Frontera."};
        };
    }

    /** Línea de crónica viva determinista para un evento. */
    public static String narrativa(Evento evento, Estado estado, long seed, String detalle) {
        Perfil perfil = perfilPara(evento);
        String[] fs = frases(evento);
        long h = seed * 31L + (evento == null ? 0 : evento.ordinal() * 17L)
                + (detalle == null ? 0 : detalle.hashCode());
        int idx = Math.floorMod(h, fs.length);
        return PREFIJO_NARRATIVA + perfil.label + ": " + fs[idx];
    }

    /** Valor actual de un objetivo en la instantánea de la colonia. */
    public static int valor(Objetivo objetivo, Economy.Resource recurso, Estado estado) {
        if (objetivo == null || estado == null) return 0;
        return switch (objetivo) {
            case CASAS -> estado.casas();
            case PRODUCTORES -> estado.productores();
            case LABORATORIOS -> estado.laboratorios();
            case BANCOS -> estado.bancos();
            case HOSPITALES -> estado.hospitales();
            case ESCUELAS -> estado.escuelas();
            case MURALLAS -> estado.murallas();
            case DEFENSAS -> estado.defensas();
            case PLANTAS -> estado.plantas();
            case TROPAS -> estado.tropas();
            case POBLACION -> estado.poblacion();
            case INVESTIGACIONES -> estado.investigaciones();
            case RECURSO -> estado.stock[Math.max(0, Math.min(RESOURCES - 1,
                    (recurso == null ? Economy.Resource.WOOD : recurso).ordinal()))];
            case SUPERVIVENCIA -> estado.diasEnPie();
            case AYUNTAMIENTO -> estado.ayuntamiento() ? 1 : 0;
            case SIN_INFECCION -> estado.infectados() == 0 ? 1 : 0;
            case SOLVENTE -> estado.sinPagar() ? 0 : 1;
            case SIN_APAGON -> estado.apagon() ? 0 : 1;
            case RUINAS -> Math.max(0, estado.ruinas());
        };
    }

    public static int progreso(Mision mision, Estado estado) {
        if (mision == null || estado == null) return 0;
        int v = valor(mision.objetivo(), mision.recurso(), estado);
        return Math.max(0, Math.min(v, Math.max(1, mision.cantidad())));
    }

    public static boolean cumple(Mision mision, Estado estado) {
        if (mision == null || estado == null) return false;
        int objetivo = switch (mision.objetivo()) {
            case AYUNTAMIENTO, SIN_INFECCION, SOLVENTE, SIN_APAGON -> 1;
            default -> Math.max(1, mision.cantidad());
        };
        return valor(mision.objetivo(), mision.recurso(), estado) >= objetivo;
    }

    public static String progresoTexto(Mision mision, Estado estado) {
        if (mision == null) return "0/0";
        int p = progreso(mision, estado);
        int total = switch (mision.objetivo()) {
            case AYUNTAMIENTO, SIN_INFECCION, SOLVENTE, SIN_APAGON -> 1;
            default -> Math.max(1, mision.cantidad());
        };
        String unidad = mision.objetivo() == Objetivo.RECURSO && mision.recurso() != null
                ? mision.recurso().label.toLowerCase(Locale.ROOT) : mision.objetivo().label;
        return p + "/" + total + " " + unidad;
    }

    /** Normaliza la cantidad de una misión para que pida un avance real respecto al estado actual. */
    static int ajustarCantidad(Objetivo objetivo, int base, Economy.Resource recurso, Estado estado) {
        int b = Math.max(1, base);
        if (objetivo == null || estado == null) return b;
        return switch (objetivo) {
            case RECURSO -> {
                int actual = valor(objetivo, recurso, estado);
                int incremento = Math.max(20, b / 2);
                yield Math.max(b, actual + incremento);
            }
            case SUPERVIVENCIA -> Math.max(b, Math.max(1, estado.diasEnPie()) + b);
            case AYUNTAMIENTO, SIN_INFECCION, SOLVENTE, SIN_APAGON -> 1;
            default -> Math.max(b, valor(objetivo, recurso, estado) + 1);
        };
    }

    private static Plantilla plantillaReactiva(Evento evento, Estado estado) {
        if (evento == null || estado == null) return null;
        return switch (evento) {
            case HORDA -> estado.murallas() < 2
                    ? p("Refuerza el perímetro",
                            "La horda anunciada obliga a levantar al menos dos tramos de muralla terminados.",
                            Objetivo.MURALLAS, 2, null, recompensa(40, 70, 10, 40, 20, 0, 0, 0))
                    : p("Llama a filas",
                            "Tras el aviso de horda, mantén vivas más tropas en el censo.",
                            Objetivo.TROPAS, Math.max(6, estado.tropas() + 1), null,
                            recompensa(0, 0, 50, 50, 30, 0, 0, 0));
            case DERROTA, DESTRUIDO -> !estado.ayuntamiento()
                    ? p("Levanta de nuevo el Ayuntamiento",
                            "Sin Ayuntamiento no hay colonia: vuelve a colocarlo en pie de guerra.",
                            Objetivo.AYUNTAMIENTO, 1, null, recompensa(80, 120, 20, 60, 30, 0, 0, 0))
                    : estado.casas() < 2
                            ? p("Techo para los tuyos",
                                    "Después del golpe, levanta casas terminadas para no perder población.",
                                    Objetivo.CASAS, 2, null, recompensa(60, 40, 20, 40, 0, 0, 0, 0))
                            : p("Asegura lo que queda",
                                    "Revisa las defensas y pon en servicio otra estructura defensiva.",
                                    Objetivo.DEFENSAS, Math.max(2, estado.defensas() + 1), null,
                                    recompensa(30, 60, 0, 50, 40, 20, 0, 0));
            case BAJA -> p("No dejes huecos en la guardia",
                    "Repón las bajas: recluta hasta tener más tropas vivas en el censo.",
                    Objetivo.TROPAS, Math.max(5, estado.tropas() + 1), null,
                    recompensa(0, 0, 50, 40, 20, 0, 0, 0));
            case QUIEBRA -> p("Recupera la solvencia",
                    "Vuelve a pagar los gastos diarios sin deudas para que la producción no se arrastre.",
                    Objetivo.SOLVENTE, 1, null, recompensa(60, 40, 40, 80, 0, 0, 0, 0));
            case APAGON -> p("Devuelve la luz",
                    "Construye o mejora una Planta o Carbonera para acabar con el apagón.",
                    Objetivo.SIN_APAGON, 1, null, recompensa(40, 60, 0, 50, 20, 30, 0, 0));
            case INFECTADO -> p("Contén el brote",
                    "Limpia y restaura los edificios infectados hasta dejar la colonia sana.",
                    Objetivo.SIN_INFECCION, 1, null, recompensa(50, 60, 20, 50, 20, 0, 0, 0));
            case SUMINISTROS -> p("Asegura la despensa",
                    "Aprovecha el envío para acumular reservas de comida en el almacén.",
                    Objetivo.RECURSO, 100, Economy.Resource.FOOD, recompensa(40, 30, 0, 50, 0, 0, 0, 0));
            case NACIMIENTO -> p("Amplía la vivienda",
                    "Con gente nueva, levanta otra Casa terminada.",
                    Objetivo.CASAS, Math.max(2, estado.casas() + 1), null,
                    recompensa(50, 30, 20, 30, 0, 0, 0, 0));
            case INVESTIGACION -> p("Sigue la pista científica",
                    "Completa otra investigación para mantener el ritmo del Laboratorio.",
                    Objetivo.INVESTIGACIONES, Math.max(2, estado.investigaciones() + 1), null,
                    recompensa(30, 30, 0, 60, 20, 0, 10, 0));
            default -> null;
        };
    }

    private static int cooldown(Evento evento) {
        if (evento == null) return 0;
        return switch (evento) {
            case BAJA, DESTRUIDO, DERROTA, APAGON, QUIEBRA, HORDA, INFECTADO -> DIAS_COOLDOWN;
            default -> 0;
        };
    }

    private static int puntuarArco(Arco arco, Estado e) {
        int[] stock = e.stock();
        int food = stock[Economy.Resource.FOOD.ordinal()];
        int iron = stock[Economy.Resource.IRON.ordinal()];
        return switch (arco) {
            case RECONSTRUCCION -> (e.casas() < 2 ? 3 : 0) + (e.bancos() < 1 ? 2 : 0)
                    + (e.productores() < 2 ? 2 : 0);
            case CERCO -> (e.murallas() < 2 ? 3 : 0) + (e.defensas() < 2 ? 3 : 0)
                    + (e.tropas() < 6 ? 2 : 0);
            case CHISPA -> (e.laboratorios() < 1 ? 4 : 0) + (e.investigaciones() < 1 ? 3 : 0)
                    + (e.escuelas() < 1 ? 2 : 0);
            case DESPENSA -> (e.productores() < 3 ? 2 : 0) + (food < 120 ? 3 : 0) + (iron < 80 ? 2 : 0);
            case CAIDA -> e.ruinas() == 0 ? 6 : 0;
        };
    }

    private static Arco elegirSiguienteArco(Arco anterior, Estado e, long seed, int arcosCompletados) {
        if (arcosCompletados == 0 && anterior == null) return Arco.RECONSTRUCCION;
        List<Arco> candidatos = new ArrayList<>();
        if (anterior == Arco.RECONSTRUCCION && arcosCompletados == 1 && e.ruinas() >= 0) return Arco.CAIDA;
        for (Arco a : Arco.values()) {
            if (a != anterior && (a != Arco.CAIDA || e.ruinas() >= 0)) candidatos.add(a);
        }
        if (candidatos.isEmpty()) return Arco.RECONSTRUCCION;
        int max = Integer.MIN_VALUE;
        for (Arco a : candidatos) max = Math.max(max, puntuarArco(a, e));
        List<Arco> empate = new ArrayList<>();
        for (Arco a : candidatos) if (puntuarArco(a, e) == max) empate.add(a);
        int pick = Math.floorMod((int) (seed + 31L * arcosCompletados), empate.size());
        return empate.get(pick);
    }

    private static Mision crearMision(int id, Arco arco, Perfil perfil, Plantilla plantilla, Estado estado,
                                      int dia, int diaLimite) {
        int cantidad = ajustarCantidad(plantilla.objetivo(), plantilla.cantidad(), plantilla.recurso(), estado);
        return new Mision(id, arco, perfil, plantilla.titulo(), plantilla.descripcion(), plantilla.objetivo(),
                cantidad, plantilla.recurso(), plantilla.recompensa(), dia, diaLimite);
    }

    private static String textoNuevaMision(Mision m) {
        String origen = m.deArco() ? " [" + m.arco().label + "]" : " [reactiva]";
        String limite = m.diaLimite() > 0 ? " · Límite: día " + m.diaLimite() : "";
        return "Nueva misión (" + m.perfil().label + ")" + origen + ": " + m.titulo() + " — "
                + m.descripcion() + " Recompensa: " + recompensaTexto(m.recompensa()) + limite + ".";
    }

    private static String textoCompletada(Mision m) {
        return "Misión cumplida (" + m.perfil().label + "): " + m.titulo() + ". Recompensa: "
                + recompensaTexto(m.recompensa()) + ".";
    }

    private static String textoFallida(Mision m) {
        return PREFIJO_NARRATIVA + m.perfil().label + ": Se agotó el plazo de «" + m.titulo()
                + "»; habrá que retomarlo cuando la Frontera lo permita.";
    }

    private static String clave(Cronica.Entrada e) {
        if (e == null) return "";
        return e.dia() + "|" + e.hora() + "|" + e.texto();
    }

    /** Líneas en español para el comando /rtscolony historia y para la futura interfaz de T34. */
    public static List<String> lineasChat(Registro r, Estado estado) {
        List<String> lines = new ArrayList<>();
        if (r == null) return lines;
        Arco arco = r.arcoActual();
        lines.add(TITULO + (arco == null ? "" : " — " + arco.label + " (" + arco.perfil.label + ")"));
        if (arco != null) {
            lines.add("Premisa: " + arco.premisa);
        }
        lines.add("Misiones activas (" + r.activas().size() + "/" + MAX_ACTIVAS + "):");
        if (r.activas().isEmpty()) {
            lines.add("  (sin misiones activas; la colonia aún no está fundada o espera acontecimientos)");
        } else {
            for (Mision m : r.activas()) {
                String tipo = m.deArco() ? m.arco().label : "Reactiva";
                String limite = m.diaLimite() > 0 ? " · Límite: día " + m.diaLimite() : "";
                lines.add("  [" + tipo + "] " + m.titulo() + " — " + progresoTexto(m, estado)
                        + " · Recompensa: " + recompensaTexto(m.recompensa()) + limite
                        + " (" + m.perfil().label + ")");
            }
        }
        lines.add("Completadas: " + r.completadas() + " · Fallidas: " + r.fallidas()
                + " · Arcos completados: " + r.arcosCompletados());
        lines.add("La crónica viva reacciona a hordas, derrotas, apagones, escasez y edificios clave; "
                + "consulta /rtscolony cronica.");
        return lines;
    }

    /**
     * Estado puro y persistente del modo historia: arco/capítulo actuales, misiones activas,
     * historial, contadores, cursores de la crónica y enfriamiento de reacciones. Se guarda con
     * líneas de texto tolerantes en {@link HistoriaMundo}.
     */
    public static final class Registro {
        private final List<Mision> activas = new ArrayList<>();
        private final List<String> historial = new ArrayList<>();
        private final Map<String, Integer> ultimaReaccion = new TreeMap<>();
        private int arcoIdx = -1;
        private int capitulo;
        private int arcosCompletados;
        private int nextId = 1;
        private int completadas, fallidas, generadas;
        private String ultimaClave = "";

        public Registro() {}

        public List<Mision> activas() {
            return Collections.unmodifiableList(new ArrayList<>(activas));
        }

        public List<String> historial() {
            return Collections.unmodifiableList(new ArrayList<>(historial));
        }

        public Arco arcoActual() {
            Arco[] all = Arco.values();
            return arcoIdx < 0 || arcoIdx >= all.length ? null : all[arcoIdx];
        }

        public int capitulo() {
            return capitulo;
        }

        public int arcosCompletados() {
            return arcosCompletados;
        }

        public int completadas() {
            return completadas;
        }

        public int fallidas() {
            return fallidas;
        }

        public int generadas() {
            return generadas;
        }

        public int nextId() {
            return nextId;
        }

        public String ultimaClave() {
            return ultimaClave;
        }

        /** Entradas de la crónica aún no vistas, tolerando el truncado a 100 entradas. */
        List<Cronica.Entrada> nuevas(List<Cronica.Entrada> todas) {
            if (todas == null || todas.isEmpty()) return List.of();
            if (ultimaClave == null || ultimaClave.isEmpty()) {
                return List.of(todas.get(todas.size() - 1));
            }
            int found = -1;
            for (int i = todas.size() - 1; i >= 0; i--) {
                if (clave(todas.get(i)).equals(ultimaClave)) {
                    found = i;
                    break;
                }
            }
            if (found < 0) return List.of(todas.get(todas.size() - 1));
            if (found == todas.size() - 1) return List.of();
            return new ArrayList<>(todas.subList(found + 1, todas.size()));
        }

        /**
         * Avanza el motor un paso: reacciona a las entradas nuevas de la crónica, caduca y completa
         * misiones y garantiza que haya una misión de arco activa si la colonia ya está fundada.
         */
        public List<Aviso> paso(Estado estado, List<Cronica.Entrada> cronica, long seed) {
            List<Aviso> out = new ArrayList<>();
            if (estado == null || !estado.fundada()) return out;

            if (cronica != null && !cronica.isEmpty()) {
                List<Cronica.Entrada> nuevas = nuevas(cronica);
                for (Cronica.Entrada e : nuevas) procesarEntrada(e, estado, seed, out);
                ultimaClave = clave(cronica.get(cronica.size() - 1));
            }

            // Caducidad de misiones reactivas con plazo.
            for (int i = activas.size() - 1; i >= 0; i--) {
                Mision m = activas.get(i);
                if (!m.caducada(estado.dia())) continue;
                activas.remove(i);
                fallidas++;
                addHistorial("Día " + estado.dia() + " — Fallida: " + m.titulo());
                out.add(new Aviso(TipoAviso.MISION_FALLIDA, textoFallida(m), m, null));
            }

            // Misiones cumplidas: se entrega la recompensa una sola vez y avanza el arco si toca.
            for (int i = activas.size() - 1; i >= 0; i--) {
                Mision m = activas.get(i);
                if (!cumple(m, estado)) continue;
                activas.remove(i);
                completadas++;
                addHistorial("Día " + estado.dia() + " — " + m.titulo()
                        + (m.deArco() ? " (" + m.arco().label + ")" : " (reactiva)"));
                out.add(new Aviso(TipoAviso.MISION_COMPLETADA, textoCompletada(m), m, m.recompensa()));
                if (m.deArco() && m.arco() == arcoActual()) {
                    capitulo++;
                    if (capitulo >= m.arco().capitulos().size()) {
                        arcosCompletados++;
                        out.add(new Aviso(TipoAviso.ARCO_COMPLETADO,
                                PREFIJO_NARRATIVA + m.arco().perfil.label + ": Arco completado — "
                                        + m.arco().label + ". " + m.arco().premisa,
                                m, null));
                        capitulo = 0;
                        arcoIdx = elegirSiguienteArco(m.arco(), estado, seed, arcosCompletados).ordinal();
                    }
                }
            }

            // Un solo hilo argumental activo a la vez; el resto de huecos son para misiones reactivas.
            boolean tieneArco = activas.stream().anyMatch(Mision::deArco);
            if (!tieneArco && activas.size() < MAX_ACTIVAS) {
                Arco arco = arcoActual();
                boolean arcoNuevo = false;
                if (arco == null) {
                    arco = elegirSiguienteArco(null, estado, seed, arcosCompletados);
                    arcoIdx = arco.ordinal();
                    capitulo = 0;
                    arcoNuevo = true;
                }
                if (capitulo >= arco.capitulos().size()) {
                    capitulo = 0;
                    arcoNuevo = true;
                }
                Plantilla plantilla = arco.capitulos().get(capitulo);
                Mision m = crearMision(nextId++, arco, arco.perfil, plantilla, estado, estado.dia(), 0);
                activas.add(m);
                generadas++;
                if (arcoNuevo) {
                    out.add(new Aviso(TipoAviso.NARRATIVA,
                            PREFIJO_NARRATIVA + arco.perfil.label + ": Nuevo arco — " + arco.label + ". "
                                    + arco.premisa,
                            null, null));
                }
                out.add(new Aviso(TipoAviso.NUEVA_MISION, textoNuevaMision(m), m, null));
            }
            return out;
        }

        private void procesarEntrada(Cronica.Entrada entrada, Estado estado, long seed, List<Aviso> out) {
            if (entrada == null) return;
            Set<Evento> eventos = clasificar(entrada.texto());
            if (eventos.isEmpty()) return;
            Evento ev = principal(eventos);
            if (ev == Evento.OTRO) return;
            int dia = estado.dia();
            int last = ultimaReaccion.getOrDefault(ev.name(), Integer.MIN_VALUE / 2);
            if (dia - last < cooldown(ev)) return;
            ultimaReaccion.put(ev.name(), dia);
            out.add(new Aviso(TipoAviso.NARRATIVA, narrativa(ev, estado, seed, entrada.texto()), null, null));

            Plantilla plantilla = plantillaReactiva(ev, estado);
            if (plantilla == null || activas.size() >= MAX_ACTIVAS || tieneTitulo(plantilla.titulo())) return;
            Mision m = crearMision(nextId++, null, perfilPara(ev), plantilla, estado, dia, dia + DIAS_LATERALES);
            activas.add(m);
            generadas++;
            out.add(new Aviso(TipoAviso.NUEVA_MISION, textoNuevaMision(m), m, null));
        }

        private boolean tieneTitulo(String titulo) {
            for (Mision m : activas) {
                if (m.titulo().equalsIgnoreCase(titulo)) return true;
            }
            return false;
        }

        private void addHistorial(String line) {
            String limpio = Cronica.limpiar(line);
            if (limpio.isEmpty()) return;
            historial.add(limpio);
            while (historial.size() > MAX_HISTORIAL) historial.remove(0);
        }

        /** Guardado en líneas: C (cabecera), R (reacciones), M (misiones) y H (historial). */
        public List<String> save() {
            List<String> out = new ArrayList<>();
            out.add("C|" + arcoIdx + "|" + capitulo + "|" + arcosCompletados + "|" + nextId + "|"
                    + completadas + "|" + fallidas + "|" + generadas + "|" + ultimaClave);
            for (Map.Entry<String, Integer> e : new TreeMap<>(ultimaReaccion).entrySet()) {
                out.add("R|" + e.getKey() + "|" + e.getValue());
            }
            for (Mision m : activas) {
                StringBuilder reward = new StringBuilder();
                int[] r = m.recompensa();
                for (int i = 0; i < r.length; i++) {
                    if (i > 0) reward.append(',');
                    reward.append(r[i]);
                }
                out.add("M|" + m.id() + "|" + (m.arco() == null ? "" : m.arco().name()) + "|"
                        + m.perfil().name() + "|" + m.titulo() + "|" + m.descripcion() + "|"
                        + m.objetivo().name() + "|" + m.cantidad() + "|"
                        + (m.recurso() == null ? "" : m.recurso().name()) + "|" + reward + "|"
                        + m.diaInicio() + "|" + m.diaLimite());
            }
            for (String h : historial) out.add("H|" + h);
            return out;
        }

        /** Carga tolerante: ignora líneas corruptas, desconoce versiones futuras y respeta los topes. */
        public void load(List<String> lines) {
            activas.clear();
            historial.clear();
            ultimaReaccion.clear();
            arcoIdx = -1;
            capitulo = 0;
            arcosCompletados = 0;
            nextId = 1;
            completadas = fallidas = generadas = 0;
            ultimaClave = "";
            if (lines == null) return;
            for (String line : lines) {
                if (line == null || line.isBlank()) continue;
                try {
                    if (line.startsWith("C|")) {
                        String[] f = line.split("\\|", 9);
                        if (f.length >= 9) {
                            arcoIdx = parseIntOr(f[1], -1);
                            capitulo = Math.max(0, parseIntOr(f[2], 0));
                            arcosCompletados = Math.max(0, parseIntOr(f[3], 0));
                            nextId = Math.max(1, parseIntOr(f[4], 1));
                            completadas = Math.max(0, parseIntOr(f[5], 0));
                            fallidas = Math.max(0, parseIntOr(f[6], 0));
                            generadas = Math.max(0, parseIntOr(f[7], 0));
                            ultimaClave = f[8] == null ? "" : f[8];
                        }
                    } else if (line.startsWith("R|")) {
                        String[] f = line.split("\\|", 3);
                        if (f.length >= 3) {
                            String key = f[1].trim();
                            boolean known = false;
                            for (Evento ev : Evento.values()) {
                                if (ev.name().equals(key)) {
                                    known = true;
                                    break;
                                }
                            }
                            if (known) ultimaReaccion.put(key, parseIntOr(f[2], 0));
                        }
                    } else if (line.startsWith("M|")) {
                        String[] f = line.split("\\|", -1);
                        if (f.length < 12 || activas.size() >= MAX_ACTIVAS) continue;
                        int id = Math.max(0, parseIntOr(f[1], 0));
                        Arco arco = f[2].trim().isEmpty() ? null : Arco.valueOf(f[2].trim());
                        Perfil perfil = Perfil.valueOf(f[3].trim());
                        String titulo = f[4].trim(), descripcion = f[5].trim();
                        Objetivo objetivo = Objetivo.valueOf(f[6].trim());
                        int cantidad = Math.max(1, parseIntOr(f[7], 1));
                        Economy.Resource recurso = f[8].trim().isEmpty() ? null
                                : Economy.Resource.valueOf(f[8].trim());
                        String[] rewardParts = f[9].trim().split(",", -1);
                        int[] reward = new int[RESOURCES];
                        boolean ok = rewardParts.length == RESOURCES;
                        for (int i = 0; ok && i < RESOURCES; i++) {
                            reward[i] = Integer.parseInt(rewardParts[i].trim());
                            if (reward[i] < 0) ok = false;
                        }
                        if (!ok) continue;
                        int diaInicio = Math.max(1, parseIntOr(f[10], 1));
                        int diaLimite = Math.max(0, parseIntOr(f[11], 0));
                        activas.add(new Mision(id, arco, perfil, titulo, descripcion, objetivo, cantidad,
                                recurso, reward, diaInicio, diaLimite));
                        nextId = Math.max(nextId, id + 1);
                    } else if (line.startsWith("H|")) {
                        addHistorial(line.substring(2));
                    }
                } catch (RuntimeException ignored) {
                    // Línea corrupta o de otra versión: se descarta sin romper la carga.
                }
            }
            if (arcoIdx < -1 || arcoIdx >= Arco.values().length) arcoIdx = -1;
            if (nextId < 1) nextId = 1;
        }

        private static int parseIntOr(String s, int fallback) {
            try {
                return Integer.parseInt(s.trim());
            } catch (RuntimeException e) {
                return fallback;
            }
        }
    }
}
