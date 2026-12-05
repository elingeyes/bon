package com.masterbon.game.entities;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.masterbon.game.GameConfig;
import com.masterbon.game.characters.ProjectileDef;
import com.masterbon.game.world.WindMath;

/**
 * Proyectil reutilizable (se crea una vez, en un pool, y se relanza con {@link #launch}).
 * Trayectoria analítica: p(t) = p0 + v0*t + 1/2*g*t^2 (+ desplazamiento del viento, con ráfagas; ver {@link WindMath}),
 * con g = gravedad * gravityScale. Es independiente del framerate y coincide exactamente con la vista previa
 * de trayectoria y con la simulación de la CPU.
 *
 * {@code position} es la PUNTA. La imagen (que debe apuntar a la DERECHA) pertenece a Assets.
 */
public final class Projectile {
    private TextureRegion region;
    private float length;
    private float spriteHeight;
    private float gravity;
    private float windAccel;      // aceleración horizontal base del viento YA multiplicada por la sensibilidad (m/s^2)
    private float gust, gustOmega, gustPhase; // ráfagas: a(t) = windAccel * (1 + gust * sin(omega t + phase))
    private int damage;
    private float mass;
    private float travelled;      // metros recorridos a lo largo de la trayectoria (para el daño por distancia)

    private final Vector2 origin = new Vector2();
    private final Vector2 launchVelocity = new Vector2();
    private final Vector2 position = new Vector2();
    private final Vector2 previousPosition = new Vector2();
    private final Vector2 tmp = new Vector2();
    private float elapsed;
    private boolean active;
    private boolean stuck;        // clavado en el rival o en el suelo (ya no vuela, pero se sigue dibujando)
    private float stuckAngle;

    // estado temporal para hits() (evita crear objetos en cada frame)
    private float tMin, tMax;

    public void launch(ProjectileDef def, TextureRegion region, Vector2 from, float dirX, float dirY, float speed) {
        launch(def, region, from, dirX, dirY, speed, 0f);
    }

    /** Igual que el anterior, pero con viento: aceleración horizontal constante {@code wind} (m/s^2), sin ráfagas. */
    public void launch(ProjectileDef def, TextureRegion region, Vector2 from, float dirX, float dirY, float speed,
                       float wind) {
        launch(def, region, from, dirX, dirY, speed, wind, 0f, 0f, 0f);
    }

    /**
     * Lanza con viento y ráfagas. {@code wind} es el viento "del mundo"; aquí se multiplica por la sensibilidad
     * del proyectil (los ligeros se desvían más que los pesados). Las ráfagas modulan el viento durante el vuelo.
     */
    public void launch(ProjectileDef def, TextureRegion region, Vector2 from, float dirX, float dirY, float speed,
                       float wind, float gust, float gustOmega, float gustPhase) {
        this.windAccel = wind * def.windSusceptibility();
        this.gust = gust;
        this.gustOmega = gustOmega;
        this.gustPhase = gustPhase;
        this.mass = def.mass;
        this.travelled = 0f;
        this.region = region;
        this.length = def.length;
        this.spriteHeight = def.length * region.getRegionHeight() / (float) region.getRegionWidth();
        this.damage = def.damage;
        this.gravity = GameConfig.GRAVITY * def.gravityScale;

        origin.set(from);
        launchVelocity.set(dirX, dirY).nor().scl(speed);
        position.set(from);
        previousPosition.set(from);
        elapsed = 0f;
        active = true;
        stuck = false;
    }

    public void update(float dt) {
        if (!active) return;
        previousPosition.set(position);
        elapsed += dt;
        positionAt(position, origin, launchVelocity, elapsed, windAccel, gust, gustOmega, gustPhase, gravity);
        travelled += position.dst(previousPosition);
    }

    /** Posición en el instante t (también la usa la vista previa). gravity en m/s^2, negativa = abajo. */
    public static Vector2 positionAt(Vector2 out, Vector2 origin, Vector2 v0, float t, float gravity) {
        return out.set(origin.x + v0.x * t,
                       origin.y + v0.y * t + 0.5f * gravity * t * t);
    }

    /** Igual que {@link #positionAt(Vector2, Vector2, Vector2, float, float)} pero con viento (aceleración en x). */
    public static Vector2 positionAt(Vector2 out, Vector2 origin, Vector2 v0, float t, float windAccel, float gravity) {
        return out.set(origin.x + v0.x * t + 0.5f * windAccel * t * t,
                       origin.y + v0.y * t + 0.5f * gravity * t * t);
    }

