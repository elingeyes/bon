package com.masterbon.game.fx;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.masterbon.game.GameConfig;
import com.masterbon.game.world.WorldDef;
import com.masterbon.game.world.WorldState;

/**
 * Paisaje del duelo dibujado con formas (cielo, sol, nubes, colinas, pinos, pasto) con los colores del
 * {@link WorldDef} elegido, y VIVO: lo que se mueve depende del {@link WorldState}.
 * <ul>
 *   <li>El viento "en vivo" (con ráfagas) empuja las nubes, dobla la hierba y los pinos, inclina la lluvia y arrastra
 *       las partículas ambientales (polen y hojas, polvo, brasas) y las rayas de viento.</li>
 *   <li>El clima del mundo sube y baja con suavidad: lluvia con rayos, tormenta de arena o erupción del volcán
 *       (bombas de lava desde el cráter). Oscurece el cielo y esconde el sol.</li>
 *   <li>Las rocas se agrietan al recibir golpes, destellan, y al romperse dejan escombros.</li>
 * </ul>
 * Las partículas ambientales usan {@link Particles} (pool fijo, sin basura). Sin texturas.
 */
public final class Background {
    /** Cantidades por cada 16 m de campo (se escalan con el ancho del nivel). */
    private static final int CLOUDS = 5;
    private static final int TUFTS = 70;
    private static final int STREAKS = 14;
    private static final int AMBIENT_POOL = 420;
    /** Cuánto de la aceleración del viento se le suma a las partículas ambientales. */
    private static final float AMBIENT_WIND_PUSH = 0.35f;

    private static final float W = GameConfig.WORLD_WIDTH;
    private static final float H = GameConfig.WORLD_HEIGHT;
    private static final float GY = GameConfig.GROUND_Y;
    private static final float CRATER_Y = GY + 3.6f;

    private final WorldDef world;
    private final WorldState state;
    private final Color skyLow = new Color(), skyHigh = new Color();
    private final Particles ambient = new Particles(AMBIENT_POOL, GY);

    /** Ancho total del campo (en el menú = el de la pantalla; en el combate = GameConfig.LEVEL_WIDTH). */
    private final float width;
    private final float craterX;
    private final int cloudCount, tuftCount, treeCount;
    private final float[] cloudX, cloudY, cloudScale, cloudSpeed;
    private final float[] tuftX, tuftH;
    private final float[] treeX, treeH;
    private final float[] streakX = new float[STREAKS];
    private final float[] streakY = new float[STREAKS];
    private final float[] streakLen = new float[STREAKS];
    /** Centro de lo que muestra la cámara: el clima y las partículas solo se generan donde se ve. */
    private float viewX = W / 2f;
    private float time;
    private float live;          // viento en vivo (aceleración con signo), actualizado en update()
    private float accAmbient, accWeather, accBomb;

    public Background(WorldDef world, WorldState state) {
        this(world, state, W);
    }

    public Background(WorldDef world, WorldState state, float levelWidth) {
        this.world = world;
        this.state = state;
        this.width = Math.max(W, levelWidth);
        this.craterX = width / 2f;
        float scale = width / W;
        cloudCount = Math.round(CLOUDS * scale);
        tuftCount = Math.round(TUFTS * scale);
        treeCount = world.trees > 0 ? Math.round(world.trees * scale) : 0;
        cloudX = new float[cloudCount];
        cloudY = new float[cloudCount];
        cloudScale = new float[cloudCount];
        cloudSpeed = new float[cloudCount];
        tuftX = new float[tuftCount];
        tuftH = new float[tuftCount];
        treeX = new float[treeCount];
        treeH = new float[treeCount];
        set(skyLow, world.skyLow);
        set(skyHigh, world.skyHigh);
        for (int i = 0; i < cloudCount; i++) {
            cloudX[i] = MathUtils.random(0f, width);
            cloudY[i] = MathUtils.random(6.0f, 8.1f);
            cloudScale[i] = MathUtils.random(0.7f, 1.3f);
            cloudSpeed[i] = MathUtils.random(0.15f, 0.4f);
        }
        for (int i = 0; i < tuftCount; i++) {
            tuftX[i] = MathUtils.random(0f, width);
            tuftH[i] = MathUtils.random(0.12f, 0.32f);
        }
        for (int i = 0; i < treeCount; i++) {
            treeX[i] = (i + MathUtils.random(0.1f, 0.9f)) * width / Math.max(1, treeCount);
            treeH[i] = MathUtils.random(0.8f, 1.5f);
        }
        for (int i = 0; i < STREAKS; i++) {
            streakX[i] = MathUtils.random(0f, W);
            streakY[i] = MathUtils.random(GY + 0.5f, H - 0.5f);
            streakLen[i] = MathUtils.random(0.5f, 1.3f);
        }
        // Que el mundo no empiece vacío: ya hay polen / brasas en el aire en el primer frame.
        for (int i = 0; i < 60; i++) update(0.1f);
    }

