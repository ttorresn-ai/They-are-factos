package com.ejemplo.rtscolony;

/**
 * Decide cuándo hay que repintar la textura del mapa cenital (T22): solo si cambió la vista
 * (centro, escala o tamaño), si el relieve se marcó sucio o si pasó el enfriamiento de 50 ms.
 * Lógica pura, sin Minecraft, para probarla con JUnit.
 */
public final class MapRepaint {
    public static final long COOLDOWN_MS = 50;

    private boolean valid;
    private boolean dirty = true;
    private int side;
    private double centerX, centerZ, scale;
    private long nextPaint;

    public void invalidate() {
        valid = false;
        dirty = true;
    }

    public void markDirty() {
        dirty = true;
    }

    /**
     * True cuando toca repintar; en ese caso actualiza el estado y fija el siguiente enfriamiento.
     * Si la vista cambió pero aún no pasó el enfriamiento, no consume el cambio: la próxima
     * llamada después del plazo sí repintará.
     */
    public boolean shouldPaint(long now, int side, double centerX, double centerZ, double scale) {
        boolean changed = !valid || side != this.side || centerX != this.centerX
                || centerZ != this.centerZ || scale != this.scale;
        if (!changed && !dirty) return false;
        if (now < nextPaint) return false;
        this.valid = true;
        this.dirty = false;
        this.side = side;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.scale = scale;
        this.nextPaint = now + COOLDOWN_MS;
        return true;
    }
}
