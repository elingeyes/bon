package com.masterbon.game.input;

import com.badlogic.gdx.InputProcessor;

/**
 * Elige qué control está activo: el normal (arrastrar con el dedo, y la cámara en Android) o el de inclinación.
 * Es la única fuente que ve el juego; el cambio se hace desde la pantalla de selección de personajes.
 *
 * Los dos modos NO funcionan a la vez porque chocan: en modo inclinación cualquier toque en la pantalla
 * significa "cargar", y en modo normal un toque suelto no debe lanzar nada.
 *
 * Si el dispositivo no tiene acelerómetro (escritorio) no hay control por inclinación y solo existe el normal.
 */
public final class ControlSelector implements GestureSource {
    private final GestureSource standard;
    private final TiltGestureSource tilt; // null si no hay acelerómetro
    private boolean tiltMode;

    /** @param tilt fuente de inclinación, o null si el dispositivo no tiene acelerómetro */
    public ControlSelector(GestureSource standard, TiltGestureSource tilt) {
        this.standard = standard;
        this.tilt = tilt;
    }

    public boolean isTiltAvailable() {
        return tilt != null;
    }

    public boolean isTiltMode() {
        return tiltMode;
    }

    /** Activa o desactiva la inclinación (se ignora si el dispositivo no la tiene). Llamar solo desde los menús. */
    public void setTiltMode(boolean on) {
        boolean newMode = on && tilt != null;
        if (newMode == tiltMode) return;
        tiltMode = newMode;
        if (tilt != null) tilt.reset();
    }

    /** El juego avisa a quién le toca (hacia dónde mira) en cada frame; la inclinación lo necesita para la dirección. */
    public void setShooterFacing(int facing) {
        if (tilt != null) tilt.setFacing(facing);
    }

    @Override
    public GestureData poll() {
        // La fuente normal se consulta SIEMPRE: así un lanzamiento pendiente (p. ej. de la cámara)
        // nunca queda sin consumir, aunque el modo activo sea otro.
        GestureData normal = standard.poll();
        return tiltMode ? tilt.poll() : normal;
    }

    /**
     * Procesador de entrada del modo activo. El juego lo pide al mostrar la pantalla de combate, y el modo
     * solo cambia en el menú (antes de empezar), así que no hace falta nada más.
     */
    @Override
    public InputProcessor getInputProcessor() {
        return tiltMode ? tilt.getInputProcessor() : standard.getInputProcessor();
    }
}
