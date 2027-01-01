package com.ejemplo.rtscolony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class VozEpicaTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/rtscolony");

    private static JsonObject soundsJson() throws Exception {
        return JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject();
    }

    @Test
    void cadaAvisoTieneEventoSonidoYArchivoOggEnSoundsJson() throws Exception {
        JsonObject sounds = soundsJson();
        for (VozEpica.Aviso aviso : VozEpica.Aviso.values()) {
            assertTrue(sounds.has(aviso.evento()), "falta el evento " + aviso.evento());
            JsonArray list = sounds.getAsJsonObject(aviso.evento()).getAsJsonArray("sounds");
            assertEquals(1, list.size(), aviso.evento());
            JsonElement first = list.get(0);
            String name = first.isJsonObject() ? first.getAsJsonObject().get("name").getAsString() : first.getAsString();
            assertEquals(aviso.sonido(), name);
            assertTrue(aviso.sonido().startsWith("rtscolony:"), aviso.sonido());
            Path ogg = ASSETS.resolve("sounds").resolve(aviso.sonido().substring("rtscolony:".length()) + ".ogg");
            assertTrue(Files.isRegularFile(ogg), "falta el .ogg de " + aviso.evento() + ": " + ogg);
            assertTrue(Files.size(ogg) > 1000, "ogg demasiado pequeño: " + ogg);
            assertFalse(aviso.texto().isBlank(), "texto vacío en " + aviso.evento());
            assertTrue(aviso.millis() >= 3000, "duración corta en " + aviso.evento());
        }
    }

    @Test
    void manifiestoOfflineYCatalogoJavaCoinciden() throws Exception {
        JsonArray manifest = JsonParser.parseString(
                Files.readString(Path.of("tools/voces_elevenlabs_manifest.json"))).getAsJsonArray();
        JsonObject sounds = soundsJson();
        Set<String> sonidos = Arrays.stream(VozEpica.Aviso.values())
                .map(VozEpica.Aviso::sonido).collect(Collectors.toSet());
        assertTrue(manifest.size() > 0);
        int avisos = 0;
        for (JsonElement element : manifest) {
            JsonObject entry = element.getAsJsonObject();
            String id = entry.get("id").getAsString();
            String texto = entry.get("texto").getAsString();
            if (id.startsWith("unidad_")) continue; // las voces de tropa se validan en VozUnidadTest
            assertTrue(id.startsWith("aviso_"), "prefijo desconocido en el manifiesto: " + id);
            avisos++;
            assertTrue(sonidos.contains("rtscolony:voice/" + id), "sin aviso Java para " + id);
            assertTrue(sounds.has("aviso." + id.substring("aviso_".length())), "sin evento en sounds.json para " + id);
            assertTrue(Arrays.stream(VozEpica.Aviso.values()).anyMatch(a -> a.texto().equals(texto)),
                    "el texto de " + id + " no coincide con VozEpica");
        }
        assertEquals(avisos, VozEpica.Aviso.values().length,
                "el manifiesto y el catálogo Java deben tener los mismos avisos épicos");
    }

    @Test
    void losSubtitulosEpicosSeDistinguenYSeLeenSobreCuero() {
        assertTrue(VozEpica.Aviso.VICTORIA.color() != VozEpica.Aviso.HORDA_1.color());
        assertTrue(VozEpica.Aviso.DERROTA.color() != VozEpica.Aviso.HORDA_1.color());
        for (VozEpica.Aviso aviso : VozEpica.Aviso.values()) {
            double ratio = AvisosCombate.contraste(aviso.color(), AvisosCombate.FONDO_CUERO);
            assertTrue(ratio >= 4.5, "poco contraste en " + aviso + ": " + ratio);
            double radio = AvisosCombate.contraste(AvisosCombate.TEXTO_RADIO, AvisosCombate.FONDO_CUERO);
            assertTrue(radio >= 4.5, "poco contraste del texto de radio: " + radio);
        }
    }
}
