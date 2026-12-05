package com.masterbon.game.characters;

import com.masterbon.game.GameConfig;

/**
 * Todo lo que distingue a un personaje de otro, como DATOS inmutables (sin lógica ni OpenGL):
 * estadísticas, animaciones, proyectil y habilidad. Fighter se construye a partir de una CharacterDef.
 * Añadir un personaje = crear su carpeta en assets/personajes/ (ver {@link CharacterLoader}), no una clase nueva.
 */
public final class CharacterDef {
    public final String id;
    public final String displayName;
    /** Reposo (obligatoria). Atajo de {@code anim(AnimState.IDLE)}. */
    public final AnimationDef idle;
    public final ProjectileDef projectile;
    public final AbilityDef ability;
    public final int maxHp;
    /** Peso (1 = normal). Más pesado = el golpe lo empuja menos y el K.O. lo lanza menos lejos. No afecta al daño. */
    public final float weight;
    public final float spriteHeight;       // alto en unidades de mundo (define también el tamaño del hitbox)
    public final float hitboxWidthScale;   // fracción del ancho del sprite que cuenta como hitbox
    public final float launchOriginX;      // fracción del ancho, hacia delante del centro
    public final float launchOriginY;      // fracción del alto

    private final AnimationDef[] anims = new AnimationDef[AnimState.VALUES.length];

    private CharacterDef(Builder b) {
        this.id = b.id;
        this.displayName = b.displayName;
        this.idle = b.anims[AnimState.IDLE.ordinal()];
        this.projectile = b.projectile;
        this.ability = b.ability;
        this.maxHp = b.maxHp;
        this.weight = b.weight;
        this.spriteHeight = b.spriteHeight;
        this.hitboxWidthScale = b.hitboxWidthScale;
        this.launchOriginX = b.launchOriginX;
        this.launchOriginY = b.launchOriginY;
        System.arraycopy(b.anims, 0, anims, 0, anims.length);
    }

    /** Animación del estado, o null si el personaje no define una (Fighter usa entonces la de reposo). */
    public AnimationDef anim(AnimState state) {
        return anims[state.ordinal()];
    }

    public boolean has(AnimState state) {
        return anims[state.ordinal()] != null;
    }

    public static Builder builder(String id, String displayName, AnimationDef idle, ProjectileDef projectile) {
        return new Builder(id, displayName, idle, projectile);
    }

    public static final class Builder {
        private final String id;
        private final String displayName;
        private final ProjectileDef projectile;
        private final AnimationDef[] anims = new AnimationDef[AnimState.VALUES.length];
        private AbilityDef ability = AbilityDef.NONE;
        private int maxHp = GameConfig.MAX_HP;
        private float weight = 1f;
        private float spriteHeight = 2.0f;
        private float hitboxWidthScale = 0.8f;
        private float launchOriginX = 0.35f;
        private float launchOriginY = 0.68f;

        private Builder(String id, String displayName, AnimationDef idle, ProjectileDef projectile) {
            if (id == null || id.isEmpty()) throw new IllegalArgumentException("id vacío");
            if (displayName == null || idle == null || projectile == null) {
                throw new IllegalArgumentException("displayName, idle y projectile son obligatorios: " + id);
            }
            this.id = id;
            this.displayName = displayName;
            this.projectile = projectile;
            this.anims[AnimState.IDLE.ordinal()] = idle;
        }

        /** Define (o quita, con null) la animación de un estado. IDLE no se puede quitar. */
        public Builder anim(AnimState state, AnimationDef def) {
            if (state == AnimState.IDLE && def == null) throw new IllegalArgumentException("IDLE es obligatoria: " + id);
            anims[state.ordinal()] = def;
            return this;
        }

        public Builder ability(AbilityDef v) { ability = v == null ? AbilityDef.NONE : v; return this; }
        public Builder maxHp(int v) { maxHp = v; return this; }
        public Builder weight(float v) { weight = v; return this; }
        public Builder spriteHeight(float v) { spriteHeight = v; return this; }
        public Builder hitboxWidthScale(float v) { hitboxWidthScale = v; return this; }
        public Builder launchOrigin(float x, float y) { launchOriginX = x; launchOriginY = y; return this; }

        public CharacterDef build() {
            if (maxHp <= 0) throw new IllegalArgumentException("maxHp debe ser > 0: " + id);
            if (weight <= 0f) throw new IllegalArgumentException("weight debe ser > 0: " + id);
            if (spriteHeight <= 0f) throw new IllegalArgumentException("spriteHeight debe ser > 0: " + id);
            if (hitboxWidthScale <= 0f || hitboxWidthScale > 1.5f) {
                throw new IllegalArgumentException("hitboxWidthScale fuera de rango: " + id);
            }
            return new CharacterDef(this);
        }
    }
}
