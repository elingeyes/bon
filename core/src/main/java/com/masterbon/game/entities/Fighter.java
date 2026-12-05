package com.masterbon.game.entities;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.masterbon.game.Assets;
import com.masterbon.game.GameConfig;
import com.masterbon.game.characters.AnimState;
import com.masterbon.game.characters.AnimationDef;
import com.masterbon.game.characters.CharacterDef;

/**
 * Combatiente en pantalla. NO hay una subclase por personaje: todo lo que cambia entre personajes
 * (vida, peso, tamaño, animaciones, proyectil, habilidad) viene de su {@link CharacterDef}.
 *
 * <h3>Animación</h3>
 * Una máquina de estados ({@link AnimState}): IDLE, AIM, THROW, HURT, KO y WIN. Cada estado es un
 * {@code Animation<TextureRegion>} de libGDX construido con los fotogramas (en caché) de su tira de PNG y su
 * velocidad (FPS). Si el personaje define {@code interpolate}, entre un fotograma y el siguiente se hace un fundido,
 * así con pocos dibujos el movimiento se ve fluido. Un estado que el personaje no define cae a otro
 * (KO -> HURT -> IDLE, el resto -> IDLE) y se complementa con efectos procedurales (inclinación al apuntar,
 * golpe de lanzamiento, saltito de victoria), por eso todos los personajes se sienten vivos aunque solo tengan "quieto".
 *
 * <pre>
 *   IDLE ──apuntando──> AIM ──suelta──> IDLE ──lanzar──> THROW ──fin──> IDLE
 *   IDLE/AIM/THROW ──golpe──> HURT ──fin──> IDLE
 *   cualquiera ──muere──> KO (final)      el ganador ──> WIN (final, hasta la revancha)
 * </pre>
 *
 * Las texturas se piden a {@link Assets}; Fighter NO es su dueño y NO las libera.
 * Las imágenes originales deben mirar a la DERECHA (si el combatiente mira a la izquierda se voltea).
 *
 * Además: respiración, sacudida al recibir un golpe (menor cuanto más pesado), zonas de impacto, barra de vida con
 * "estela", veneno (daño al inicio de sus turnos) y una muerte tipo ragdoll (el cuerpo sale volando, rebota y queda tendido).
 */
public final class Fighter {
    private static final float BAR_WIDTH = 1.4f;
    private static final float BAR_HEIGHT = 0.16f;
    private static final float BAR_OFFSET = 0.25f;       // separación sobre la cabeza
    private static final float HIT_FLASH_SECONDS = 0.25f;
    private static final float POISON_FLASH_SECONDS = 0.5f;
    private static final float TRAIL_DRAIN_PER_SECOND = 0.6f;
    private static final float MAX_AIM_LEAN_DEGREES = 9f;     // inclinación hacia atrás al apuntar a tope
    private static final float THROW_KICK_DEGREES = 11f;      // golpe hacia delante al lanzar
    private static final int MAX_POISON_PIPS = 5;

    private final CharacterDef def;
    private final Animation<TextureRegion>[] animations;     // por AnimState; null si el personaje no la define
    private final TextureRegion projectileRegion;
    private final Vector2 position = new Vector2();          // centro de los pies
    private final int facing;                                // +1 mira a la derecha, -1 a la izquierda
    private final Color tint;
    private final Color drawColor = new Color();
    private final float width;                               // se deriva de la proporción de la imagen
    private final float height;
    private final float lightness;                           // 1 / peso (acotado): cuánto lo empujan los golpes

    private int hp;
    private AnimState pose = AnimState.IDLE;
    private float poseTime;
    private float flashTimer;
    private float poisonFlash;
    private float time;
    private float flinch;            // 1 al recibir un golpe, baja a 0 (empujoncito visual)
    private float trailRatio = 1f;   // vida "que se está yendo" (estela blanca de la barra)

    private boolean aimWanted;       // el jugador (o la CPU) está apuntando
    private float aimForce;          // 0..1
    private float aimLean;           // inclinación suavizada (0..1)
    private float throwKick;         // 1 al lanzar, baja a 0

    private int poisonDamage;
    private int poisonTurns;

    // ---- ragdoll (solo tras knockOut) ----
    private boolean ragdoll;
    private boolean settled;
    private float rx, ry, rRot, rvx, rvy, rAng, restRot; // (rx, ry) = CENTRO del cuerpo

