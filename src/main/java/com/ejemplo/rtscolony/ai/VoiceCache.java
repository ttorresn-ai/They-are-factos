package com.ejemplo.rtscolony.ai;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Caché en disco del audio de texto a voz, indexada por proveedor, modelo, voz y texto.
 * Guarda PCM mono de 16 bits a 48 kHz (el mismo formato de {@link VoiceApi#RATE}).
 * Los fallos de disco se ignoran: la caché es una optimización, nunca un requisito.
 * Sin clases de Minecraft para poder probarla con JUnit.
 */
final class VoiceCache {
    private static final String VERSION = "v1";

    private VoiceCache() {}

    /** Hash SHA-256 estable para la combinación proveedor+modelo+voz+texto. */
    static String key(String provider, String model, String voice, String text) {
        String data = VERSION + "\n" + clean(provider).toLowerCase(Locale.ROOT) + "\n" + clean(model) + "\n"
                + clean(voice) + "\n" + (text == null ? "" : text);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static Path file(Path dir, String key) {
        return dir.resolve(key + ".pcm");
    }

    /** true si hay un archivo de caché no vacío para esa clave. */
    static boolean has(Path dir, String key) {
        if (dir == null || key == null || key.length() != 64) return false;
        try {
            Path file = file(dir, key);
            return Files.isRegularFile(file) && Files.size(file) >= 2 && Files.size(file) % 2 == 0;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** Devuelve el audio guardado, o null si no existe o está corrupto. */
    static short[] get(Path dir, String key) {
        if (dir == null || key == null || key.length() != 64) return null;
        try {
            Path file = file(dir, key);
            if (!Files.isRegularFile(file)) return null;
            byte[] bytes = Files.readAllBytes(file);
            if (bytes.length < 2 || (bytes.length & 1) != 0) return null;
            short[] audio = new short[bytes.length / 2];
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(audio);
            return audio;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Guarda el audio de forma atómica; si falla el disco, no interrumpe la partida. */
    static void put(Path dir, String key, short[] audio) {
        if (dir == null || key == null || key.length() != 64 || audio == null || audio.length == 0) return;
        Path temp = null;
        try {
            Files.createDirectories(dir);
            ByteBuffer bytes = ByteBuffer.allocate(audio.length * 2).order(ByteOrder.LITTLE_ENDIAN);
            bytes.asShortBuffer().put(audio);
            temp = Files.createTempFile(dir, key + "-", ".tmp");
            Files.write(temp, bytes.array());
            Path target = file(dir, key);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            temp = null;
        } catch (IOException | RuntimeException ignored) {
            // Sin espacio o permisos: se sigue sin caché.
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // Limpieza best-effort.
                }
            }
        }
    }
}
