package com.ejemplo.rtscolony.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AiClientTest {
    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    private String url(int status, String response, AtomicReference<String> body, AtomicReference<String> auth)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            if (body != null) body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (auth != null) auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Test
    void readsOpenAiCompatibleAnswerAndSendsKeyAndJsonMode() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> auth = new AtomicReference<>();
        String url = url(200, "{\"choices\":[{\"message\":{\"content\":\" Hola, colono \"}}]}", body, auth);
        String answer = AiClient.chat(new AiClient.Config(url, "deepseek-chat", "clave-de-prueba"),
                List.of(new AiClient.Message("user", "saluda")), 100, true);
        assertEquals("Hola, colono", answer);
        assertEquals("Bearer clave-de-prueba", auth.get());
        var json = JsonParser.parseString(body.get()).getAsJsonObject();
        assertEquals("deepseek-chat", json.get("model").getAsString());
        assertEquals("json_object", json.getAsJsonObject("response_format").get("type").getAsString());
        assertEquals(100, json.get("max_tokens").getAsInt());
    }

    @Test
    void explainsInsufficientBalanceAndRateLimits() throws Exception {
        String url402 = url(402, "{\"error\":{\"message\":\"Insufficient Balance\"}}", null, null);
        AiClient.AiException noMoney = assertThrows(AiClient.AiException.class,
                () -> AiClient.chat(new AiClient.Config(url402, "deepseek-chat", "k"),
                        List.of(new AiClient.Message("user", "x")), 10, false));
        assertTrue(noMoney.getMessage().contains("Saldo insuficiente"));
        server.stop(0);

        String url429 = url(429, "{}", null, null);
        AiClient.AiException limited = assertThrows(AiClient.AiException.class,
                () -> AiClient.chat(new AiClient.Config(url429, "deepseek-chat", "k"),
                        List.of(new AiClient.Message("user", "x")), 10, false));
        assertTrue(limited.getMessage().contains("Límite o saldo"));
    }

    @Test
    void rejectsMissingKeyBeforeCallingNetwork() {
        AiClient.AiException error = assertThrows(AiClient.AiException.class,
                () -> AiClient.chat(new AiClient.Config("https://api.deepseek.com", "deepseek-chat", " "),
                        List.of(new AiClient.Message("user", "x")), 10, false));
        assertTrue(error.getMessage().contains("Falta la clave"));
    }
}
