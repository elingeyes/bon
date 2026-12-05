package com.masterbon.game.characters;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.masterbon.game.Assets;
import com.masterbon.game.GameConfig;

/**
 * Lee los personajes desde assets/personajes/ (sin programar):
 *
 *   personajes/index.json              lista de carpetas:  ["arquero", "ninja"]
 *   personajes/ninja/personaje.json    estadísticas (opcional: todo tiene valor por defecto)
 *   personajes/ninja/quieto.png        imágenes: quieto y proyectil son obligatorias; el resto de estados es opcional
 *                                      (apuntar, lanzar, golpeado, derrota, victoria; ver {@link AnimState})
 *
 * Un personaje con errores NO tumba el juego: se omite y se informa el motivo (en español).
 * Las claves del JSON que empiezan con "_" se ignoran (sirven para escribir comentarios).
 */
public final class CharacterLoader {
    public static final String ROOT = "personajes";

    private static final String INDEX_FILE = ROOT + "/index.json";
    private static final String CHARACTER_FILE = "personaje.json";
    private static final float DEFAULT_FRAME_TIME = 0.12f;
    private static final int MAX_TEXTURE_SIZE = 4096;
    private static final int MAX_NAME_LENGTH = 20;

    private static final String[] CHARACTER_KEYS = buildCharacterKeys();
    private static final String[] ANIMATION_KEYS = {"archivo", "fotogramas", "duracion", "fps", "bucle", "interpolar"};
    private static final String[] PROJECTILE_KEYS = {
            "archivo", "largo", "dano", "velocidad", "gravedad", "cantidad", "abanico", "masa", "estela"};
    private static final String[] ABILITY_KEYS = {"tipo", "radio", "dano", "turnos", "bono_cabeza", "bono_combo"};

    private CharacterLoader() {}

    /** Claves del personaje: las fijas + una por cada estado de animación (quieto, apuntar, lanzar...). */
    private static String[] buildCharacterKeys() {
        String[] fixed = {"nombre", "vida", "peso", "altura", "hitbox_ancho", "origen_disparo", "habilidad", "proyectil"};
        String[] all = new String[fixed.length + AnimState.VALUES.length];
        System.arraycopy(fixed, 0, all, 0, fixed.length);
        for (int i = 0; i < AnimState.VALUES.length; i++) all[fixed.length + i] = AnimState.VALUES[i].key;
        return all;
    }

    /** Carga todos los personajes del índice. Debe llamarse con el contexto OpenGL ya creado. */
    public static CharacterLibrary loadAll(Assets assets) {
        Array<CharacterDef> loaded = new Array<CharacterDef>();
        Array<String> errors = new Array<String>();

        FileHandle indexFile = Gdx.files.internal(INDEX_FILE);
        if (!indexFile.exists()) {
            return fail(errors, "No existe " + INDEX_FILE + " (la lista de carpetas de personajes).");
        }
        JsonValue list;
        try {
            list = new JsonReader().parse(indexFile.readString("UTF-8"));
        } catch (RuntimeException e) {
            return fail(errors, INDEX_FILE + " no es un JSON válido: " + e.getMessage());
        }
        if (list == null || !list.isArray()) {
            return fail(errors, INDEX_FILE + " debe ser una lista, por ejemplo: [\"arquero\", \"ninja\"]");
        }

        Array<String> seen = new Array<String>();
        for (JsonValue entry : list) {
            String id = entry.isString() ? entry.asString() : null;
            if (id == null) {
                report(errors, INDEX_FILE + ": cada elemento debe ser el nombre de una carpeta entre comillas.");
                continue;
            }
            if (seen.contains(id, false)) {
                report(errors, ROOT + "/" + id + ": aparece repetido en index.json.");
                continue;
            }
            seen.add(id);
            try {
                loaded.add(load(id, assets));
            } catch (RuntimeException e) {
                report(errors, ROOT + "/" + id + ": " + e.getMessage());
            }
        }

        CharacterDef[] defs = new CharacterDef[loaded.size];
        for (int i = 0; i < defs.length; i++) defs[i] = loaded.get(i);
        return new CharacterLibrary(defs, toArray(errors));
    }

