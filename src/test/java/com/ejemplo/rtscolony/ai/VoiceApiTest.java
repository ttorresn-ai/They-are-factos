package com.ejemplo.rtscolony.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class VoiceApiTest {
    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    private String url(int status, byte[] response, AtomicReference<String> query, AtomicReference<String> key,
                       AtomicReference<String> body) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            if (query != null) query.set(exchange.getRequestURI().getRawQuery());
            if (key != null) key.set(exchange.getRequestHeaders().getFirst("xi-api-key"));
            if (body != null) {
                body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            }
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Test
    void elevenLabsRequestUsesExpectedEndpointAndReturns48kPcm() throws Exception {
        ByteBuffer pcm = ByteBuffer.allocate(4800).order(ByteOrder.LITTLE_ENDIAN); // 2400 muestras a 24 kHz
        for (int i = 0; i < 2400; i++) pcm.putShort((short) (Math.sin(i * 0.05) * 8000));
        AtomicReference<String> query = new AtomicReference<>();
        AtomicReference<String> key = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String base = url(200, pcm.array(), query, key, body);

        short[] audio = VoiceApi.speak("elevenlabs", base, "clave-eleven", "eleven_flash_v2_5",
                "Charon", "", "Habla con autoridad", "¡A la orden, señor!");
        assertEquals(4800, audio.length);
        assertTrue(Math.abs(audio[10]) > 100);
        assertEquals("output_format=pcm_24000", query.get());
        assertEquals("clave-eleven", key.get());
        var json = JsonParser.parseString(body.get()).getAsJsonObject();
        assertEquals("¡A la orden, señor!", json.get("text").getAsString());
        assertEquals("eleven_flash_v2_5", json.get("model_id").getAsString());
        assertTrue(json.has("voice_settings"));
    }

    @Test
    void elevenLabsReportsRejectedKey() throws Exception {
        String base = url(401, "{\"detail\":{\"status\":\"invalid_api_key\"}}".getBytes(StandardCharsets.UTF_8),
                null, null, null);
        AiClient.AiException error = assertThrows(AiClient.AiException.class,
                () -> VoiceApi.speak("elevenlabs", base, "mala", "eleven_flash_v2_5", "Kore", "", "", "hola"));
        assertTrue(error.getMessage().contains("clave rechazada"));
    }

    @Test
    void mapsGameVoicesToElevenLabsIdsAndHonoursOverrides() {
        assertEquals("pNInz6obpgDQGcFmaJgB", VoiceApi.elevenVoice("Charon", ""));
        assertEquals("TxGEqnHWrfWFTfGW9XjX", VoiceApi.elevenVoice("Orus", ""));
        assertEquals("my-custom-id", VoiceApi.elevenVoice("Kore", "Kore=my-custom-id, Aoede=otra"));
        assertEquals("AbCdEfGhIjKlMnOpQrSt", VoiceApi.elevenVoice("AbCdEfGhIjKlMnOpQrSt", ""));
    }
}
