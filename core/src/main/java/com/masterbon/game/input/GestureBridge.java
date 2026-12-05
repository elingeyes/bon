package com.masterbon.game.input;

import com.badlogic.gdx.InputProcessor;

/**
 * Puente thread-safe entre el hilo de la cámara/ML Kit (productor) y el hilo de render
 * de libGDX (consumidor).
 *
 * <p>El módulo Android llama a {@link #publish(GestureData)} desde su executor de CameraX;
 * el juego llama a {@link #poll()} desde render(). Nunca se bloquea el render: la sección
 * crítica solo copia una referencia.</p>
 */
public final class GestureBridge implements GestureSource {
    private final Object lock = new Object();
    private GestureData latest = GestureData.IDLE;

    /** Llamar desde cualquier hilo. */
    public void publish(GestureData data) {
        if (data == null) return;
        synchronized (lock) {
            // Un lanzamiento pendiente no se pisa con lecturas de "apuntando" más nuevas.
            if (latest.launch && !data.launch) return;
            latest = data;
        }
    }

    /** La cámara no necesita registrar ningún procesador de entrada. */
    @Override
    public InputProcessor getInputProcessor() {
        return null;
    }

    @Override
    public GestureData poll() {
        synchronized (lock) {
            GestureData current = latest;
            if (current.launch) latest = GestureData.IDLE; // el lanzamiento se consume una sola vez
            return current;
        }
    }
}
