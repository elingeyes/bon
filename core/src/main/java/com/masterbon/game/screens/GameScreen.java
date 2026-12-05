package com.masterbon.game.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.masterbon.game.GameConfig;
import com.masterbon.game.GameContext;
import com.masterbon.game.Sfx;
import com.masterbon.game.Tournament;
import com.masterbon.game.characters.AbilityDef;
import com.masterbon.game.characters.AbilityType;
import com.masterbon.game.characters.CharacterDef;
import com.masterbon.game.characters.ProjectileDef;
import com.masterbon.game.entities.DamageCalculator;
import com.masterbon.game.entities.Fighter;
import com.masterbon.game.entities.HitZone;
import com.masterbon.game.entities.Projectile;
import com.masterbon.game.fx.Background;
import com.masterbon.game.fx.FloatingTexts;
import com.masterbon.game.fx.Parallax;
import com.masterbon.game.fx.Particles;
import com.masterbon.game.input.GestureData;
import com.masterbon.game.input.GestureSource;
import com.masterbon.game.input.GestureStatus;
import com.masterbon.game.ui.Button;
import com.masterbon.game.ui.ButtonInput;
import com.masterbon.game.ui.Palette;
import com.masterbon.game.world.WorldDef;
import com.masterbon.game.world.WorldState;

/**
 * Combate por turnos entre dos personajes (2 jugadores en el mismo dispositivo, o jugador vs CPU).
 *
 * Máquina de estados:
 *   AIMING ──lanzar──> PROJECTILE_FLYING ──impacto / suelo / fuera──> TURN_PAUSE ──> AIMING (el otro)
 *                                          └──impacto que mata──────> GAME_OVER ──Revancha──> AIMING
 *                                                                          └─Elegir personajes─> selección
 *
 * Sensación "Bowmasters":
 *   - Zonas de impacto: cabeza (daño x2), cuerpo, piernas (menos daño).
 *   - Las flechas se clavan en el cuerpo o en el suelo.
 *   - Sangre / polvo, números de daño, sacudida de cámara, parada de impacto y cámara lenta.
 *   - El K.O. lanza el cuerpo por los aires (ragdoll) con cámara lenta y zoom.
 *   - La CPU calcula su tiro y va afinando la puntería cuando falla.
 *
 * Mundos ({@link WorldDef} + {@link WorldState}): viento que cambia cada turno y sopla con ráfagas durante el vuelo,
 * clima que lo intensifica y obstáculos de roca que detienen los proyectiles y se pueden DESTRUIR a golpes.
 *
 * Daño ({@link DamageCalculator}): base x zona x distancia x potencia, con tope por impacto (45% de la vida máxima)
 * y por turno (60%). Habilidades de personaje: precisión (cabezazos), ráfaga (combo), temblor, explosión y veneno
 * (el veneno cobra al inicio de los turnos del envenenado).
 *
 * Todo suena con {@link Sfx} (lanzar, impacto, cabezazo, suelo, muro, explosión, veneno, derrumbe, K.O...).
 */
public class GameScreen extends ScreenAdapter {
    private enum State { AIMING, PROJECTILE_FLYING, TURN_PAUSE, GAME_OVER }

    private static final float W = GameConfig.WORLD_WIDTH;
    private static final float H = GameConfig.WORLD_HEIGHT;
    /** Ancho TOTAL del campo de duelo: la pantalla (W) solo muestra un trozo y la cámara se desplaza. */
    private static final float LEVEL_W = GameConfig.LEVEL_WIDTH;

    private static final float MAX_FRAME_TIME = 1f / 30f;
    private static final float MIN_FORWARD_AIM = 0.1f;       // evita apuntar "hacia atrás"
    private static final float OUT_OF_BOUNDS_MARGIN = 1f;
    private static final float TURN_PAUSE_SECONDS = 1.4f;   // se ve dónde cayó el tiro antes de pasar al otro lado
    private static final float RESTART_LOCK_SECONDS = 1.6f;  // evita reiniciar sin querer
    private static final float PREVIEW_STEP = 0.07f;
    private static final float PREVIEW_MAX_TIME = 3.5f;

    /** Proyectiles que pueden estar a la vez en pantalla (volando + clavados). Se reutilizan en rotación. */
    private static final int POOL_SIZE = GameConfig.MAX_PROJECTILES * 4;

    private static final float KO_ZOOM = 0.72f;

    // ---- cámara del campo ancho (como en Bowmasters) ----
    /** Al apuntar, el tirador queda a esta distancia (m) del centro de la pantalla, en el lado contrario al rival. */
    private static final float CAM_SHOOTER_OFFSET = 4.5f;
    /** Durante el vuelo la cámara mira un poco por delante del proyectil. */
    private static final float CAM_LEAD = 2.0f;
    /** El proyectil nunca se aleja más de esto (m) del centro de la pantalla en horizontal (mitad de pantalla = 8). */
    private static final float CAM_MAX_LAG = 5.5f;
    /** Si el proyectil sube más allá de este margen bajo el borde superior, la cámara sube con él. */
    private static final float CAM_TOP_MARGIN = 1.6f;
    private static final float CAM_MAX_RISE = 9f;
    private static final float CAM_PAN_SPEED = 4f;       // al cambiar de turno (1/s del suavizado exponencial)
    private static final float CAM_FOLLOW_SPEED = 6f;    // siguiendo al proyectil

    // Dificultad de la CPU: error máximo de puntería (se reduce al fallar y se recupera al acertar).
    private static final float CPU_ANGLE_ERROR_DEG = 10f;
    private static final float CPU_FORCE_ERROR = 0.14f;
    private static final float CPU_MIN_ERROR_SCALE = 0.12f;

    private static final float CPU_WIND_ERROR = 0.25f;   // la CPU se equivoca hasta un 25% al estimar el viento

    private static final Color KO_COLOR = new Color(1f, 0.25f, 0.2f, 1f);
    private static final Color DAMAGE_COLOR = new Color(1f, 1f, 1f, 1f);
    private static final Color POISON_COLOR = new Color(0.55f, 1f, 0.45f, 1f);
    private static final Color FIRE_COLOR = new Color(1f, 0.6f, 0.2f, 1f);
    /** Fuerza con la que una explosión daña las rocas cercanas (una flecha pesa 1). */
    private static final float EXPLOSION_OBSTACLE_POWER = 1.5f;
    private static final Color MISS_COLOR = new Color(0.62f, 0.60f, 0.55f, 1f);
    private static final Color LEG_COLOR = new Color(0.80f, 0.90f, 1f, 1f);
    private static final String HINT_TEXT = "Arrastra hacia atrás y suelta para lanzar";
    private static final String HINT_TILT = "Inclina para apuntar, mantén para cargar y suelta";
    private static final String HEADSHOT_TEXT = "¡CABEZAZO!";
    private static final String KO_TEXT = "¡K.O.!";

    private final GameContext ctx;
    private final GestureSource gestureSource;
    private final boolean vsCpu;
    private final FitViewport viewport = new FitViewport(W, H);
    private final ButtonInput buttonInput;
    private final Button menuButton;
    private final Button rematchButton;
    private final Button changeButton;

    private final Fighter[] fighters = new Fighter[2];
    private final Projectile[] projectiles = new Projectile[POOL_SIZE]; // pool
    private int poolCursor;

    private final WorldDef world;
    private final WorldState worldState;
    private final Background background;
    private final Parallax parallax;
    private final TextureRegion vineta, glow;
    private final TextureRegion[] portrait = new TextureRegion[2];
    private final Particles particles = new Particles(450, GameConfig.GROUND_Y);
    private final FloatingTexts floaters = new FloatingTexts(12);

    // Textos precalculados: así no se crean Strings nuevos en cada frame (menos GC en Android).
    private final String[] turnText = new String[2];
    private final String[] winText = new String[2];
    private final String[] sideName = new String[2];
    private String scoreText;

    private final Rectangle tmpBounds = new Rectangle();
    private final Vector2 tmpOrigin = new Vector2();
    private final Vector2 tmpVelocity = new Vector2();
    private final Vector2 tmpPoint = new Vector2();
    private final Vector2 obstaclePoint = new Vector2();

    private State state;
    private float stateTimer;
    private int currentIndex; // quién dispara: 0 = Jugador 1, 1 = Jugador 2 (o CPU)
    private int winnerIndex;
    private final int[] wins = new int[2];
    private int shotsFired;