    /** Igual que los anteriores pero con ráfagas (ver {@link WindMath}). */
    public static Vector2 positionAt(Vector2 out, Vector2 origin, Vector2 v0, float t, float windAccel,
                                     float gust, float gustOmega, float gustPhase, float gravity) {
        return out.set(origin.x + v0.x * t + WindMath.displacement(t, windAccel, gust, gustOmega, gustPhase),
                       origin.y + v0.y * t + 0.5f * gravity * t * t);
    }

    public Vector2 getVelocity(Vector2 out) {
        return out.set(launchVelocity.x + WindMath.velocity(elapsed, windAccel, gust, gustOmega, gustPhase),
                       launchVelocity.y + gravity * elapsed);
    }

    /** Velocidad (m/s) en este instante. */
    public float getSpeed() {
        getVelocity(tmp);
        return tmp.len();
    }

    /** Metros recorridos desde que salió (sirve para el daño por distancia). */
    public float getTravelled() { return travelled; }

    public float getMass() { return mass; }

    /**
     * ¿El tramo recorrido en este frame (previousPosition -> position) toca el rectángulo?
     * Al comprobar el segmento completo, un proyectil rápido nunca "atraviesa" al rival entre frames.
     */
    public boolean hits(Rectangle r) {
        if (!active) return false;
        tMin = 0f;
        tMax = 1f;
        return clipAxis(previousPosition.x, position.x - previousPosition.x, r.x, r.x + r.width)
            && clipAxis(previousPosition.y, position.y - previousPosition.y, r.y, r.y + r.height);
    }

    /** Recorta [tMin, tMax] contra la "losa" [lo, hi] de un eje. false si el segmento queda fuera. */
    private boolean clipAxis(float start, float delta, float lo, float hi) {
        if (Math.abs(delta) < 1e-6f) return start >= lo && start <= hi; // paralelo a este eje
        float t1 = (lo - start) / delta;
        float t2 = (hi - start) / delta;
        if (t1 > t2) { float s = t1; t1 = t2; t2 = s; }
        tMin = Math.max(tMin, t1);
        tMax = Math.min(tMax, t2);
        return tMin <= tMax;
    }

    /** Punto exacto donde el último hits() == true tocó el rectángulo. Solo es válido justo después de hits(). */
    public Vector2 getImpactPoint(Vector2 out) {
        return out.set(previousPosition).lerp(position, tMin);
    }

    /** Fracción (0..1) del último tramo en la que ocurrió el último hits() == true. Sirve para ver qué se tocó primero. */
    public float getHitFraction() { return tMin; }

    /** Deja el proyectil clavado en (x, y), hundiendo la punta {@code sink} metros en la dirección del vuelo. */
    public void stickAt(float x, float y, float sink) {
        getVelocity(tmp);
        stuckAngle = tmp.angleDeg();
        position.set(x + MathUtils.cosDeg(stuckAngle) * sink, y + MathUtils.sinDeg(stuckAngle) * sink);
        active = false;
        stuck = true;
    }

    /** Ángulo (grados) de la dirección de vuelo en este instante. */
    public float getFlightAngle() {
        getVelocity(tmp);
        return tmp.angleDeg();
    }

    public int getDamage() { return damage; }
    public Vector2 getPosition() { return position; }
    public Vector2 getPreviousPosition() { return previousPosition; }
    public boolean isActive() { return active; }
    public boolean isStuck() { return stuck; }

    /** Detiene el vuelo (si los clavados ya estaban, se quedan donde están). */
    public void deactivate() { active = false; }

    /** Quita todo: ni vuela ni queda clavado. */
    public void clear() {
        active = false;
        stuck = false;
    }

    /** Llamar entre batch.begin() y batch.end(). Rota el sprite según la velocidad. */
    public void draw(SpriteBatch batch) {
        if (!active && !stuck) return;
        float angle = stuck ? stuckAngle : getFlightAngle();
        // el origen de rotación es la punta (borde derecho, centro vertical) = position
        batch.draw(region,
                position.x - length, position.y - spriteHeight / 2f,
                length, spriteHeight / 2f,
                length, spriteHeight,
                1f, 1f, angle);
    }
}
