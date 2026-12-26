# Dominó Táctico — APK Android 100% Nativo

Aplicación Android nativa escrita en **Kotlin y Jetpack Compose** (sin WebView), compatible con **Android 8.0 (API 26) hasta Android 17 (API 37)**.

## Cómo compilar el APK en GitHub Actions

1. Sube este proyecto a un repositorio de GitHub.
2. Ve a la pestaña **Actions** en GitHub.
3. Selecciona el flujo **Compilar APK Nativo (Android 8-17)**.
   - Se ejecuta automáticamente en cada `push` a `main` o `master` que modifique `android/` o `.github/workflows/build-apk.yml`.
   - También puedes lanzarlo manualmente con **Run workflow**.
4. Cuando termine en verde, abre la ejecución y descarga el artefacto **`domino-tactico-debug-apk`** (`domino-tactico-debug.apk`).
5. Instala el APK en tu celular Android (habilitando *Instalar aplicaciones desconocidas* si el sistema lo solicita).

## Características incluidas

- Interfaz **100% nativa** adaptada a vertical y horizontal (*edge-to-edge*, rotación automática).
- Icono adaptativo y **Splash Screen** nativa de dominó `[6|6]`.
- Trazado serpiente **Boustrophedon** garantizado sin solapamientos hasta 28 fichas con numeración consecutiva `1..28`.
- **Zoom con pellizco**, arrastre y doble toque para re-centrar en el paño.
- **Guardado automático** y botón *Continuar Partida*.
- Audio procedimental nativo (`AudioTrack`) y vibración háptica (`VibrationEffect`).
- Modos **4 Manos** y **Bots IA (Fácil / Medio / Experto)** con velocidad configurable.
- Reglas tradicionales activables: Capicúa (+25), Paso Corrido (+25), Pase Forzado (+10), Chuchazo `[0|0]` (+20) y metas de 100/150/200 tantos.
- Panel Táctico (*Jugadas*, *Pintas 0–6*, *Historial*), deshacer/rehacer ilimitado e intercambio de fichas.
- Pruebas unitarias JUnit ejecutadas automáticamente antes de compilar el APK.
