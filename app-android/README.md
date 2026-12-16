# El Titán Admin — App Android

Aplicación Android nativa (Kotlin + Jetpack Compose + MVVM) para administrar el catálogo, categorías, fotos y ventas de **El Titán — Cotillón & Decoración**, sincronizada con la misma base de datos Firebase y el mismo repositorio de imágenes que la web.

## Requisitos

- JDK 17–25 (en esta PC: `C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot`).
- Android SDK (`sdk.dir` en `app-android/local.properties`, archivo ignorado por git).

## 1. Configurar `.env`

Copiá `.env.example` a `.env` dentro de `app-android/` y completá las credenciales reales de Firebase, el usuario admin y los repos de GitHub:

```powershell
Copy-Item .env.example .env
```

Variables principales:
- `VITE_FIREBASE_API_KEY`, `VITE_FIREBASE_AUTH_DOMAIN`, `VITE_FIREBASE_PROJECT_ID`, `VITE_FIREBASE_STORAGE_BUCKET`, `VITE_FIREBASE_MESSAGING_SENDER_ID`, `VITE_FIREBASE_APP_ID`
- `ELTITAN_ADMIN_EMAIL`, `ELTITAN_ADMIN_PASSWORD`
- `VITE_GITHUB_IMAGES_REPO` (ej. `flitzfa/eltitan-imagenes`) y `VITE_GITHUB_IMAGES_BRANCH` (`main`)
- `ELTITAN_UPDATES_REPO` (ej. `flitzfa/web-eltitan`)

El token de GitHub para subir fotos **no va en `.env`**: se lee desde Firestore (`config/github`, campo `token`), igual que en el panel admin web.

## 2. Compilar el APK

```powershell
cd app-android
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot"
.\gradlew.bat assembleDebug
```

El APK queda en `app-android\app\build\outputs\apk\debug\app-debug.apk`.

## 3. Correr tests unitarios

En Windows, si la carpeta del proyecto tiene caracteres con tilde (como `Páginas`), Gradle codifica mal el `@argfile` del classpath al lanzar los tests. Usá el script incluido que ejecuta los tests en una copia temporal ASCII (`%USERPROFILE%\.eltitan-admin\workdir`):

```powershell
cd app-android
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot"
.\scripts\test-unitarios.ps1
```