    // ---- viento ----
    private float wind;             // aceleración horizontal actual (m/s^2, con signo); 0 si el mundo no tiene viento
    private String windText = "";
    private boolean winSoundPlayed;

    private boolean showPreview;
    private float aimDirX, aimDirY, aimForce;

    // ---- efectos de "juice" ----
    private float hitStop;          // congela el juego un instante al golpear
    private float slowTimer;        // cámara lenta (segundos reales)
    /** Sacudida por "trauma" (0..1): el desplazamiento escala al cuadrado, así se siente natural. */
    private float trauma;
    private float time;             // segundos reales desde que empezó la pantalla (animaciones de UI y sacudida)
    private float headFlash;        // destello blanco de 1 frame en el cabezazo
    // Destellos aditivos de impacto (pool de 8, 0.08 s)
    private static final int FLASHES = 8;
    private static final float FLASH_SECONDS = 0.08f;
    private final float[] flashX = new float[FLASHES], flashY = new float[FLASHES], flashSize = new float[FLASHES];
    private final float[] flashLife = new float[FLASHES];
    private int flashCursor;
    private float camX = W / 2f, camY = H / 2f, camZoom = 1f;
    private float camFocusX = W / 2f;       // último punto que seguía la cámara (el impacto, durante la pausa)
    private float leadX, leadY;             // proyectil que va por delante
    private boolean hasLead;
    private final String[] hudName = new String[2];
    private final String[] hpText = new String[2];
    private final int[] hpShown = {-1, -1};
    private String rivalText = "";

    // ---- CPU ----
    private float aiTimer;
    private float cpuWind;
    private float aiErrorScale = 1f;
    private final float cpuStartScale, cpuMinScale;   // el torneo sube la dificultad de la CPU ronda a ronda
    private final Tournament tournament;             // null = partida normal
    private final int roundShown;                    // ronda (desde 1) que se está jugando
    private boolean turnHit;        // ¿acertó algún proyectil en este turno?
    private int turnDamage;         // daño total hecho al rival en este turno (para el tope por turno)
    private int turnHits;           // aciertos directos de este turno (para el combo de ráfaga)

    public GameScreen(GameContext ctx, CharacterDef player1, CharacterDef player2, boolean vsCpu, WorldDef world) {
        this(ctx, player1, player2, vsCpu, world, null);
    }

    /** Combate de un torneo contra la CPU ({@code tournament} puede ser null: partida normal). */
    public GameScreen(GameContext ctx, CharacterDef player1, CharacterDef player2, boolean vsCpu, WorldDef world,
                      Tournament tournament) {
        this.ctx = ctx;
        this.tournament = tournament;
        this.roundShown = tournament == null ? 0 : tournament.roundNumber();
        this.cpuStartScale = tournament == null ? 1f : tournament.cpuStartScale();
        this.cpuMinScale = tournament == null ? CPU_MIN_ERROR_SCALE : tournament.cpuMinScale();
        this.world = world;
        this.worldState = new WorldState(world);
        this.background = new Background(world, worldState, LEVEL_W);
        this.buttonInput = new ButtonInput(viewport).withClickSound(ctx.sfx);
        this.gestureSource = ctx.gestures;
        this.vsCpu = vsCpu;

        // Si es un duelo "espejo" (mismo personaje), el Jugador 2 se tiñe para distinguirlo.
        // Gradación: unifica personajes y fondo (pradera = frío y desaturado, volcán = luz cálida de lava).
        Color grade = world.lava ? new Color(1f, 0.78f, 0.68f, 1f)
                : (world == WorldDef.CANON ? new Color(1f, 0.90f, 0.80f, 1f) : new Color(0.80f, 0.85f, 0.95f, 1f));
        Color p2Tint = player1 == player2 ? new Color(grade.r, grade.g * 0.7f, grade.b * 0.7f, 1f) : grade;
        fighters[0] = new Fighter(player1, ctx.assets, GameConfig.FIGHTER_MARGIN, GameConfig.GROUND_Y, +1, grade);
        fighters[1] = new Fighter(player2, ctx.assets, LEVEL_W - GameConfig.FIGHTER_MARGIN, GameConfig.GROUND_Y, -1, p2Tint);
        parallax = new Parallax(ctx.assets, world);
        vineta = ctx.assets.region("ui/vineta.png");
        glow = ctx.assets.region("ui/glow.png");
        portrait[0] = ctx.assets.regionOrNull("ui/retrato_" + player1.id + ".png");
        portrait[1] = ctx.assets.regionOrNull("ui/retrato_" + player2.id + ".png");
        for (int i = 0; i < projectiles.length; i++) projectiles[i] = new Projectile();

        sideName[0] = "Jugador 1";
        sideName[1] = vsCpu ? "CPU" : "Jugador 2";
        hudName[0] = "J1 " + player1.displayName;
        hudName[1] = (vsCpu ? "CPU " : "J2 ") + player2.displayName;
        rivalText = "Rival a " + Math.round(LEVEL_W - 2f * GameConfig.FIGHTER_MARGIN) + " m";
        turnText[0] = "Turno: " + sideName[0] + " (" + player1.displayName + ")";
        turnText[1] = "Turno: " + sideName[1] + " (" + player2.displayName + ")";
        winText[0] = "Gana " + sideName[0] + " (" + player1.displayName + ")";
        winText[1] = "Gana " + sideName[1] + " (" + player2.displayName + ")";
        if (tournament != null) {
            winText[0] = tournament.isLastRound() ? "¡CAMPEÓN DEL TORNEO!" : "¡Ronda superada!";
            winText[1] = "Eliminado en la ronda " + roundShown + " de " + tournament.rounds();
        }
        refreshScoreText();

        menuButton = new Button(0.3f, H - 1.0f, 1.9f, 0.7f, "Menú", Palette.BUTTON_ALT,
                new Runnable() { @Override public void run() { GameScreen.this.ctx.flow.showMenu(); } });
        rematchButton = new Button(3.9f, 4.4f, 3.2f, 0.9f, "Revancha", Palette.BUTTON,
                new Runnable() { @Override public void run() { onRematchClicked(); } });
        rematchButton.blood = true;
        changeButton = new Button(7.5f, 4.4f, 4.6f, 0.9f, "Elegir personajes", Palette.BUTTON_ALT,
                new Runnable() { @Override public void run() { onChangeClicked(); } });
        buttonInput.add(menuButton);
        buttonInput.add(rematchButton);
        buttonInput.add(changeButton);

        startMatch();
    }

    // ---------------- Ciclo de vida ----------------

