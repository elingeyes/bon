package com.masterbon.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;

/**
 * Zona tocable. Con {@code label} y {@code fill} se dibuja como botón; sin ellos solo sirve de
 * área sensible (por ejemplo, las tarjetas de personaje, que se dibujan aparte).
 */
public final class Button {
    public final Rectangle bounds = new Rectangle();
    public final Color fill;
    public String label;
    public boolean visible = true;
    public boolean pressed;
    /** Opacidad 0..1 del botón "pulido" (para animaciones de entrada). */
    public float alpha = 1f;
    /** true = piedra roja (botón principal: JUGAR, Revancha). */
    public boolean blood;
    private float hover, press, flash;
    private boolean wasPressed;
    private final Runnable onClick;

    public Button(float x, float y, float width, float height, String label, Color fill, Runnable onClick) {
        this.bounds.set(x, y, width, height);
        this.label = label;
        this.fill = fill;
        this.onClick = onClick;
    }

    public boolean contains(float x, float y) {
        return visible && bounds.contains(x, y);
    }

    public void click() {
        if (onClick != null) onClick.run();
    }

    /** Fondo del botón (entre shapes.begin(Filled) y end()). */
    public void drawShape(ShapeRenderer sr) {
        if (!visible || fill == null) return;
        sr.setColor(0f, 0f, 0f, 1f);
        sr.rect(bounds.x - 0.05f, bounds.y - 0.05f, bounds.width + 0.1f, bounds.height + 0.1f);
        float lift = pressed ? 0.18f : 0f;
        sr.setColor(Math.min(1f, fill.r + lift), Math.min(1f, fill.g + lift), Math.min(1f, fill.b + lift), 1f);
        sr.rect(bounds.x, bounds.y, bounds.width, bounds.height);
    }

    /**
     * Botón "pulido" del menú principal: sombra, borde, cuerpo con brillo superior y franja inferior más oscura;
     * al pulsarlo se hunde. Necesita blending activado. Usa {@link #alpha}.
     */
    public void drawFancyShape(ShapeRenderer sr) {
        if (!visible || fill == null || alpha <= 0.01f) return;
        float dip = pressed ? 0.06f : 0f;
        float x = bounds.x, y = bounds.y - dip, w = bounds.width, h = bounds.height;
        float lift = pressed ? 0.12f : 0f;
        sr.setColor(0f, 0f, 0f, 0.35f * alpha);
        sr.rect(x + 0.06f, y - 0.10f, w, h);                       // sombra
        sr.setColor(0.05f, 0.05f, 0.08f, alpha);
        sr.rect(x - 0.06f, y - 0.06f, w + 0.12f, h + 0.12f);        // borde
        sr.setColor(fill.r * 0.55f, fill.g * 0.55f, fill.b * 0.55f, alpha);
        sr.rect(x, y, w, h);                                       // base oscura
        sr.setColor(Math.min(1f, fill.r + lift), Math.min(1f, fill.g + lift), Math.min(1f, fill.b + lift), alpha);
        sr.rect(x, y + h * 0.14f, w, h * 0.86f);                   // cuerpo
        sr.setColor(1f, 1f, 1f, 0.18f * alpha);
        sr.rect(x + 0.06f, y + h * 0.58f, w - 0.12f, h * 0.34f);   // brillo superior
    }

    /**
     * Botón de piedra tallada (NinePatch). Hover/pulsado se suavizan; en Android no hay hover, así que se usa
     * "pulsado" y un destello de 0.15 s al soltar. Entre batch.begin() y end(), ANTES de {@link #drawFancyLabel}.
     */
    public void drawStone(SpriteBatch b, StoneSkin skin, float time) {
        if (!visible || alpha <= 0.01f) return;
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 1f / 30f);
        if (wasPressed && !pressed) flash = 1f;                  // soltó: destello breve
        wasPressed = pressed;
        flash = Math.max(0f, flash - dt / 0.15f);
        float hovered = Math.max(pressed ? 1f : 0f, flash);
        hover += (hovered - hover) * Math.min(1f, dt * 12f);
        press += ((pressed ? 1f : 0f) - press) * Math.min(1f, dt * 20f);

        float s = 1f + 0.03f * hover - 0.04f * press;
        float cx = bounds.x + bounds.width / 2f, cy = bounds.y + bounds.height / 2f;
        float w = bounds.width * s, h = bounds.height * s;
        float x = cx - w / 2f, y = cy - h / 2f - 0.05f * press;

        b.setColor(0f, 0f, 0f, (0.55f - 0.2f * press) * alpha);                  // sombra profunda y desplazada
        skin.stone.draw(b, x + 0.10f, y - 0.24f + 0.12f * press, w, h);
        float lit = MathUtils.clamp(0.80f + 0.20f * hover - 0.22f * press, 0f, 1f); // nunca > 1: un canal > 1 corrompe el color
        b.setColor(lit, lit, lit, alpha);
        (press > 0.5f ? skin.stonePressed : (blood ? skin.blood : skin.stone)).draw(b, x, y, w, h);
        if (hover > 0.01f) {                                                       // runa: borde brillante que respira
            float padX = w * StoneSkin.RUNE_PAD_FRACTION, padY = h * (28f / 128f);   // el halo mide 28 px a cada lado
            b.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            b.setColor(1f, 0.68f, 0.28f, hover * (0.65f + 0.2f * MathUtils.sin(time * 4f)) * alpha);
            b.draw(skin.rune, x - padX, y - padY, w + 2f * padX, h + 2f * padY);
            b.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        b.setColor(Color.WHITE);
    }

    /** Texto del botón pulido (con sombra). Entre batch.begin() y end(), después de {@link #drawFancyShape}. */
    public void drawFancyLabel(UiText text, SpriteBatch batch) {
        if (!visible || label == null || alpha <= 0.01f) return;
        float dip = 0.05f * press;
        float size = Math.min(0.62f, bounds.height * 0.58f);
        float available = bounds.width - 0.4f;
        float width = text.width(label, size);
        if (width > available) size *= available / width;
        float cx = bounds.x + bounds.width / 2f;
        float top = bounds.y - dip + bounds.height / 2f + size * 0.5f;
        shadowColor.set(0f, 0f, 0f, 0.5f * alpha);
        textColor.set(Palette.TEXT.r, Palette.TEXT.g, Palette.TEXT.b, alpha);
        text.drawCentered(batch, label, cx + size * 0.05f, top - size * 0.05f, size, shadowColor);
        text.drawCentered(batch, label, cx, top, size, textColor);
    }

    private final Color shadowColor = new Color();
    private final Color textColor = new Color();

    /** Texto del botón (entre batch.begin() y end()), después de dibujar el fondo. Se reduce si no cabe. */
    public void drawLabel(UiText text, SpriteBatch batch) {
        if (!visible || label == null) return;
        float size = Math.min(0.5f, bounds.height * 0.6f);
        float available = bounds.width - 0.3f;
        float width = text.width(label, size);
        if (width > available) size *= available / width;
        float centerY = bounds.y + bounds.height / 2f;
        text.drawCentered(batch, label, bounds.x + bounds.width / 2f, centerY + size * 0.5f, size, Palette.TEXT);
    }
}
