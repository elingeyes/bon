package com.masterbon.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectMap;
import com.masterbon.game.characters.AnimationDef;

/**
 * Dueño ÚNICO de los recursos gráficos. Las texturas se piden por ruta y se cargan una sola vez
 * (caché): dos personajes que usen el mismo PNG comparten la misma textura en GPU.
 * Todo se libera una sola vez en {@link #dispose()}. Quien las pide NO las libera.
 *
 * Debe crearse después de que exista el contexto OpenGL (es decir, dentro de create()).
 */
public final class Assets implements Disposable {
    public final BitmapFont font;

    private final ObjectMap<String, Texture> textures = new ObjectMap<String, Texture>();
    private final ObjectMap<String, TextureRegion> regions = new ObjectMap<String, TextureRegion>();

    public Assets() {
        font = loadFont();
    }

    /** Fuente propia (con tildes, ñ, ¡ y ¿). Si faltara, se usa la de libGDX para no cerrar el juego. */
    private static BitmapFont loadFont() {
        BitmapFont f;
        try {
            f = new BitmapFont(Gdx.files.internal("ui/font.fnt"));
        } catch (RuntimeException e) {
            Gdx.app.error("Assets", "No se pudo cargar ui/font.fnt, se usa la fuente por defecto "
                    + "(sin tildes ni ñ): " + e.getMessage());
            f = new BitmapFont();
        }
        f.setUseIntegerPositions(false);
        f.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return f;
    }

    /** Textura de assets/{path}. Se carga la primera vez y se reutiliza después. */
    public Texture texture(String path) {
        Texture texture = textures.get(path);
        if (texture == null) {
            texture = new Texture(Gdx.files.internal(path));
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            textures.put(path, texture);
        }
        return texture;
    }

    /** Región que cubre toda la textura (para imágenes sueltas como proyectiles). También en caché. */
    public TextureRegion region(String path) {
        TextureRegion region = regions.get(path);
        if (region == null) {
            region = new TextureRegion(texture(path));
            regions.put(path, region);
        }
        return region;
    }

    /** Como {@link #region} pero devuelve null si el archivo no existe (retratos de personajes nuevos, arte opcional). */
    public TextureRegion regionOrNull(String path) {
        if (!regions.containsKey(path) && !Gdx.files.internal(path).exists()) return null;
        return region(path);
    }

    /** Fotograma {@code index} de una tira de animación (en caché). */
    public TextureRegion frame(AnimationDef anim, int index) {
        String key = anim.path + "#" + anim.frames + "#" + index;
        TextureRegion region = regions.get(key);
        if (region == null) {
            Texture texture = texture(anim.path);
            int frameWidth = texture.getWidth() / anim.frames;
            region = new TextureRegion(texture, index * frameWidth, 0, frameWidth, texture.getHeight());
            regions.put(key, region);
        }
        return region;
    }

    @Override
    public void dispose() {
        for (Texture texture : textures.values()) texture.dispose();
        textures.clear();
        regions.clear();
        font.dispose();
    }
}