    @SuppressWarnings("unchecked")
    public Fighter(CharacterDef def, Assets assets, float x, float groundY, int facing, Color tint) {
        this.def = def;
        this.position.set(x, groundY);
        this.facing = facing >= 0 ? 1 : -1;
        this.tint = new Color(tint);

        animations = (Animation<TextureRegion>[]) new Animation[AnimState.VALUES.length];
        for (AnimState state : AnimState.VALUES) {
            AnimationDef a = def.anim(state);
            if (a != null) animations[state.ordinal()] = buildAnimation(a, assets);
        }
        projectileRegion = assets.region(def.projectile.texturePath); // precarga: sin tirones al disparar

        TextureRegion first = animations[AnimState.IDLE.ordinal()].getKeyFrame(0f);
        this.height = def.spriteHeight;
        this.width = height * first.getRegionWidth() / (float) first.getRegionHeight();
        this.lightness = MathUtils.clamp(1f / def.weight, 0.35f, 2f);
        this.hp = def.maxHp;
    }

    /** Arma la animación con los fotogramas (en caché) de la tira horizontal del PNG. */
    private static Animation<TextureRegion> buildAnimation(AnimationDef a, Assets assets) {
        TextureRegion[] frames = new TextureRegion[a.frames];
        for (int i = 0; i < a.frames; i++) frames[i] = assets.frame(a, i);
        Animation<TextureRegion> animation = new Animation<TextureRegion>(a.frameDuration, frames);
        animation.setPlayMode(a.loop ? Animation.PlayMode.LOOP : Animation.PlayMode.NORMAL);
        return animation;
    }

    // ---------------- Lógica ----------------

    /** Avanza animaciones y efectos. Llamar una vez por frame. */
    public void update(float dt) {
        time += dt;
        poseTime += dt;
        if (flashTimer > 0f) flashTimer -= dt;
        if (poisonFlash > 0f) poisonFlash -= dt;
        if (flinch > 0f) flinch = Math.max(0f, flinch - dt * 4f);
        if (throwKick > 0f) throwKick = Math.max(0f, throwKick - dt * 5f);

        float ratio = getHealthRatio();
        if (trailRatio > ratio) trailRatio = Math.max(ratio, trailRatio - TRAIL_DRAIN_PER_SECOND * dt);
        else trailRatio = ratio;

        if (ragdoll) {
            updateRagdoll(dt);
            return;
        }

        // Inclinación al apuntar: sigue a la fuerza del tiro, suavizada.
        float leanTarget = aimWanted ? 0.35f + 0.65f * aimForce : 0f;
        aimLean += (leanTarget - aimLean) * Math.min(1f, dt * 12f);

        // Transiciones automáticas entre estados.
        switch (pose) {
            case IDLE:
                if (aimWanted) setPose(AnimState.AIM);
                break;
            case AIM:
                if (!aimWanted) setPose(AnimState.IDLE);
                break;
            case THROW:
            case HURT:
                if (poseTime >= duration(pose)) setPose(aimWanted ? AnimState.AIM : AnimState.IDLE);
                break;
            default:
                break; // WIN (bucle) y KO (final) no terminan solos
        }
    }

    /** Indica (cada frame) si este combatiente está apuntando y con qué fuerza (0..1). */
    public void setAiming(boolean aiming, float force) {
        aimWanted = aiming;
        aimForce = MathUtils.clamp(force, 0f, 1f);
    }

    /** Reproduce el lanzamiento: la animación THROW (si la hay) y un golpe procedural hacia delante. */
    public void playThrow() {
        throwKick = 1f;
        if (isDefined(AnimState.THROW)) requestPose(AnimState.THROW);
    }

    public void takeDamage(int amount) {
        if (amount <= 0) return;
        hp = Math.max(0, hp - amount);
        flashTimer = HIT_FLASH_SECONDS; // destello rojo para todos, tengan animación de daño o no
        flinch = 1f;
        if (isDefined(AnimState.HURT)) requestPose(AnimState.HURT);
    }

    /** Daño del veneno: sin empujón ni animación de golpe, con destello verde. */
    public void takePoisonDamage(int amount) {
        if (amount <= 0) return;
        hp = Math.max(0, hp - amount);
        poisonFlash = POISON_FLASH_SECONDS;
    }

    /**
     * Envenena: {@code damagePerTurn} al inicio de cada uno de sus próximos {@code turns} turnos.
     * No se acumula: si ya estaba envenenado se queda con el mayor daño y los mayores turnos.
     */
    public void addPoison(int damagePerTurn, int turns) {
        if (damagePerTurn <= 0 || turns <= 0 || isDead()) return;
        poisonDamage = Math.max(poisonDamage, damagePerTurn);
        poisonTurns = Math.max(poisonTurns, turns);
        poisonFlash = POISON_FLASH_SECONDS;
    }

