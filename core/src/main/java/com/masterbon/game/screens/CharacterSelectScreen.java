package com.masterbon.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.masterbon.game.GameConfig;
import com.masterbon.game.GameContext;
import com.masterbon.game.Tournament;
import com.masterbon.game.world.WorldDef;
import com.masterbon.game.characters.CharacterDef;
import com.masterbon.game.ui.Button;
import com.masterbon.game.ui.ButtonInput;
import com.masterbon.game.ui.Palette;

/**
 * Bienvenida y selección de personajes: primero elige el Jugador 1, luego el Jugador 2.
 * Las tarjetas se generan solas a partir de assets/personajes/ (ver CharacterLoader).
 * La lógica vive en {@link SelectionModel}; esta clase solo dibuja y traduce toques.
 */
public class CharacterSelectScreen extends ScreenAdapter {
    private static final int PAGE_SIZE = 4;
    private static final float W = GameConfig.WORLD_WIDTH;
    private static final float H = GameConfig.WORLD_HEIGHT;
    private static final float CARD_W = 3.4f;
    private static final float CARD_H = 5.3f;
    private static final float CARD_GAP = 0.4f;
    private static final float CARD_Y = 1.0f;
    private static final float PORTRAIT_H = 2.6f;
    private static final float START_DELAY = 1.0f;

    private static final String SUBTITLE = "Selecciona tu personaje para jugar";
    private static final String[] PROMPTS = {"Jugador 1: elige tu personaje", "Jugador 2: elige tu personaje"};
    private static final String FIGHT_TEXT = "¡A pelear!";
    private static final String TOURNEY_PROMPT = "Torneo: elige a tu campeón";
    private static final String TOURNEY_START = "¡Que empiece el torneo!";
    private static final String CPU_PROMPT = "CPU: elige su personaje";
    private static final String MODE_2P = "Modo: 2 jugadores";
    private static final String MODE_CPU = "Modo: vs CPU";
    private static final String CONTROL_DRAG = "Control: Arrastrar";
    private static final String CONTROL_TILT = "Control: Inclinar";
    private static final String[] DIFFICULTY = {"", "fácil", "medio", "difícil"};
    private static final String[] SOUND_LABELS = {"Sonido: Todo", "Sonido: Sin música", "Sonido: No"};
    private static final String EMPTY_TEXT = "No se encontró ningún personaje válido";

    private final GameContext ctx;
    private final FitViewport viewport = new FitViewport(W, H);
    private final ButtonInput input;
    private final CharacterDef[] defs;
    private final SelectionModel model;

    // Todo lo que se muestra se prepara UNA vez aquí (sin crear Strings ni objetos en render).
    private final TextureRegion[] portraits;
    private final String[][] statLines;
    private final float[][] statSizes;
    private final String[] pageText;
    private final String welcome;
    private final String errorText;
    private final float maxSpriteHeight;

    private final Button[] cards = new Button[PAGE_SIZE];
    private final Button backButton;
    private final Button prevButton;
    private final Button nextButton;
    private final Button modeButton;
    private final Button controlButton;
    private final Button worldButton;
    private final Button soundButton;

    private boolean starting;
    private float startTimer;

