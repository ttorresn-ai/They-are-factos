package com.ejemplo.rtscolony.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;

/**
 * Voz a texto (API con formato OpenAI, p. ej. Whisper en Groq) y texto a voz
 * (ElevenLabs o Gemini). El audio de Simple Voice Chat es mono de 16 bits a 48 kHz.
 * Sin clases de Minecraft.
 */
final class VoiceApi {
    static final int RATE = 48000;

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    private VoiceApi() {}

    // ---------- Voz a texto ----------

    static String transcribe(AiClient.Config config, String model, short[] audio) throws AiClient.AiException {
        check(config.url(), config.key(), "Falta la clave de voz a texto (oido_clave o clave)");
        String boundary = "rtscolony" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        try {
            field(body, boundary, "model", model);
            field(body, boundary, "language", "es");
            field(body, boundary, "response_format", "json");
            body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"voz.wav\"\r\n"
                    + "Content-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            body.write(wav16k(audio));
            body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new AiClient.AiException("No se pudo preparar el audio");
        }
        JsonObject json = send(HttpRequest.newBuilder(URI.create(trim(config.url()) + "/audio/transcriptions"))
                .header("Authorization", "Bearer " + config.key())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())), "Voz a texto");
        return json.has("text") ? json.get("text").getAsString().trim() : "";
    }

    private static void field(ByteArrayOutputStream body, String boundary, String name, String value)
            throws IOException {
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n"
                + value + "\r\n").getBytes(StandardCharsets.UTF_8));
    }

    /** WAV a 16 kHz (promediando de tres en tres): suficiente para reconocer voz y pesa un tercio. */
    static byte[] wav16k(short[] audio) {
        int samples = audio.length / 3;
        ByteBuffer out = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN);
        out.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + samples * 2)
                .put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16)
                .putShort((short) 1).putShort((short) 1).putInt(16000).putInt(32000)
                .putShort((short) 2).putShort((short) 16)
                .put("data".getBytes(StandardCharsets.US_ASCII)).putInt(samples * 2);
        for (int i = 0; i < samples; i++) {
            out.putShort((short) ((audio[i * 3] + audio[i * 3 + 1] + audio[i * 3 + 2]) / 3));
        }
        return out.array();
    }

    // ---------- Texto a voz ----------

    /** Enruta según el proveedor configurado. */
    static short[] speak(String provider, String url, String key, String model, String voice, String voiceMap,
                         String style, String text) throws AiClient.AiException {
        if ("elevenlabs".equalsIgnoreCase(provider)) return eleven(url, key, model, voice, voiceMap, text);
        return gemini(url, key, model, voice, style, text);
    }

    /** Modelo efectivo (el mismo que se envía a la API) para la clave de caché. */
    private static String effectiveModel(String provider, String model) {
        boolean eleven = "elevenlabs".equalsIgnoreCase(provider);
        if (model == null || model.isBlank()) return eleven ? "eleven_flash_v2_5" : "";
        return model.trim();
    }

    /** Voz efectiva que se envía a la API (para ElevenLabs, ya traducida con voz_mapa). */
    private static String effectiveVoice(String provider, String voice, String voiceMap) {
        boolean eleven = "elevenlabs".equalsIgnoreCase(provider);
        return eleven ? elevenVoice(voice, voiceMap) : (voice == null ? "" : voice.trim());
    }

    /** Clave de caché para texto+voz+modelo del proveedor configurado. */
    static String cacheKey(String provider, String model, String voice, String voiceMap, String text) {
        return VoiceCache.key(provider, effectiveModel(provider, model), effectiveVoice(provider, voice, voiceMap),
                text);
    }

    /**
     * Hay voz disponible si existe clave o si ya está el audio en caché (un acierto no gasta créditos
     * ni necesita red). Si no, la conversación sigue solo con texto.
     */
    static boolean canSpeak(Path cacheDir, String provider, String key, String model, String voice,
                            String voiceMap, String text) {
        if (key != null && !key.isBlank()) return true;
        return VoiceCache.has(cacheDir, cacheKey(provider, model, voice, voiceMap, text));
    }

    /** Habla usando la caché en disco: primero busca el texto+voz+modelo y solo pide a la API si falta. */
    static short[] speakCached(Path cacheDir, String provider, String url, String key, String model, String voice,
                               String voiceMap, String style, String text) throws AiClient.AiException {
        String id = cacheKey(provider, model, voice, voiceMap, text);
        short[] cached = VoiceCache.get(cacheDir, id);
        if (cached != null) return cached;
        short[] audio = speak(provider, url, key, model, voice, voiceMap, style, text);
        VoiceCache.put(cacheDir, id, audio);
        return audio;
    }

    private static short[] gemini(String url, String key, String model, String voice, String style, String text)
            throws AiClient.AiException {
        check(url, key, "Falta voz_clave en config/rtscolony-ia.properties");
        JsonObject part = new JsonObject();
        part.addProperty("text", text);
        if (model.startsWith("gemini-3.8")) {
            JsonObject metadata = new JsonObject();
            metadata.addProperty("style", style);
            part.add("speech_metadata", metadata);
        }
        JsonObject content = new JsonObject();
        content.addProperty("role", "user");
        content.add("parts", array(part));
        JsonObject prebuilt = new JsonObject();
        prebuilt.addProperty("voiceName", voice);
        JsonObject voiceConfig = new JsonObject();
        voiceConfig.add("prebuiltVoiceConfig", prebuilt);
        JsonObject speech = new JsonObject();
        speech.add("voiceConfig", voiceConfig);
        JsonObject generation = new JsonObject();
        JsonArray modalities = new JsonArray();
        modalities.add("AUDIO");
        generation.add("responseModalities", modalities);
        generation.add("speechConfig", speech);
        JsonObject body = new JsonObject();
        body.add("contents", array(content));
        body.add("generationConfig", generation);

        JsonObject json = send(HttpRequest.newBuilder(URI.create(trim(url) + "/models/" + model + ":generateContent"))
                .header("x-goog-api-key", key)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())), "Texto a voz");
        try {
            String data = json.getAsJsonArray("candidates").get(0).getAsJsonObject()
                    .getAsJsonObject("content").getAsJsonArray("parts").get(0).getAsJsonObject()
                    .getAsJsonObject("inlineData").get("data").getAsString();
            return to48k(Base64.getDecoder().decode(data));
        } catch (RuntimeException e) {
            throw new AiClient.AiException("Texto a voz: respuesta no reconocida");
        }
    }

    /** ElevenLabs devuelve PCM mono de 24 kHz con output_format=pcm_24000. */
    private static short[] eleven(String url, String key, String model, String voice, String voiceMap, String text)
            throws AiClient.AiException {
        check(url, key, "Falta voz_clave (o ELEVENLABS_API_KEY) para ElevenLabs");
        String base = trim(url);
        if (!base.endsWith("/v1")) base += "/v1";
        JsonObject body = new JsonObject();
        body.addProperty("text", text);
        body.addProperty("model_id", model == null || model.isBlank() ? "eleven_flash_v2_5" : model);
        JsonObject settings = new JsonObject();
        settings.addProperty("stability", 0.5);
        settings.addProperty("similarity_boost", 0.75);
        settings.addProperty("style", 0.35);
        settings.addProperty("use_speaker_boost", true);
        body.add("voice_settings", settings);
        String endpoint = base + "/text-to-speech/" + elevenVoice(voice, voiceMap) + "?output_format=pcm_24000";
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(60))
                    .header("xi-api-key", key)
                    .header("Content-Type", "application/json")
                    .header("Accept", "audio/pcm")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
            int status = response.statusCode();
            if (status == 401 || status == 403) throw new AiClient.AiException("ElevenLabs: clave rechazada");
            if (status == 402) throw new AiClient.AiException("ElevenLabs: faltan créditos");
            if (status == 429) throw new AiClient.AiException("ElevenLabs: límite o créditos agotados");
            if (status == 404) {
                throw new AiClient.AiException("ElevenLabs: voz o modelo no encontrados (revisa voz_mapa y voz_modelo)");
            }
            if (status != 200) throw new AiClient.AiException("ElevenLabs: error " + status + detail(response.body()));
            byte[] audio = response.body();
            if (audio == null || audio.length < 2) throw new AiClient.AiException("ElevenLabs: audio vacío");
            return to48k(audio);
        } catch (IOException e) {
            throw new AiClient.AiException("ElevenLabs: sin conexión");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiClient.AiException("Petición cancelada");
        } catch (IllegalArgumentException e) {
            throw new AiClient.AiException("ElevenLabs: url no válida");
        }
    }

    /**
     * Los nombres de voz del juego (Charon, Orus, Kore, Aoede) se traducen a identificadores
     * públicos de ElevenLabs; voz_mapa permite cambiarlos sin recompilar. Un identificador
     * largo pasado directamente también se acepta.
     */
    static String elevenVoice(String voice, String voiceMap) {
        if (voiceMap != null && !voiceMap.isBlank()) {
            for (String pair : voiceMap.split(",")) {
                int at = pair.indexOf('=');
                if (at > 0 && pair.substring(0, at).trim().equalsIgnoreCase(voice == null ? "" : voice)) {
                    String id = pair.substring(at + 1).trim();
                    if (!id.isEmpty()) return id;
                }
            }
        }
        if (voice != null && voice.matches("[A-Za-z0-9]{15,}")) return voice;
        return switch (voice == null ? "" : voice) {
            case "Charon" -> "pNInz6obpgDQGcFmaJgB"; // Adam
            case "Orus" -> "TxGEqnHWrfWFTfGW9XjX";   // Josh
            case "Kore" -> "21m00Tcm4TlvDq8ikWAM";   // Rachel
            case "Aoede" -> "EXAVITQu4vr4xnSDxMaL";  // Bella
            default -> "21m00Tcm4TlvDq8ikWAM";
        };
    }

    private static String detail(byte[] body) {
        if (body == null || body.length == 0) return "";
        try {
            JsonObject json = JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!json.has("detail")) return "";
            JsonElement detail = json.get("detail");
            if (detail.isJsonObject() && detail.getAsJsonObject().has("message")) {
                return ": " + detail.getAsJsonObject().get("message").getAsString();
            }
            if (detail.isJsonPrimitive()) return ": " + detail.getAsString();
        } catch (RuntimeException ignored) {
            // El cuerpo de error no era JSON; se devuelve solo el código.
        }
        return "";
    }

    /** Acepta WAV o PCM sin cabecera (24 kHz) y lo pasa a 48 kHz. */
    static short[] to48k(byte[] audio) {
        ByteBuffer in = ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN);
        int rate = 24000, start = 0, length = audio.length;
        if (audio.length > 12 && audio[0] == 'R' && audio[1] == 'I' && audio[2] == 'F' && audio[3] == 'F') {
            start = length = 0;
            for (int at = 12; at + 8 <= audio.length;) {
                String id = new String(audio, at, 4, StandardCharsets.US_ASCII);
                int size = in.getInt(at + 4);
                if (id.equals("fmt ")) rate = in.getInt(at + 12);
                if (id.equals("data")) {
                    start = at + 8;
                    length = size < 0 ? audio.length - start : Math.min(size, audio.length - start);
                    break;
                }
                if (size < 0 || size > audio.length) break;
                at += 8 + size + (size & 1);
            }
        }
        int samples = length / 2;
        if (samples == 0 || rate <= 0) throw new IllegalArgumentException("audio vacío");
        short[] out = new short[(int) Math.min((long) samples * RATE / rate, RATE * 60L)];
        for (int i = 0; i < out.length; i++) { // interpolación lineal
            double at = (double) i * rate / RATE;
            int a = (int) at, b = Math.min(a + 1, samples - 1);
            double f = at - a;
            out[i] = (short) Math.round(in.getShort(start + a * 2) * (1 - f) + in.getShort(start + b * 2) * f);
        }
        return out;
    }

    // ---------- Común ----------

    private static JsonArray array(JsonObject only) {
        JsonArray a = new JsonArray();
        a.add(only);
        return a;
    }

    private static String trim(String url) {
        return url.replaceAll("/+$", "");
    }

    private static void check(String url, String key, String noKey) throws AiClient.AiException {
        if (key.isBlank()) throw new AiClient.AiException(noKey);
        boolean local = url.matches("http://(localhost|127\\.0\\.0\\.1)(:\\d+)?(/.*)?");
        if (!url.startsWith("https://") && !local) throw new AiClient.AiException("La URL de la IA debe usar https");
    }

    private static JsonObject send(HttpRequest.Builder request, String what) throws AiClient.AiException {
        try {
            HttpResponse<String> response = HTTP.send(request.timeout(Duration.ofSeconds(60)).build(),
                    HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status == 401 || status == 403) throw new AiClient.AiException(what + ": clave rechazada");
            if (status == 402) throw new AiClient.AiException(what + ": saldo insuficiente");
            if (status == 429) throw new AiClient.AiException(what + ": límite o saldo agotado");
            if (status == 404) throw new AiClient.AiException(what + ": modelo o url no encontrados");
            if (status != 200) throw new AiClient.AiException(what + ": error " + status);
            return JsonParser.parseString(response.body()).getAsJsonObject();
        } catch (IOException e) {
            throw new AiClient.AiException(what + ": sin conexión");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiClient.AiException("Petición cancelada");
        } catch (RuntimeException e) {
            throw new AiClient.AiException(what + ": respuesta no reconocida");
        }
    }
}
