package com.masterbon.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.masterbon.game.characters.CharacterDef;
import com.masterbon.game.characters.CharacterLibrary;
import com.masterbon.game.characters.CharacterLoader;
import com.masterbon.game.input.ControlSelector;
import com.masterbon.game.input.GestureSource;
import com.masterbon.game.input.TiltGestureSource;
import com.masterbon.game.input.TouchGestureSource;
import com.masterbon.game.screens.CharacterSelectScreen;
import com.masterbon.game.screens.GameScreen;
import com.masterbon.game.screens.MenuScreen;
import com.masterbon.game.world.WorldDef;

/**
 * Punto de entrada del core, compartido por todas las plataformas.
 * Flujo: menú principal -> selección de personajes -> combate -> (revancha | selección | menú).
 * Entre pantallas hay un fundido a negro (ver {@link #switchTo}).
 *
 * <ul>
 *   <li>{@code new MasterBonGame()}: usa control táctil/ratón.</li>
 *   <li>{@code new MasterBonGame(bridge)}: usa la fuente que inyecte la plataforma
 *       (en Android, el GestureBridge alimentado por ML Kit).</li>
 * </ul>
 * Además, si el dispositivo tiene acelerómetro, el jugador puede elegir el control por inclinación
 * en la pantalla de selección (ver ControlSelector).
 */
public class MasterBonGame extends Game implements ScreenFlow {
    private interface ScreenFactory { Screen create(); }

    private static final float FADE_OUT = 0.18f;
    private static final float FADE_IN = 0.25f;

    private final GestureSource externalSource;
    private GameContext context;

    // ---- transición ----
    private ScreenFactory pending;   // pantalla que se creará cuando el fundido llegue a negro
    private float fadeTimer;         // >0 mientras dura el fundido
    private boolean fadingOut;
    private final Matrix4 overlay = new Matrix4();

    public MasterBonGame() {
        this(null);
    }

    public MasterBonGame(GestureSource externalSource) {
        this.externalSource = externalSource;
    }

    @Override
    public void create() {
        Assets assets = new Assets();
        CharacterLibrary library = CharacterLoader.loadAll(assets); // lee assets/personajes/
        GestureSource standard = externalSource != null ? externalSource : new TouchGestureSource();
        // El control por inclinación solo existe si el dispositivo tiene acelerómetro (no en escritorio).
        TiltGestureSource tilt = Gdx.input.isPeripheralAvailable(Input.Peripheral.Accelerometer)
                ? new TiltGestureSource() : null;
        ControlSelector controls = new ControlSelector(standard, tilt);
        context = new GameContext(assets, new SpriteBatch(), new ShapeRenderer(), controls, library, this, new Sfx());
        setNow(new MenuScreen(context)); // la primera pantalla aparece sin fundido de salida
        fadeTimer = FADE_IN;
    }

    @Override
    public void showMenu() {
        switchTo(new ScreenFactory() { @Override public Screen create() { return new MenuScreen(context); } });
    }

    @Override
    public void showCharacterSelect() {
        switchTo(new ScreenFactory() { @Override public Screen create() { return new CharacterSelectScreen(context); } });
    }

    @Override
    public void startTournamentMatch(final Tournament tournament) {
        switchTo(new ScreenFactory() {
            @Override public Screen create() {
                return new GameScreen(context, tournament.player(), tournament.opponent(), true, tournament.world(),
                        tournament);
            }
        });
    }

    @Override
    public void startMatch(final CharacterDef player1, final CharacterDef player2, final boolean vsCpu,
                           final WorldDef world) {
        switchTo(new ScreenFactory() {
            @Override public Screen create() { return new GameScreen(context, player1, player2, vsCpu, world); }
        });
    }

    /**
     * Cambio de pantalla con fundido: se oscurece la actual, se crea y muestra la nueva justo cuando todo está negro
     * (así el "tirón" de crear la pantalla no se ve) y se aclara. Mientras oscurece no se aceptan toques.
     */
    private void switchTo(ScreenFactory next) {
        if (pending != null) return; // ya hay un cambio en curso: se ignora el segundo
        pending = next;
        fadingOut = true;
        fadeTimer = FADE_OUT;
        Gdx.input.setInputProcessor(null);
    }

    /** Cambia de pantalla y libera la anterior (las pantallas solo liberan lo propio, nunca lo compartido). */
    private void setNow(Screen next) {
        Screen old = getScreen();
        setScreen(next);
        if (old != null) old.dispose();
    }

    @Override
    public void render() {
        super.render();
        if (fadeTimer <= 0f || context == null) return;
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 1f / 20f);
        fadeTimer -= dt;
        float alpha;
        if (fadingOut) {
            alpha = 1f - Math.max(0f, fadeTimer) / FADE_OUT;
            if (fadeTimer <= 0f) {
                ScreenFactory factory = pending;
                pending = null;
                fadingOut = false;
                setNow(factory.create());
                fadeTimer = FADE_IN;
                alpha = 1f;
            }
        } else {
            alpha = Math.max(0f, fadeTimer) / FADE_IN;
        }
        drawFade(alpha);
    }

    private void drawFade(float alpha) {
        if (alpha <= 0.003f) return;
        overlay.setToOrtho2D(0f, 0f, 1f, 1f);
        ShapeRenderer shapes = context.shapes;
        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setProjectionMatrix(overlay);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.03f, 0.04f, 0.08f, alpha);
        shapes.rect(0f, 0f, 1f, 1f);
        shapes.end();
    }

    @Override
    public void dispose() {
        Screen current = getScreen();
        super.dispose();                         // oculta la pantalla actual
        if (current != null) current.dispose();  // 1) la pantalla
        if (context != null) context.dispose();  // 2) lo compartido (batch, shapes, imágenes, fuente)
    }
}
