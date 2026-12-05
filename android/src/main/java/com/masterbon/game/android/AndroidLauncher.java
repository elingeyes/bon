package com.masterbon.game.android;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.masterbon.game.MasterBonGame;
import com.masterbon.game.input.CompositeGestureSource;
import com.masterbon.game.input.GestureStatus;
import com.masterbon.game.input.TouchGestureSource;

/**
 * Lanza el juego con DOS controles a la vez: el táctil (siempre) y la cámara (si el usuario da permiso).
 * Así, si no hay permiso, hay poca luz o falla la cámara, el dedo sigue funcionando.
 *
 * AndroidApplication es una Activity normal (no un LifecycleOwner), y CameraX necesita uno:
 * por eso esta clase lleva su propio {@link LifecycleRegistry} y lo sincroniza con el ciclo de vida.
 */
public class AndroidLauncher extends AndroidApplication implements LifecycleOwner {
    private static final int REQUEST_CAMERA = 7001;

    private final LifecycleRegistry lifecycleRegistry = new LifecycleRegistry(this);
    private PoseGestureSource pose;

    @NonNull
    @Override
    public Lifecycle getLifecycle() {
        return lifecycleRegistry;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lifecycleRegistry.setCurrentState(Lifecycle.State.CREATED);

        pose = new PoseGestureSource(this, this);
        CompositeGestureSource controls = new CompositeGestureSource(new TouchGestureSource(), pose.getSource());

        AndroidApplicationConfiguration configuration = new AndroidApplicationConfiguration();
        configuration.useImmersiveMode = true; // Recommended, but not required.
        // Sensores: el control por inclinación solo usa el acelerómetro. La brújula (activa por defecto en
        // libGDX) y el giroscopio no se usan, así que se apagan para no gastar batería.
        configuration.useAccelerometer = true;
        configuration.useCompass = false;
        configuration.useGyroscope = false;
        initialize(new MasterBonGame(controls), configuration);

        ensureCameraPermission();
    }

    private void ensureCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            pose.start();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQUEST_CAMERA);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            pose.start();
        } else if (requestCode == REQUEST_CAMERA) {
            GestureStatus.set(GestureStatus.DENIED); // se sigue jugando con el dedo, pero se avisa en pantalla
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        lifecycleRegistry.setCurrentState(Lifecycle.State.STARTED);
    }

    @Override
    protected void onResume() {
        super.onResume();
        lifecycleRegistry.setCurrentState(Lifecycle.State.RESUMED);
    }

    @Override
    protected void onPause() {
        lifecycleRegistry.setCurrentState(Lifecycle.State.STARTED);
        super.onPause();
    }

    @Override
    protected void onStop() {
        lifecycleRegistry.setCurrentState(Lifecycle.State.CREATED);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        lifecycleRegistry.setCurrentState(Lifecycle.State.DESTROYED);
        if (pose != null) pose.stop();
        super.onDestroy();
    }
}
