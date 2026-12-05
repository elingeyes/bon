# MasterBon - Paso 8: control por inclinación (acelerómetro)

Nuevo modo de control: gira el móvil para apuntar, mantén un dedo para cargar la fuerza y suelta para lanzar.
Solo aparece en dispositivos con acelerómetro (móviles y tablets). En escritorio no hay botón y todo sigue igual.

## Como aplicarlo
Copia el contenido de esta carpeta sobre tu proyecto (sobrescribe). No hace falta tocar ningun build.gradle ni el manifiesto.

## Como se juega
1. En la pantalla de seleccion pulsa el boton de arriba a la izquierda: "Control: Arrastrar" -> "Control: Inclinar".
2. APUNTA: sujeta el movil en horizontal y giralo como un volante. Nivelado = 45 grados.
   El lado que mira al rival sube = tiro mas alto; baja = tiro mas bajo. Con 30 grados de giro cubres todo el rango (10 a 80).
3. CARGA: manten un dedo pulsado en cualquier parte. La fuerza sube de 25% a 100% en 1,5 s.
   La linea punteada te muestra el tiro, y puedes seguir afinando el angulo mientras cargas.
4. LANZA: suelta el dedo. Un toque muy corto (menos de 0,15 s) no lanza, para evitar tiros por error.
Si cambia el turno mientras mantienes el dedo, la pulsacion se cancela (hay que volver a pulsar).

El modo normal (arrastrar con el dedo y la camara) y el de inclinacion NO funcionan a la vez: en inclinacion
cualquier toque significa "cargar", y la camara se ignora. La eleccion se recuerda hasta cerrar el juego.

## Archivos
NUEVOS (core/.../input/)
  TiltTracker.java        la logica (Java puro, sin libGDX ni Android): ejes, suavizado, carga de fuerza
  TiltGestureSource.java  conecta el acelerometro y los toques con TiltTracker
  ControlSelector.java    elige entre el control normal y el de inclinacion
REEMPLAZAN
  core/.../GameContext.java                  ahora recibe un ControlSelector (sigue exponiendo "gestures")
  core/.../MasterBonGame.java                crea la fuente de inclinacion solo si hay acelerometro
  core/.../screens/GameScreen.java           avisa a quien dispara (hacia donde mira) y muestra la pista del modo activo
  core/.../screens/CharacterSelectScreen.java  boton "Control: ..." (oculto si no hay acelerometro)
  android/.../AndroidLauncher.java           acelerometro explicito y brujula/giroscopio apagados (ahorra bateria)

## Ajustes (constantes en TiltTracker)
- TILT_RANGE_DEG       giro necesario para cubrir todo el rango de angulos (30). Subelo si cuesta ser preciso.
- NEUTRAL_ANGLE_DEG    angulo con el movil nivelado (45).
- MIN_FORCE / CHARGE_SECONDS   fuerza inicial (0.25) y segundos hasta el maximo (1.5).
- MIN_HOLD_SECONDS     toque minimo para que lance (0.15).
- SMOOTHING_SECONDS    suavizado del sensor (0.06). Si el angulo tiembla, subelo; si responde lento, bajalo.
- RELEASE_LOOKBACK_SECONDS   al soltar se usa el angulo de hace 0,10 s, para que el golpe del dedo no mueva la punteria.

## Notas
- Probado: la logica de TiltTracker, TiltGestureSource y ControlSelector con un banco de pruebas (45 comprobaciones:
  las 4 rotaciones de pantalla, carga de fuerza, toque corto, sacudida al soltar, cambio de turno, modo sin acelerometro).
- NO probado en un movil real: la sensibilidad (TILT_RANGE_DEG, SMOOTHING_SECONDS) conviene ajustarla jugando.
- Con el movil casi plano sobre la mesa el angulo no es fiable y se conserva el ultimo.
