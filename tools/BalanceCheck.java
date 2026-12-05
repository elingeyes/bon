import com.masterbon.game.entities.DamageCalculator;
import com.masterbon.game.entities.HitZone;
import com.masterbon.game.world.WindMath;

/**
 * Banco de pruebas SIN libGDX para equilibrar el daño y comprobar el viento. Desde la raíz del proyecto:
 *
 *   javac -d /tmp/bc -sourcepath core/src/main/java tools/BalanceCheck.java && java -cp /tmp/bc BalanceCheck
 *
 * Edita las tablas de abajo con los valores de tus personajes (personaje.json) y mira cuántos aciertos hacen falta.
 */
public class BalanceCheck {
    static final String[] NAME = {"Arquero", "Gigante", "Ninja", "Mago", "Alquimista"};
    static final int[] HP = {100, 115, 88, 90, 95};
    static final int[] BASE = {20, 19, 9, 15, 12};
    static final float[] SPEED = {1f, .9f, 1.15f, .95f, .9f};
    static final float[] MASS = {1f, 1.8f, .5f, .8f, .9f};
    static final float[] HEAD_BONUS = {.3f, 0, 0, 0, 0};
    /** Daño extra por acierto de la habilidad (explosión directa del Mago; veneno ~ 4 x 3 x 80% del Alquimista). */
    static final float[] EXTRA = {0, 0, 0, 8, 9.6f};
    static final double[] ZONE_MIX = {.15, .60, .25}; // cabeza, cuerpo, piernas (probabilidad de cada zona)

    public static void main(String[] args) {
        // 1) el viento con ráfagas (fórmula cerrada) contra una integración numérica
        float a = 1.8f, g = .5f, w = 2.7f, ph = 1.1f;
        double v = 0, x = 0, dt = 1e-5, err = 0;
        for (int i = 1; i <= 300000; i++) {
            double t = i * dt, acc = a * (1 + g * Math.sin(w * t + ph));
            x += v * dt + .5 * acc * dt * dt;
            v += acc * dt;
            if (i % 50000 == 0) err = Math.max(err, Math.abs(x - WindMath.displacement((float) t, a, g, w, ph)));
        }
        System.out.println("Viento: error maximo de posicion = " + err + " m (debe ser ~0)\n");

        // 2) aciertos esperados para matar
        HitZone[] zones = {HitZone.HEAD, HitZone.BODY, HitZone.LEGS};
        System.out.println("Aciertos esperados para matar (fila ataca a columna; ninja = 2 dardos por tiro):");
        System.out.printf("%-11s", "");
        for (String n : NAME) System.out.printf("%-11s", n);
        System.out.println();
        for (int i = 0; i < NAME.length; i++) {
            System.out.printf("%-11s", NAME[i]);
            for (int j = 0; j < NAME.length; j++) {
                float speed = com.masterbon.game.GameConfig.MAX_LAUNCH_SPEED * SPEED[i] * .8f;
                double e = 0;
                for (int k = 0; k < 3; k++) {
                    e += ZONE_MIX[k] * DamageCalculator.directHit(BASE[i], zones[k], HEAD_BONUS[i], 1f, 27f, speed, SPEED[i], MASS[i], HP[j]);
                }
                double perTurn = (i == 2 ? 2 * e : e) + EXTRA[i];
                perTurn = Math.min(perTurn, DamageCalculator.turnCap(HP[j]));
                System.out.printf("%-11.1f", HP[j] / perTurn);
            }
            System.out.println();
        }
    }
}
