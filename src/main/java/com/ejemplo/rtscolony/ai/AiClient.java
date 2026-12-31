package com.ejemplo.rtscolony.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/** Cliente mínimo para cualquier API con formato "chat/completions" de OpenAI. Sin clases de Minecraft. */
public final class AiClient {
    public record Message(String role, String content) {}

    public record Config(String url, String model, String key) {}

    /** El mensaje está pensado para mostrarse al jugador; nunca incluye la clave. */
    public static final class AiException extends Exception {
        AiException(String message) {
            super(message);
        }
    }

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    private AiClient() {}

    public static String chat(Config config, List<Message> messages, int maxTokens, boolean json) throws AiException {
        if (config.key().isBlank()) throw new AiException("Falta la clave: ponla en config/rtscolony-ia.properties");
        boolean local = config.url().matches("http://(localhost|127\\.0\\.0\\.1)(:\\d+)?(/.*)?");
        if (!config.url().startsWith("https://") && !local) throw new AiException("La url de la IA debe usar https");

        JsonObject body = new JsonObject();
        body.addProperty("model", config.model());
        JsonArray list = new JsonArray();
        for (Message m : messages) {
            JsonObject o = new JsonObject();
            o.addProperty("role", m.role());
            o.addProperty("content", m.content());
            list.add(o);
        }
        body.add("messages", list);
        body.addProperty(config.url().contains("groq.com") ? "max_completion_tokens" : "max_tokens", maxTokens);
        if (config.model().contains("gpt-oss")) body.addProperty("reasoning_effort", "low");
        if (json) {
            JsonObject format = new JsonObject();
            format.addProperty("type", "json_object");
            body.add("response_format", format);
        }

        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(config.url().replaceAll("/+$", "") + "/chat/completions"))
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Bearer " + config.key())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status == 401 || status == 403) throw new AiException("La API rechazó la clave");
            if (status == 402) throw new AiException("Saldo insuficiente de la API: recarga o cambia de proveedor");
            if (status == 429) throw new AiException("Límite o saldo de la API alcanzado: espera o revisa tu plan");
            if (status == 404) throw new AiException("Modelo o url no encontrados: revisa la configuración");
            if (status != 200) throw new AiException("La API respondió con error " + status);
            var content = JsonParser.parseString(response.body()).getAsJsonObject()
                    .getAsJsonArray("choices").get(0).getAsJsonObject()
                    .getAsJsonObject("message").get("content");
            if (content == null || content.isJsonNull() || content.getAsString().isBlank()) {
                throw new AiException("La IA no devolvió texto; intenta de nuevo");
            }
            return content.getAsString().trim();
        } catch (IOException e) {
            throw new AiException("No hay conexión con la API");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiException("Petición cancelada");
        } catch (RuntimeException e) {
            throw new AiException("Respuesta de la API no reconocida");
        }
    }
}
