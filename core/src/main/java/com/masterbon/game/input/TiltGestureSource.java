package com.masterbon.game.input;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;

/**
 * Control por inclinación: gira el móvil para apuntar, mantén un dedo para cargar la fuerza y suelta para lanzar.
 * Toda la lógica está en {@link TiltTracker}; esta clase solo le pasa el acelerómetro y los eventos táctiles.
 *
 * Solo tiene sentido si el dispositivo tiene acelerómetro (ver {@link ControlSelector#isTiltAvailable()}).
 */
public final class TiltGestureSource implements GestureSource {
    /** Evita saltos si un frame tarda mucho (pausa de la app, por ejemplo). */
    private static final float MAX_DT = 0.1f;

    private final TiltTracker tracker = new TiltTracker();

    private final InputProcessor touch = new InputAdapter() {
        @Override
        public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            if (pointer != 0) return false;
            tracker.press();
            return true;
        }

        @Override
        public boolean touchUp(int screenX, int screenY, int pointer, int button) {
            if (pointer != 0) return false;
            tracker.release();
            return true;
        }

        @Override
        public boolean touchCancelled(int screenX, int screenY, int pointer, int button) {
            if (pointer != 0) return false;
            tracker.cancel(); // el sistema interrumpió el toque: no se lanza
            return true;
        }
    };

    /** Lado al que mira quien dispara (+1 derecha, -1 izquierda); el juego lo actualiza en cada turno. */
    public void setFacing(int facing) {
        tracker.setFacing(facing);
    }

    /** Descarta cualquier pulsación y calibración previa (al activar o desactivar este modo). */
    public void reset() {
        tracker.reset();
    }

    @Override
    public GestureData poll() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), MAX_DT);
        return tracker.update(dt,
                Gdx.input.getAccelerometerX(),
                Gdx.input.getAccelerometerY(),
                Gdx.input.getAccelerometerZ(),
                Gdx.input.getRotation());
    }

    @Override
    public InputProcessor getInputProcessor() {
        return touch;
    }
}