    @Override
    public void show() {
        // Los botones van primero: si el toque cae en un botón, el control de lanzamiento no lo recibe.
        InputMultiplexer multiplexer = new InputMultiplexer();
        multiplexer.addProcessor(buttonInput);
        InputProcessor gesture = gestureSource.getInputProcessor(); // null si el control es la cámara
        if (gesture != null) multiplexer.addProcessor(gesture);
        Gdx.input.setInputProcessor(multiplexer);
        ctx.sfx.playMusic(world.music);
        updateWindSound();
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
        ctx.sfx.stopWind();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void render(float delta) {
        update(Math.min(delta, MAX_FRAME_TIME));
        draw();
    }

    // Esta pantalla no crea recursos de GPU propios: batch, shapes, imágenes y fuente son de GameContext.

    // ---------------- Lógica ----------------

    private void startMatch() {
        for (Fighter f : fighters) f.reset();
        for (Projectile p : projectiles) p.clear();
        particles.clear();
        floaters.clear();
        hitStop = 0f;
        slowTimer = 0f;
        trauma = 0f;
        headFlash = 0f;
        for (int i = 0; i < FLASHES; i++) flashLife[i] = 0f;
        camX = aimCameraX(fighters[0]);
        camFocusX = camX;
        camY = H / 2f;
        camZoom = 1f;
        hasLead = false;
        aiErrorScale = cpuStartScale;
        turnHit = false;
        currentIndex = 0;
        winSoundPlayed = false;
        turnDamage = 0;
        turnHits = 0;
        worldState.reset();
        newWind();
        setState(State.AIMING, 0f);
    }

    /** Sortea el viento del turno (el clima lo refuerza) y prepara el texto del HUD. */
    private void newWind() {
        worldState.rollWind();
        wind = worldState.wind();
        if (world.hasWind()) {
            windText = "Viento " + (Math.round(Math.abs(wind) * 10f) / 10f) + (worldState.gust() > 0.05f ? " (ráfagas)" : "");
        } else {
            windText = "";
        }
        updateWindSound();
    }

    private void updateWindSound() {
        ctx.sfx.setWind(world.hasWind() ? Math.abs(wind) / 3f : 0f);
    }

    private void setState(State newState, float timer) {
        state = newState;
        stateTimer = timer;
        if (newState == State.AIMING && isCpuTurn()) aiTimer = MathUtils.random(0.9f, 1.6f); // "piensa" un momento
    }

    private boolean isCpuTurn() {
        return vsCpu && currentIndex == 1;
    }

    private void refreshScoreText() {
        if (tournament != null) {
            scoreText = "Torneo  -  Ronda " + roundShown + " de " + tournament.rounds();
            return;
        }
        scoreText = "J1  " + wins[0] + " - " + wins[1] + "  " + (vsCpu ? "CPU" : "J2");
    }

    private void deactivateFlyingProjectiles() {
        for (Projectile p : projectiles) p.deactivate(); // los ya clavados se quedan
    }

    /** Siguiente proyectil libre del pool (rotando, así se reciclan primero los clavados más viejos). */
    private Projectile nextProjectile() {
        for (int tries = 0; tries < projectiles.length; tries++) {
            poolCursor = (poolCursor + 1) % projectiles.length;
            if (!projectiles[poolCursor].isActive()) return projectiles[poolCursor];
        }
        return projectiles[poolCursor]; // no debería pasar: como mucho hay MAX_PROJECTILES volando
    }

    private void addTrauma(float t) {
        trauma = Math.min(1f, trauma + t);
    }

    private void spawnFlash(float x, float y, float size) {
        int i = flashCursor;
        flashCursor = (flashCursor + 1) % FLASHES;
        flashX[i] = x; flashY[i] = y; flashSize[i] = size; flashLife[i] = FLASH_SECONDS;
    }

    @Override
    public void dispose() {
        parallax.dispose(); // las siluetas del fondo son texturas propias de esta pantalla
    }

    private void update(float realDt) {
        // Tiempo "del juego": se congela un instante al golpear (hit-stop) y se ralentiza en los grandes momentos.
        float dt = realDt;
        if (hitStop > 0f) {
            hitStop -= realDt;
            dt = 0f;
        } else if (slowTimer > 0f) {
            slowTimer -= realDt;
            dt = realDt * GameConfig.SLOWMO_SCALE;
        }
        time += realDt;
        trauma = Math.max(0f, trauma - realDt * 1.6f);
        for (int i = 0; i < FLASHES; i++) if (flashLife[i] > 0f) flashLife[i] -= realDt;

        worldState.update(realDt);
        background.setView(camX);
        background.update(realDt);
        parallax.update(realDt, wind);
        if (worldState.isErupting() && MathUtils.random() < realDt * 1.5f) addTrauma(0.08f); // retumba el volcán
        for (Fighter f : fighters) f.update(dt);
        particles.update(dt);
        floaters.update(dt);
        updateCamera(realDt);

        boolean gameOverMenu = state == State.GAME_OVER && stateTimer <= 0f;
        rematchButton.visible = gameOverMenu;
        changeButton.visible = gameOverMenu;

        // Se consulta SIEMPRE, aunque no sea momento de usarlo: así un "launch" que llegue
        // durante el vuelo, la pausa o el turno de la CPU se descarta en vez de dispararse después.
        ctx.controls.setShooterFacing(fighters[currentIndex].getFacing()); // la inclinación necesita saber hacia dónde se dispara
        GestureData g = gestureSource.poll();
        showPreview = false;

        switch (state) {
            case AIMING:
                if (isCpuTurn()) updateCpuAiming(realDt);
                else updateAiming(g);
                break;
            case PROJECTILE_FLYING:
                if (dt > 0f) updateProjectiles(dt);
                break;
            case TURN_PAUSE:
                stateTimer -= realDt;
                if (stateTimer <= 0f) {
                    currentIndex = 1 - currentIndex; // alterna 0 <-> 1
                    newWind();
                    ctx.sfx.play(Sfx.Id.TURN, 0.5f, 1f);
                    if (!applyPoisonTurn()) setState(State.AIMING, 0f); // el veneno puede terminar el combate
                    break;
                }
                break;
            case GAME_OVER:
                stateTimer -= realDt;
                if (stateTimer <= 0f && !winSoundPlayed) {
                    winSoundPlayed = true;
                    ctx.sfx.play(Sfx.Id.WIN, 0.8f, 1f);
                }
                if (stateTimer <= 0f && g.launch && tournament == null) startMatch(); // con cámara: lanzar = revancha
                break;
        }

        // Cada combatiente sabe si está apuntando (anima "apuntar" y se inclina según la fuerza del tiro).
        for (int i = 0; i < fighters.length; i++) {
            boolean aiming = state == State.AIMING && i == currentIndex
                    && (isCpuTurn() ? aiTimer < 0.7f : showPreview);
            fighters[i].setAiming(aiming, isCpuTurn() ? 0.65f : aimForce);
        }
    }

    /**
     * Al empezar el turno de un envenenado: cobra el veneno. Devuelve true si lo mató (el combate termina).
     */
    private boolean applyPoisonTurn() {
        Fighter victim = fighters[currentIndex];
        int dealt = victim.tickPoison();
        if (dealt <= 0) return false;
        ctx.sfx.playVaried(Sfx.Id.POISON, 0.6f);
        floaters.spawn("-" + dealt + " veneno", victim.getX(), victim.getFeetY() + victim.getHeight() + 0.9f, 0.5f,
                POISON_COLOR, 1.2f);
        particles.burst(victim.getX(), victim.getFeetY() + victim.getHeight() * 0.6f, 12, 0f, 1f, 120f, 0.5f, 2f,
                0.8f, 0.05f, 0.4f, 0.9f, 0.3f, 0f);
        if (victim.isDead()) {
            knockOut(victim, false, 1 - currentIndex);
            return true;
        }
        return false;
    }

    /** Centro de cámara para apuntar: el tirador queda a un lado y se ve el campo hacia donde apunta (el rival NO se ve). */
    private float aimCameraX(Fighter shooter) {
        return MathUtils.clamp(shooter.getX() + shooter.getFacing() * CAM_SHOOTER_OFFSET, W / 2f, LEVEL_W - W / 2f);
    }

    /** ¿La cámara ya llegó al tirador? Mientras viaja de un lado al otro no se puede lanzar. */
    private boolean cameraSettled() {
        return Math.abs(camX - aimCameraX(fighters[currentIndex])) < 0.8f && Math.abs(camY - H / 2f) < 0.8f;
    }

    /** Busca el proyectil en vuelo que va más adelantado en el sentido del disparo. */
    private void findLeadProjectile() {
        hasLead = false;
        int facing = fighters[currentIndex].getFacing();
        for (Projectile p : projectiles) {
            if (!p.isActive()) continue;
            Vector2 pos = p.getPosition();
            if (!hasLead || (facing > 0 ? pos.x > leadX : pos.x < leadX)) {
                leadX = pos.x;
                leadY = pos.y;
                hasLead = true;
            }
        }
    }

    /**
     * Cámara: al apuntar mira al tirador (sin ver al rival); al lanzar SIGUE al proyectil por el campo; tras el impacto
     * se queda donde cayó y, al cambiar el turno, viaja hasta el otro tirador. En el K.O. se acerca al cuerpo que vuela.
     */
    private void updateCamera(float realDt) {
        float targetZoom = 1f;
        float tx;
        float ty = H / 2f;
        float speed = CAM_PAN_SPEED;
        float halfW = W / 2f;
        if (state == State.GAME_OVER) {
            Fighter victim = fighters[1 - winnerIndex];
            targetZoom = KO_ZOOM;
            halfW = W / 2f * targetZoom;
            float halfH = H / 2f * targetZoom;
            tx = MathUtils.clamp(victim.getBodyX(), halfW, LEVEL_W - halfW);
            ty = MathUtils.clamp(victim.getBodyY() + 0.6f, halfH, H - halfH);
            speed = 3.5f;
        } else if (state == State.PROJECTILE_FLYING || state == State.TURN_PAUSE) {
            int facing = fighters[currentIndex].getFacing();
            if (state == State.PROJECTILE_FLYING) findLeadProjectile(); else hasLead = false;
            if (hasLead) camFocusX = leadX;
            tx = MathUtils.clamp(camFocusX + (hasLead ? facing * CAM_LEAD : 0f), halfW, LEVEL_W - halfW);
            if (hasLead) {
                ty = H / 2f + MathUtils.clamp(leadY - (H - CAM_TOP_MARGIN), 0f, CAM_MAX_RISE); // un tiro muy alto sube la cámara
            }
            speed = CAM_FOLLOW_SPEED;
        } else {
            tx = aimCameraX(fighters[currentIndex]);
        }
        float k = Math.min(1f, realDt * speed);
        camZoom += (targetZoom - camZoom) * Math.min(1f, realDt * 3.5f);
        camX += (tx - camX) * k;
        camY += (ty - camY) * Math.min(1f, realDt * 4f);
        if (state == State.PROJECTILE_FLYING && hasLead) {
            // el proyectil nunca se sale de pantalla aunque vaya muy rápido
            camX = MathUtils.clamp(camX, leadX - CAM_MAX_LAG, leadX + CAM_MAX_LAG);
        }
        camX = MathUtils.clamp(camX, halfW, LEVEL_W - halfW);
    }

    private void updateAiming(GestureData g) {
        Fighter shooter = fighters[currentIndex];
        if (!cameraSettled()) return; // la cámara aún viaja hasta ti: se descarta el gesto
        if (!g.hasAim() || g.dirX * shooter.getFacing() <= MIN_FORWARD_AIM) return;

        if (g.launch) {
            fire(shooter, g);
            setState(State.PROJECTILE_FLYING, 0f);
        } else if (GameConfig.SHOW_AIM_PREVIEW) {
            showPreview = true;
            aimDirX = g.dirX;
            aimDirY = g.dirY;
            aimForce = g.force;
        }
    }

    /** Turno de la CPU: espera un momento y dispara con el tiro que calculó. */
    private void updateCpuAiming(float realDt) {
        aiTimer -= realDt;
        if (aiTimer > 0f || !cameraSettled()) return;
        GestureData shot = computeCpuShot(fighters[currentIndex], fighters[1 - currentIndex]);
        fire(fighters[currentIndex], shot);
        setState(State.PROJECTILE_FLYING, 0f);
    }

    /**
     * Busca (por simulación, con la misma fórmula del proyectil real) un ángulo y una fuerza que pasen por el
     * pecho del rival. Entre los tiros buenos elige uno al azar (así no repite siempre el mismo) y le suma un
     * error que baja cada vez que falla: la CPU "aprende" como en Bowmasters.
     */
    private GestureData computeCpuShot(Fighter shooter, Fighter target) {
        ProjectileDef pd = shooter.getDef().projectile;
        float gravity = GameConfig.GRAVITY * pd.gravityScale;
        int facing = shooter.getFacing();
        shooter.getLaunchOrigin(tmpOrigin);
        target.getBounds(tmpBounds);
        float tx = tmpBounds.x + tmpBounds.width / 2f;
        float ty = tmpBounds.y + tmpBounds.height * 0.62f;
        // La CPU ve el viento, pero lo estima con error (así en mundos ventosos también falla).
        cpuWind = wind * pd.windSusceptibility() * (1f + MathUtils.random(-CPU_WIND_ERROR, CPU_WIND_ERROR));

        // 1) mejor distancia posible
        float best = Float.MAX_VALUE;
        for (float force = 0.45f; force <= 1.0001f; force += 0.025f) {
            for (float deg = 8f; deg <= 80f; deg += 1f) {
                best = Math.min(best, closestApproach(pd, gravity, facing, force, deg, tx, ty));
            }
        }
        // 2) elegir al azar entre los casi tan buenos como el mejor (muestreo por reserva)
        float chosenForce = 1f;
        float chosenDeg = 45f;
        int seen = 0;
        for (float force = 0.45f; force <= 1.0001f; force += 0.025f) {
            for (float deg = 8f; deg <= 80f; deg += 1f) {
                if (closestApproach(pd, gravity, facing, force, deg, tx, ty) <= best + 0.2f) {
                    seen++;
                    if (MathUtils.random(seen - 1) == 0) {
                        chosenForce = force;
                        chosenDeg = deg;
                    }
                }
            }
        }
        // 3) error humano
        chosenDeg += MathUtils.random(-1f, 1f) * CPU_ANGLE_ERROR_DEG * aiErrorScale;
        chosenForce *= 1f + MathUtils.random(-1f, 1f) * CPU_FORCE_ERROR * aiErrorScale;

        float rad = chosenDeg * MathUtils.degreesToRadians;
        return GestureData.ofLaunch(facing * MathUtils.cos(rad), MathUtils.sin(rad), chosenForce);
    }

    /** Distancia mínima entre la trayectoria de un tiro de prueba y el punto (tx, ty). */
    private float closestApproach(ProjectileDef pd, float gravity, int facing, float force, float deg,
                                  float tx, float ty) {
        float speed = force * GameConfig.MAX_LAUNCH_SPEED * pd.speedMultiplier;
        float rad = deg * MathUtils.degreesToRadians;
        tmpVelocity.set(facing * MathUtils.cos(rad) * speed, MathUtils.sin(rad) * speed);
        float minSq = Float.MAX_VALUE;
        for (float t = 0.05f; t < 6f; t += 0.025f) {
            Projectile.positionAt(tmpPoint, tmpOrigin, tmpVelocity, t, cpuWind, gravity);
            if (tmpPoint.y < GameConfig.GROUND_Y && t > 0.1f) break;
            if (worldState.blocks(tmpPoint.x, tmpPoint.y)) break; // chocó con una roca
            float dx = tmpPoint.x - tx;
            float dy = tmpPoint.y - ty;
            minSq = Math.min(minSq, dx * dx + dy * dy);
        }
        return (float) Math.sqrt(minSq);
    }

    /** Lanza los proyectiles que defina el personaje (1 normalmente; en abanico si count > 1). */
    private void fire(Fighter shooter, GestureData g) {
        ProjectileDef pd = shooter.getDef().projectile;
        float speed = g.force * GameConfig.MAX_LAUNCH_SPEED * pd.speedMultiplier;
        shooter.getLaunchOrigin(tmpOrigin);
        turnHit = false;
        turnDamage = 0;
        turnHits = 0;
        shotsFired++;

        for (int i = 0; i < pd.count; i++) {
            // reparte los proyectiles simétricamente alrededor de la dirección apuntada
            float offset = (i - (pd.count - 1) / 2f) * pd.spreadDegrees * MathUtils.degreesToRadians;
            float cos = MathUtils.cos(offset);
            float sin = MathUtils.sin(offset);
            nextProjectile().launch(pd, shooter.getProjectileRegion(), tmpOrigin,
                    g.dirX * cos - g.dirY * sin,
                    g.dirX * sin + g.dirY * cos,
                    speed, wind, worldState.gust(), worldState.gustOmega(), worldState.gustPhase());
        }
        shooter.playThrow();
        ctx.sfx.playVaried(Sfx.Id.THROW, 0.8f);
    }

    private void updateProjectiles(float dt) {
        Fighter target = fighters[1 - currentIndex];
        target.getBounds(tmpBounds);
        boolean anyActive = false;
        float[] trail = fighters[currentIndex].getDef().projectile.trail;

        for (Projectile p : projectiles) {
            if (!p.isActive()) continue;
            p.update(dt);

            // 1) Rocas y rival: gana lo que se toque primero a lo largo del tramo recorrido en este frame.
            float obstacleT = 2f;
            int obstacleHit = -1;
            for (int i = 0; i < worldState.obstacleCount(); i++) {
                if (!worldState.isAlive(i)) continue;
                if (p.hits(worldState.rect(i)) && p.getHitFraction() < obstacleT) {
                    obstacleT = p.getHitFraction();
                    obstacleHit = i;
                    p.getImpactPoint(obstaclePoint);
                }
            }
            boolean hitTarget = p.hits(tmpBounds); // el último hits() debe ser el del rival (onProjectileHit usa su punto)
            if (obstacleHit >= 0 && (!hitTarget || obstacleT <= p.getHitFraction())) {
                if (onObstacleHit(p, obstacleHit)) return; // una explosión pudo terminar el combate
                continue;
            }

            // 2) Impacto contra el rival (antes que el suelo: la hitbox nace en el suelo).
            if (hitTarget) {
                boolean killed = onProjectileHit(p, target);
                if (killed) return; // el combate terminó
                continue;
            }

            // 3) Suelo o fuera de la pantalla: este proyectil se detiene.
            Vector2 pos = p.getPosition();
            boolean hitGround = pos.y <= GameConfig.GROUND_Y;
            boolean outOfBounds = pos.x < -OUT_OF_BOUNDS_MARGIN
                    || pos.x > LEVEL_W + OUT_OF_BOUNDS_MARGIN;
            if (outOfBounds) {
                p.deactivate();
                continue;
            }
            if (hitGround) {
                float gx = pos.x;
                p.stickAt(gx, GameConfig.GROUND_Y, 0.06f);
                ctx.sfx.playVaried(Sfx.Id.GROUND, 0.6f);
                particles.burst(gx, GameConfig.GROUND_Y, 9, 0f, 1f, 110f, 1f, 3.2f, 0.55f, 0.06f,
                        0.48f, 0.37f, 0.22f, -9f);
                if (onLanding(gx, GameConfig.GROUND_Y, true)) return;
                continue;
            }

            // Estela detrás del proyectil en vuelo (con el color de su proyectil).
            particles.emit(pos.x, pos.y, 0f, 0f, 0.28f, 0.045f, trail[0], trail[1], trail[2], 0f);
            anyActive = true;
        }

        // El turno pasa cuando ya no queda ningún proyectil en vuelo.
        if (!anyActive) {
            if (isCpuTurn()) {
                // la CPU afina la puntería cuando falla y se relaja un poco cuando acierta
                aiErrorScale = turnHit ? Math.min(cpuStartScale, aiErrorScale * 1.35f)
                                       : Math.max(cpuMinScale, aiErrorScale * 0.7f);
            }
            setState(State.TURN_PAUSE, TURN_PAUSE_SECONDS);
        }
    }

    /** Límite por turno: devuelve cuánto de {@code damage} se puede aplicar todavía y lo suma al total del turno. */
    private int capTurnDamage(Fighter target, int damage) {
        int allowed = Math.max(0, DamageCalculator.turnCap(target.getMaxHp()) - turnDamage);
        int applied = Math.min(damage, allowed);
        turnDamage += applied;
        return applied;
    }

    /** Un proyectil golpea una roca: se clava, la daña (según su masa) y puede romperla. true si el combate terminó. */
    private boolean onObstacleHit(Projectile p, int index) {
        float ix = obstaclePoint.x;
        float iy = obstaclePoint.y;
        boolean destroyed = worldState.damageObstacle(index, p.getMass());
        particles.impact(ix, iy, 0f, 1f, p.getMass(), world.rock[0], world.rock[1], world.rock[2]);
        spawnFlash(ix, iy, 1.4f);
        if (destroyed) {
            p.clear(); // la roca ya no está: el proyectil no se queda flotando
            crumble(index);
        } else {
            p.stickAt(ix, iy, 0.06f);
            ctx.sfx.playVaried(Sfx.Id.WALL, 0.7f);
        }
        return onLanding(ix, iy, false);
    }

    /** Efecto de una roca que se rompe: nube de escombros, ruido y sacudida. */
    private void crumble(int index) {
        Rectangle r = worldState.rect(index);
        float cx = r.x + r.width / 2f;
        for (int k = 0; k < 4; k++) {
            particles.burst(cx, r.y + r.height * (0.15f + 0.25f * k), 10, 0f, 1f, 300f, 1.5f, 5f, 0.9f, 0.09f,
                    world.rock[0], world.rock[1], world.rock[2], -12f);
        }
        particles.burst(cx, r.y + 0.2f, 16, 0f, 1f, 200f, 0.5f, 2f, 1.1f, 0.12f, 0.7f, 0.65f, 0.6f, 0f);
        ctx.sfx.play(Sfx.Id.CRUMBLE, 0.9f, 1f);
        addTrauma(0.35f);
        floaters.spawn("¡Derrumbe!", cx, r.y + r.height + 0.4f, 0.5f, Palette.TEXT, 1.0f);
    }

    /** Aplica el impacto: daño por zona / distancia / potencia, habilidad y K.O. Devuelve true si el rival murió. */
    private boolean onProjectileHit(Projectile p, Fighter target) {
        p.getImpactPoint(tmpPoint);
        float ix = tmpPoint.x;
        float iy = tmpPoint.y;
        p.getVelocity(tmpVelocity);
        float impactSpeed = tmpVelocity.len();
        tmpVelocity.nor();
        float dirX = tmpVelocity.x;
        float dirY = tmpVelocity.y;

        Fighter shooter = fighters[currentIndex];
        ProjectileDef pd = shooter.getDef().projectile;
        AbilityDef ability = shooter.getDef().ability;

        HitZone zone = target.zoneAt(iy);
        boolean head = zone == HitZone.HEAD;
        float headBonus = ability.type == AbilityType.PRECISION ? ability.headBonus : 0f;
        float combo = ability.type == AbilityType.BURST
                ? DamageCalculator.comboMultiplier(ability.comboBonus, turnHits) : 1f;
        int damage = DamageCalculator.directHit(p.getDamage(), zone, headBonus, combo, p.getTravelled(), impactSpeed,
                pd.speedMultiplier, p.getMass(), target.getMaxHp());
        damage = capTurnDamage(target, damage);

        if (damage > 0) target.takeDamage(damage);
        turnHit = true;
        turnHits++;
        p.stickAt(ix, iy, 0.14f); // se queda clavada en el cuerpo

        // Efectos del impacto: los proyectiles pesados sacuden y congelan más la imagen.
        float heft = MathUtils.clamp(p.getMass(), 0.5f, 2.2f);
        // Receta de impacto: destello, chispas, esquirlas (sangre apagada #70262A), onda de choque y polvo.
        particles.impact(ix, iy, dirX, dirY, heft, 0.44f, 0.15f, 0.165f);
        particles.burst(ix, iy, head ? 10 : 5, dirX, dirY, 80f, 1.5f, head ? 7f : 5f, 0.7f, 0.07f,
                0.44f, 0.15f, 0.165f, -12f);
        spawnFlash(ix, iy, head ? 2.6f : 2.0f);
        // Números con peso: el tamaño crece con el daño relativo; crítico dorado x1.3; fallo gris y sin pop.
        float dmgSize = 0.45f + 0.9f * damage / (float) Math.max(1, target.getMaxHp());
        floaters.spawn(damage > 0 ? "-" + damage : "0", ix, iy + 0.5f, head ? dmgSize * 1.3f : dmgSize,
                damage <= 0 ? MISS_COLOR : (head ? Palette.CRIT : (zone == HitZone.LEGS ? LEG_COLOR : DAMAGE_COLOR)),
                1.0f, damage > 0);
        if (head) {
            floaters.spawn(HEADSHOT_TEXT, target.getX(), target.getFeetY() + target.getHeight() + 1.3f,
                    0.7f, Palette.GOLD, 1.2f);
        }
        if (combo > 1.01f) {
            floaters.spawn("Combo x" + (Math.round(combo * 100f) / 100f), target.getX(), iy - 0.3f, 0.4f, Palette.GOLD, 0.9f);
        }
        ctx.sfx.playVaried(head ? Sfx.Id.HEADSHOT : Sfx.Id.HIT, head ? 1f : 0.85f);
        addTrauma(head ? 0.55f : 0.25f);
        if (head) headFlash = 0.12f;
        hitStop = Math.max(hitStop, (head ? 0.10f : 0.05f) * (0.8f + 0.2f * heft));

        if (target.isDead()) {
            knockOut(target, head, currentIndex);
            return true;
        }

        // Habilidad al impactar: veneno / explosión.
        switch (ability.type) {
            case POISON:
                target.addPoison(ability.damage, ability.turns);
                ctx.sfx.playVaried(Sfx.Id.POISON, 0.7f);
                floaters.spawn("¡Envenenado!", target.getX(), target.getFeetY() + target.getHeight() + 0.7f, 0.5f,
                        POISON_COLOR, 1.1f);
                particles.burst(ix, iy, 14, 0f, 1f, 200f, 0.5f, 2.5f, 0.8f, 0.06f, 0.4f, 0.9f, 0.3f, 0f);
                break;
            case EXPLOSIVE:
                if (explode(ix, iy, ability)) return true;
                break;
            default:
                break;
        }
        if (head) slowTimer = Math.max(slowTimer, GameConfig.SLOWMO_HEADSHOT_SECONDS);
        return false;
    }

    /**
     * Habilidad de un proyectil que cae al suelo o contra una roca (no contra el rival: eso lo resuelve
     * {@link #onProjectileHit}). true si mató al rival.
     */
    private boolean onLanding(float x, float y, boolean onGround) {
        AbilityDef ability = fighters[currentIndex].getDef().ability;
        Fighter target = fighters[1 - currentIndex];
        switch (ability.type) {
            case EXPLOSIVE:
                return explode(x, y, ability);
            case QUAKE:
                if (onGround) return quake(x, target, ability);
                return false;
            case POISON:
                if (target.distanceTo(x, y) <= ability.radius) {
                    target.addPoison(ability.damage, Math.max(1, ability.turns - 1)); // el frasco se rompe cerca: menos turnos
                    ctx.sfx.playVaried(Sfx.Id.POISON, 0.7f);
                    floaters.spawn("¡Gas venenoso!", target.getX(), target.getFeetY() + target.getHeight() + 0.7f, 0.5f,
                            POISON_COLOR, 1.1f);
                }
                particles.burst(x, y, 16, 0f, 1f, 200f, 0.4f, 2f, 1.0f, 0.08f, 0.4f, 0.9f, 0.3f, 0f);
                return false;
            default:
                return false;
        }
    }

    /** Explosión: daño en área al rival (cae con la distancia) y daño a las rocas cercanas. true si lo mató. */
    private boolean explode(float x, float y, AbilityDef ability) {
        Fighter target = fighters[1 - currentIndex];
        particles.burst(x, y, 26, 0f, 1f, 360f, 2f, 8f, 0.7f, 0.10f, 1f, 0.55f, 0.1f, -6f);
        particles.burst(x, y, 12, 0f, 1f, 360f, 1f, 4f, 0.5f, 0.16f, 1f, 0.9f, 0.4f, 0f);
        ctx.sfx.playVaried(Sfx.Id.EXPLOSION, 0.9f);
        particles.shockwave(x, y, Math.min(2.4f, 0.8f + ability.radius * 0.5f));
        spawnFlash(x, y, 3.2f);
        addTrauma(0.45f);
        for (int i = 0; i < worldState.obstacleCount(); i++) {
            if (worldState.isAlive(i) && worldState.distanceToObstacle(i, x, y) <= ability.radius) {
                if (worldState.damageObstacle(i, EXPLOSION_OBSTACLE_POWER)) crumble(i);
            }
        }
        int damage = capTurnDamage(target, DamageCalculator.areaDamage(ability.damage, target.distanceTo(x, y), ability.radius));
        if (damage <= 0) return false;
        target.takeDamage(damage);
        floaters.spawn("-" + damage, target.getX(), target.getFeetY() + target.getHeight() * 0.8f, 0.5f, FIRE_COLOR, 1.0f);
        if (target.isDead()) {
            knockOut(target, false, currentIndex);
            return true;
        }
        return false;
    }

    /** Temblor: una piedra pesada que cae cerca del rival le hace daño con la sacudida del suelo. true si lo mató. */
    private boolean quake(float x, Fighter target, AbilityDef ability) {
        float dist = target.distanceTo(x, GameConfig.GROUND_Y);
        addTrauma(0.40f);
        particles.shockwave(x, GameConfig.GROUND_Y, 1.4f);
        float tx = target.getX();
        particles.burst(tx, GameConfig.GROUND_Y, 14, 0f, 1f, 160f, 1f, 4f, 0.6f, 0.07f, 0.5f, 0.4f, 0.25f, -9f);
        int damage = capTurnDamage(target, DamageCalculator.areaDamage(ability.damage, dist, ability.radius));
        if (damage <= 0) return false;
        target.takeDamage(damage);
        floaters.spawn("¡TEMBLOR! -" + damage, tx, target.getFeetY() + target.getHeight() * 0.7f, 0.5f, Palette.GOLD, 1.1f);
        if (target.isDead()) {
            knockOut(target, false, currentIndex);
            return true;
        }
        return false;
    }

    /** Botones de fin de combate del torneo: seguir, reintentar o empezar otro; y salir al menú. */
    private void prepareTournamentButtons() {
        if (tournament.isChampion()) rematchButton.label = "Nuevo torneo";
        else if (tournament.isEliminated()) rematchButton.label = "Reintentar torneo";
        else rematchButton.label = "Siguiente ronda";
        changeButton.label = "Menú";
        rematchButton.bounds.set(3.2f, 4.4f, 4.5f, 0.9f);
        changeButton.bounds.set(8.1f, 4.4f, 3.2f, 0.9f);
    }

    private void onRematchClicked() {
        if (tournament == null) {
            startMatch();
        } else if (tournament.isChampion()) {
            ctx.flow.showCharacterSelect();                         // nuevo torneo: se elige personaje otra vez
        } else if (tournament.isEliminated()) {
            ctx.flow.startTournamentMatch(tournament.restart());
        } else {
            ctx.flow.startTournamentMatch(tournament);              // ya apunta al siguiente rival
        }
    }

    private void onChangeClicked() {
        if (tournament == null) ctx.flow.showCharacterSelect(); else ctx.flow.showMenu();
    }

    private void knockOut(Fighter target, boolean head, int winner) {
        // Las flechas clavadas en el cuerpo no deben quedarse flotando cuando el cuerpo sale volando.
        target.getBounds(tmpBounds);
        tmpBounds.x -= 0.4f;
        tmpBounds.y -= 0.4f;
        tmpBounds.width += 0.8f;
        tmpBounds.height += 0.8f;
        for (Projectile p : projectiles) {
            if (p.isStuck() && tmpBounds.contains(p.getPosition())) p.clear();
        }
        deactivateFlyingProjectiles();

        target.knockOut(head ? 1f : 0.55f);
        winnerIndex = winner;
        fighters[winner].win(); // animación de victoria
        wins[winnerIndex]++;
        refreshScoreText();
        if (tournament != null) {
            tournament.recordResult(winner == 0);   // el jugador es siempre el lado 0
            prepareTournamentButtons();
        }

        slowTimer = GameConfig.SLOWMO_KO_SECONDS;
        ctx.sfx.play(Sfx.Id.KO, 1f, 1f);
        addTrauma(0.9f);
        particles.shockwave(target.getBodyX(), target.getBodyY(), 1.6f);
        spawnFlash(target.getBodyX(), target.getBodyY(), 3.4f);
        particles.burst(target.getBodyX(), target.getBodyY(), 40, 0f, 1f, 360f, 2f, 8f, 0.9f, 0.08f,
                0.78f, 0.05f, 0.05f, -12f);
        floaters.spawn(KO_TEXT, target.getBodyX(), target.getBodyY() + 1.6f, 1.0f, KO_COLOR, 1.8f);
        setState(State.GAME_OVER, RESTART_LOCK_SECONDS);
    }

    // ---------------- Dibujo ----------------

    private void draw() {
        ShapeRenderer shapes = ctx.shapes;
        SpriteBatch batch = ctx.batch;
        OrthographicCamera cam = (OrthographicCamera) viewport.getCamera();

        ScreenUtils.clear(world.skyHigh[0], world.skyHigh[1], world.skyHigh[2], 1f);
        viewport.apply();

        // ===== Pasada 1: el mundo (con sacudida por trauma y zoom de cámara) =====
        float sh = trauma * trauma, tt = time * 40f;
        float nX = MathUtils.sin(tt) * 0.6f + MathUtils.sin(tt * 2.3f + 1.7f) * 0.4f;
        float nY = MathUtils.sin(tt * 1.7f + 4f) * 0.6f + MathUtils.sin(tt * 3.1f) * 0.4f;
        cam.up.set(0f, 1f, 0f);
        cam.direction.set(0f, 0f, -1f);
        cam.position.set(camX + 0.45f * sh * nX, camY + 0.35f * sh * nY, 0f);
        cam.zoom = camZoom * (1f - 0.04f * sh);        // empujón de zoom con los golpes fuertes
        cam.rotate(2.5f * sh * nX, 0f, 0f, 1f);         // inclinación leve
        cam.update();
        shapes.setProjectionMatrix(cam.combined);
        batch.setProjectionMatrix(cam.combined);
        float viewW = W * cam.zoom + 1.5f;              // un margen por si la cámara se inclina

        // cielo -> capas lejanas (parallax + niebla A) -> colinas y árboles del mundo -> niebla B -> suelo
        beginShapes(shapes);
        background.drawSky(shapes);
        shapes.end();

        batch.begin();
        parallax.drawBack(batch, camX, viewW);
        batch.end();

        beginShapes(shapes);
        background.drawLand(shapes);
        shapes.end();

        batch.begin();
        parallax.drawMid(batch, camX, viewW);
        batch.end();

        beginShapes(shapes);
        background.drawGround(shapes);
        background.drawObstacles(shapes);
        for (Fighter f : fighters) f.drawShadow(shapes);
        shapes.end();

        batch.begin();
        fighters[1].draw(batch);
        fighters[0].draw(batch);
        for (Projectile p : projectiles) p.draw(batch);
        drawLights(batch);
        parallax.drawFront(batch, camX, viewW);          // niebla a ras de suelo, por delante de todo
        batch.end();

        beginShapes(shapes);
        particles.draw(shapes);
        particles.drawShocks(shapes);
        background.drawWeather(shapes);
        for (Fighter f : fighters) f.drawHealthBar(shapes);
        if (state == State.AIMING) {
            fighters[currentIndex].drawTurnMarker(shapes, currentIndex == 0 ? Palette.PLAYER_1 : Palette.PLAYER_2);
        }
        if (showPreview) drawAimPreview(shapes);
        shapes.end();

        batch.begin();
        floaters.draw(ctx.text, batch);
        batch.end();

        // ===== Pasada 2: la interfaz (fija, sin zoom ni sacudida) =====
        cam.up.set(0f, 1f, 0f);
        cam.direction.set(0f, 0f, -1f);
        cam.position.set(W / 2f, H / 2f, 0f);
        cam.zoom = 1f;
        cam.update(); // también deja la cámara lista para convertir los toques en los botones
        shapes.setProjectionMatrix(cam.combined);
        batch.setProjectionMatrix(cam.combined);

        // viñeta (más fuerte cuando alguien está a punto de caer) y destello del cabezazo
        float low = 0f;
        for (Fighter f : fighters) {
            float r = f.getHealthRatio();
            if (r > 0f && r < 0.30f) low = Math.max(low, 1f - r / 0.30f);
        }
        batch.begin();
        batch.setColor(1f, 1f, 1f, Math.min(1f, 0.75f + 0.25f * low * (0.6f + 0.4f * MathUtils.sin(time * 6f))));
        batch.draw(vineta, 0f, 0f, W, H);
        batch.setColor(Color.WHITE);
        if (headFlash > 0f) {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 1f, 1f, headFlash);
            batch.draw(glow, 0f, 0f, W, H);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            batch.setColor(Color.WHITE);
            headFlash = 0f;                                          // dura un solo frame
        }
        menuButton.drawStone(batch, ctx.skin, time);
        rematchButton.drawStone(batch, ctx.skin, time);
        changeButton.drawStone(batch, ctx.skin, time);
        batch.end();

        beginShapes(shapes);
        if (world.hasWind() && state != State.GAME_OVER) drawWindsock(shapes, W / 2f - 1.9f, H - 1.2f, wind, world.windMax, time);
        drawHudBars(shapes);
        shapes.end();

        batch.begin();
        drawHudFrames(batch);
        drawHud(batch);
        drawHudBarLabels(batch);
        menuButton.drawFancyLabel(ctx.text, batch);
        rematchButton.drawFancyLabel(ctx.text, batch);
        changeButton.drawFancyLabel(ctx.text, batch);
        batch.end();
    }