    /**
     * Cobra un turno de veneno (llamar al inicio del turno de este combatiente).
     * Devuelve el daño aplicado (0 si no estaba envenenado).
     */
    public int tickPoison() {
        if (poisonTurns <= 0) return 0;
        int dealt = Math.min(poisonDamage, hp);
        takePoisonDamage(dealt);
        poisonTurns--;
        if (poisonTurns == 0) poisonDamage = 0;
        return dealt;
    }

    public boolean isPoisoned() { return poisonTurns > 0; }
    public int getPoisonTurns() { return poisonTurns; }
    public int getPoisonDamage() { return poisonDamage; }

    /** Pone al ganador en la animación de victoria (en bucle hasta la revancha). */
    public void win() {
        if (ragdoll || isDead()) return;
        aimWanted = false;
        setPose(AnimState.WIN);
    }

    public boolean isDead() { return hp <= 0; }

    public void reset() {
        hp = def.maxHp;
        flashTimer = 0f;
        poisonFlash = 0f;
        flinch = 0f;
        throwKick = 0f;
        aimLean = 0f;
        aimWanted = false;
        trailRatio = 1f;
        poisonDamage = 0;
        poisonTurns = 0;
        ragdoll = false;
        settled = false;
        setPose(AnimState.IDLE);
    }

    /**
     * Muerte tipo ragdoll: el cuerpo sale despedido hacia atrás (lejos del rival), gira, rebota y queda tendido.
     * Los personajes pesados salen despedidos menos lejos. Reproduce la animación KO (o HURT si no hay).
     * @param power 0..1 (qué tan fuerte fue el golpe final; un headshot empuja más)
     */
    public void knockOut(float power) {
        ragdoll = true;
        settled = false;
        aimWanted = false;
        setPose(AnimState.KO);
        rx = position.x;
        ry = position.y + height / 2f;
        rRot = 0f;
        rvx = -facing * (0.8f + 0.6f * power) * lightness;   // "hacia atrás": el rival está delante (facing)
        rvy = (5f + 3.5f * power) * (0.85f + 0.15f * lightness);
        rAng = facing * (260f + 200f * power) * Math.min(1.2f, 0.6f + 0.4f * lightness);
    }

    private void updateRagdoll(float dt) {
        if (settled) {
            rRot = MathUtils.lerp(rRot, restRot, Math.min(1f, dt * 10f));
            ry = GameConfig.GROUND_Y + halfExtent(rRot);
            return;
        }
        rvy += GameConfig.GRAVITY * dt;
        rx += rvx * dt;
        ry += rvy * dt;
        rRot += rAng * dt;

        float ext = halfExtent(rRot);
        if (ry - ext <= GameConfig.GROUND_Y) {
            ry = GameConfig.GROUND_Y + ext;
            if (Math.abs(rvy) < 2.5f) {
                settled = true;
                restRot = Math.round(rRot / 90f) * 90f; // se queda tendido (un múltiplo de 90°)
                rvx = 0f;
                rAng = 0f;
            } else {
                rvy = -rvy * 0.35f;
                rvx *= 0.6f;
                rAng *= 0.5f;
            }
        }
    }

    /** Mitad de la altura que ocupa el cuerpo (rectángulo girado) por encima de su centro. */
    private float halfExtent(float rotDegrees) {
        float cos = Math.abs(MathUtils.cosDeg(rotDegrees));
        float sin = Math.abs(MathUtils.sinDeg(rotDegrees));
        return cos * height / 2f + sin * width / 2f;
    }

    // ---------------- Estados ----------------

    private boolean isDefined(AnimState state) {
        return animations[state.ordinal()] != null;
    }

    /** Estado cuya animación se usa de verdad: el pedido, o su sustituto (KO -> HURT -> IDLE; el resto -> IDLE). */
    private AnimState resolve(AnimState state) {
        if (isDefined(state)) return state;
        if (state == AnimState.KO && isDefined(AnimState.HURT)) return AnimState.HURT;
        return AnimState.IDLE;
    }

    private float duration(AnimState state) {
        return animations[resolve(state).ordinal()].getAnimationDuration();
    }

