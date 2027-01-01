package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.UnitKind;

/** Generado por tools/voces.py: no editar a mano. */
final class VoiceLines {
    record Line(String text, int millis) {}

    private VoiceLines() {}

    static String profile(UnitKind kind) {
        return switch (kind) {
            case ARCHER, RANGER, SCOUT -> "exploradora";
            case MILITIA, SPEARMAN, SHIELD, HALBERDIER, RIFLE, ASSAULT, GUNNER, MARSHAL, DRUMMER, CARABINERO, DRIVER -> "soldado";
            case SNIPER, CROSSBOW, CAZADOR -> "francotirador";
            case FLAMER, SHOTGUN -> "piromano";
            case ROCKET, MORTAR, GRENADIER -> "borrachin";
            case COLOSSUS, WALKER -> "caballero";
            case BERSERKER -> "bruto";
            case MEDIC -> "doctora";
            case TESLA, GAUSS, CRYO, ACID, ENGINEER -> "cientifico";
            case DRONE, SENTRY -> "maquina";
            case DOG, BOMB_DOG -> "perro";
        };
    }

    /** Frases por evento: listo, elegir, mover, atacar, quieto, harto. */
    static Line[][] of(String profile) {
        return switch (profile) {
            case "exploradora" -> EXPLORADORA;
            case "soldado" -> SOLDADO;
            case "francotirador" -> FRANCOTIRADOR;
            case "piromano" -> PIROMANO;
            case "borrachin" -> BORRACHIN;
            case "caballero" -> CABALLERO;
            case "bruto" -> BRUTO;
            case "doctora" -> DOCTORA;
            case "cientifico" -> CIENTIFICO;
            case "maquina" -> MAQUINA;
            case "perro" -> PERRO;
            default -> SOLDADO;
        };
    }

    private static final Line[][] EXPLORADORA = {
        {new Line("¡Ya llegué! ¿Cuánto pagan?", 1372)},
        {new Line("¿Qué pasa, jefe?", 907), new Line("Aquí estoy, y sin un céntimo.", 1762), new Line("Dime, pero rápido.", 1087)},
        {new Line("¡Voy volando!", 696), new Line("Vale, vale, ya camino.", 1540), new Line("Si hay taberna, mejor.", 1414)},
        {new Line("¡A cazar podridos!", 1129), new Line("¡Esta va gratis!", 971), new Line("¡Uno menos, y contando!", 1256)},
        {new Line("De aquí no me muevo.", 1034), new Line("Me siento un ratito.", 1139)},
        {new Line("¿Me vas a pagar por cada clic?", 1583), new Line("¡Que ya te oí, pesado!", 1129)},
    };

    private static final Line[][] SOLDADO = {
        {new Line("¡Soldado listo para servir!", 2094)},
        {new Line("¡A la orden, señor!", 1455), new Line("¡Por la humanidad!", 1135), new Line("Diga usted, comandante.", 2039)},
        {new Line("¡En marcha!", 1539), new Line("¡Sí, señor!", 1337), new Line("¡Avanzando con orgullo!", 1779)},
        {new Line("¡Por la colonia!", 1413), new Line("¡No pasará ni uno!", 1956), new Line("¡Fuego sin piedad!", 1249)},
        {new Line("¡Posición asegurada!", 1627), new Line("¡Aquí resisto, señor!", 2157)},
        {new Line("¡Con respeto, señor, ya lo escuché!", 2915), new Line("¡Mi mamá estaría tan orgullosa!", 2271)},
    };

    private static final Line[][] FRANCOTIRADOR = {
        {new Line("Alguien va a perder la cabeza.", 1664)},
        {new Line("Te escucho.", 746), new Line("Silencio.", 673), new Line("¿A quién?", 683)},
        {new Line("Entendido.", 980), new Line("Sin ruido.", 776), new Line("Buscaré un buen ángulo.", 1509)},
        {new Line("Justo entre los ojos.", 1588), new Line("Qué bonito estallan.", 1315), new Line("No respires.", 962)},
        {new Line("Espero. Siempre espero.", 1504), new Line("Desde aquí lo veo todo.", 1432)},
        {new Line("Tu cabeza también es redonda.", 1870), new Line("Sigue tocando. A ver qué pasa.", 1909)},
    };

    private static final Line[][] PIROMANO = {
        {new Line("¿Alguien pidió fuego? ¡Ja, ja, ja!", 1884)},
        {new Line("¿Hueles eso? ¡Soy yo!", 1028), new Line("¿Quemamos algo?", 824), new Line("¡Calentito, calentito!", 1324)},
        {new Line("¡Voy, voy, con la llama encendida!", 1599), new Line("¿Allá hay cosas que arden?", 1181), new Line("¡Je, je, vamos!", 926)},
        {new Line("¡Arde, arde, arde!", 1252), new Line("¡Barbacoa de zombi!", 977), new Line("¡Ja, ja, ja, fuego!", 987)},
        {new Line("Me quedo mirando la llamita.", 1244), new Line("Quieto... pero caliente.", 1079)},
        {new Line("¡No me toques, que me enciendo!", 1629), new Line("¿Quieres que te chamusque las cejas?", 1414)},
    };

