package com.masterbon.game.fx;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.masterbon.game.Assets;
import com.masterbon.game.GameConfig;
import com.masterbon.game.world.WorldDef;

/**
 * Capas de fondo con parallax y niebla, dibujadas con SpriteBatch (unos 8 quads por frame).
 * <ul>
 *   <li>Cada capa es una textura que se repite ({@code Repeat}) y se desplaza a {@code parallax} veces la cámara
 *       (0 = fija, 1 = sigue al mundo, &gt; 1 = pasa por delante más rápido).</li>
 *   <li>Perspectiva atmosférica: las siluetas son blancas y se TIÑEN al dibujar: lejos = color del cielo,
 *       cerca = oscuro y contrastado.</li>
 *   <li>La niebla (assets/ui/niebla.png) deriva con el viento.</li>
 * </ul>
 * Las siluetas se generan en el constructor con Pixmap (sin arte externo) y se liberan en {@link #dispose()}.
 * La textura de niebla es de {@link Assets}: no se libera aquí.
 */
public final class Parallax implements Disposable {
    private static final float GY = GameConfig.GROUND_Y;

    private static final class Layer {
        Texture tex;
        float parallax, tileW, y, h, windDrift, drift, alpha;
        final Color tint = new Color();
    }

    private final Array<Layer> back = new Array<Layer>();    // detrás de colinas y árboles del mundo
    private final Array<Layer> mid = new Array<Layer>();     // entre árboles y suelo
    private final Array<Layer> front = new Array<Layer>();   // por delante, a ras de suelo
    private final Array<Texture> owned = new Array<Texture>();
    private final Array<Layer> all = new Array<Layer>();

    public Parallax(Assets assets, WorldDef world) {
        Texture fog = assets.texture("ui/niebla.png");
        fog.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.ClampToEdge);

        // 3: montañas lejanas, tinte casi igual al cielo
        back.add(ridgeLayer(world, ridge(1024, 256, 110f, 95f, 3, false), 0.25f, 40f, GY - 0.3f, 4.2f));
        // 4: niebla A
        back.add(fogLayer(world, fog, 0.35f, 0.50f, 30f, GY + 0.1f, 3.0f, 0.10f));
        // 5: colinas medias
        back.add(ridgeLayer(world, ridge(1024, 256, 70f, 60f, 5, false), 0.50f, 28f, GY - 0.3f, 3.0f));
        // 6: árboles o riscos de fondo
        if (world.trees > 0) {
            back.add(ridgeLayer(world, ridge(1024, 256, 40f, 12f, 9, true), 0.75f, 20f, GY - 0.3f, 2.2f));
        } else if (!world.lava) {
            back.add(ridgeLayer(world, ridge(1024, 256, 55f, 70f, 11, false), 0.75f, 20f, GY - 0.3f, 2.4f));
        }
        // 7: niebla B
        mid.add(fogLayer(world, fog, 0.80f, 0.35f, 24f, GY - 0.2f, 2.4f, 0.16f));
        // 9: niebla de primer plano, a ras de suelo
        front.add(fogLayer(world, fog, 1.25f, 0.15f, 20f, GY - 0.5f, 1.8f, 0.30f));
    }

    private Layer ridgeLayer(WorldDef world, Texture tex, float f, float tileW, float y, float h) {
        owned.add(tex);
        Layer l = new Layer();
        l.tex = tex; l.parallax = f; l.tileW = tileW; l.y = y; l.h = h; l.alpha = 1f;
        // lejos (f bajo) ≈ color del cielo; cerca ≈ oscuro y contrastado
        float[] sky = world.skyLow, dark = world.groundDark;
        l.tint.set(dark[0], dark[1], dark[2], 1f).lerp(sky[0], sky[1], sky[2], 1f, (1f - f) * 0.85f);
        float k = 0.6f + 0.4f * f;
        l.tint.r *= k; l.tint.g *= k; l.tint.b *= k;
        l.tint.a = 1f;
        all.add(l);
        return l;
    }

    private Layer fogLayer(WorldDef world, Texture fog, float f, float alpha, float tileW, float y, float h, float windDrift) {
        Layer l = new Layer();
        l.tex = fog; l.parallax = f; l.tileW = tileW; l.y = y; l.h = h; l.alpha = alpha; l.windDrift = windDrift;
        float[] sky = world.skyLow;
        l.tint.set(sky[0], sky[1], sky[2], 1f).lerp(0.62f, 0.58f, 0.52f, 1f, 0.45f);
        l.tint.a = alpha;
        all.add(l);
        return l;
    }

    /** Silueta que se repite sin costura: periodos enteros de seno. Con {@code pines} añade árboles triangulares. */
    private static Texture ridge(int w, int h, float base, float amp, int seed, boolean pines) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        pm.setColor(0f, 0f, 0f, 0f);
        pm.fill();
        pm.setColor(1f, 1f, 1f, 1f);
        for (int x = 0; x < w; x++) {
            float t = x / (float) w * MathUtils.PI2;
            float y = base + amp * (0.5f * MathUtils.sin(t * 3 + seed) + 0.3f * MathUtils.sin(t * 7 + seed * 2)
                    + 0.2f * MathUtils.sin(t * 13 + seed * 3));
            int iy = Math.max(1, Math.min(h - 1, (int) y));
            pm.fillRectangle(x, h - iy, 1, iy);
        }
        if (pines) {
            MathUtils.random.setSeed(seed);
            for (int x = 6; x < w; x += 22) {
                int px = x + MathUtils.random(-6, 6);
                int ph = MathUtils.random(70, 130);
                int pw = ph / 3;
                int baseY = h - (int) base + 6;
                for (int k = 0; k < 3; k++) {            // tres pisos por pino
                    int top = baseY - ph + k * ph / 4 - ph / 5;
                    int bot = top + ph / 2;
                    pm.fillTriangle(px - pw + k * 2, bot, px + pw - k * 2, bot, px, top);
                }
            }
        }
        Texture tx = new Texture(pm);
        pm.dispose();
        tx.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        tx.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.ClampToEdge);
        return tx;
    }

    /** La niebla deriva con el viento (aceleración con signo, m/s^2). */
    public void update(float dt, float wind) {
        for (Layer l : all) {
            if (l.windDrift != 0f) l.drift += (0.25f + wind * l.windDrift * 4f) * dt;   // siempre se mueve un poco
        }
    }

    public void drawBack(SpriteBatch b, float camX, float viewW) { drawAll(b, back, camX, viewW); }

    public void drawMid(SpriteBatch b, float camX, float viewW) { drawAll(b, mid, camX, viewW); }

    public void drawFront(SpriteBatch b, float camX, float viewW) { drawAll(b, front, camX, viewW); }

    private void drawAll(SpriteBatch b, Array<Layer> layers, float camX, float viewW) {
        for (int i = 0; i < layers.size; i++) drawLayer(b, layers.get(i), camX, viewW);
        b.setColor(Color.WHITE);
    }

    private void drawLayer(SpriteBatch b, Layer l, float camX, float viewW) {
        float left = camX - viewW / 2f;
        float u = (camX * l.parallax - viewW / 2f + l.drift) / l.tileW;   // parallax 1 sigue al mundo; 0 queda fija
        b.setColor(l.tint);
        b.draw(l.tex, left, l.y, viewW, l.h, u, 1f, u + viewW / l.tileW, 0f);
    }

    @Override
    public void dispose() {
        for (Texture t : owned) t.dispose();
        owned.clear();
        back.clear(); mid.clear(); front.clear(); all.clear();
    }
}