    /** Cambia de estado salvo que ya esté en uno final (KO / WIN): eso solo lo deshace {@link #reset()}. */
    private void requestPose(AnimState next) {
        if (pose == AnimState.KO || pose == AnimState.WIN) return;
        setPose(next);
    }

    private void setPose(AnimState next) {
        pose = next;
        poseTime = 0f;
    }

    // ---------------- Datos ----------------

    public CharacterDef getDef() { return def; }
    public TextureRegion getProjectileRegion() { return projectileRegion; }
    public AnimState getPose() { return pose; }
    public int getHp() { return hp; }
    public int getMaxHp() { return def.maxHp; }
    public float getHealthRatio() { return hp / (float) def.maxHp; }
    /** Vida "que se está yendo": la estela clara de la barra (>= getHealthRatio()). */
    public float getTrailRatio() { return Math.max(trailRatio, getHealthRatio()); }
    public int getFacing() { return facing; }
    public float getX() { return position.x; }
    public float getFeetY() { return position.y; }
    public float getHeight() { return height; }
    public boolean isRagdoll() { return ragdoll; }

    /** Centro del cuerpo (sigue al ragdoll si ya está volando). Sirve para que la cámara lo siga. */
    public float getBodyX() { return ragdoll ? rx : position.x; }
    public float getBodyY() { return ragdoll ? ry : position.y + height / 2f; }

    /** Zona del cuerpo según la altura (en el mundo) del impacto. */
    public HitZone zoneAt(float worldY) {
        float rel = (worldY - position.y) / height;
        if (rel >= 1f - GameConfig.HEAD_FRACTION) return HitZone.HEAD;
        if (rel <= GameConfig.LEGS_FRACTION) return HitZone.LEGS;
        return HitZone.BODY;
    }

    /** Hitbox: más estrecha que el sprite para que los impactos se sientan justos. */
    public Rectangle getBounds(Rectangle out) {
        float w = width * def.hitboxWidthScale;
        return out.set(position.x - w / 2f, position.y, w, height);
    }