    /** Luces aditivas (entre batch.begin() y end()): brillo bajo cada proyectil, destellos de impacto y resplandor de lava. */
    private void drawLights(SpriteBatch batch) {
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float[] trail = fighters[currentIndex].getDef().projectile.trail;
        for (Projectile p : projectiles) {
            if (!p.isActive()) continue;
            Vector2 pos = p.getPosition();
            batch.setColor(trail[0], trail[1], trail[2], 0.7f);
            batch.draw(glow, pos.x - 0.9f, pos.y - 0.9f, 1.8f, 1.8f);
        }
        for (int i = 0; i < FLASHES; i++) {
            if (flashLife[i] <= 0f) continue;
            float k = flashLife[i] / FLASH_SECONDS;
            float size = flashSize[i] * (1.3f - 0.3f * k);
            batch.setColor(1f, 0.85f, 0.55f, k);
            batch.draw(glow, flashX[i] - size / 2f, flashY[i] - size / 2f, size, size);
        }
        if (world.lava) { // resplandor a ras de suelo, siempre visible, que late
            float pulse = 0.5f + 0.5f * MathUtils.sin(time * 1.3f);
            batch.setColor(1f, 0.42f, 0.12f, 0.35f + 0.15f * pulse);
            batch.draw(glow, camX - W / 2f - 1f, GameConfig.GROUND_Y - 0.9f, W + 2f, 1.8f);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    /** SpriteBatch.end() desactiva el blending; las formas con transparencia (sombras, partículas) lo necesitan. */
    private static void beginShapes(ShapeRenderer shapes) {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
    }

    private void drawHud(SpriteBatch batch) {
        float center = W / 2f;
        if (state == State.GAME_OVER) {
            ctx.text.drawCenteredShadow(batch, winText[winnerIndex], center, H - 0.25f, 0.6f, Palette.GOLD);
        } else {
            ctx.text.drawCenteredShadow(batch, turnText[currentIndex], center, H - 0.25f, 0.5f,
                    currentIndex == 0 ? Palette.PLAYER_1 : Palette.PLAYER_2);
        }
        ctx.text.drawCenteredShadow(batch, scoreText, center, H - 0.95f, 0.4f, Palette.TEXT);
        if (world.hasWind() && state != State.GAME_OVER) {
            ctx.text.drawCenteredShadow(batch, windText, center + 0.7f, H - 1.55f, 0.4f, Palette.TEXT);
        }
        ctx.text.draw(batch, world.name, W - 0.3f - ctx.text.width(world.name, 0.36f), H - 0.3f, 0.36f, Palette.TEXT_DIM);
        String weatherLabel = worldState.weatherLabel();
        if (!weatherLabel.isEmpty()) {
            ctx.text.draw(batch, weatherLabel, W - 0.3f - ctx.text.width(weatherLabel, 0.3f), H - 0.75f, 0.3f, Palette.GOLD);
        }

        // Estado de la cámara (solo en Android con el control normal): dice por qué no responde.
        if (GestureStatus.get() != GestureStatus.OFF && !ctx.controls.isTiltMode()) {
            ctx.text.draw(batch, GestureStatus.text(), 0.3f, 0.55f, 0.3f, Palette.TEXT_DIM);
        }

        // Pista para quien juega por primera vez (desaparece al primer lanzamiento).
        if (shotsFired == 0 && state == State.AIMING && !isCpuTurn()) {
            ctx.text.drawCenteredShadow(batch, ctx.controls.isTiltMode() ? HINT_TILT : HINT_TEXT,
                    center, 1.05f, 0.4f, Palette.TEXT);
        }
    }

    // ---- Barras de vida: píldora con retrato (interfaz fija: el rival casi nunca está en pantalla) ----
    private static final float BAR_W = 3.0f, BAR_H = 0.30f, PORTRAIT_R = 0.5f, PORTRAIT_SHIFT = 0.75f;
    private static final float BAR_Y = H - 2.0f;
    private final Color fillColor = new Color();

    /** El retrato queda en el borde exterior de la pantalla y solapa la barra: J1 a la izquierda, J2 a la derecha. */
    private float barX(int i) { return i == 0 ? 0.3f + PORTRAIT_SHIFT : W - 0.3f - PORTRAIT_SHIFT - BAR_W; }

    private float portraitX(int i) { return i == 0 ? 0.3f + PORTRAIT_R : W - 0.3f - PORTRAIT_R; }

    /** Verde apagado -> ámbar -> rojo sangre; por debajo del 30 % pulsa hacia un rojo vivo. */
    private void barColor(float ratio, float pulse, Color out) {
        if (ratio > 0.60f) out.set(0.32f, 0.48f, 0.27f, 1f);
        else if (ratio > 0.30f) out.set(0.72f, 0.52f, 0.20f, 1f).lerp(0.32f, 0.48f, 0.27f, 1f, (ratio - 0.30f) / 0.30f);
        else out.set(0.44f, 0.15f, 0.165f, 1f).lerp(0.62f, 0.16f, 0.17f, 1f, ratio / 0.30f);
        if (ratio < 0.30f) out.lerp(1f, 0.15f, 0.12f, 1f, pulse * 0.6f);
    }

    private void drawHudBars(ShapeRenderer shapes) {
        for (int i = 0; i < 2; i++) {
            Fighter f = fighters[i];
            float x = barX(i);
            float ratio = f.getHealthRatio();
            float pulse = ratio < 0.30f ? 0.5f + 0.5f * MathUtils.sin(time * 9f) : 0f;
            shapes.setColor(0.07f, 0.06f, 0.06f, 0.95f);
            shapes.rect(x, BAR_Y, BAR_W, BAR_H);                                    // fondo oscuro
            float trailRatio = f.getTrailRatio();
            if (trailRatio > ratio) {                                                // estela clara: lo que se acaba de perder
                shapes.setColor(0.93f, 0.86f, 0.72f, 1f);
                shapes.rect(x, BAR_Y, BAR_W * trailRatio, BAR_H);
            }
            if (ratio > 0f) {
                barColor(ratio, pulse, fillColor);
                shapes.setColor(fillColor);
                shapes.rect(x, BAR_Y, BAR_W * ratio, BAR_H);
                shapes.setColor(1f, 1f, 1f, 0.12f);
                shapes.rect(x, BAR_Y + BAR_H * 0.55f, BAR_W * ratio, BAR_H * 0.3f); // brillo
            }
            if (i == currentIndex && state != State.GAME_OVER) {                     // marca de quién tiene el turno
                Color c = i == 0 ? Palette.PLAYER_1 : Palette.PLAYER_2;
                shapes.setColor(c);
                float dir = i == 0 ? 1f : -1f;
                float edge = i == 0 ? x + BAR_W : x;
                shapes.triangle(edge + dir * 0.15f, BAR_Y + BAR_H / 2f, edge + dir * 0.40f, BAR_Y + BAR_H + 0.08f,
                        edge + dir * 0.40f, BAR_Y - 0.08f);
            }
        }
        // Flecha en el borde de la pantalla hacia donde está el rival (solo si no se le ve y es momento de apuntar).
        if (state == State.AIMING) {
            Fighter rival = fighters[1 - currentIndex];
            float dx = rival.getX() - camX;
            if (Math.abs(dx) > W / 2f + 0.5f) {
                float dir = Math.signum(dx);
                float ex = dir > 0 ? W - 0.25f : 0.25f;
                shapes.setColor(Palette.GOLD);
                shapes.triangle(ex, H / 2f, ex - dir * 0.35f, H / 2f + 0.22f, ex - dir * 0.35f, H / 2f - 0.22f);
            }
        }
    }

    /** Marco dorado de la barra, halo rojo si queda poca vida y retrato circular. Entre batch.begin() y end(). */
    private void drawHudFrames(SpriteBatch batch) {
        for (int i = 0; i < 2; i++) {
            float x = barX(i);
            float ratio = fighters[i].getHealthRatio();
            if (ratio > 0f && ratio < 0.30f) {          // halo rojo aditivo detrás del marco
                float pulse = 0.5f + 0.5f * MathUtils.sin(time * 9f);
                batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
                batch.setColor(1f, 0.12f, 0.08f, 0.35f + 0.35f * pulse);
                batch.draw(glow, x - 0.5f, BAR_Y - 0.5f, BAR_W + 1.0f, BAR_H + 1.0f);
                batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            }
            batch.setColor(Color.WHITE);
            ctx.skin.frame.draw(batch, x - 0.05f, BAR_Y - 0.05f, BAR_W + 0.10f, BAR_H + 0.10f);
            if (portrait[i] != null) {
                float cx = portraitX(i), cy = BAR_Y + BAR_H / 2f;
                batch.draw(portrait[i], cx - PORTRAIT_R, cy - PORTRAIT_R, PORTRAIT_R * 2f, PORTRAIT_R * 2f);
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void drawShadowText(SpriteBatch batch, String text, float x, float topY, float size, Color color) {
        ctx.text.draw(batch, text, x + size * 0.06f, topY - size * 0.06f, size, Palette.SHADOW);
        ctx.text.draw(batch, text, x, topY, size, color);
    }

    private void drawHudBarLabels(SpriteBatch batch) {
        for (int i = 0; i < 2; i++) {
            int hp = fighters[i].getHp();
            if (hp != hpShown[i]) {
                hpShown[i] = hp;
                hpText[i] = hp + " / " + fighters[i].getMaxHp();
            }
            float x = barX(i);
            Color c = i == 0 ? Palette.PLAYER_1 : Palette.PLAYER_2;
            drawShadowText(batch, hudName[i], x, BAR_Y + BAR_H + 0.55f, 0.32f, c);
            ctx.text.draw(batch, hpText[i], x + 0.08f, BAR_Y - 0.06f, 0.26f, Palette.TEXT);
        }
        if (state == State.AIMING) {
            Fighter rival = fighters[1 - currentIndex];
            float dx = rival.getX() - camX;
            if (Math.abs(dx) > W / 2f + 0.5f) {
                float tw = ctx.text.width(rivalText, 0.3f);
                float tx = dx > 0 ? W - 0.7f - tw : 0.7f;
                drawShadowText(batch, rivalText, tx, H / 2f + 0.18f, 0.3f, Palette.GOLD);
            }
        }
    }

    /**
     * Manga de viento: sin viento cuelga floja; con viento se estira y ondea. 5 tramos alternando rojo apagado y crema.
     * Interfaz (cámara fija), entre shapes.begin(Filled) y end().
     */
    private void drawWindsock(ShapeRenderer sr, float px, float py, float windNow, float windMax, float t) {
        float s = windMax <= 0f ? 0f : Math.min(1f, Math.abs(windNow) / windMax);
        float dir = windNow >= 0f ? 1f : -1f;
        sr.setColor(0.10f, 0.09f, 0.09f, 1f);
        sr.rectLine(px, py - 0.9f, px, py, 0.07f);                          // poste
        float x = px, y = py, droop = (1f - s) * 80f;                       // sin viento cuelga; con viento se estira
        for (int i = 0; i < 5; i++) {
            float flutter = MathUtils.sin(t * (6f + 8f * s) - i * 0.9f) * (4f + 14f * s) * (i / 4f + 0.3f);
            float ang = -droop + flutter, len = 0.26f;
            float dx = dir * MathUtils.cosDeg(ang), dy = MathUtils.sinDeg(ang);
            float nx = -dy, ny = dx, w0 = 0.20f - i * 0.022f, w1 = w0 - 0.022f;
            float ex = x + dx * len, ey = y + dy * len;
            if (i % 2 == 0) sr.setColor(0.44f, 0.15f, 0.16f, 1f); else sr.setColor(0.80f, 0.76f, 0.66f, 1f);
            sr.triangle(x + nx * w0 / 2, y + ny * w0 / 2, x - nx * w0 / 2, y - ny * w0 / 2, ex - nx * w1 / 2, ey - ny * w1 / 2);
            sr.triangle(x + nx * w0 / 2, y + ny * w0 / 2, ex - nx * w1 / 2, ey - ny * w1 / 2, ex + nx * w1 / 2, ey + ny * w1 / 2);
            x = ex; y = ey;
        }
    }

    /** Trayectoria prevista del proyectil central, con el mismo cálculo analítico del real. */
    private void drawAimPreview(ShapeRenderer shapes) {
        Fighter shooter = fighters[currentIndex];
        ProjectileDef pd = shooter.getDef().projectile;
        float gravity = GameConfig.GRAVITY * pd.gravityScale;

        shooter.getLaunchOrigin(tmpOrigin);
        tmpVelocity.set(aimDirX, aimDirY).scl(aimForce * GameConfig.MAX_LAUNCH_SPEED * pd.speedMultiplier);
        // La línea NO incluye el viento (salvo que GameConfig.PREVIEW_SHOWS_WIND lo active): hay que compensarlo.
        float previewWind = GameConfig.PREVIEW_SHOWS_WIND ? wind * pd.windSusceptibility() : 0f;
        for (float t = PREVIEW_STEP; t < PREVIEW_MAX_TIME; t += PREVIEW_STEP) {
            Projectile.positionAt(tmpPoint, tmpOrigin, tmpVelocity, t, previewWind, gravity);
            if (tmpPoint.y <= GameConfig.GROUND_Y) break;
            if (worldState.blocks(tmpPoint.x, tmpPoint.y)) break;
            float fade = 1f - t / PREVIEW_MAX_TIME;
            shapes.setColor(1f, 1f, 1f, 0.35f + 0.65f * fade);
            shapes.circle(tmpPoint.x, tmpPoint.y, 0.03f + 0.05f * fade, 8);
        }
    }
}
