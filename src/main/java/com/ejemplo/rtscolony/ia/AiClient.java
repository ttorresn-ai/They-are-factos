package com.ejemplo.rtscolony.ia;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Cliente mínimo para APIs compatibles con OpenAI (Gemini, Groq y similares).
 * No depende de Minecraft, así se puede probar aparte.
 */
public final class AiClient {
    public static final class Config {
        public String proveedor = "gemini";
        public String url = "";
        public String modelo = "";
        public String clave = "";

        /** Cambia de proveedor y pone su URL y modelo. La clave se borra: cada uno usa la suya. */
        public boolean preset(String name) {
            switch (name) {
                case "gemini" -> {
                    url = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
                    modelo = "gemini-3.5-flash-lite";
                }
                case "groq" -> {
                    url = "https://api.groq.com/openai/v1/chat/completions";
                    modelo = "openai/gpt-oss-120b";
                }
                default -> {
                    return false;
                }
            }
            if (!name.equals(proveedor)) clave = "";
            proveedor = name;
            return true;
        }

        public String effectiveKey() {
            if (!clave.isBlank()) return clave.trim();
            String env = System.getenv("RTSCOLONY_IA_KEY");
            return env == null ? "" : env.trim();
        }

        public static Config load(Path file) throws IOException {
            Config c = null;
            if (Files.exists(file)) {
                try {
                    c = new Gson().fromJson(Files.readString(file, StandardCharsets.UTF_8), Config.class);
                } catch (RuntimeException e) {
                    throw new IOException("JSON mal escrito en " + file.getFileName());
                }
            }
            boolean fresh = c == null;
            if (fresh) c = new Config();
            if (c.proveedor == null) c.proveedor = "gemini";
            if (c.clave == null) c.clave = "";
            if (c.url == null || c.url.isBlank() || c.modelo == null || c.modelo.isBlank()) {
                if (!c.preset(c.proveedor)) c.preset("gemini");
            }
            if (fresh) c.save(file);
            return c;
        }

        public void save(Path file) throws IOException {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(this),
                    StandardCharsets.UTF_8);
        }
    }

    public record Message(String role, String content) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).build();

    public static CompletableFuture<String> chat(Config config, List<Message> messages,
                                                 int maxTokens, boolean json) {
        String key = config.effectiveKey();
        if (key.isEmpty()) return CompletableFuture.failedFuture(new IOException("Falta la clave: usa /ia clave <tu clave>"));
        HttpRequest request;
        try {
            JsonObject body = new JsonObject();
            body.addProperty("model", config.modelo);
            body.addProperty("max_tokens", maxTokens);
            JsonArray list = new JsonArray();
            for (Message m : messages) {
                JsonObject o = new JsonObject();
                o.addProperty("role", m.role());
                o.addProperty("content", m.content());
                list.add(o);
            }
            body.add("messages", list);
            if (json) {
                JsonObject format = new JsonObject();
                format.addProperty("type", "json_object");
                body.add("response_format", format);
            }
            request = HttpRequest.newBuilder(URI.create(config.url))
                    .timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + key)
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                    .build();
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(new IOException("URL o clave con formato inválido"));
        }
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .handle((response, error) -> {
                    if (error != null) throw new IllegalStateException("No hay conexión con la IA");
                    return reply(response.statusCode(), response.body());
                });
    }

    static String reply(int status, String body) {
        if (status != 200) {
            throw new IllegalStateException(switch (status) {
                case 401, 403 -> "La API rechazó la clave (" + status + ")";
                case 404 -> "Modelo o URL no encontrados: revisa /ia modelo";
                case 413, 429 -> "Límite gratuito alcanzado: espera un rato o cambia de proveedor";
                default -> "La API respondió con error " + status;
            });
        }
        try {
            String content = JsonParser.parseString(body).getAsJsonObject()
                    .getAsJsonArray("choices").get(0).getAsJsonObject()
                    .getAsJsonObject("message").get("content").getAsString().trim();
            if (content.isEmpty()) throw new IllegalStateException();
            return content;
        } catch (RuntimeException e) {
            throw new IllegalStateException("La IA devolvió una respuesta vacía o ilegible");
        }
    }
}
