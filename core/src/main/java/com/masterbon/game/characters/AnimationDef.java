package com.masterbon.game.characters;

/**
 * Describe una animación como una TIRA horizontal de fotogramas del mismo tamaño en un solo PNG:
 *
 *   [ f0 | f1 | f2 | f3 ]   -> frames = 4, el ancho del PNG se divide en 4 partes iguales.
 *
 * Una imagen fija es simplemente una tira de 1 fotograma ({@link #still(String)}).
 * Todas las animaciones de un mismo personaje deben tener la misma proporción de fotograma.
 *
 * Además de los fotogramas y su velocidad (en segundos por fotograma, o en FPS), guarda:
 * <ul>
 *   <li>{@code loop}: true = se repite; false = se reproduce una vez y se queda en el último fotograma.</li>
 *   <li>{@code interpolate}: true = entre un fotograma y el siguiente se hace un fundido (cross-fade),
 *       así con pocos dibujos el movimiento se ve fluido a cualquier FPS de pantalla.</li>
 * </ul>
 * La clase es inmutable: los métodos {@code with...} devuelven una copia modificada.
 */
public final class AnimationDef {
    public final String path;
    public final int frames;
    public final float frameDuration;
    public final boolean loop;
    public final boolean interpolate;

    public AnimationDef(String path, int frames, float frameDuration) {
        this(path, frames, frameDuration, false, false);
    }

    public AnimationDef(String path, int frames, float frameDuration, boolean loop, boolean interpolate) {
        if (path == null || path.isEmpty()) throw new IllegalArgumentException("path vacío");
        if (frames < 1) throw new IllegalArgumentException("frames debe ser >= 1: " + path);
        if (frameDuration <= 0f) throw new IllegalArgumentException("frameDuration debe ser > 0: " + path);
        this.path = path;
        this.frames = frames;
        this.frameDuration = frameDuration;
        this.loop = loop;
        this.interpolate = interpolate;
    }

    /** Imagen fija (1 fotograma). */
    public static AnimationDef still(String path) {
        return new AnimationDef(path, 1, 0.2f);
    }

    /** Tira de {@code frames} fotogramas, cada uno visible {@code frameDuration} segundos. */
    public static AnimationDef strip(String path, int frames, float frameDuration) {
        return new AnimationDef(path, frames, frameDuration);
    }

    /** Igual que {@link #strip} pero indicando la velocidad en fotogramas por segundo. */
    public static AnimationDef stripFps(String path, int frames, float fps) {
        if (fps <= 0f) throw new IllegalArgumentException("fps debe ser > 0: " + path);
        return new AnimationDef(path, frames, 1f / fps);
    }

    public AnimationDef withLoop(boolean value) {
        return new AnimationDef(path, frames, frameDuration, value, interpolate);
    }

    public AnimationDef withInterpolation(boolean value) {
        return new AnimationDef(path, frames, frameDuration, loop, value);
    }

    /** Fotogramas por segundo equivalentes. */
    public float fps() {
        return 1f / frameDuration;
    }

    /** Duración de una pasada completa, en segundos. */
    public float duration() {
        return frames * frameDuration;
    }
}
