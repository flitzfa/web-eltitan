Etapa 6: Integración Firebase, GitHub Images, Ventas/WhatsApp y tests unitarios (`app-android/`)

Contexto:
Ya terminamos toda la Parte 1 (Web + Panel Admin PWA) y la Etapa 5 (base de la app Android `app-android/` con paquete `com.eltitan.admin`, tema de El Titán y `assembleDebug` verde).
En esta última etapa dejamos la app Android 100% alineada con la web de **El Titán** y con los tests unitarios pasando.

IMPORTANTE: Trabajá directamente en `master` dentro de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan\app-android\`. Podés leer `src/js/cart.js` y `src/js/firebase-config.js` de la raíz como referencia del formato exacto de WhatsApp y config de la web, pero **NO modifiques ningún archivo de la web**.

Tarea:
1. **Configuración por `.env` / `BuildConfig` (`FirebaseConfigManager.kt`, `app-android/.env.example`, `app-android/app/build.gradle.kts`):**
   - Asegurá que `FirebaseConfigManager.kt` lea las credenciales desde `BuildConfig` (vía el plugin `secrets` desde `.env` / `.env.example`): `FIREBASE_API_KEY`, `FIREBASE_PROJECT_ID`, `FIREBASE_APP_ID`, `FIREBASE_STORAGE_BUCKET`, `FIREBASE_GCM_SENDER_ID`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `GITHUB_IMAGES_REPO`, `GITHUB_IMAGES_BRANCH`, `APP_UPDATE_REPO`.
   - Actualizá `app-android/.env.example` con todas esas claves y valores placeholder claros (por ejemplo `GITHUB_IMAGES_REPO=flitzfa/eltitan-imagenes`, `GITHUB_IMAGES_BRANCH=main`, `APP_UPDATE_REPO=flitzfa/web-eltitan`).
   - Si faltan las claves de Firebase en `.env`, la app no debe crashear al iniciar: manejá el estado de forma segura mostrando un aviso claro en la UI si `FirebaseConfigManager` no está configurado.
2. **Subida de imágenes (`GitHubImageStore.kt`):**
   - Usá `BuildConfig.GITHUB_IMAGES_REPO` (fallback `"flitzfa/eltitan-imagenes"`) y `BuildConfig.GITHUB_IMAGES_BRANCH` (fallback `"main"`) para subir fotos y armar las URLs de GitHub Pages / jsDelivr / raw, manteniendo la lectura del token desde Firestore `config/github` (`token`), 100% compatible con la web.
3. **Parser de pedidos de WhatsApp (`WhatsAppOrderParser.kt`):**
   - Leé `src/js/cart.js` en la raíz del proyecto para ver el formato exacto que genera el carrito web de El Titán (`¡Hola *El Titán*! 🎈 Quiero hacer el siguiente pedido:`, ítems numerados, `(Ref: SKU)`, variante, cantidad, subtotal, `*Total estimado: $...*`).
   - Adaptá `WhatsAppOrderParser.kt` para que parsee sin fallas tanto pedidos del carrito web de El Titán (con y sin SKU, con y sin variante, precios con punto de miles argentino como `$ 12.500`) como pedidos escritos de forma similar.
4. **Actualizador (`AppUpdater.kt`):**
   - Usá `BuildConfig.APP_UPDATE_REPO` (fallback `"flitzfa/web-eltitan"`) y nombre de archivo APK `"ElTitan-Admin.apk"`, sin ningún resto de repositorios anteriores.
5. **Arreglar `testDebugUnitTest` y agregar tests de `WhatsAppOrderParser`:**
   - Investigá y arreglá el problema de classpath que hacía fallar `.\gradlew.bat testDebugUnitTest` con `ClassNotFoundException` en Etapa 5.
   - Escribí/actualizá tests unitarios completos para `WhatsAppOrderParser` cubriendo el formato real de `src/js/cart.js` (múltiples productos, SKU, variante, formato de precio ARS) y casos borde.
6. **Documentación (`app-android/README.md`):**
   - Creá `app-android/README.md` con instrucciones claras para configurar `app-android/.env` desde `.env.example`, compilar con `.\gradlew.bat assembleDebug` (indicando el `JAVA_HOME` si aplica) y correr los tests con `.\gradlew.bat testDebugUnitTest`.

Criterio de terminado:
- Dentro de `app-android\`:
  - `.\gradlew.bat assembleDebug` termina con código 0 y genera `app\build\outputs\apk\debug\app-debug.apk`.
  - `.\gradlew.bat testDebugUnitTest` termina con código 0 y todos los tests unitarios pasan.
- 0 menciones a `luana`, `luani`, `cosmétic`, `cosmetic`, `maquillaje` en todo `app-android/`.

Reglas:
- No hagas commits de git.
- No toques ningún archivo de la web (raíz, `src/`, `public/`, `index.html`, `admin.html`, `README.md`) ni `.orquestador/`, `.gitignore`, `AGENTS.md`, `PLAN.md`.
- No modifiques nada fuera de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`.
- Cuando termines, respondé con un resumen corto: archivos cambiados, qué arreglaste en los tests y resultado de `assembleDebug` y `testDebugUnitTest`.
