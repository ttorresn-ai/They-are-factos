package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** T38: voces de unidad con ElevenLabs, manifiesto, sounds.json, .ogg y cola anti-spam. */
class VozUnidadTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/rtscolony");

    private static JsonObject soundsJson() throws Exception {
        return JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject();
    }

    private static JsonArray manifest() throws Exception {
        return JsonParser.parseString(Files.readString(
                Path.of("tools/voces_elevenlabs_manifest.json"))).getAsJsonArray();
    }

    @Test
    void todasLasUnidadesActualesTienenPerfilYCuatroEventos() {
        for (UnitKind kind : UnitKind.values()) {
            String perfil = VozUnidad.perfil(kind);
            assertNotNull(perfil, kind.name());
            assertTrue(VozUnidad.PERFILES.contains(perfil), kind.name() + " -> " + perfil);
            for (VozUnidad.Evento tipo : VozUnidad.Evento.values()) {
                VozUnidad.Linea linea = VozUnidad.linea(kind, tipo);
                assertNotNull(linea, kind + " / " + tipo);
                assertEquals(perfil, linea.perfil(), kind.name());
                assertEquals(tipo, linea.tipo(), kind.name());
                assertEquals("unidad_" + perfil + "_" + tipo.name().toLowerCase(Locale.ROOT), linea.id());
                assertEquals("unidad." + perfil + "." + tipo.name().toLowerCase(Locale.ROOT), linea.evento());
                assertEquals("rtscolony:voice/" + linea.id(), linea.sonido());
                assertFalse(linea.texto().isBlank(), linea.id());
                assertTrue(linea.millis() >= 500, "duración demasiado corta en " + linea.id());
            }
        }
        assertEquals(VozUnidad.PERFILES.size() * VozUnidad.Evento.values().length, VozUnidad.total());
        assertEquals(VozUnidad.total(), VozUnidad.catalogo().size());
    }

    @Test
    void manifiestoSoundsYArchivosOggCoincidenConElCatalogo() throws Exception {
        JsonArray manifest = manifest();
        Map<String, JsonObject> entradas = new HashMap<>();
        for (JsonElement element : manifest) {
            JsonObject entry = element.getAsJsonObject();
            String id = entry.get("id").getAsString();
            assertFalse(entradas.containsKey(id), "id duplicado en el manifiesto: " + id);
            entradas.put(id, entry);
        }
        JsonObject sounds = soundsJson();
        Set<String> perfilesEnManifiesto = new HashSet<>();
        int unidades = 0;
        for (JsonElement element : manifest) {
            JsonObject entry = element.getAsJsonObject();
            if (entry.get("id").getAsString().startsWith("unidad_")) unidades++;
        }
        assertEquals(VozUnidad.total(), unidades, "el manifiesto debe tener las mismas frases de unidad");

        for (VozUnidad.Linea linea : VozUnidad.catalogo()) {
            JsonObject entry = entradas.get(linea.id());
            assertNotNull(entry, "falta en el manifiesto: " + linea.id());
            assertEquals(linea.texto(), entry.get("texto").getAsString(), linea.id());
            assertFalse(entry.get("voz").getAsString().isBlank(), linea.id());
            perfilesEnManifiesto.add(linea.perfil());

            assertTrue(sounds.has(linea.evento()), "sin evento en sounds.json: " + linea.evento());
            JsonArray list = sounds.getAsJsonObject(linea.evento()).getAsJsonArray("sounds");
            assertEquals(1, list.size(), linea.evento());
            JsonElement first = list.get(0);
            String name = first.isJsonObject() ? first.getAsJsonObject().get("name").getAsString() : first.getAsString();
            assertEquals(linea.sonido(), name, linea.evento());

            Path ogg = ASSETS.resolve("sounds").resolve(linea.rutaOgg());
            assertTrue(Files.isRegularFile(ogg), "falta el .ogg de " + linea.id() + ": " + ogg);
            assertTrue(Files.size(ogg) > 1000, "ogg demasiado pequeño: " + ogg);
        }
        assertEquals(new HashSet<>(VozUnidad.PERFILES), perfilesEnManifiesto);
    }

    @Test
    void cacheDeElevenLabsGuardaCadaFraseDeUnidad() throws Exception {
        JsonObject cache = JsonParser.parseString(Files.readString(
                Path.of("tools/voces_elevenlabs_cache.json"))).getAsJsonObject();
        for (VozUnidad.Linea linea : VozUnidad.catalogo()) {
            assertTrue(cache.has(linea.id()), "falta en la caché: " + linea.id());
            JsonObject item = cache.getAsJsonObject(linea.id());
            assertFalse(item.get("hash").getAsString().isBlank(), linea.id());
            assertEquals(linea.texto().length(), item.get("caracteres").getAsInt(), linea.id());
            Path archivo = Path.of(item.get("archivo").getAsString());
            assertTrue(Files.isRegularFile(archivo), "archivo de caché inexistente: " + archivo);
        }
    }

    @Test
    void lasVocesDeUnidadRespetanLaColaYLaPrioridad() {
        VozUnidad.Linea muerte = VozUnidad.linea(UnitKind.RIFLE, VozUnidad.Evento.BAJA);
        long duracion = Math.max(1500, muerte.millis() + 600);
        AudioQueue cola = new AudioQueue();
        AudioQueue.Pedido primera = AudioQueue.Pedido.tropa(muerte.id(), muerte.evento(), "u1", 7, duracion);
        assertTrue(cola.encolar(primera, 0).aceptado());
        // Otra baja en el mismo tipo de evento espera al enfriamiento (2,5 s) y no satura el canal.
        VozUnidad.Linea otra = VozUnidad.linea(UnitKind.MEDIC, VozUnidad.Evento.BAJA);
        AudioQueue.Pedido segunda = AudioQueue.Pedido.tropa(otra.id(), otra.evento(), "u2", 7,
                Math.max(1500, otra.millis() + 600));
        assertFalse(cola.encolar(segunda, 1000).aceptado());
        assertTrue(cola.encolar(segunda, 3000).aceptado());

        assertTrue(AudioQueue.prioridadTropa(5) > AudioQueue.prioridadTropa(0));
        assertTrue(AudioQueue.prioridadTropa(0) > AudioQueue.prioridadTropa(7));
        assertTrue(AudioQueue.prioridadTropa(7) > AudioQueue.prioridadTropa(3));
        assertTrue(AudioQueue.prioridadTropa(3) > AudioQueue.prioridadTropa(6));
        assertTrue(AudioQueue.prioridadTropa(6) > AudioQueue.prioridadTropa(2));
        assertTrue(AudioQueue.prioridadTropa(2) > AudioQueue.prioridadTropa(1));
        for (VozEpica.Aviso aviso : VozEpica.Aviso.values()) {
            assertTrue(AudioQueue.prioridad(aviso) > AudioQueue.prioridadTropa(5), aviso.name());
        }
    }
}