    private static final Line[][] BORRACHIN = {
        {new Line("Llegó el mejor. De nada.", 1641)},
        {new Line("¿Quién me llama? Ah, tú.", 2555), new Line("El genio te escucha.", 1981), new Line("No estoy borracho, estoy apuntando.", 2484)},
        {new Line("Ya voy, no empujes.", 1435), new Line("En línea recta... más o menos.", 2220), new Line("Sí, sí, para allá.", 1721)},
        {new Line("¡Allá va el regalito!", 1718), new Line("¡Miren y aprendan!", 1323), new Line("¡Bum! Soy un artista.", 2103)},
        {new Line("Buena idea, descansemos.", 1954), new Line("Aquí me planto, como un barril.", 2749)},
        {new Line("¡Más respeto a una leyenda!", 2030), new Line("¿Invitas tú la siguiente, o no?", 2647)},
    };

    private static final Line[][] CABALLERO = {
        {new Line("Buenos días. ¿En qué puedo aplastar?", 2656)},
        {new Line("A su servicio, estimado.", 2137), new Line("Dígame usted.", 956), new Line("Un placer, como siempre.", 1969)},
        {new Line("Con mucho gusto.", 1251), new Line("Allá voy, con permiso.", 1709), new Line("Caminando con elegancia.", 1892)},
        {new Line("Disculpen la molestia.", 1498), new Line("Lamento mucho este golpe.", 1938), new Line("¡Por la colonia, caballeros!", 2259)},
        {new Line("Aguardaré aquí, con paciencia.", 2167), new Line("Nadie pasará, se lo aseguro.", 2229)},
        {new Line("Le ruego un poco de compostura.", 2137), new Line("Mi paciencia tiene blindaje, pero no tanto.", 3300)},
    };

    private static final Line[][] BRUTO = {
        {new Line("¡Tengo hambre de pelea!", 1552)},
        {new Line("¿Qué quieres?", 638), new Line("¡Habla ya!", 986), new Line("¡Rrr! ¡Dime!", 2118)},
        {new Line("¡Muévete, muévete!", 1639), new Line("¡Allá voy!", 1406), new Line("¡Fuera del camino!", 1639)},
        {new Line("¡Aaah! ¡Sangre!", 1857), new Line("¡Los parto en dos!", 1320), new Line("¡Vengan todos!", 1131)},
        {new Line("¡Odio esperar!", 1275), new Line("Está bien. Me aguanto.", 2220)},
        {new Line("¡Deja de picarme!", 1552), new Line("¡Te voy a morder el dedo!", 1436)},
    };

    private static final Line[][] DOCTORA = {
        {new Line("Doctora de guardia. Intenten no morirse.", 2333)},
        {new Line("¿Dónde te duele?", 882), new Line("Te escucho.", 777), new Line("¿Otro herido?", 731)},
        {new Line("Voy enseguida.", 963), new Line("Que nadie sangre hasta que llegue.", 1613), new Line("En camino.", 673)},
        {new Line("¡Les daré su última receta!", 1613), new Line("Cuidado, muerden.", 1172), new Line("Esto no es muy médico.", 1300)},
        {new Line("Monto el consultorio aquí.", 1439), new Line("Me quedo cerca.", 1033)},
        {new Line("Para eso no hay pastillas.", 1590), new Line("¿Quieres una inyección? Grande.", 1950)},
    };

    private static final Line[][] CIENTIFICO = {
        {new Line("¡Excelente! Sujetos de prueba gratis.", 2255)},
        {new Line("¿Sí? Estaba calculando.", 1473), new Line("Fascinante, dime.", 1127), new Line("¿Un experimento?", 960)},
        {new Line("Procedo al punto indicado.", 1462), new Line("Trasladando el laboratorio.", 1462), new Line("Sí, sí, ya voy.", 1205)},
        {new Line("¡Por la ciencia!", 859), new Line("¡Observen la reacción!", 1272), new Line("¡Veamos cuánto aguantan!", 1451)},
        {new Line("Aquí instalo mis instrumentos.", 2065), new Line("Observaré sin moverme.", 1283)},
        {new Line("¡Me haces perder los decimales!", 1730), new Line("No toques los botones. Ni a mí.", 1942)},
    };

    private static final Line[][] MAQUINA = {
        {new Line("Unidad en línea.", 965)},
        {new Line("Esperando órdenes.", 1385), new Line("Sistema activo.", 1153), new Line("Afirmativo.", 945)},
        {new Line("Desplazando.", 894), new Line("Ruta calculada.", 1165), new Line("Coordenadas aceptadas.", 1503)},
        {new Line("Objetivo fijado.", 1174), new Line("Eliminando amenaza.", 1410), new Line("Fuego autorizado.", 1094)},
        {new Line("Modo centinela.", 1003), new Line("Posición fija.", 969)},
        {new Line("Error. Demasiados clics.", 1923), new Line("Deje de pulsar, humano.", 1556)},
    };

    private static final Line[][] PERRO = {
        {new Line("¡Guau!", 419)},
        {new Line("¡Guau!", 160), new Line("¡Guau!", 160), new Line("¡Guau!", 160)},
        {new Line("¡Guau, guau!", 419), new Line("¡Guau, guau!", 419), new Line("¡Guau, guau!", 419)},
        {new Line("¡Grrr! ¡Guau!", 909), new Line("¡Grrr! ¡Guau!", 909), new Line("¡Grrr! ¡Guau!", 909)},
        {new Line("Auuu...", 699), new Line("Auuu...", 699)},
        {new Line("Grrrr...", 800), new Line("Grrrr...", 800)},
    };
}
