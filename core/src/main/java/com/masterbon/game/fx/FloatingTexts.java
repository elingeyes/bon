package com.masterbon.game.fx;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.masterbon.game.ui.Palette;
import com.masterbon.game.ui.UiText;

/** Textos que suben y se desvanecen ("-40", "¡CABEZAZO!"). Pool fijo, se dibujan entre batch.begin() y end(). */
public final class FloatingTexts {
    private final int max;
    private final String[] text;
    private final float[] x, y, vy, life, maxLife, size;
    private final Color[] color;
    private final boolean[] pop;
    private static final float OUTLINE = 0.03f;
    private static final float[] DX = {-1f, 0f, 1f, -1f, 1f, -1f, 0f, 1f};
    private static final float[] DY = {-1f, -1f, -1f, 0f, 0f, 1f, 1f, 1f};
    private final Color tmp = new Color();
    private final Color shadow = new Color();
    private int cursor;

    public FloatingTexts(int max) {
        this.max = max;
        text = new String[max];
        x = new float[max]; y = new float[max]; vy = new float[max];
        life = new float[max]; maxLife = new float[max]; size = new float[max];
        color = new Color[max];
        pop = new boolean[max];
        for (int i = 0; i < max; i++) color[i] = new Color(Color.WHITE);
    }

    public void spawn(String message, float px, float py, float textSize, Color c, float lifeSeconds) {
        spawn(message, px, py, textSize, c, lifeSeconds, true);
    }

    /** {@code withPop} = entra grande y se asienta, con un temblor corto (golpes); false = aparece quieto (fallos). */
    public void spawn(String message, float px, float py, float textSize, Color c, float lifeSeconds, boolean withPop) {
        int i = cursor;
        pop[i] = withPop;
        cursor = (cursor + 1) % max;
        text[i] = message;
        x[i] = px; y[i] = py; vy[i] = 1.4f;
        life[i] = lifeSeconds; maxLife[i] = lifeSeconds; size[i] = textSize;
        color[i].set(c);
    }

    public void update(float dt) {
        for (int i = 0; i < max; i++) {
            if (life[i] <= 0f) continue;
            life[i] -= dt;
            y[i] += vy[i] * dt;
            vy[i] *= Math.max(0f, 1f - 1.5f * dt); // frena poco a poco
        }
    }

    public void draw(UiText ui, SpriteBatch batch) {
        for (int i = 0; i < max; i++) {
            if (life[i] <= 0f) continue;
            float t = 1f - life[i] / maxLife[i];                       // 0 al nacer, 1 al morir
            float a = Math.min(1f, life[i] / maxLife[i] * 2f);
            float scale = 1f;
            float shakeX = 0f;
            if (pop[i]) {
                scale = t < 0.12f ? MathUtils.lerp(0.4f, 1.35f, t / 0.12f)          // entra grande
                        : t < 0.25f ? MathUtils.lerp(1.35f, 1.0f, (t - 0.12f) / 0.13f) : 1f;
                if (t < 0.2f) shakeX = MathUtils.random(-0.04f, 0.04f);              // temblor al aparecer
            }
            float s = size[i] * scale;
            float px = x[i] + shakeX;
            // contorno: 8 copias oscuras desplazadas
            shadow.set(Palette.SHADOW);
            shadow.r = 0.05f; shadow.g = 0.04f; shadow.b = 0.04f;
            shadow.a = 0.9f * a;
            for (int k = 0; k < 8; k++) {
                ui.drawCentered(batch, text[i], px + DX[k] * OUTLINE, y[i] + DY[k] * OUTLINE - OUTLINE, s, shadow);
            }
            tmp.set(color[i]);
            tmp.a = a;
            ui.drawCentered(batch, text[i], px, y[i], s, tmp);
        }
    }

    public void clear() {
        for (int i = 0; i < max; i++) life[i] = 0f;
    }
}
