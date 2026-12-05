package com.masterbon.game.screens;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.masterbon.game.GameConfig;
import com.masterbon.game.GameContext;
import com.masterbon.game.Sfx;
import com.masterbon.game.characters.CharacterDef;
import com.masterbon.game.entities.Fighter;
import com.masterbon.game.entities.Projectile;
import com.masterbon.game.fx.Background;
import com.masterbon.game.fx.Particles;
import com.masterbon.game.ui.Button;
import com.masterbon.game.ui.ButtonInput;
import com.masterbon.game.ui.Palette;
import com.masterbon.game.world.WorldDef;
import com.masterbon.game.world.WorldState;

/**
 * Menú principal (antes de elegir personajes), con tres paneles:
 * <ul>
 *   <li><b>Principal</b>: JUGAR (pasa a la selección de personajes), Modos y mundos, Configuración y Salir (solo escritorio).</li>
 *   <li><b>Modos y mundos</b>: 2 jugadores o vs CPU, y un selector de mundo con su descripción, viento, obstáculos y clima.</li>
 *   <li><b>Configuración</b>: sonido (todo / sin música / silencio) y control (arrastrar / inclinar, si hay acelerómetro).</li>
 * </ul>
 * El fondo es el mundo elegido, VIVO (viento, clima, partículas), y dos personajes se lanzan proyectiles de adorno
 * usando las mismas animaciones del combate (apuntar, lanzar). Los botones entran deslizándose y suenan con {@link Sfx}.
 * Teclado: Enter = Jugar, Esc / Atrás = volver (en el panel principal, Esc cierra el juego en escritorio).
 * Las opciones elegidas se guardan en {@link GameContext}, así que la selección de personajes las recuerda.
 */
public class MenuScreen extends ScreenAdapter {
    private enum Panel { MAIN, MODES, SETTINGS }

    private static final float W = GameConfig.WORLD_WIDTH;
    private static final float H = GameConfig.WORLD_HEIGHT;
    private static final float MAX_FRAME_TIME = 1f / 30f;
    private static final float ENTER_SECONDS = 0.35f;
    private static final float ENTER_STAGGER = 0.07f;

    private static final String TAGLINE = "¡Apunta, dispara y gana!";
    private static final String[] DIFFICULTY = {"", "fácil", "medio", "difícil"};
    private static final Color[] DIFFICULTY_COLOR = {
            Palette.TEXT, new Color(0.55f, 0.9f, 0.45f, 1f), new Color(1f, 0.82f, 0.35f, 1f), new Color(1f, 0.45f, 0.4f, 1f)};
    private static final String[] SOUND_LABELS = {"Sonido: Todo", "Sonido: Sin música", "Sonido: No"};
    private static final String CONTROL_DRAG = "Control: Arrastrar";
    private static final String CONTROL_TILT = "Control: Inclinar";
    private static final String MODE_2P = "Modo: 2 jugadores";
    private static final String MODE_CPU = "Modo: vs CPU";

    private final GameContext ctx;
    private final FitViewport viewport = new FitViewport(W, H);
    private final ButtonInput input;
    private final Matrix4 tmpMatrix = new Matrix4();

    // ---- fondo vivo ----
    private WorldState worldState;
    private Background background;

    // ---- duelo de adorno ----
    private final Fighter[] duelists = new Fighter[2];
    private final Projectile projectile = new Projectile();
    private final Particles dust = new Particles(60, GameConfig.GROUND_Y);
    private final Vector2 tmpOrigin = new Vector2();
    private int shooter;
    private float duelTimer = 1.2f;
    private float aimTime = -1f;          // >= 0 mientras el tirador apunta
    private float clearTimer;             // tiempo que se queda el proyectil clavado antes de borrarse

    // ---- título ----
    private final String[] letters;
    private final float[] letterX;
    private final float titleWidth;
    private static final float TITLE_SIZE = 1.35f;

    // ---- botones ----
    private final TextureRegion titleImage;
    private final Button tournamentButton;
    private final Button playButton, modesButton, settingsButton, exitButton;
    private final Button modeButton, worldPrev, worldNext, modesBack;
    private final Button soundButton, controlButton, settingsBack;
    private final Button[] mainButtons, modesButtons, settingsButtons;
    private final float[] mainBaseX, modesBaseX, settingsBaseX;