    /** Distancia desde un punto hasta el hitbox (0 si está dentro). Sirve para el daño en área. */
    public float distanceTo(float px, float py) {
        float w = width * def.hitboxWidthScale;
        float dx = Math.max(Math.max(position.x - w / 2f - px, 0f), px - (position.x + w / 2f));
        float dy = Math.max(Math.max(position.y - py, 0f), py - (position.y + height));
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** Punto desde el que sale el proyectil (delante del cuerpo, a la altura del hombro). */
    public Vector2 getLaunchOrigin(Vector2 out) {
        return out.set(position.x + facing * width * def.launchOriginX, position.y + height * def.launchOriginY);
    }

    // ---------------- Dibujo ----------------

    /** Sombra en el suelo. Llamar entre shapes.begin(Filled) y end() con blending activado. */
    public void drawShadow(ShapeRenderer sr) {
        float cx = ragdoll ? rx : position.x;
        float w = width * (ragdoll ? 0.9f : 0.8f);
        sr.setColor(0f, 0f, 0f, 0.22f);
        sr.ellipse(cx - w / 2f, GameConfig.GROUND_Y - 0.1f, w, 0.22f, 20);
    }

    /** Llamar entre batch.begin() y batch.end(). */
    public void draw(SpriteBatch batch) {
        drawColor.set(tint);
        if (poisonFlash > 0f || poisonTurns > 0) {
            float k = poisonFlash > 0f ? 0.55f * poisonFlash / POISON_FLASH_SECONDS : 0f;
            drawColor.lerp(0.45f, 1f, 0.40f, 1f, Math.max(k, poisonTurns > 0 ? 0.18f : 0f));
        }
        if (flashTimer > 0f) drawColor.lerp(1f, 0.15f, 0.15f, 1f, flashTimer / HIT_FLASH_SECONDS);

        if (ragdoll) {
            float sx = facing > 0 ? 1f : -1f; // escala negativa = reflejo horizontal
            drawAnimation(batch, pose, poseTime, rx - width / 2f, ry - height / 2f, width / 2f, height / 2f,
                    width, height, sx, rRot);
        } else {
            float breathe = 1f + 0.012f * MathUtils.sin(time * 3f + (facing > 0 ? 0f : 1.6f));
            float h = height * breathe;
            float shove = -facing * 0.22f * flinch * flinch * lightness;  // empujoncito hacia atrás (menos si pesa mucho)
            float hop = 0f;
            if (pose == AnimState.WIN && !isDefined(AnimState.WIN)) {
                hop = 0.16f * Math.abs(MathUtils.sin(poseTime * 6f)); // saltito de victoria si no hay animación
            }
            // Inclinación: hacia atrás al apuntar, golpe hacia delante al lanzar (rotación del mundo: + = antihorario).
            float lean = facing * (MAX_AIM_LEAN_DEGREES * aimLean - THROW_KICK_DEGREES * throwKick * throwKick);
            float sx = facing > 0 ? 1f : -1f;
            drawAnimation(batch, pose, poseTime, position.x - width / 2f + shove, position.y + hop,
                    width / 2f, 0f, width, h, sx, lean);
        }
        batch.setColor(Color.WHITE); // restaura para no teñir lo que se dibuje después
    }

    /**
     * Dibuja el fotograma de {@code state} en el instante {@code t}. Con interpolación, mezcla el fotograma actual
     * con el siguiente según la fracción de tiempo transcurrida (cross-fade).
     */
    private void drawAnimation(SpriteBatch batch, AnimState state, float t, float x, float y, float originX, float originY,
                               float w, float h, float scaleX, float rotation) {
        AnimState resolved = resolve(state);
        Animation<TextureRegion> anim = animations[resolved.ordinal()];
        AnimationDef a = def.anim(resolved);
        TextureRegion[] frames = anim.getKeyFrames();
        int index = anim.getKeyFrameIndex(t);

        batch.setColor(drawColor);
        batch.draw(frames[index], x, y, originX, originY, w, h, scaleX, 1f, rotation);

        if (a.interpolate && frames.length > 1) {
            boolean finished = !a.loop && t >= anim.getAnimationDuration();
            boolean lastOfOnce = !a.loop && index == frames.length - 1;
            if (!finished && !lastOfOnce) {
                float pos = t / a.frameDuration;
                float frac = pos - (float) Math.floor(pos);
                int next = (index + 1) % frames.length;
                batch.setColor(drawColor.r, drawColor.g, drawColor.b, drawColor.a * frac);
                batch.draw(frames[next], x, y, originX, originY, w, h, scaleX, 1f, rotation);
            }
        }
    }

    /** Llamar entre shapes.begin(Filled) y shapes.end(). */
    public void drawHealthBar(ShapeRenderer sr) {
        if (ragdoll) return;
        float x = position.x - BAR_WIDTH / 2f;
        float y = position.y + height + BAR_OFFSET;
        float ratio = getHealthRatio();

        sr.setColor(0.12f, 0.12f, 0.12f, 1f);
        sr.rect(x - 0.03f, y - 0.03f, BAR_WIDTH + 0.06f, BAR_HEIGHT + 0.06f);

        if (trailRatio > ratio) {                 // estela: lo que se acaba de perder
            sr.setColor(1f, 0.95f, 0.85f, 1f);
            sr.rect(x, y, BAR_WIDTH * trailRatio, BAR_HEIGHT);
        }
        if (ratio > 0f) {
            sr.setColor(MathUtils.lerp(0.90f, 0.20f, ratio), MathUtils.lerp(0.20f, 0.80f, ratio), 0.15f, 1f);
            sr.rect(x, y, BAR_WIDTH * ratio, BAR_HEIGHT);
        }
        // Gotas verdes bajo la barra: una por turno de veneno que le queda.
        if (poisonTurns > 0) {
            int pips = Math.min(poisonTurns, MAX_POISON_PIPS);
            for (int i = 0; i < pips; i++) {
                float px = x + 0.09f + i * 0.2f;
                sr.setColor(0.05f, 0.2f, 0.05f, 1f);
                sr.circle(px, y - 0.15f, 0.09f, 10);
                sr.setColor(0.45f, 1f, 0.35f, 1f);
                sr.circle(px, y - 0.15f, 0.065f, 10);
            }
        }
    }

    /** Triángulo que marca de quién es el turno, sobre la barra de vida. Entre shapes.begin(Filled) y end(). */
    public void drawTurnMarker(ShapeRenderer sr, Color color) {
        if (ragdoll) return;
        float bob = 0.08f * MathUtils.sin(time * 6f);
        float cx = position.x;
        float y = position.y + height + BAR_OFFSET + BAR_HEIGHT + 0.45f + bob;
        sr.setColor(0f, 0f, 0f, 1f);
        sr.triangle(cx - 0.30f, y + 0.04f, cx + 0.30f, y + 0.04f, cx, y - 0.40f);
        sr.setColor(color);
        sr.triangle(cx - 0.24f, y, cx + 0.24f, y, cx, y - 0.32f);
    }
}
