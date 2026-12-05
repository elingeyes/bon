package com.masterbon.game.input;

import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;

/**
 * Junta varias fuentes de control (p. ej. táctil + cámara) para que funcionen a la vez:
 * si la cámara falla o no hay permiso, el dedo sigue funcionando.
 *
 * Prioridad en cada frame: un lanzamiento de cualquiera > apuntado de la primera fuente que apunte > nada.
 * TODAS se consultan siempre, para que un lanzamiento pendiente de una fuente nunca quede sin consumir.
 */
public final class CompositeGestureSource implements GestureSource {
    private final GestureSource[] sources;

    public CompositeGestureSource(GestureSource... sources) {
        this.sources = sources.clone();
    }

    @Override
    public GestureData poll() {
        GestureData best = GestureData.IDLE;
        for (GestureSource s : sources) {
            GestureData d = s.poll();
            if (d.launch) {
                if (!best.launch) best = d;
            } else if (d.aiming && !best.launch && !best.aiming) {
                best = d;
            }
        }
        return best;
    }

    @Override
    public InputProcessor getInputProcessor() {
        InputMultiplexer multiplexer = null;
        InputProcessor single = null;
        for (GestureSource s : sources) {
            InputProcessor p = s.getInputProcessor();
            if (p == null) continue;
            if (single == null) {
                single = p;
            } else {
                if (multiplexer == null) {
                    multiplexer = new InputMultiplexer();
                    multiplexer.addProcessor(single);
                }
                multiplexer.addProcessor(p);
            }
        }
        return multiplexer != null ? multiplexer : single;
    }
}
