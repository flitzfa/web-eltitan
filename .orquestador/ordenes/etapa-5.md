Etapa 5: Base del proyecto Android y rebranding (`app-android/`)

Contexto:
Ya terminamos toda la Parte 1 (web catálogo + panel admin PWA) de **El Titán** (*Cotillón & Decoración*) en la raíz de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`.
Ahora arrancamos la Parte 2: portar la app Android de gestión a la subcarpeta `app-android/`.

Referencias (SOLO LECTURA — NO modificar absolutamente nada ahí):
- `D:\BACKUP 27-6\Downloads\maquillajes-luana (12) - copia`

IMPORTANTE: Trabajá directamente en `master` dentro de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan\app-android\`. No uses worktree ni toques archivos de la web en la raíz ni nada fuera de `web-eltitan`.

Tarea:
1. **Copiar y limpiar la base del proyecto Android en `app-android/`:**
   - Copiá desde la referencia a `app-android/` los archivos del proyecto Gradle: `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew`, `gradlew.bat`, `gradle/`, `app/` (excluyendo `app/build/`), `.env.example`.
   - **NO** copies `.gradle/`, `.idea/`, `.kotlin/`, `build/`, `*.apk`, `debug.keystore` ni credenciales reales.
   - Para compilar localmente, podés crear `app-android/local.properties` con `sdk.dir=C\:\\Users\\flitzfa\\AppData\\Local\\Android\\Sdk` (ya está en `.gitignore`, no se sube a git).
   - En `app-android/settings.gradle.kts`, cambiá `rootProject.name` a `"ElTitanAdmin"`.
2. **Rebranding de paquete, app ID y versión (`app-android/app/build.gradle.kts` y código):**
   - `applicationId = "com.eltitan.admin"`
   - `versionCode = 1`, `versionName = "1.0"`
   - `namespace = "com.eltitan.admin"` y mové/actualizá el paquete Kotlin de `com.example` a `com.eltitan.admin` (en `app/src/main/java/com/eltitan/admin/...`, `AndroidManifest.xml`, y cualquier test en `app/src/test/`).
   - En `app-android/app/src/main/res/values/strings.xml`, poné `app_name` = `"El Titán Admin"`.
3. **Tema visual de El Titán (`ui/theme/` y `res/values/`):**
   - Adaptá `Color.kt`, `Theme.kt`, `GlassStyle.kt`, `res/values/colors.xml` y `res/values/themes.xml` a la paleta de **El Titán**:
     - Fondo marfil cálido: `#FFFBF7`
     - Superficie: `#FFFFFF` / `#FFF2E8`
     - Primario coral-fucsia: `#E11D68` (dark `#BE1256`, soft `#FFE4EE`)
     - Secundario dorado cálido: `#D97706` (soft `#FEF3C7`)
     - Terciario violeta: `#7C3AED`
     - Tinta oscura: `#1F1A24`
4. **Textos de pantallas y limpieza de marca:**
   - Revisá todas las pantallas (`MainActivity.kt`, `ProductListScreen.kt`, `ProductFormScreen.kt`, `CategoryManagerDialog.kt`, `SalesScreen.kt`, `SaleFormScreen.kt`, `UpdateDialog.kt`) para reemplazar cualquier texto/título/placeholder de Maquillajes Luana o cosmética (ej. "Labial", "Tono", "Luana") por **El Titán** y ejemplos de cotillón y decoración (ej. "Set de Globos", "Dorado", "ET-001").
   - Dejá `.env.example` limpio y sin claves reales.
   - *(Nota: la adaptación detallada de `FirebaseConfigManager`, `GitHubImageStore`, `WhatsAppOrderParser` y `AppUpdater` se termina y prueba en la Etapa 6, pero asegurá que todo compile limpio desde ya).*
5. **Compilación:**
   - Corré `.\gradlew.bat assembleDebug` dentro de `app-android\` para comprobar que compila sin errores (si hace falta especificar `JAVA_HOME` con el JDK compatible de Android Studio/sistema, usalo e indicalo en el resumen).

Criterio de terminado:
- `.\gradlew.bat assembleDebug` dentro de `app-android\` termina con código 0 y genera el APK debug en `app-android\app\build\outputs\apk\debug\`.
- 0 menciones a `luana`, `luani`, `cosmétic`, `cosmetic`, `maquillaje` en `app-android/app/build.gradle.kts`, `app-android/settings.gradle.kts`, `app-android/app/src/main/res/` y `app-android/app/src/main/java/com/eltitan/admin/ui/`.

Reglas:
- No hagas commits de git.
- No toques ningún archivo de la web (raíz, `src/`, `public/`, `index.html`, `admin.html`) ni `.orquestador/`, `.gitignore`, `AGENTS.md`, `PLAN.md`.
- No modifiques nada fuera de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`.
- Cuando termines, respondé con un resumen corto: estructura creada en `app-android/`, cambios de tema/rebranding y resultado de `.\gradlew.bat assembleDebug`.
