package com.masterbon.game.input;

import com.badlogic.gdx.InputProcessor;

/**
 * Lo único que el juego (core) necesita saber de cómo se controla.
 * Se consulta UNA vez por frame desde el hilo de render.
 */
public interface GestureSource {
    /** Nunca devuelve null. El evento {@code launch} se entrega una sola vez. */
    GestureData poll();

    /**
     * Procesador de entrada que esta fuente necesita registrar (el táctil lo necesita; la cámara no).
     * null si no requiere ninguno. Así el juego no tiene que saber de qué tipo es la fuente.
     */
    InputProcessor getInputProcessor();
}
