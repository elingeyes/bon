package com.masterbon.game.input;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;

/**
 * Control provisional (pasos 1-3): estilo tirachinas. Arrastra hacia atrás desde cualquier
 * punto de la pantalla y suelta para lanzar. Funciona con dedo en Android y con ratón en desktop.
 * Será reemplazado por la fuente basada en ML Kit sin tocar el resto del juego.
 */
public class TouchGestureSource extends InputAdapter implements GestureSource {
    /** Arrastre (como fracción del lado menor de la pantalla) que equivale a force = 1. */
    private static final float MAX_DRAG_FRACTION = 0.35f;
    /** Arrastres menores a esto se ignoran (permite cancelar volviendo al punto inicial). */
    private static final float MIN_DRAG_FRACTION = 0.03f;

    private boolean dragging;
    private float startX, startY, curX, curY;
    private GestureData pendingLaunch;

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
        if (pointer != 0) return false;
        dragging = true;
        startX = curX = screenX;
        startY = curY = screenY;
        return true;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
        if (pointer != 0 || !dragging) return false;
        curX = screenX;
        curY = screenY;
        return true;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (pointer != 0 || !dragging) return false;
        curX = screenX;
        curY = screenY;
        dragging = false;
        GestureData launch = compute(true);
        if (launch != null) pendingLaunch = launch;
        return true;
    }

    @Override
    public InputProcessor getInputProcessor() {
        return this;
    }

    @Override
    public GestureData poll() {
        if (pendingLaunch != null) {
            GestureData d = pendingLaunch;
            pendingLaunch = null;
            return d;
        }
        if (dragging) {
            GestureData d = compute(false);
            if (d != null) return d;
        }
        return GestureData.IDLE;
    }

    private GestureData compute(boolean launch) {
        float pullX = startX - curX;  // se lanza en sentido contrario al arrastre
        float pullY = curY - startY;  // la Y de pantalla crece hacia abajo -> se invierte
        float len = (float) Math.sqrt(pullX * pullX + pullY * pullY);
        float ref = Math.min(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        if (len < ref * MIN_DRAG_FRACTION) return null;
        float force = len / (ref * MAX_DRAG_FRACTION);
        return launch ? GestureData.ofLaunch(pullX, pullY, force)
                      : GestureData.ofAim(pullX, pullY, force);
    }
}
