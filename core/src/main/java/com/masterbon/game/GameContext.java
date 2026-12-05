package com.masterbon.game;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Disposable;
import com.masterbon.game.characters.CharacterLibrary;
import com.masterbon.game.input.ControlSelector;
import com.masterbon.game.input.GestureSource;
import com.masterbon.game.ui.StoneSkin;
import com.masterbon.game.ui.UiText;
import com.masterbon.game.world.WorldDef;

/**
 * Todo lo que comparten las pantallas, creado UNA vez y liberado UNA vez (aquí, no en cada pantalla):
 * así cambiar de pantalla no recompila shaders ni recarga imágenes.
 */
public final class GameContext implements Disposable {
    public final Assets assets;
    public final SpriteBatch batch;
    public final ShapeRenderer shapes;
    public final UiText text;
    /** Texturas de piedra para botones y marcos (viven en Assets). */
    public final StoneSkin skin;
    /** Lo mismo que {@link #controls}, visto como la fuente que consulta el juego. */
    public final GestureSource gestures;
    /** Para cambiar entre el control normal y el de inclinación. */
    public final ControlSelector controls;
    public final CharacterLibrary characters;
    public final ScreenFlow flow;
    /** Efectos de sonido (el dueño es esta clase: se cargan una vez y se liberan una vez). */
    public final Sfx sfx;
    /** Mundo elegido en el menú; se recuerda al volver a la selección. */
    public int worldIndex;
    /** Modo elegido en el menú: true = el Jugador 2 lo controla la CPU. */
    public boolean vsCpu;
    /** true = la selección de personaje es la del torneo contra la CPU (se elige solo el propio). */
    public boolean tournamentMode;

    public GameContext(Assets assets, SpriteBatch batch, ShapeRenderer shapes, ControlSelector controls,
                       CharacterLibrary characters, ScreenFlow flow, Sfx sfx) {
        this.assets = assets;
        this.batch = batch;
        this.shapes = shapes;
        this.text = new UiText(assets.font);
        this.skin = new StoneSkin(assets);
        this.controls = controls;
        this.gestures = controls;
        this.characters = characters;
        this.flow = flow;
        this.sfx = sfx;
    }

    public WorldDef world() {
        return WorldDef.ALL[worldIndex];
    }

    @Override
    public void dispose() {
        batch.dispose();
        shapes.dispose();
        sfx.dispose();
        assets.dispose(); // al final: las pantallas ya no usan nada de esto
    }
}