    public CharacterSelectScreen(GameContext ctx) {
        this.ctx = ctx;
        this.input = new ButtonInput(viewport).withClickSound(ctx.sfx);
        this.defs = ctx.characters.all();
        this.model = new SelectionModel(defs.length, PAGE_SIZE);

        portraits = new TextureRegion[defs.length];
        statLines = new String[defs.length][];
        statSizes = new float[defs.length][];
        float tallest = 0.01f;
        for (int i = 0; i < defs.length; i++) {
            CharacterDef d = defs[i];
            portraits[i] = ctx.assets.frame(d.idle, 0);
            int count = d.projectile.count;
            statLines[i] = new String[]{
                    "Vida: " + d.maxHp,
                    "Ataque: " + d.projectile.damage + (count > 1 ? " x" + count : ""),
                    "Velocidad: x" + (Math.round(d.projectile.speedMultiplier * 100f) / 100f),
                    "Peso: " + (Math.round(d.weight * 10f) / 10f),
                    "Habilidad: " + d.ability.summary()};
            statSizes[i] = new float[statLines[i].length];
            for (int k = 0; k < statLines[i].length; k++) {   // reduce la línea si no cabe en la tarjeta
                float size = 0.29f;
                float w = ctx.text.width(statLines[i][k], size);
                float max = CARD_W - 0.6f;
                statSizes[i][k] = w > max ? size * max / w : size;
            }
            tallest = Math.max(tallest, d.spriteHeight);
        }
        maxSpriteHeight = tallest;

        pageText = new String[model.pageCount()];
        for (int i = 0; i < pageText.length; i++) pageText[i] = (i + 1) + "/" + pageText.length;
        welcome = "Bienvenidos a " + GameConfig.GAME_TITLE;
        errorText = buildErrorText();

        for (int slot = 0; slot < PAGE_SIZE; slot++) {
            final int s = slot;
            cards[slot] = new Button(0f, CARD_Y, CARD_W, CARD_H, null, null, new Runnable() {
                @Override public void run() { onCardTapped(s); }
            });
            input.add(cards[slot]);
        }
        backButton = addButton(0.3f, 0.2f, 2.3f, "Volver", Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() {
                starting = false;
                // En la primera elección "Volver" regresa al menú principal; después, deshace la última elección.
                if (!model.back()) CharacterSelectScreen.this.ctx.flow.showMenu();
            }
        });
        prevButton = addButton(12.2f, 0.2f, 1.0f, "<", Palette.BUTTON, new Runnable() {
            @Override public void run() { if (!starting) { model.prevPage(); layoutCards(); } }
        });
        nextButton = addButton(14.7f, 0.2f, 1.0f, ">", Palette.BUTTON, new Runnable() {
            @Override public void run() { if (!starting) { model.nextPage(); layoutCards(); } }
        });
        modeButton = new Button(11.9f, 8.1f, 3.8f, 0.7f, ctx.vsCpu ? MODE_CPU : MODE_2P, Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() {
                if (starting) return;
                CharacterSelectScreen.this.ctx.vsCpu = !CharacterSelectScreen.this.ctx.vsCpu;
                CharacterSelectScreen.this.modeButton.label =
                        CharacterSelectScreen.this.ctx.vsCpu ? MODE_CPU : MODE_2P;
            }
        });
        input.add(modeButton);
        // Solo existe si el dispositivo tiene acelerómetro; si no, queda oculto y se usa el control normal.
        controlButton = new Button(0.3f, 8.1f, 3.8f, 0.7f,
                ctx.controls.isTiltMode() ? CONTROL_TILT : CONTROL_DRAG, Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() {
                if (starting) return;
                boolean tilt = !CharacterSelectScreen.this.ctx.controls.isTiltMode();
                CharacterSelectScreen.this.ctx.controls.setTiltMode(tilt);
                CharacterSelectScreen.this.controlButton.label = tilt ? CONTROL_TILT : CONTROL_DRAG;
            }
        });
        controlButton.visible = ctx.controls.isTiltAvailable();
        input.add(controlButton);
        // Mundo: cada pulsación pasa al siguiente (Pradera -> Cañón -> Volcán -> ...). Se recuerda en el contexto.
        worldButton = new Button(0.3f, 7.2f, 4.4f, 0.7f, worldLabel(), Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() {
                if (starting) return;
                CharacterSelectScreen.this.ctx.worldIndex =
                        (CharacterSelectScreen.this.ctx.worldIndex + 1) % WorldDef.ALL.length;
                CharacterSelectScreen.this.worldButton.label = worldLabel();
            }
        });
        input.add(worldButton);
        soundButton = new Button(11.3f, 7.2f, 4.4f, 0.7f, SOUND_LABELS[ctx.sfx.getMode()],
                Palette.BUTTON_ALT, new Runnable() {
            @Override public void run() {
                if (starting) return;
                int mode = CharacterSelectScreen.this.ctx.sfx.nextMode();
                CharacterSelectScreen.this.soundButton.label = SOUND_LABELS[mode];
            }
        });
        input.add(soundButton);
        modeButton.visible = !ctx.tournamentMode;    // en el torneo el mundo y el rival los decide el torneo
        worldButton.visible = !ctx.tournamentMode;
        layoutCards();
    }

    private String worldLabel() {
        WorldDef w = ctx.world();
        return "Mundo: " + w.name + " (" + DIFFICULTY[w.difficulty] + ")";
    }

    private Button addButton(float x, float y, float w, String label, Color fill, Runnable action) {
        Button b = new Button(x, y, w, 0.7f, label, fill, action);
        input.add(b);
        return b;
    }

    private String buildErrorText() {
        String[] errors = ctx.characters.errors();
        if (errors.length == 0) return null;
        String text = "Aviso: " + errors[0];
        if (errors.length > 1) text += "  (y " + (errors.length - 1) + " aviso(s) más en el log)";
        return text;
    }

    // ---------------------------------------------------------------- lógica de toques

    private void onCardTapped(int slot) {
        if (starting) return;
        if (!model.pick(model.pageStart() + slot)) return;
        // En el torneo solo se elige el propio personaje: el rival lo pone el torneo.
        if (ctx.tournamentMode || model.stage() == SelectionModel.Stage.DONE) {
            starting = true;
            startTimer = START_DELAY; // deja ver las dos elecciones antes de empezar
        }
    }

    /** Coloca (y centra) las tarjetas de la página actual. */
    private void layoutCards() {
        int n = model.pageItems();
        float total = n * CARD_W + Math.max(0, n - 1) * CARD_GAP;
        float startX = (W - total) / 2f;
        for (int slot = 0; slot < PAGE_SIZE; slot++) {
            cards[slot].visible = slot < n;
            cards[slot].bounds.x = startX + slot * (CARD_W + CARD_GAP);
        }
    }

    // ---------------------------------------------------------------- ciclo de vida

    @Override
    public void show() {
        Gdx.input.setInputProcessor(input);
        ctx.sfx.playMusic("menu");
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void render(float delta) {
        if (starting) {
            startTimer -= delta;
            if (startTimer <= 0f) {
                starting = false;
                if (ctx.tournamentMode) {
                    ctx.flow.startTournamentMatch(new Tournament(defs[model.player1()], defs, ctx.worldIndex));
                } else {
                    ctx.flow.startMatch(defs[model.player1()], defs[model.player2()], ctx.vsCpu, ctx.world());
                }
                return; // esta pantalla ya fue reemplazada
            }
        }
        backButton.label = model.stage() == SelectionModel.Stage.PLAYER_1 ? "Menú" : "Volver";
        prevButton.visible = model.hasPrev();
        nextButton.visible = model.hasNext();
        draw();
    }

    // ---------------------------------------------------------------- dibujo

    private void draw() {
        ShapeRenderer shapes = ctx.shapes;
        SpriteBatch batch = ctx.batch;

        ScreenUtils.clear(Palette.BACKGROUND.r, Palette.BACKGROUND.g, Palette.BACKGROUND.b, 1f);
        viewport.apply();
        Matrix4 combined = viewport.getCamera().combined;
        shapes.setProjectionMatrix(combined);
        batch.setProjectionMatrix(combined);

        shapes.begin(ShapeRenderer.ShapeType.Filled);
        drawCardShapes(shapes);
        shapes.end();

        batch.begin();
        drawHeader(batch);
        drawCardContents(batch);
        float t = Gdx.graphics.getFrameId() / 60f;
        backButton.drawStone(batch, ctx.skin, t);
        prevButton.drawStone(batch, ctx.skin, t);
        nextButton.drawStone(batch, ctx.skin, t);
        modeButton.drawStone(batch, ctx.skin, t);
        controlButton.drawStone(batch, ctx.skin, t);
        worldButton.drawStone(batch, ctx.skin, t);
        soundButton.drawStone(batch, ctx.skin, t);
        backButton.drawLabel(ctx.text, batch);
        prevButton.drawLabel(ctx.text, batch);
        nextButton.drawLabel(ctx.text, batch);
        modeButton.drawLabel(ctx.text, batch);
        controlButton.drawLabel(ctx.text, batch);
        worldButton.drawLabel(ctx.text, batch);
        soundButton.drawLabel(ctx.text, batch);
        if (model.pageCount() > 1) {
            ctx.text.drawCentered(batch, pageText[model.page()], 13.95f, 0.72f, 0.4f, Palette.TEXT_DIM);
        }
        if (errorText != null) ctx.text.drawWrapped(batch, errorText, 2.9f, 0.95f, 0.26f, 9.0f, Palette.ERROR);
        batch.end();
    }

    private void drawCardShapes(ShapeRenderer shapes) {
        for (int slot = 0; slot < model.pageItems(); slot++) {
            int index = model.pageStart() + slot;
            float x = cards[slot].bounds.x;
            if (index == model.player2()) {
                shapes.setColor(Palette.PLAYER_2);
                shapes.rect(x - 0.14f, CARD_Y - 0.14f, CARD_W + 0.28f, CARD_H + 0.28f);
            }
            if (index == model.player1()) {
                shapes.setColor(Palette.PLAYER_1);
                shapes.rect(x - 0.07f, CARD_Y - 0.07f, CARD_W + 0.14f, CARD_H + 0.14f);
            }
            shapes.setColor(Palette.PANEL);
            shapes.rect(x, CARD_Y, CARD_W, CARD_H);
            shapes.setColor(Palette.PANEL_DARK);
            shapes.rect(x + 0.2f, portraitBottom() - 0.06f, CARD_W - 0.4f, 0.08f); // "suelo" bajo el retrato
        }
    }

    private static float portraitBottom() {
        return CARD_Y + CARD_H - 0.3f - PORTRAIT_H;
    }

    private void drawHeader(SpriteBatch batch) {
        ctx.text.drawCenteredShadow(batch, welcome, W / 2f, 8.75f, 0.85f, Palette.GOLD);
        ctx.text.drawCentered(batch, SUBTITLE, W / 2f, 7.8f, 0.48f, Palette.TEXT_DIM);
        if (defs.length == 0) {
            ctx.text.drawCentered(batch, EMPTY_TEXT, W / 2f, 4.5f, 0.55f, Palette.ERROR);
            return;
        }
        if (ctx.tournamentMode) {
            boolean picked = model.player1() != SelectionModel.NONE;
            ctx.text.drawCentered(batch, picked ? TOURNEY_START : TOURNEY_PROMPT, W / 2f, 7.1f,
                    picked ? 0.6f : 0.52f, picked ? Palette.GOLD : Palette.PLAYER_1);
            return;
        }
        switch (model.stage()) {
            case PLAYER_1: ctx.text.drawCentered(batch, PROMPTS[0], W / 2f, 7.1f, 0.52f, Palette.PLAYER_1); break;
            case PLAYER_2: ctx.text.drawCentered(batch, ctx.vsCpu ? CPU_PROMPT : PROMPTS[1], W / 2f, 7.1f, 0.52f, Palette.PLAYER_2); break;
            default: ctx.text.drawCentered(batch, FIGHT_TEXT, W / 2f, 7.1f, 0.6f, Palette.GOLD); break;
        }
    }

    private void drawCardContents(SpriteBatch batch) {
        for (int slot = 0; slot < model.pageItems(); slot++) {
            int index = model.pageStart() + slot;
            CharacterDef def = defs[index];
            float x = cards[slot].bounds.x;
            float cx = x + CARD_W / 2f;

            // retrato: la altura es proporcional a spriteHeight, así el Gigante se ve más grande que el Ninja
            TextureRegion portrait = portraits[index];
            float ph = PORTRAIT_H * def.spriteHeight / maxSpriteHeight;
            float pw = ph * portrait.getRegionWidth() / (float) portrait.getRegionHeight();
            if (pw > CARD_W - 0.4f) {
                ph *= (CARD_W - 0.4f) / pw;
                pw = CARD_W - 0.4f;
            }
            batch.draw(portrait, cx - pw / 2f, portraitBottom(), pw, ph);

            float nameTop = portraitBottom() - 0.12f;
            ctx.text.drawCentered(batch, def.displayName, cx, nameTop, 0.46f, Palette.TEXT);
            String[] lines = statLines[index];
            for (int i = 0; i < lines.length; i++) {
                ctx.text.draw(batch, lines[i], x + 0.3f, nameTop - 0.55f - i * 0.33f, statSizes[index][i], Palette.TEXT_DIM);
            }

            if (index == model.player1()) {
                ctx.text.draw(batch, "J1", x + 0.15f, CARD_Y + CARD_H - 0.1f, 0.42f, Palette.PLAYER_1);
            }
            if (index == model.player2()) {
                String tag = ctx.vsCpu ? "CPU" : "J2";
                float w = ctx.text.width(tag, 0.42f);
                ctx.text.draw(batch, tag, x + CARD_W - w - 0.15f, CARD_Y + CARD_H - 0.1f, 0.42f, Palette.PLAYER_2);
            }
        }
    }
}