    // ------------------------------------------------------------------ un personaje

    static CharacterDef load(String id, Assets assets) {
        if (!id.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("nombre de carpeta no válido (usa solo letras sin tildes, números, _ o -).");
        }
        String dir = ROOT + "/" + id + "/";
        JsonValue root = readCharacterJson(dir);
        if (root != null) {
            requireObject(root, CHARACTER_FILE);
            checkKeys(root, CHARACTER_KEYS, CHARACTER_FILE);
        }

        String name = name(root, id);
        int hp = integer(root, "vida", "vida", GameConfig.MAX_HP, 1, 100000);
        float weight = number(root, "peso", "peso", 1f, 0.3f, 5f);
        float height = number(root, "altura", "altura", 2.0f, 0.3f, 8f);
        float hitboxWidth = number(root, "hitbox_ancho", "hitbox_ancho", 0.8f, 0.1f, 1.5f);
        float[] origin = launchOrigin(root);

        AnimationDef idle = animation(root, AnimState.IDLE, dir, true);
        ProjectileDef projectile = projectile(root, dir);
        AbilityDef ability = ability(root);

        CharacterDef.Builder builder = CharacterDef.builder(id, name, idle, projectile)
                .ability(ability)
                .maxHp(hp)
                .weight(weight)
                .spriteHeight(height)
                .hitboxWidthScale(hitboxWidth)
                .launchOrigin(origin[0], origin[1]);
        for (AnimState state : AnimState.VALUES) {
            if (state == AnimState.IDLE) continue;
            AnimationDef a = animation(root, state, dir, false); // null si el personaje no la define
            if (a != null) builder.anim(state, a);
        }
        CharacterDef def = builder.build();
        validateImages(def, assets);
        return def;
    }

    private static JsonValue readCharacterJson(String dir) {
        FileHandle file = Gdx.files.internal(dir + CHARACTER_FILE);
        if (!file.exists()) return null; // sin JSON: todo por defecto
        try {
            return new JsonReader().parse(file.readString("UTF-8"));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(CHARACTER_FILE + " no es un JSON válido (revisa comas y comillas): "
                    + e.getMessage());
        }
    }

