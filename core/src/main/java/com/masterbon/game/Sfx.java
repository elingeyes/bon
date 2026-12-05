package com.masterbon.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;

/**
 * Efectos de sonido (assets/sonidos/*.wav). Se cargan UNA vez y se liberan UNA vez (GameContext).
 * Si falta un archivo o el dispositivo no tiene audio, ese sonido simplemente no suena: el juego sigue.
 */
public final class Sfx implements Disposable {
    public enum Id {
        THROW("lanzar"), HIT("impacto"), HEADSHOT("cabezazo"), GROUND("tierra"), WALL("muro"),
        KO("ko"), CLICK("boton"), TURN("turno"), WIN("victoria"),
        EXPLOSION("explosion"), POISON("veneno"), CRUMBLE("derrumbe");

        final String file;
        Id(String file) { this.file = file; }
    }

    private static final float WIND_MAX_VOLUME = 0.55f;
    private static final float MUSIC_VOLUME = 0.35f;

    private final Sound[] sounds = new Sound[Id.values().length];
    private Sound wind;
    private long windId = -1;
    private boolean enabled = true;          // efectos de sonido
    private boolean musicEnabled = true;     // música de fondo
    private Music music;
    private String musicName;

    public Sfx() {
        for (Id id : Id.values()) sounds[id.ordinal()] = load(id.file);
        wind = load("viento");
    }

    private static Sound load(String name) {
        try {
            return Gdx.audio.newSound(Gdx.files.internal("sonidos/" + name + ".wav"));
        } catch (RuntimeException e) {
            Gdx.app.error("Sfx", "No se pudo cargar sonidos/" + name + ".wav: " + e.getMessage());
            return null;
        }
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) stopWind();
    }

    public boolean isMusicEnabled() { return musicEnabled; }

    public void setMusicEnabled(boolean on) {
        musicEnabled = on;
        if (music == null) return;
        if (on) { if (!music.isPlaying()) music.play(); }
        else music.pause();
    }

    /** Modo de sonido para el botón del menú: 0 = todo, 1 = solo efectos (sin música), 2 = silencio. */
    public int getMode() {
        if (!enabled) return 2;
        return musicEnabled ? 0 : 1;
    }

    /** Pasa al siguiente modo (todo -> sin música -> silencio -> todo) y devuelve el nuevo. */
    public int nextMode() {
        int mode = (getMode() + 1) % 3;
        setEnabled(mode != 2);
        setMusicEnabled(mode == 0);
        return mode;
    }

    /**
     * Música de fondo en bucle (assets/musica/{name}.ogg). Si ya suena esa misma, no la reinicia.
     * Con la música apagada solo se deja cargada: suena en cuanto se vuelva a activar.
     */
    public void playMusic(String name) {
        if (name == null) return;
        if (name.equals(musicName) && music != null) {
            if (musicEnabled && !music.isPlaying()) music.play();
            return;
        }
        releaseMusic();
        musicName = name;
        try {
            music = Gdx.audio.newMusic(Gdx.files.internal("musica/" + name + ".ogg"));
            music.setLooping(true);
            music.setVolume(MUSIC_VOLUME);
            if (musicEnabled) music.play();
        } catch (RuntimeException e) {
            Gdx.app.error("Sfx", "No se pudo cargar musica/" + name + ".ogg: " + e.getMessage());
            music = null;
        }
    }

    private void releaseMusic() {
        if (music != null) {
            music.stop();
            music.dispose();
            music = null;
        }
        musicName = null;
    }

    public void play(Id id) {
        play(id, 1f, 1f);
    }

    /** Reproduce con volumen (0..1) y tono (1 = normal; 0.5..2). */
    public void play(Id id, float volume, float pitch) {
        Sound s = sounds[id.ordinal()];
        if (!enabled || s == null) return;
        s.play(MathUtils.clamp(volume, 0f, 1f), MathUtils.clamp(pitch, 0.5f, 2f), 0f);
    }

    /** Igual que play pero con un poco de variación de tono, para que no suene siempre idéntico. */
    public void playVaried(Id id, float volume) {
        play(id, volume, MathUtils.random(0.92f, 1.08f));
    }

    /** Viento de fondo en bucle. strength01 = 0 lo apaga; 1 = tan fuerte como el máximo del mundo. */
    public void setWind(float strength01) {
        if (!enabled || wind == null || strength01 <= 0.01f) {
            stopWind();
            return;
        }
        float volume = WIND_MAX_VOLUME * MathUtils.clamp(strength01, 0f, 1f);
        if (windId == -1) windId = wind.loop(volume);
        else wind.setVolume(windId, volume);
    }

    public void stopWind() {
        if (wind != null && windId != -1) wind.stop(windId);
        windId = -1;
    }

    @Override
    public void dispose() {
        stopWind();
        releaseMusic();
        for (Sound s : sounds) if (s != null) s.dispose();
        if (wind != null) wind.dispose();
    }
}
