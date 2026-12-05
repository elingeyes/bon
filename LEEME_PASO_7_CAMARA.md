# MasterBon - Paso 7: control por camara (CameraX + ML Kit Pose Detection)

El juego usa a la vez el dedo y la camara frontal. Si no hay permiso, hay poca luz o falla la camara, el dedo sigue funcionando.

## Como se juega con la camara
1. Colocate de modo que se vea tu torso y un brazo completo (a 1-2 metros, con buena luz).
2. LEVANTA la mano por encima del hombro y mantenla quieta ~0,4 s (se fija el "ancla").
3. APUNTA: aleja la mano del ancla. Se lanza en sentido contrario (igual que arrastrar hacia atras con el dedo).
   La distancia define la fuerza.
4. LANZA: vuelve la mano hacia el ancla con un movimiento rapido.
5. CANCELA: baja la mano por debajo del hombro.
Usa el brazo que tengas mas alto (diestro o zurdo, sin menu). Tras lanzar hay que bajar la mano para volver a empezar.

## Archivos
- core/.../input/ArmGestureTracker.java    logica del gesto (Java puro, sin Android)
- core/.../input/CompositeGestureSource.java  junta dedo + camara
- android/.../PoseGestureSource.java       CameraX + ML Kit -> ArmGestureTracker -> GestureBridge
- android/.../AndroidLauncher.java         permisos, ciclo de vida y arranque
- android/build.gradle, AndroidManifest.xml  dependencias y permiso CAMERA

## Ajustes (constantes en ArmGestureTracker)
- STEADY_MS            tiempo quieto para armarse (400)
- MIN_PULL / MAX_PULL  distancia (en largos de brazo) para empezar a apuntar y para fuerza 1 (0.10 / 0.60)
- RELEASE_SPEED        velocidad de vuelta que cuenta como "soltar" (2.5)
- RAISE_ABOVE_SHOULDER y CANCEL_BELOW_SHOULDER  umbrales de altura de la mano
Si lanza sin querer: sube RELEASE_SPEED. Si cuesta lanzar: bajalo. Si cuesta armarse: baja STEADY_MS.
Modelo de pose mas preciso (algo mas lento): cambia a com.google.mlkit:pose-detection-accurate y PoseDetectorOptions de 'accurate'.