    private static String name(JsonValue root, String id) {
        JsonValue v = child(root, "nombre");
        if (v == null) return Character.toUpperCase(id.charAt(0)) + id.substring(1);
        if (!v.isString() || v.asString().trim().isEmpty()) {
            throw new IllegalArgumentException("\"nombre\" debe ser un texto entre comillas, por ejemplo \"Mago\".");
        }
        String name = v.asString().trim();
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("\"nombre\" es muy largo (máximo " + MAX_NAME_LENGTH + " letras).");
        }
        return name;
    }

    private static float[] launchOrigin(JsonValue root) {
        JsonValue v = child(root, "origen_disparo");
        if (v == null) return new float[]{0.35f, 0.68f};
        String msg = "\"origen_disparo\" debe ser dos números entre 0 y 1, por ejemplo [0.35, 0.68].";
        if (!v.isArray()) throw new IllegalArgumentException(msg);
        float[] out = new float[2];
        int n = 0;
        for (JsonValue item : v) {
            if (!item.isNumber() || n >= 2) throw new IllegalArgumentException(msg);
            out[n++] = item.asFloat();
        }
        if (n != 2 || out[0] < 0f || out[0] > 1f || out[1] < 0f || out[1] > 1.2f) {
            throw new IllegalArgumentException(msg);
        }
        return out;
    }

    private static AnimationDef animation(JsonValue root, AnimState state, String dir, boolean mandatory) {
        String key = state.key;
        JsonValue obj = child(root, key);
        if (obj == null) {
            if (!mandatory) return null;
            return new AnimationDef(dir + key + ".png", 1, DEFAULT_FRAME_TIME, state.defaultLoop, state.defaultInterpolate);
        }
        requireObject(obj, key);
        checkKeys(obj, ANIMATION_KEYS, key);
        String file = fileName(obj, key, key + ".png");
        int frames = integer(obj, "fotogramas", key + ".fotogramas", 1, 1, 64);
        if (child(obj, "duracion") != null && child(obj, "fps") != null) {
            throw new IllegalArgumentException("\"" + key + "\" tiene \"duracion\" y \"fps\" a la vez: usa solo uno de los dos.");
        }
        float duration = number(obj, "duracion", key + ".duracion", DEFAULT_FRAME_TIME, 0.01f, 5f);
        if (child(obj, "fps") != null) {
            duration = 1f / number(obj, "fps", key + ".fps", 1f / DEFAULT_FRAME_TIME, 0.2f, 60f);
        }
        boolean loop = bool(obj, "bucle", key + ".bucle", state.defaultLoop);
        boolean interpolate = bool(obj, "interpolar", key + ".interpolar", state.defaultInterpolate);
        // Con un solo fotograma no hay nada que repetir ni mezclar.
        if (frames == 1) interpolate = false;
        return new AnimationDef(dir + file, frames, duration, loop, interpolate);
    }

    private static AbilityDef ability(JsonValue root) {
        JsonValue obj = child(root, "habilidad");
        if (obj == null) return AbilityDef.NONE;
        requireObject(obj, "habilidad");
        checkKeys(obj, ABILITY_KEYS, "habilidad");
        JsonValue typeValue = obj.get("tipo");
        if (typeValue == null || !typeValue.isString()) {
            throw new IllegalArgumentException("\"habilidad\" necesita \"tipo\" (" + abilityKeys() + ").");
        }
        AbilityType type = AbilityType.fromKey(typeValue.asString().trim().toLowerCase());
        if (type == null) {
            throw new IllegalArgumentException("\"habilidad.tipo\" vale \"" + typeValue.asString()
                    + "\" y debe ser uno de: " + abilityKeys() + ".");
        }
        // Valores por defecto de cada tipo (el JSON puede cambiarlos).
        float radius = 0f, headBonus = 0f, comboBonus = 0f;
        int damage = 0, turns = 1;
        switch (type) {
            case EXPLOSIVE: radius = 1.7f; damage = 8; break;
            case QUAKE: radius = 2.2f; damage = 8; break;
            case POISON: radius = 1.4f; damage = 4; turns = 3; break;
            case PRECISION: headBonus = 0.3f; break;
            case BURST: comboBonus = 0.15f; break;
            default: break;
        }
        radius = number(obj, "radio", "habilidad.radio", radius, 0f, 6f);
        damage = integer(obj, "dano", "habilidad.dano", damage, 0, 1000);
        turns = integer(obj, "turnos", "habilidad.turnos", turns, 1, 10);
        headBonus = number(obj, "bono_cabeza", "habilidad.bono_cabeza", headBonus, 0f, 2f);
        comboBonus = number(obj, "bono_combo", "habilidad.bono_combo", comboBonus, 0f, 1f);
        if ((type == AbilityType.EXPLOSIVE || type == AbilityType.QUAKE || type == AbilityType.POISON)
                && (radius <= 0f || damage <= 0)) {
            throw new IllegalArgumentException("la habilidad \"" + type.key + "\" necesita \"radio\" y \"dano\" mayores que 0.");
        }
        return new AbilityDef(type, radius, damage, turns, headBonus, comboBonus);
    }

    private static String abilityKeys() {
        StringBuilder sb = new StringBuilder();
        for (AbilityType t : AbilityType.values()) sb.append(sb.length() == 0 ? "" : ", ").append(t.key);
        return sb.toString();
    }

    private static ProjectileDef projectile(JsonValue root, String dir) {
        JsonValue obj = child(root, "proyectil");
        if (obj != null) {
            requireObject(obj, "proyectil");
            checkKeys(obj, PROJECTILE_KEYS, "proyectil");
        }
        String file = obj == null ? "proyectil.png" : fileName(obj, "proyectil", "proyectil.png");
        float[] t = trail(obj);
        return ProjectileDef.builder(dir + file)
                .length(number(obj, "largo", "proyectil.largo", 0.7f, 0.1f, 3f))
                .damage(integer(obj, "dano", "proyectil.dano", GameConfig.HIT_DAMAGE, 0, 10000))
                .speedMultiplier(number(obj, "velocidad", "proyectil.velocidad", 1f, 0.3f, 3f))
                .gravityScale(number(obj, "gravedad", "proyectil.gravedad", 1f, 0.2f, 3f))
                .count(integer(obj, "cantidad", "proyectil.cantidad", 1, 1, GameConfig.MAX_PROJECTILES))
                .spreadDegrees(number(obj, "abanico", "proyectil.abanico", 0f, 0f, 45f))
                .mass(number(obj, "masa", "proyectil.masa", 1f, 0.2f, 6f))
                .trail(t[0], t[1], t[2])
                .build();
    }

    private static float[] trail(JsonValue projectileObj) {
        JsonValue v = child(projectileObj, "estela");
        if (v == null) return new float[]{1f, 1f, 1f};
        String msg = "\"proyectil.estela\" debe ser tres números entre 0 y 1 (rojo, verde, azul), por ejemplo [1, 0.5, 0.1].";
        if (!v.isArray()) throw new IllegalArgumentException(msg);
        float[] out = new float[3];
        int n = 0;
        for (JsonValue item : v) {
            if (!item.isNumber() || n >= 3 || item.asFloat() < 0f || item.asFloat() > 1f) throw new IllegalArgumentException(msg);
            out[n++] = item.asFloat();
        }
        if (n != 3) throw new IllegalArgumentException(msg);
        return out;
    }

    // ------------------------------------------------------------------ imágenes

    /** Comprueba que las imágenes existan, se puedan leer y que las tiras se dividan bien. */
    private static void validateImages(CharacterDef def, Assets assets) {
        float idleAspect = 0f;
        for (AnimState state : AnimState.VALUES) {
            AnimationDef a = def.anim(state);
            if (a == null) continue;
            Texture t = loadTexture(a.path, assets);
            String file = shortName(a.path);
            int w = t.getWidth();
            int h = t.getHeight();
            if (w % a.frames != 0) {
                throw new IllegalArgumentException(file + " mide " + w + "x" + h + " y declaras " + a.frames
                        + " fotograma(s): el ancho (" + w + ") debe dividirse exacto entre " + a.frames + ".");
            }
            float aspect = (w / a.frames) / (float) h;
            if (a == def.idle) {
                idleAspect = aspect;
            } else if (Math.abs(aspect - idleAspect) > 0.02f * idleAspect) {
                throw new IllegalArgumentException(file + ": cada fotograma mide " + (w / a.frames) + "x" + h
                        + ", con otra proporción que los de " + shortName(def.idle.path)
                        + ". Todos los fotogramas deben tener la misma proporción.");
            }
        }
        loadTexture(def.projectile.texturePath, assets);
    }

    private static Texture loadTexture(String path, Assets assets) {
        String file = shortName(path);
        if (!Gdx.files.internal(path).exists()) {
            throw new IllegalArgumentException("no se encontró la imagen \"" + file
                    + "\" (debe estar en la carpeta del personaje, respetando mayúsculas y minúsculas).");
        }
        Texture t;
        try {
            t = assets.texture(path);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("no se pudo leer la imagen \"" + file + "\": " + e.getMessage());
        }
        if (t.getWidth() > MAX_TEXTURE_SIZE || t.getHeight() > MAX_TEXTURE_SIZE) {
            throw new IllegalArgumentException(file + " mide " + t.getWidth() + "x" + t.getHeight()
                    + ": supera " + MAX_TEXTURE_SIZE + " px y algunos móviles no la soportan. Redúcela.");
        }
        return t;
    }

    private static String shortName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    // ------------------------------------------------------------------ lectura de valores

    private static JsonValue child(JsonValue parent, String key) {
        return parent == null ? null : parent.get(key);
    }

    private static void requireObject(JsonValue v, String label) {
        if (!v.isObject()) {
            throw new IllegalArgumentException("\"" + label + "\" debe ser un bloque con llaves { ... }.");
        }
    }

    /** Detecta claves mal escritas (por ejemplo "vda") en lugar de ignorarlas en silencio. */
    private static void checkKeys(JsonValue obj, String[] allowed, String where) {
        for (JsonValue v : obj) {
            String key = v.name();
            if (key == null || key.startsWith("_")) continue;
            boolean known = false;
            for (String a : allowed) if (a.equals(key)) { known = true; break; }
            if (!known) {
                StringBuilder sb = new StringBuilder();
                for (String a : allowed) sb.append(sb.length() == 0 ? "" : ", ").append(a);
                throw new IllegalArgumentException("clave desconocida \"" + key + "\" en " + where
                        + ". Claves válidas: " + sb + ".");
            }
        }
    }

    private static String fileName(JsonValue obj, String section, String defaultFile) {
        JsonValue v = child(obj, "archivo");
        if (v == null) return defaultFile;
        String f = v.isString() ? v.asString().trim() : "";
        String lower = f.toLowerCase();
        boolean okName = !f.isEmpty() && !f.contains("/") && !f.contains("\\") && !f.contains("..");
        boolean okExt = lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg");
        if (!okName || !okExt) {
            throw new IllegalArgumentException("\"" + section + ".archivo\" debe ser el nombre de una imagen "
                    + ".png o .jpg dentro de la carpeta del personaje, por ejemplo \"" + defaultFile + "\".");
        }
        return f;
    }

    private static float number(JsonValue parent, String key, String label, float def, float min, float max) {
        JsonValue v = child(parent, key);
        if (v == null) return def;
        if (!v.isNumber()) {
            throw new IllegalArgumentException("\"" + label + "\" debe ser un número (por ejemplo " + fmt(def) + ").");
        }
        float f = v.asFloat();
        if (f < min || f > max) {
            throw new IllegalArgumentException("\"" + label + "\" vale " + fmt(f)
                    + " y debe estar entre " + fmt(min) + " y " + fmt(max) + ".");
        }
        return f;
    }

    private static int integer(JsonValue parent, String key, String label, int def, int min, int max) {
        JsonValue v = child(parent, key);
        if (v == null) return def;
        if (!v.isNumber() || v.asFloat() != Math.rint(v.asFloat())) {
            throw new IllegalArgumentException("\"" + label + "\" debe ser un número entero (por ejemplo " + def + ").");
        }
        int i = Math.round(v.asFloat());
        if (i < min || i > max) {
            throw new IllegalArgumentException("\"" + label + "\" vale " + i
                    + " y debe estar entre " + min + " y " + max + ".");
        }
        return i;
    }

    private static boolean bool(JsonValue parent, String key, String label, boolean def) {
        JsonValue v = child(parent, key);
        if (v == null) return def;
        if (!v.isBoolean()) {
            throw new IllegalArgumentException("\"" + label + "\" debe ser true o false (sin comillas).");
        }
        return v.asBoolean();
    }

    private static String fmt(float f) {
        return f == (int) f ? String.valueOf((int) f) : String.valueOf(f);
    }

    // ------------------------------------------------------------------ errores

    private static void report(Array<String> errors, String message) {
        errors.add(message);
        Gdx.app.error("Personajes", message);
    }

    private static CharacterLibrary fail(Array<String> errors, String message) {
        report(errors, message);
        return new CharacterLibrary(new CharacterDef[0], toArray(errors));
    }

    private static String[] toArray(Array<String> list) {
        String[] out = new String[list.size];
        for (int i = 0; i < out.length; i++) out[i] = list.get(i);
        return out;
    }
}
