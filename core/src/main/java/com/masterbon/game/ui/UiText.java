package com.masterbon.game.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Align;

/**
 * Dibuja texto indicando el tamaño en UNIDADES DEL MUNDO (alto de línea), sin importar el tamaño
 * original de la fuente. {@code topY} es el borde superior del texto. Llamar entre batch.begin() y end().
 */
public final class UiText {
    private final BitmapFont font;
    private final GlyphLayout layout = new GlyphLayout();
    private final float baseLineHeight;

    public UiText(BitmapFont font) {
        this.font = font;
        font.getData().setScale(1f);
        this.baseLineHeight = font.getLineHeight();
    }

    private void prepare(float size, Color color) {
        font.getData().setScale(size / baseLineHeight);
        font.setColor(color);
    }

    public float width(String text, float size) {
        prepare(size, Palette.TEXT);
        layout.setText(font, text);
        return layout.width;
    }

    public void draw(SpriteBatch batch, String text, float x, float topY, float size, Color color) {
        prepare(size, color);
        layout.setText(font, text);
        font.draw(batch, layout, x, topY);
    }

    public void drawCentered(SpriteBatch batch, String text, float centerX, float topY, float size, Color color) {
        prepare(size, color);
        layout.setText(font, text);
        font.draw(batch, layout, centerX - layout.width / 2f, topY);
    }

    /** Centrado con sombra, para que se lea sobre fondos claros (cielo). */
    public void drawCenteredShadow(SpriteBatch batch, String text, float centerX, float topY, float size, Color color) {
        drawCentered(batch, text, centerX + size * 0.06f, topY - size * 0.06f, size, Palette.SHADOW);
        drawCentered(batch, text, centerX, topY, size, color);
    }

    /** Texto que se parte en varias líneas si supera {@code maxWidth}. */
    public void drawWrapped(SpriteBatch batch, String text, float x, float topY, float size,
                            float maxWidth, Color color) {
        prepare(size, color);
        layout.setText(font, text, color, maxWidth, Align.left, true);
        font.draw(batch, layout, x, topY);
    }
}