    /** Centro horizontal de la cámara (llamar cada frame antes de update y de dibujar). */
    public void setView(float centerX) { viewX = centerX; }

    private static void set(Color out, float[] rgb) {
        out.set(rgb[0], rgb[1], rgb[2], 1f);
    }

    private void setColor(ShapeRenderer sr, float[] rgb) {
        sr.setColor(rgb[0], rgb[1], rgb[2], 1f);
    }

    // ------------------------------------------------------------------ animación

    /** Avanza el mundo. Se llama con tiempo REAL (el clima sigue aunque haya cámara lenta). */
    public void update(float dt) {
        time += dt;
        live = state.liveWind();
        float intensity = state.weatherIntensity();

        for (int i = 0; i < cloudCount; i++) {
            cloudX[i] += (cloudSpeed[i] + live * 0.12f) * dt;
            if (cloudX[i] > width + 2f) cloudX[i] = -2f;
            if (cloudX[i] < -2.2f) cloudX[i] = width + 2f;
        }
        // Las rayas de viento viven alrededor de la cámara: se envuelven respecto a lo que se ve (aunque la cámara salte).
        float left = viewX - W / 2f - 1.5f;
        float span = W + 3f;
        for (int i = 0; i < STREAKS; i++) {
            float rel = (streakX[i] + live * 2.2f * dt - left) % span;
            if (rel < 0f) rel += span;
            streakX[i] = left + rel;
        }

        ambient.update(dt);
        ambient.pushX(live * AMBIENT_WIND_PUSH * dt);
        emitAmbient(dt, intensity);
        emitWeather(dt, intensity);
    }

    /** Partículas ambientales permanentes del mundo. */
    private void emitAmbient(float dt, float intensity) {
        switch (world.ambient) {
            case POLLEN:
                accAmbient += 5f * dt;
                while (accAmbient >= 1f) {
                    accAmbient -= 1f;
                    ambient.emit(MathUtils.random(viewX - W / 2f - 1f, viewX + W / 2f + 1f), MathUtils.random(GY + 0.3f, H - 1f),
                            live * 0.25f + MathUtils.random(-0.1f, 0.1f), MathUtils.random(-0.05f, 0.18f),
                            MathUtils.random(5f, 9f), 0.035f, 1f, 1f, 0.7f, 0f, 0f, 0.75f);
                    if (MathUtils.random() < 0.18f) { // de vez en cuando, una hojita que cae con el viento
                        ambient.emit(MathUtils.random(viewX - W / 2f - 1f, viewX + W / 2f + 1f), MathUtils.random(H - 3f, H),
                                live * 0.5f, MathUtils.random(-0.2f, 0.2f), MathUtils.random(5f, 8f), 0.06f,
                                0.42f, 0.66f, 0.25f, -0.18f, 0f, 0.9f);
                    }
                }
                break;
            case DUST:
                accAmbient += (8f + 44f * intensity) * dt;
                while (accAmbient >= 1f) {
                    accAmbient -= 1f;
                    float dir = live >= 0f ? 1f : -1f;
                    float x = dir > 0f ? viewX - W / 2f - 0.5f : viewX + W / 2f + 0.5f;
                    ambient.emit(x, MathUtils.random(GY + 0.1f, H - 2f),
                            dir * (1.2f + 4f * intensity) + live * 0.8f, MathUtils.random(-0.1f, 0.2f),
                            3.2f, 0.018f + 0.02f * intensity, 0.86f, 0.68f, 0.42f, 0f,
                            0.12f, 0.30f + 0.45f * intensity);
                }
                break;
            case EMBERS:
                accAmbient += 9f * dt;
                while (accAmbient >= 1f) {
                    accAmbient -= 1f;
                    ambient.emit(MathUtils.random(viewX - W / 2f, viewX + W / 2f), GY + MathUtils.random(0f, 0.6f),
                            live * 0.3f + MathUtils.random(-0.15f, 0.15f), MathUtils.random(0.4f, 1.1f),
                            MathUtils.random(4f, 7f), 0.035f, 1f, 0.55f, 0.15f, 0f, 0f, 0.9f);
                }
                break;
            default:
                break;
        }
    }

