package com.masterbon.game.android;

import android.content.Context;
import android.graphics.PointF;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseDetection;
import com.google.mlkit.vision.pose.PoseDetector;
import com.google.mlkit.vision.pose.PoseLandmark;
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions;
import com.masterbon.game.input.ArmGestureTracker;
import com.masterbon.game.input.GestureBridge;
import com.masterbon.game.input.GestureData;
import com.masterbon.game.input.GestureSource;
import com.masterbon.game.input.GestureStatus;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Control por cámara: la cámara frontal (CameraX) alimenta ML Kit Pose Detection, que localiza hombro, codo y
 * muñeca; {@link ArmGestureTracker} (en core, probado sin Android) convierte el brazo en apuntar / lanzar, y el
 * resultado se publica en un {@link GestureBridge} que el juego consulta desde su hilo de render.
 *
 * Uso: crear una vez, pasar {@link #getSource()} al juego (junto al táctil), y llamar a {@link #start()} cuando
 * haya permiso de cámara y a {@link #stop()} al cerrar. No muestra vista previa: solo analiza imágenes.
 */
public final class PoseGestureSource {
    private static final String TAG = "PoseGesture";
    /** Confianza mínima de ML Kit para fiarnos de un punto del cuerpo (0..1). */
    private static final float MIN_LIKELIHOOD = 0.3f;

    private final Context context;
    private final LifecycleOwner owner;
    private final GestureBridge bridge = new GestureBridge();
    private final ArmGestureTracker tracker = new ArmGestureTracker(true); // cámara frontal = espejo

    private ExecutorService executor;
    private PoseDetector detector;
    private ProcessCameraProvider cameraProvider;
    private volatile boolean running;

    // Brazo en uso: 0 = ninguno, 1 = izquierdo, 2 = derecho. Solo cambia cuando no hay gesto en curso.
    private int armInUse;
    private final float[] leftArm = new float[6];   // sx, sy, ex, ey, wx, wy
    private final float[] rightArm = new float[6];

    public PoseGestureSource(Context context, LifecycleOwner owner) {
        this.context = context.getApplicationContext();
        this.owner = owner;
    }

    /** Fuente que se entrega al juego. Segura de consultar aunque la cámara aún no haya arrancado. */
    public GestureSource getSource() {
        return bridge;
    }

    /** Arranca la cámara y la detección. Llamar desde el hilo principal y SOLO con permiso de cámara concedido. */
    public void start() {
        if (running) return;
        running = true;
        GestureStatus.set(GestureStatus.STARTING);
        executor = Executors.newSingleThreadExecutor();
        detector = PoseDetection.getClient(new PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE) // modo vídeo: sigue a la persona entre frames
            .build());

        final ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(context);
        future.addListener(new Runnable() {
            @Override public void run() {
                try {
                    cameraProvider = future.get();
                    bind();
                } catch (ExecutionException e) {
                    Log.e(TAG, "No se pudo iniciar la cámara: " + e.getMessage());
                    GestureStatus.set(GestureStatus.ERROR);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (RuntimeException e) {
                    Log.e(TAG, "No se pudo enlazar la cámara: " + e.getMessage());
                    GestureStatus.set(GestureStatus.ERROR);
                }
            }
        }, ContextCompat.getMainExecutor(context));
    }

    private void bind() {
        if (!running || cameraProvider == null) return;
        ImageAnalysis analysis = new ImageAnalysis.Builder()
            // Si ML Kit va más lento que la cámara se descartan frames viejos: nunca se acumula retraso.
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build();
        analysis.setAnalyzer(executor, new ImageAnalysis.Analyzer() {
            @Override public void analyze(@NonNull ImageProxy image) {
                PoseGestureSource.this.analyze(image);
            }
        });
        cameraProvider.unbindAll();
        cameraProvider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, analysis);
        Log.i(TAG, "Cámara frontal y detección de pose iniciadas");
        GestureStatus.set(GestureStatus.NO_PERSON);
    }

    /** Libera cámara y detector. Llamar al cerrar la actividad. */
    public void stop() {
        if (!running) return;
        running = false;
        if (cameraProvider != null) cameraProvider.unbindAll();
        if (detector != null) detector.close();
        if (executor != null) executor.shutdown();
        tracker.reset();
        bridge.publish(GestureData.IDLE);
        GestureStatus.set(GestureStatus.OFF);
    }

    // ------------------------------------------------------------------ análisis (hilo del executor)

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void analyze(@NonNull final ImageProxy proxy) {
        android.media.Image media = proxy.getImage();
        if (media == null || !running) {
            proxy.close();
            return;
        }
        InputImage input = InputImage.fromMediaImage(media, proxy.getImageInfo().getRotationDegrees());
        detector.process(input)
            .addOnSuccessListener(executor, new com.google.android.gms.tasks.OnSuccessListener<Pose>() {
                @Override public void onSuccess(Pose pose) { onPose(pose); }
            })
            .addOnFailureListener(executor, new com.google.android.gms.tasks.OnFailureListener() {
                @Override public void onFailure(@NonNull Exception e) {
                    Log.e(TAG, "ML Kit falló: " + e.getMessage());
                    publishLost();
                }
            })
            .addOnCompleteListener(executor, new com.google.android.gms.tasks.OnCompleteListener<Pose>() {
                @Override public void onComplete(@NonNull com.google.android.gms.tasks.Task<Pose> task) {
                    proxy.close(); // sin esto la cámara se queda sin frames
                }
            });
    }

    private void onPose(Pose pose) {
        boolean leftOk = readArm(pose, PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW,
            PoseLandmark.LEFT_WRIST, leftArm);
        boolean rightOk = readArm(pose, PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW,
            PoseLandmark.RIGHT_WRIST, rightArm);

        // Con un gesto en curso se mantiene el mismo brazo; si no, se elige el que tenga la mano más alta
        // (en la imagen, "más alta" = menor Y). Así sirve igual para diestros y zurdos, sin menú.
        if (tracker.getStage() == 0) {
            int choice = 0;
            if (leftOk && rightOk) choice = leftArm[5] <= rightArm[5] ? 1 : 2;
            else if (leftOk) choice = 1;
            else if (rightOk) choice = 2;
            armInUse = choice;
        }

        float[] a = armInUse == 1 && leftOk ? leftArm : (armInUse == 2 && rightOk ? rightArm : null);
        long now = SystemClock.elapsedRealtime();
        GestureData data = a == null
            ? tracker.update(now, false, 0f, 0f, 0f, 0f, 0f, 0f)
            : tracker.update(now, true, a[0], a[1], a[2], a[3], a[4], a[5]);
        bridge.publish(data);
        if (a == null) GestureStatus.set(GestureStatus.NO_PERSON);
        else {
            int stage = tracker.getStage();
            GestureStatus.set(stage == 2 ? GestureStatus.AIMING
                : stage == 1 ? GestureStatus.HOLD_STILL : GestureStatus.RAISE_HAND);
        }
    }

    private void publishLost() {
        GestureStatus.set(GestureStatus.NO_PERSON);
        bridge.publish(tracker.update(SystemClock.elapsedRealtime(), false, 0f, 0f, 0f, 0f, 0f, 0f));
    }

    /** Rellena out = {hombroX, hombroY, codoX, codoY, muñecaX, muñecaY}. false si falta algún punto fiable. */
    private static boolean readArm(Pose pose, int shoulderType, int elbowType, int wristType, float[] out) {
        PoseLandmark s = pose.getPoseLandmark(shoulderType);
        PoseLandmark e = pose.getPoseLandmark(elbowType);
        PoseLandmark w = pose.getPoseLandmark(wristType);
        if (s == null || e == null || w == null) return false;
        if (s.getInFrameLikelihood() < MIN_LIKELIHOOD || e.getInFrameLikelihood() < MIN_LIKELIHOOD
            || w.getInFrameLikelihood() < MIN_LIKELIHOOD) return false;
        PointF ps = s.getPosition();
        PointF pe = e.getPosition();
        PointF pw = w.getPosition();
        out[0] = ps.x; out[1] = ps.y;
        out[2] = pe.x; out[3] = pe.y;
        out[4] = pw.x; out[5] = pw.y;
        return true;
    }
}
