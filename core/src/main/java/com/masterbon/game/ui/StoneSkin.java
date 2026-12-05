package com.masterbon.game.ui;

import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.masterbon.game.Assets;

/**
 * Texturas de la interfaz de piedra tallada (las crea tools/generar_arte.py en assets/ui/). Se piden a {@link Assets},
 * que es el dueño: aquí no hay nada que liberar. Los NinePatch están escalados para que sus esquinas midan
 * {@link #CORNER_WORLD} unidades de mundo (el UI se dibuja en metros, no en píxeles).
 */
public final class StoneSkin {
    /** Esquina de los PNG de botón, en píxeles (coincide con BORDE de generar_arte.py). */
    private static final int CORNER_PX = 26;
    public static final float CORNER_WORLD = 0.26f;
    /** Relleno transparente del halo rúnico a ancho 256 px (ver generar_arte.py). */
    public static final float RUNE_PAD_FRACTION = 28f / 256f;

    public final NinePatch stone, stonePressed, blood;
    public final TextureRegion rune;
    public final NinePatch frame;

    public StoneSkin(Assets assets) {
        stone = patch(assets, "ui/btn_piedra.png");
        stonePressed = patch(assets, "ui/btn_piedra_pulsado.png");
        blood = patch(assets, "ui/btn_sangre.png");
        rune = assets.region("ui/btn_runa.png");
        TextureRegion f = assets.region("ui/barra_marco.png");
        frame = new NinePatch(f, 12, 12, 12, 12);
        float k = 0.09f / 12f;
        frame.scale(k, k);
    }

    private static NinePatch patch(Assets assets, String path) {
        NinePatch p = new NinePatch(assets.region(path), CORNER_PX, CORNER_PX, CORNER_PX, CORNER_PX);
        float k = CORNER_WORLD / CORNER_PX;
        p.scale(k, k);
        return p;
    }
}