    /** Partículas del fenómeno climático (lluvia y bombas de lava; la arena ya va con el ambiente). */
    private void emitWeather(float dt, float intensity) {
        if (intensity <= 0.02f) return;
        switch (world.weather) {
            case RAIN:
                accWeather += 150f * intensity * dt;
                while (accWeather >= 1f) {
                    accWeather -= 1f;
                    float y = MathUtils.random(GY + 3f, H + 0.6f);
                    float speed = MathUtils.random(12.5f, 15.5f);
                    ambient.emit(MathUtils.random(viewX - W / 2f - 2f, viewX + W / 2f + 2f), y, live * 0.6f, -speed,
                            (y - GY) / speed, 0.012f, 0.75f, 0.85f, 1f, 0f, 0.03f, 0.55f);
                }
                break;
            case ERUPTION:
                accBomb += 7f * intensity * dt;
                while (accBomb >= 1f) {
                    accBomb -= 1f;
                    // bombas de lava: salen del cráter, suben y caen (gravedad negativa = hacia abajo)
                    ambient.emit(craterX + MathUtils.random(-0.4f, 0.4f), CRATER_Y, MathUtils.random(-3.4f, 3.4f),
                            MathUtils.random(6f, 10.5f), 2.4f, 0.09f, 1f, 0.5f, 0.1f, -9f, 0f, 1f);
                }
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------ dibujo

    /** Entre shapes.begin(Filled) y end(), con blending activado. */
    public void draw(ShapeRenderer sr) {
        drawSky(sr);
        drawLand(sr);
    }

    /** Cielo, sol, resplandor y nubes. En combate se dibuja antes de las capas de parallax. */
    public void drawSky(ShapeRenderer sr) {
        float intensity = state.weatherIntensity();
        boolean rain = world.weather == WorldDef.Weather.RAIN;
        boolean storm = world.weather == WorldDef.Weather.SANDSTORM;
        boolean erupt = world.weather == WorldDef.Weather.ERUPTION;

        // cielo con degradado (esquinas: abajo-izq, abajo-der, arriba-der, arriba-izq)
        float left = viewX - W / 2f;
        sr.rect(left - 2f, GY - 0.2f, W + 4f, H - GY + 2.2f, skyLow, skyLow, skyHigh, skyHigh);
        setColor(sr, world.skyHigh);
        sr.rect(left - 2f, H + 2f, W + 4f, 20f);

        if (world.sun) {
            // el sol se esconde tras la lluvia o la arena
            float visible = 1f - intensity * (rain ? 1f : (storm ? 0.75f : 0f));
            float sx = viewX + 4.8f, sy = 7.4f;   // el sol está lejísimos: se queda fijo en la pantalla
            sr.setColor(1f, 0.95f, 0.6f, 0.18f * visible);
            sr.circle(sx, sy, 1.9f + 0.05f * MathUtils.sin(time), 32);
            sr.setColor(1f, 0.95f, 0.6f, 0.30f * visible);
            sr.circle(sx, sy, 1.35f, 32);
            sr.setColor(1f, 0.97f, 0.75f, visible);
            sr.circle(sx, sy, 0.85f, 32);
        }
        if (world.lava) {
            // resplandor del volcán en el horizonte: late, y en la erupción es mucho más intenso
            float pulse = 0.5f + 0.5f * MathUtils.sin(time * 1.3f);
            float boost = erupt ? intensity : 0f;
            sr.setColor(1f, 0.45f, 0.1f, 0.14f + 0.05f * pulse + 0.14f * boost);
            sr.circle(craterX, GY - 0.5f, 6.8f + 1.2f * boost, 48);
            sr.setColor(1f, 0.55f, 0.15f, 0.12f + 0.10f * boost);
            sr.circle(craterX, GY - 0.5f, 4.6f + 0.8f * boost, 48);
        }

        // nubes (en el volcán son humo oscuro; con lluvia se vuelven grises)
        if (world.lava) {
            sr.setColor(0.18f, 0.10f, 0.12f, 0.85f);
        } else {
            float gray = rain ? intensity * 0.42f : 0f;
            sr.setColor(1f - gray, 1f - gray * 0.95f, 1f - gray * 0.75f, 0.92f);
        }
        for (int i = 0; i < cloudCount; i++) {
            float s = cloudScale[i] * (1f + (rain ? 0.35f * intensity : 0f));
            float cx = cloudX[i], cy = cloudY[i];
            sr.circle(cx, cy, 0.38f * s, 16);
            sr.circle(cx + 0.45f * s, cy + 0.12f * s, 0.48f * s, 16);
            sr.circle(cx + 0.95f * s, cy, 0.38f * s, 16);
            sr.circle(cx + 0.45f * s, cy - 0.12f * s, 0.34f * s, 16);
        }

    }

    /** Colinas, cono del volcán y pinos. En combate va después de las capas lejanas de parallax. */
    public void drawLand(ShapeRenderer sr) {
        float intensity = state.weatherIntensity();
        boolean erupt = world.weather == WorldDef.Weather.ERUPTION;
        float left = viewX - W / 2f;

        // colinas lejanas y cercanas
        setColor(sr, world.farHill);
        for (float ox = 0f; ox < width; ox += W) {      // el mismo paisaje se repite cada 16 m (solo lo que se ve)
            if (ox + 22f < left || ox - 6f > left + W) continue;
            sr.circle(ox + 3.0f, GY - 2.2f, 4.6f, 48);
            sr.circle(ox + 10.5f, GY - 3.0f, 5.6f, 48);
            sr.circle(ox + 16.0f, GY - 2.0f, 4.0f, 48);
        }
        if (world.lava) {
            // cono del volcán con cráter brillante (en la erupción el cráter arde más y echa un chorro de lava)
            float boost = erupt ? intensity : 0f;
            sr.setColor(world.farHill[0] * 0.8f, world.farHill[1] * 0.8f, world.farHill[2] * 0.8f, 1f);
            sr.triangle(craterX - 4.2f, GY, craterX + 4.2f, GY, craterX, GY + 3.6f);
            sr.setColor(1f, 0.5f, 0.1f, 0.9f);
            sr.triangle(craterX - 0.55f, GY + 3.05f, craterX + 0.55f, GY + 3.05f, craterX, GY + 3.6f);
            if (boost > 0.02f) {
                float flicker = 0.85f + 0.15f * MathUtils.sin(time * 18f);
                sr.setColor(1f, 0.75f, 0.2f, 0.85f * boost);
                sr.triangle(craterX - 0.32f, CRATER_Y - 0.1f, craterX + 0.32f, CRATER_Y - 0.1f,
                        craterX, CRATER_Y + (0.6f + 1.4f * boost) * flicker);
                sr.setColor(1f, 0.35f, 0.05f, 0.9f * boost);   // regueros de lava por la ladera
                sr.rectLine(craterX - 0.15f, CRATER_Y - 0.1f, craterX - 0.9f, GY + 1.2f, 0.08f + 0.08f * boost);
                sr.rectLine(craterX + 0.15f, CRATER_Y - 0.1f, craterX + 1.1f, GY + 1.0f, 0.08f + 0.08f * boost);
            }
        }
        setColor(sr, world.nearHill);
        for (float ox = 0f; ox < width; ox += W) {
            if (ox + 22f < left || ox - 6f > left + W) continue;
            sr.circle(ox + 0.5f, GY - 2.6f, 3.9f, 48);
            sr.circle(ox + 7.0f, GY - 3.4f, 4.4f, 48);
            sr.circle(ox + 14.0f, GY - 2.8f, 4.0f, 48);
        }

        // pinos sobre el borde del suelo (se doblan con el viento)
        float treeLean = MathUtils.clamp(live * 0.035f, -0.14f, 0.14f);
        for (int i = 0; i < treeCount; i++) {
            float tx = treeX[i], th = treeH[i];
            float sway = treeLean + 0.015f * MathUtils.sin(time * 1.7f + i * 1.3f);
            sr.setColor(0.35f, 0.24f, 0.14f, 1f);
            sr.rect(tx - 0.05f, GY, 0.1f, th * 0.25f);
            setColor(sr, world.tree);
            sr.triangle(tx - 0.42f, GY + th * 0.2f, tx + 0.42f, GY + th * 0.2f, tx + sway * th * 0.6f, GY + th * 0.75f);
            sr.triangle(tx - 0.32f, GY + th * 0.5f, tx + 0.32f, GY + th * 0.5f, tx + sway * th, GY + th);
        }
    }

    /** Suelo con pasto. Se dibuja DESPUÉS de los árboles y ANTES de los combatientes. */
    public void drawGround(ShapeRenderer sr) {
        setColor(sr, world.ground);
        sr.rect(-2f, -2f, width + 4f, GY + 2f);
        setColor(sr, world.groundTop);
        sr.rect(-2f, GY - 0.18f, width + 4f, 0.18f);   // franja clara del borde
        setColor(sr, world.groundDark);
        sr.rect(-2f, GY - 0.30f, width + 4f, 0.12f);   // sombra bajo el borde
        setColor(sr, world.tuft);
        // la hierba se inclina con el viento y ondula con las ráfagas
        float lean = MathUtils.clamp(live * 0.03f, -0.10f, 0.10f);
        for (int i = 0; i < tuftCount; i++) {
            float x = tuftX[i], th = tuftH[i];
            float tipX = x + lean * (th / 0.2f) + 0.02f * MathUtils.sin(time * 2f + i);
            sr.triangle(x - 0.06f, GY - 0.02f, x + 0.06f, GY - 0.02f, tipX, GY + th);
        }
        if (world.lava) {
            // grietas de lava en el suelo: brillan más en la erupción
            float boost = world.weather == WorldDef.Weather.ERUPTION ? state.weatherIntensity() : 0f;
            float pulse = MathUtils.clamp(0.65f + 0.35f * MathUtils.sin(time * 2f) + 0.3f * boost, 0f, 1f);
            sr.setColor(1f, 0.45f + 0.2f * boost, 0.1f, pulse);
            for (float ox = 0f; ox < width; ox += W) {
                sr.rect(ox + 1.2f, GY - 0.9f, 1.6f, 0.07f);
                sr.rect(ox + 5.7f, GY - 0.7f, 2.0f, 0.07f);
                sr.rect(ox + 9.2f, GY - 1.0f, 1.8f, 0.07f);
                sr.rect(ox + 13.0f, GY - 0.8f, 1.5f, 0.07f);
            }
        }
    }

    /**
     * Bloques de roca del mundo. Entre shapes.begin(Filled) y end(). Se dibujan antes que los combatientes.
     * Los dañados muestran grietas, los golpeados destellan y tiemblan, y los destruidos dejan escombros.
     */
    public void drawObstacles(ShapeRenderer sr) {
        for (int i = 0; i < state.obstacleCount(); i++) {
            Rectangle r = state.rect(i);
            if (!state.isAlive(i)) {
                drawRubble(sr, r);
                continue;
            }
            float flash = state.flash(i);
            float x = r.x + 0.03f * MathUtils.sin(time * 70f) * flash;   // tiembla un instante al recibir un golpe
            float y = r.y, ow = r.width, oh = r.height;

            if (y <= GameConfig.GROUND_Y + 0.01f) {                 // las islas flotantes no proyectan sombra en el suelo
                sr.setColor(0f, 0f, 0f, 0.25f);
                sr.ellipse(x - 0.1f, y - 0.1f, ow + 0.2f, 0.22f, 16);   // sombra
            }
            setColor(sr, world.rock);
            sr.rect(x, y, ow, oh);
            setColor(sr, world.rockLight);
            sr.rect(x, y, ow * 0.22f, oh);                          // cara iluminada
            sr.setColor(world.rock[0] * 0.7f, world.rock[1] * 0.7f, world.rock[2] * 0.7f, 1f);
            for (float ly = y + 0.7f; ly < y + oh - 0.1f; ly += 0.7f) {
                sr.rect(x, ly, ow, 0.05f);                          // juntas de los bloques
            }
            setColor(sr, world.rockLight);
            sr.rect(x - 0.05f, y + oh - 0.1f, ow + 0.1f, 0.1f);     // borde superior

            if (state.isDestructible(i)) drawCracks(sr, i, x, y, ow, oh);

            if (flash > 0f) {
                sr.setColor(1f, 1f, 1f, 0.55f * flash);
                sr.rect(x, y, ow, oh);
            }
        }
    }

    /** Grietas: más y más largas cuanto menos vida le queda. Siempre las mismas para cada obstáculo (sin azar por frame). */
    private void drawCracks(ShapeRenderer sr, int i, float x, float y, float ow, float oh) {
        float damage = 1f - state.healthRatio(i);
        int cracks = (int) (damage * 5f + 0.5f);
        if (cracks <= 0) return;
        sr.setColor(0.08f, 0.06f, 0.06f, 0.85f);
        for (int k = 0; k < cracks; k++) {
            float fx = (k * 0.37f + i * 0.21f + 0.15f) % 1f;      // posición pseudo-aleatoria pero fija
            float cx = x + ow * (0.15f + 0.7f * fx);
            float cy = y + oh * (0.9f - 0.8f * ((k * 0.53f + 0.1f) % 1f));
            float len = 0.35f + 0.5f * damage;
            float side = (k % 2 == 0 ? 0.12f : -0.12f) * ow;
            sr.rectLine(cx, cy, cx + side, cy - len * 0.6f, 0.035f);
            sr.rectLine(cx + side, cy - len * 0.6f, cx, cy - len, 0.03f);
        }
    }

    /** Escombros que deja una roca destruida. */
    private void drawRubble(ShapeRenderer sr, Rectangle r) {
        setColor(sr, world.rock);
        float w = r.width;
        sr.triangle(r.x - 0.1f, r.y, r.x + w * 0.45f, r.y, r.x + w * 0.2f, r.y + 0.34f);
        sr.triangle(r.x + w * 0.35f, r.y, r.x + w + 0.15f, r.y, r.x + w * 0.7f, r.y + 0.26f);
        setColor(sr, world.rockLight);
        sr.triangle(r.x + w * 0.15f, r.y, r.x + w * 0.55f, r.y, r.x + w * 0.4f, r.y + 0.2f);
    }

    /**
     * Partículas ambientales y del clima, rayas de viento, tinte de la tormenta y rayos.
     * Entre shapes.begin(Filled) y end(), con blending. Va DELANTE de todo (menos la barra de vida).
     */
    public void drawWeather(ShapeRenderer sr) {
        ambient.draw(sr);

        if (Math.abs(live) > 0.15f) {
            float alpha = MathUtils.clamp(Math.abs(live) / 2.5f, 0.15f, 0.55f);
            float dir = Math.signum(live);
            sr.setColor(1f, 1f, 1f, alpha);
            for (int i = 0; i < STREAKS; i++) {
                float len = streakLen[i] * (0.6f + Math.abs(live) * 0.25f) * dir;
                sr.rectLine(streakX[i], streakY[i], streakX[i] + len, streakY[i], 0.03f);
            }
        }

        float intensity = state.weatherIntensity();
        if (intensity > 0.01f) {
            switch (world.weather) {
                case RAIN:
                    sr.setColor(0.06f, 0.09f, 0.18f, 0.40f * intensity);
                    break;
                case SANDSTORM:
                    sr.setColor(0.82f, 0.62f, 0.34f, 0.38f * intensity);
                    break;
                case ERUPTION:
                    sr.setColor(0.35f, 0.05f, 0.02f, (0.26f + 0.04f * MathUtils.sin(time * 9f)) * intensity);
                    break;
                default:
                    sr.setColor(0f, 0f, 0f, 0f);
                    break;
            }
            sr.rect(viewX - W / 2f - 3f, -3f, W + 6f, H + 26f);
        }
        float lightning = state.lightning();
        if (lightning > 0.01f) {
            sr.setColor(1f, 1f, 1f, 0.5f * lightning * lightning);
            sr.rect(viewX - W / 2f - 3f, -3f, W + 6f, H + 26f);
        }
    }
}
