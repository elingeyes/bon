package com.masterbon.game.ui;

import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.masterbon.game.Sfx;

/**
 * Convierte toques de pantalla en clics sobre {@link Button}s (coordenadas del mundo, respetando las
 * franjas del viewport). Un botón se activa al SOLTAR sobre él; si el dedo se aleja, se cancela.
 * Devuelve true solo cuando el toque empezó en un botón, así el resto del juego no lo recibe.
 */
public final class ButtonInput extends InputAdapter {
    private final Viewport viewport;
    private final Array<Button> buttons = new Array<Button>();
    private final Vector2 tmp = new Vector2();
    private Button pressed;
    private Sfx sfx;

    public ButtonInput(Viewport viewport) {
        this.viewport = viewport;
    }

    /** Si se indica, suena un "clic" cada vez que se pulsa un botón o una tarjeta. */
    public ButtonInput withClickSound(Sfx sfx) {
        this.sfx = sfx;
        return this;
    }

    public void add(Button button) {
        buttons.add(button);
    }

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
        if (pointer != 0) return false;
        viewport.unproject(tmp.set(screenX, screenY));
        for (int i = buttons.size - 1; i >= 0; i--) {
            Button b = buttons.get(i);
            if (b.contains(tmp.x, tmp.y)) {
                pressed = b;
                b.pressed = true;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
        if (pressed == null || pointer != 0) return false;
        viewport.unproject(tmp.set(screenX, screenY));
        pressed.pressed = pressed.contains(tmp.x, tmp.y);
        return true;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (pressed == null || pointer != 0) return false;
        Button b = pressed;
        pressed = null;
        b.pressed = false;
        viewport.unproject(tmp.set(screenX, screenY));
        if (b.contains(tmp.x, tmp.y)) {
            if (sfx != null) sfx.play(Sfx.Id.CLICK);
            b.click();
        }
        return true;
    }
}