    private Panel panel = Panel.MAIN;
    private float panelTime;
    private float time;
    private String statusText;
    private String difficultyText;
    private final Color cardLow = new Color(), cardHigh = new Color();

    public MenuScreen(GameContext ctx) {
        this.ctx = ctx;
        this.input = new ButtonInput(viewport).withClickSound(ctx.sfx);

        titleImage = ctx.assets.regionOrNull("ui/titulo.png");
        String title = GameConfig.GAME_TITLE;
        letters = new String[title.length()];
        letterX = new float[title.length()];
        float x = 0f;
        for (int i = 0; i < letters.length; i++) {
            letters[i] = String.valueOf(title.charAt(i));
            letterX[i] = x;
            x += ctx.text.width(letters[i], TITLE_SIZE) + 0.03f;
        }
        titleWidth = x;

        // ---------------- panel principal ----------------
        playButton = new Button(0f, 0f, 6.4f, 1.15f, "JUGAR", Palette.BUTTON, new Runnable() {
            @Override public void run() {
                MenuScreen.this.ctx.tournamentMode = false;
                MenuScreen.this.ctx.flow.showCharacterSelect();
            }
        });
        playButton.blood = true;
        tournamentButton = new Button(0f, 0f, 5.4f, 0.9f, "Torneo vs CPU", Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() {
                MenuScreen.this.ctx.tournamentMode = true;
                MenuScreen.this.ctx.flow.showCharacterSelect();
            }
        });
        modesButton = new Button(0f, 0f, 5.4f, 0.9f, "Modos y mundos", Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() { setPanel(Panel.MODES); }
        });
        settingsButton = new Button(0f, 0f, 5.4f, 0.9f, "Configuración", Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() { setPanel(Panel.SETTINGS); }
        });
        exitButton = new Button(0f, 0f, 5.4f, 0.9f, "Salir", new Color(0.55f, 0.28f, 0.30f, 1f), new Runnable() {
            @Override public void run() { Gdx.app.exit(); }
        });
        // En Android el sistema decide cuándo se cierra una app: solo hay "Salir" en escritorio.
        boolean desktop = Gdx.app.getType() == Application.ApplicationType.Desktop;
        exitButton.visible = desktop;
        mainButtons = desktop ? new Button[]{playButton, tournamentButton, modesButton, settingsButton, exitButton}
                              : new Button[]{playButton, tournamentButton, modesButton, settingsButton};

        // ---------------- modos y mundos ----------------
        modeButton = new Button(0f, 0f, 6.4f, 0.9f, ctx.vsCpu ? MODE_CPU : MODE_2P, Palette.BUTTON, new Runnable() {
            @Override public void run() {
                MenuScreen.this.ctx.vsCpu = !MenuScreen.this.ctx.vsCpu;
                modeButton.label = MenuScreen.this.ctx.vsCpu ? MODE_CPU : MODE_2P;
                refreshStatus();
            }
        });
        worldPrev = new Button(0f, 0f, 0.9f, 0.9f, "<", Palette.BUTTON, new Runnable() {
            @Override public void run() { changeWorld(-1); }
        });
        worldNext = new Button(0f, 0f, 0.9f, 0.9f, ">", Palette.BUTTON, new Runnable() {
            @Override public void run() { changeWorld(+1); }
        });
        modesBack = new Button(0f, 0f, 3.6f, 0.8f, "Volver", Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() { setPanel(Panel.MAIN); }
        });
        modesButtons = new Button[]{modeButton, worldPrev, worldNext, modesBack};

        // ---------------- configuración ----------------
        soundButton = new Button(0f, 0f, 6.4f, 0.9f, SOUND_LABELS[ctx.sfx.getMode()], Palette.BUTTON, new Runnable() {
            @Override public void run() {
                int mode = MenuScreen.this.ctx.sfx.nextMode();
                soundButton.label = SOUND_LABELS[mode];
            }
        });
        controlButton = new Button(0f, 0f, 6.4f, 0.9f, ctx.controls.isTiltMode() ? CONTROL_TILT : CONTROL_DRAG,
                Palette.BUTTON, new Runnable() {
            @Override public void run() {
                boolean tilt = !MenuScreen.this.ctx.controls.isTiltMode();
                MenuScreen.this.ctx.controls.setTiltMode(tilt);
                controlButton.label = tilt ? CONTROL_TILT : CONTROL_DRAG;
            }
        });
        controlButton.visible = ctx.controls.isTiltAvailable(); // sin acelerómetro no hay control por inclinación
        settingsBack = new Button(0f, 0f, 3.6f, 0.8f, "Volver", Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() { setPanel(Panel.MAIN); }
        });
        settingsButtons = ctx.controls.isTiltAvailable()
                ? new Button[]{soundButton, controlButton, settingsBack} : new Button[]{soundButton, settingsBack};

        layoutPanels();
        mainBaseX = baseX(mainButtons);
        modesBaseX = baseX(modesButtons);
        settingsBaseX = baseX(settingsButtons);
        for (Button b : mainButtons) input.add(b);
        for (Button b : modesButtons) input.add(b);
        for (Button b : settingsButtons) input.add(b);

        rebuildBackdrop();
        buildDuelists();
        refreshStatus();
        setPanel(Panel.MAIN);
    }

    // ---------------------------------------------------------------- composición

    private void layoutPanels() {
        float top = 5.25f;
        float step = 1.05f;
        for (int i = 0; i < mainButtons.length; i++) {
            Button b = mainButtons[i];
            b.bounds.x = (W - b.bounds.width) / 2f;
            b.bounds.y = top - i * step - (i > 0 ? 0.1f : 0f);
        }
        modeButton.bounds.set((W - 6.4f) / 2f, 5.4f, 6.4f, 0.9f);
        worldPrev.bounds.set(3.3f, 3.35f, 0.9f, 0.9f);
        worldNext.bounds.set(W - 3.3f - 0.9f, 3.35f, 0.9f, 0.9f);
        modesBack.bounds.set((W - 3.6f) / 2f, 1.05f, 3.6f, 0.8f);

        soundButton.bounds.set((W - 6.4f) / 2f, 5.0f, 6.4f, 0.9f);
        controlButton.bounds.set((W - 6.4f) / 2f, 3.8f, 6.4f, 0.9f);
        settingsBack.bounds.set((W - 3.6f) / 2f, ctx.controls.isTiltAvailable() ? 2.3f : 3.8f, 3.6f, 0.8f);
    }

    private static float[] baseX(Button[] buttons) {
        float[] out = new float[buttons.length];
        for (int i = 0; i < out.length; i++) out[i] = buttons[i].bounds.x;
        return out;
    }

    /** Crea el mundo vivo del fondo con el mundo elegido (se vuelve a crear al cambiarlo). */
    private void rebuildBackdrop() {
        WorldDef world = ctx.world();
        worldState = new WorldState(world);
        worldState.rollWind();
        background = new Background(world, worldState);
    }

    private void buildDuelists() {
        if (ctx.characters.size() == 0) return;
        int a = MathUtils.random(ctx.characters.size() - 1);
        int b = ctx.characters.size() > 1 ? (a + 1 + MathUtils.random(ctx.characters.size() - 2)) % ctx.characters.size() : a;
        CharacterDef left = ctx.characters.get(a);
        CharacterDef right = ctx.characters.get(b);
        duelists[0] = new Fighter(left, ctx.assets, 2.3f, GameConfig.GROUND_Y, +1, Color.WHITE);
        duelists[1] = new Fighter(right, ctx.assets, 13.7f, GameConfig.GROUND_Y, -1,
                a == b ? new Color(1f, 0.65f, 0.65f, 1f) : Color.WHITE);
    }

    private void changeWorld(int delta) {
        int n = WorldDef.ALL.length;
        ctx.worldIndex = (ctx.worldIndex + delta + n) % n;
        rebuildBackdrop();
        ctx.sfx.playMusic(ctx.world().music);
        refreshStatus();
    }

    private void refreshStatus() {
        statusText = "Mundo: " + ctx.world().name + "   |   " + (ctx.vsCpu ? "vs CPU" : "2 jugadores");
        difficultyText = "Dificultad: " + DIFFICULTY[ctx.world().difficulty];
    }

    private void setPanel(Panel next) {
        panel = next;
        panelTime = 0f;
        playButton.visible = next == Panel.MAIN;
        tournamentButton.visible = next == Panel.MAIN;
        modesButton.visible = next == Panel.MAIN;
        settingsButton.visible = next == Panel.MAIN;
        exitButton.visible = next == Panel.MAIN && mainButtons.length == 5;
        for (Button b : modesButtons) b.visible = next == Panel.MODES;
        soundButton.visible = next == Panel.SETTINGS;
        controlButton.visible = next == Panel.SETTINGS && ctx.controls.isTiltAvailable();
        settingsBack.visible = next == Panel.SETTINGS;
        for (Button b : activeButtons()) b.alpha = 0f;
    }

    private Button[] activeButtons() {
        switch (panel) {
            case MODES: return modesButtons;
            case SETTINGS: return settingsButtons;
            default: return mainButtons;
        }
    }

    private float[] activeBaseX() {
        switch (panel) {
            case MODES: return modesBaseX;
            case SETTINGS: return settingsBaseX;
            default: return mainBaseX;
        }
    }

    // ---------------------------------------------------------------- ciclo de vida

    @Override
    public void show() {
        InputMultiplexer multiplexer = new InputMultiplexer();
        multiplexer.addProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.ENTER && panel == Panel.MAIN) {
                    MenuScreen.this.ctx.sfx.play(Sfx.Id.CLICK);
                    MenuScreen.this.ctx.tournamentMode = false;
                    MenuScreen.this.ctx.flow.showCharacterSelect();
                    return true;
                }
                if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
                    if (panel != Panel.MAIN) {
                        setPanel(Panel.MAIN);
                    } else if (keycode == Input.Keys.ESCAPE && Gdx.app.getType() == Application.ApplicationType.Desktop) {
                        Gdx.app.exit();
                    }
                    return true;
                }
                return false;
            }
        });
        multiplexer.addProcessor(input);
        Gdx.input.setInputProcessor(multiplexer);
        Gdx.input.setCatchKey(Input.Keys.BACK, true); // Atrás en Android vuelve al panel principal en vez de cerrar
        ctx.sfx.stopWind();
        ctx.sfx.playMusic("menu");
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
        Gdx.input.setCatchKey(Input.Keys.BACK, false);
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, MAX_FRAME_TIME);
        update(dt);
        draw();
    }

    // ---------------------------------------------------------------- lógica

    private void update(float dt) {
        time += dt;
        panelTime += dt;
        worldState.update(dt);
        background.update(dt);
        dust.update(dt);
        updateDuel(dt);
        animateButtons();
    }

    /** Los botones entran uno tras otro deslizándose desde los lados, con un pequeño rebote. */
    private void animateButtons() {
        Button[] buttons = activeButtons();
        float[] baseX = activeBaseX();
        for (int i = 0; i < buttons.length; i++) {
            float t = MathUtils.clamp((panelTime - i * ENTER_STAGGER) / ENTER_SECONDS, 0f, 1f);
            float e = easeOutBack(t);
            float from = (i % 2 == 0 ? -1f : 1f) * 9f;
            buttons[i].bounds.x = baseX[i] + (1f - e) * from;
            buttons[i].alpha = MathUtils.clamp(t * 2f, 0f, 1f);
        }
        // el botón JUGAR "respira" para llamar la atención
        if (panel == Panel.MAIN && panelTime > 0.8f) {
            float pulse = 0.5f + 0.5f * MathUtils.sin(time * 3f);
            playButton.bounds.width = 6.4f + 0.18f * pulse;
            playButton.bounds.x = mainBaseX[0] - 0.09f * pulse;
        }
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    /** Los dos personajes se turnan: uno apunta, lanza y el proyectil cae delante del otro. */
    private void updateDuel(float dt) {
        if (duelists[0] == null) return;
        Fighter shooterFighter = duelists[shooter];
        float charge = aimTime >= 0f ? MathUtils.clamp(aimTime / 0.8f, 0f, 1f) : 0f;
        shooterFighter.setAiming(aimTime >= 0f, 0.4f + 0.6f * charge);
        duelists[1 - shooter].setAiming(false, 0f);
        for (Fighter f : duelists) f.update(dt);

        if (projectile.isActive()) {
            projectile.update(dt);
            if (projectile.getPosition().y <= GameConfig.GROUND_Y) {
                float gx = projectile.getPosition().x;
                projectile.stickAt(gx, GameConfig.GROUND_Y, 0.06f);
                dust.burst(gx, GameConfig.GROUND_Y, 9, 0f, 1f, 110f, 1f, 3.2f, 0.55f, 0.06f, 0.48f, 0.37f, 0.22f, -9f);
                ctx.sfx.playVaried(Sfx.Id.GROUND, 0.25f);
                clearTimer = 1.1f;
            }
            return;
        }
        if (projectile.isStuck()) {
            clearTimer -= dt;
            if (clearTimer <= 0f) projectile.clear();
            return;
        }

        if (aimTime >= 0f) {
            aimTime += dt;
            if (aimTime >= 0.8f) {
                launchDecoration();
                aimTime = -1f;
                duelTimer = 2.4f;
                shooter = 1 - shooter;
            }
        } else {
            duelTimer -= dt;
            if (duelTimer <= 0f) aimTime = 0f;
        }
    }

    /** Lanza un proyectil por una parábola exacta que cae justo delante del rival (sin dañarlo). */
    private void launchDecoration() {
        Fighter from = duelists[shooter];
        Fighter to = duelists[1 - shooter];
        float g = GameConfig.GRAVITY * from.getDef().projectile.gravityScale;
        from.getLaunchOrigin(tmpOrigin);
        float flight = 1.35f;
        float targetX = to.getX() - from.getFacing() * 2.2f;
        float vx = (targetX - tmpOrigin.x) / flight;
        float vy = (GameConfig.GROUND_Y - tmpOrigin.y - 0.5f * g * flight * flight) / flight;
        float speed = (float) Math.sqrt(vx * vx + vy * vy);
        projectile.launch(from.getDef().projectile, from.getProjectileRegion(), tmpOrigin, vx, vy, speed);
        from.playThrow();
        ctx.sfx.playVaried(Sfx.Id.THROW, 0.25f);
    }

    // ---------------------------------------------------------------- dibujo

    private static void beginShapes(ShapeRenderer shapes) {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
    }

    private void draw() {
        ShapeRenderer shapes = ctx.shapes;
        SpriteBatch batch = ctx.batch;
        WorldDef world = ctx.world();

        ScreenUtils.clear(world.skyHigh[0], world.skyHigh[1], world.skyHigh[2], 1f);
        viewport.apply();
        tmpMatrix.set(viewport.getCamera().combined);
        shapes.setProjectionMatrix(tmpMatrix);
        batch.setProjectionMatrix(tmpMatrix);

        // ---- mundo vivo ----
        beginShapes(shapes);
        background.draw(shapes);
        background.drawGround(shapes);
        for (Fighter f : duelists) if (f != null) f.drawShadow(shapes);
        shapes.end();

        batch.begin();
        for (Fighter f : duelists) if (f != null) f.draw(batch);
        projectile.draw(batch);
        batch.end();

        beginShapes(shapes);
        dust.draw(shapes);
        background.drawWeather(shapes);
        // sombreado arriba y abajo para que el título y el pie se lean sobre cualquier cielo
        shapes.rect(0f, H - 3.2f, W, 3.2f, Color.CLEAR, Color.CLEAR, Palette.SHADOW, Palette.SHADOW);
        shapes.rect(0f, 0f, W, 1.4f, Palette.SHADOW, Palette.SHADOW, Color.CLEAR, Color.CLEAR);
        if (panel == Panel.MODES) drawWorldCardShape(shapes);
        shapes.end();

        batch.begin();
        drawTitle(batch);
        for (Button b : activeButtons()) b.drawStone(batch, ctx.skin, time);
        for (Button b : activeButtons()) b.drawFancyLabel(ctx.text, batch);
        if (panel == Panel.MODES) drawWorldCardText(batch);
        drawFooter(batch);
        batch.end();
    }

    /** Título con las letras ondulando y un contorno oscuro para que destaque. */
    private void drawTitle(SpriteBatch batch) {
        if (titleImage != null) {
            drawTitleImage(batch);
            return;
        }
        float x0 = (W - titleWidth) / 2f;
        float baseY = H - 0.45f + 0.04f * MathUtils.sin(time * 1.5f);
        float appear = MathUtils.clamp(time / 0.6f, 0f, 1f);
        for (int i = 0; i < letters.length; i++) {
            float wave = MathUtils.sin(time * 3f + i * 0.6f);
            float y = baseY + 0.09f * wave - (1f - appear) * 2f;
            Color c = Palette.GOLD;
            float x = x0 + letterX[i];
            ctx.text.draw(batch, letters[i], x + 0.07f, y - 0.09f, TITLE_SIZE, Palette.SHADOW);
            ctx.text.draw(batch, letters[i], x - 0.035f, y, TITLE_SIZE, Palette.SHADOW);
            ctx.text.draw(batch, letters[i], x + 0.035f, y, TITLE_SIZE, Palette.SHADOW);
            ctx.text.draw(batch, letters[i], x, y, TITLE_SIZE, c);
        }
        ctx.text.drawCenteredShadow(batch, TAGLINE, W / 2f, H - 2.0f, 0.46f, Palette.TEXT);
    }

    /** Logo como imagen (assets/ui/titulo.png): entra con rebote, flota y brilla cada 5 s. */
    private void drawTitleImage(SpriteBatch batch) {
        float appear = Interpolation.swingOut.apply(MathUtils.clamp(time / 0.9f, 0f, 1f));
        float w = 7.4f * appear;
        float h = w * titleImage.getRegionHeight() / (float) titleImage.getRegionWidth();
        float cx = W / 2f;
        float cy = H - 1.15f + 0.05f * MathUtils.sin(time * 1.5f);
        float a = MathUtils.clamp(time / 0.35f, 0f, 1f);
        batch.setColor(1f, 1f, 1f, a);
        batch.draw(titleImage, cx - w / 2f, cy - h / 2f, w, h);
        // destello: la imagen otra vez, aditiva, un instante cada 5 s
        float phase = (time % 5f) / 0.6f;
        if (time > 1.2f && phase < 1f) {
            float flash = MathUtils.sin(phase * MathUtils.PI);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 0.9f, 0.65f, 0.55f * flash);
            batch.draw(titleImage, cx - w / 2f, cy - h / 2f, w, h);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        batch.setColor(Color.WHITE);
        ctx.text.drawCenteredShadow(batch, TAGLINE, W / 2f, H - 2.1f, 0.46f, Palette.TEXT);
    }

    private void drawFooter(SpriteBatch batch) {
        if (panel == Panel.MAIN) {
            ctx.text.drawCenteredShadow(batch, statusText, W / 2f, 0.75f, 0.32f, Palette.TEXT_DIM);
        } else if (panel == Panel.SETTINGS) {
            ctx.text.drawCenteredShadow(batch, "Configuración", W / 2f, 6.5f, 0.5f, Palette.GOLD);
        } else {
            ctx.text.drawCenteredShadow(batch, "Modos y mundos", W / 2f, 6.9f, 0.5f, Palette.GOLD);
        }
    }

    // ---- tarjeta del mundo (panel Modos y mundos) ----
    private static final float CARD_X = 4.5f, CARD_Y = 2.45f, CARD_W = 7.0f, CARD_H = 2.45f;

    private void drawWorldCardShape(ShapeRenderer shapes) {
        float a = MathUtils.clamp(panelTime * 3f, 0f, 1f);
        shapes.setColor(0f, 0f, 0f, 0.35f * a);
        shapes.rect(CARD_X + 0.07f, CARD_Y - 0.09f, CARD_W, CARD_H);
        shapes.setColor(0.05f, 0.05f, 0.08f, a);
        shapes.rect(CARD_X - 0.06f, CARD_Y - 0.06f, CARD_W + 0.12f, CARD_H + 0.12f);
        shapes.setColor(Palette.PANEL.r, Palette.PANEL.g, Palette.PANEL.b, 0.94f * a);
        shapes.rect(CARD_X, CARD_Y, CARD_W, CARD_H);
        WorldDef w = ctx.world();
        // franja con los colores del mundo, como "muestra"
        cardLow.set(w.skyLow[0], w.skyLow[1], w.skyLow[2], a);
        cardHigh.set(w.skyHigh[0], w.skyHigh[1], w.skyHigh[2], a);
        shapes.rect(CARD_X, CARD_Y + CARD_H - 0.22f, CARD_W, 0.22f, cardLow, cardLow, cardHigh, cardHigh);
    }

    private void drawWorldCardText(SpriteBatch batch) {
        WorldDef w = ctx.world();
        float cx = CARD_X + CARD_W / 2f;
        float top = CARD_Y + CARD_H - 0.35f;
        ctx.text.drawCentered(batch, w.name, cx, top, 0.6f, Palette.GOLD);
        ctx.text.drawCentered(batch, difficultyText, cx, top - 0.68f, 0.36f,
                DIFFICULTY_COLOR[w.difficulty]);
        ctx.text.drawWrapped(batch, w.description, CARD_X + 0.3f, top - 1.15f, 0.29f, CARD_W - 0.6f, Palette.TEXT);
        ctx.text.drawCentered(batch, w.info, cx, CARD_Y + 0.5f, 0.24f, Palette.TEXT_DIM);
    }
}
