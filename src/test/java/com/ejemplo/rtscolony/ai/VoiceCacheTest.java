package com.ejemplo.rtscolony.ai;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VoiceCacheTest {
    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    private String pcmServer(AtomicInteger requests) throws IOException {
        ByteBuffer pcm = ByteBuffer.allocate(4800).order(ByteOrder.LITTLE_ENDIAN); // 2400 muestras a 24 kHz
        for (int i = 0; i < 2400; i++) pcm.putShort((short) (Math.sin(i * 0.05) * 8000));
        byte[] body = pcm.array();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Test
    void keyDependsOnProviderModelVoiceAndText() {
        String base = VoiceCache.key("elevenlabs", "eleven_flash_v2_5", "pNInz6obpgDQGcFmaJgB", "Hola");
        assertEquals(base, VoiceCache.key(" ElevenLabs ", "eleven_flash_v2_5", "pNInz6obpgDQGcFmaJgB", "Hola"));
        assertEquals(64, base.length());
        assertNotEquals(base, VoiceCache.key("elevenlabs", "eleven_flash_v2_5", "pNInz6obpgDQGcFmaJgB", "hola"));
        assertNotEquals(base, VoiceCache.key("elevenlabs", "eleven_multilingual_v2", "pNInz6obpgDQGcFmaJgB", "Hola"));
        assertNotEquals(base, VoiceCache.key("elevenlabs", "eleven_flash_v2_5", "TxGEqnHWrfWFTfGW9XjX", "Hola"));
        assertNotEquals(base, VoiceCache.key("gemini", "eleven_flash_v2_5", "pNInz6obpgDQGcFmaJgB", "Hola"));
    }

    @Test
    void putAndGetRoundTripAndCorruptEntriesAreMisses(@TempDir Path dir) throws Exception {
        short[] audio = {0, 1, -1, 1234, -1234, Short.MAX_VALUE, Short.MIN_VALUE};
        String key = VoiceCache.key("elevenlabs", "modelo", "voz", "texto");
        assertFalse(VoiceCache.has(dir, key));
        assertNull(VoiceCache.get(dir, key));

        VoiceCache.put(dir, key, audio);
        assertTrue(VoiceCache.has(dir, key));
        assertArrayEquals(audio, VoiceCache.get(dir, key));

        // Archivo truncado (bytes impares): se ignora y se vuelve a pedir a la API.
        Files.write(dir.resolve(key + ".pcm"), new byte[] {1, 2, 3});
        assertFalse(VoiceCache.has(dir, key));
        assertNull(VoiceCache.get(dir, key));
    }

    @Test
    void speakCachedHitsApiOnceThenServesFromDiskEvenWithoutKey(@TempDir Path dir) throws Exception {
        AtomicInteger requests = new AtomicInteger();
        String base = pcmServer(requests);

        short[] first = VoiceApi.speakCached(dir, "elevenlabs", base, "clave", "eleven_flash_v2_5", "Charon",
                "", "", "¡A la orden, señor!");
        short[] second = VoiceApi.speakCached(dir, "elevenlabs", base, "", "eleven_flash_v2_5", "Charon",
                "", "", "¡A la orden, señor!");

        assertEquals(1, requests.get());
        assertEquals(4800, first.length);
        assertArrayEquals(first, second);
        assertTrue(VoiceApi.canSpeak(dir, "elevenlabs", "", "eleven_flash_v2_5", "Charon", "", "¡A la orden, señor!"));
        assertFalse(VoiceApi.canSpeak(dir, "elevenlabs", "", "eleven_flash_v2_5", "Charon", "", "Otra frase"));

        // Otra voz o modelo no reutiliza el audio: vuelve a llamar a la API.
        VoiceApi.speakCached(dir, "elevenlabs", base, "clave", "eleven_flash_v2_5", "Kore",
                "", "", "¡A la orden, señor!");
        VoiceApi.speakCached(dir, "elevenlabs", base, "clave", "eleven_multilingual_v2", "Charon",
                "", "", "¡A la orden, señor!");
        assertEquals(3, requests.get());
    }

    @Test
    void withoutKeyAndWithoutCacheFailsSoCallerFallsBackToText(@TempDir Path dir) {
        Path cache = dir.resolve("vacia");
        assertFalse(VoiceApi.canSpeak(cache, "elevenlabs", "", "eleven_flash_v2_5", "Charon", "", "Hola"));
        assertTrue(VoiceApi.canSpeak(cache, "elevenlabs", "clave", "eleven_flash_v2_5", "Charon", "", "Hola"));
        AiClient.AiException error = assertThrows(AiClient.AiException.class,
                () -> VoiceApi.speakCached(cache, "elevenlabs", "https://api.elevenlabs.io/v1", "",
                        "eleven_flash_v2_5", "Charon", "", "", "Hola"));
        assertNotNull(error.getMessage());
        assertTrue(error.getMessage().contains("clave"));
    }
}
