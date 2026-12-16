Etapa 4: Panel de administración web y documentación de despliegue

Contexto:
Estamos construyendo **El Titán** (*Cotillón & Decoración*), e-commerce costo $0 (Vite + Vanilla JS ES Modules + Firebase).
Ya están aprobadas las Etapas 1, 2 y 3 (base web/PWA, identidad visual y catálogo/carrito/WhatsApp con modo demo).
En esta etapa cerramos la **Parte 1 (Web)** revisando y puliendo el panel de administración (`admin.html`, `src/js/admin/*.js`, `src/css/admin/*.css`) y agregando un `README.md` propio de El Titán con la guía clara para conectar Firebase, el repo de imágenes en GitHub y desplegar en GitHub Pages.

IMPORTANTE: Trabajá directamente en `master` en `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`. No uses worktree ni toques archivos fuera de esta carpeta.

Tarea:
1. **Auditar y pulir `admin.html` y `src/js/admin/{main,auth,categories,products}.js`:**
   - Revisá todos los textos, placeholders, ejemplos de categorías/productos/variantes (por ej. si hay ejemplos tipo "Labial", "Rubor", "Tono", cambialos por ejemplos de cotillón/decoración como "Globos", "Color / Modelo", "Dorado", "Fucsia", "ET-001").
   - Verificá que `src/js/admin/products.js` use `GITHUB_IMAGES_REPO`, `GITHUB_IMAGES_BRANCH` (si corresponde) y `GITHUB_IMAGES_PAGES_BASE` desde `src/js/firebase-config.js` (sin ningún repo ni usuario hardcodeado), y que si falta `config/github` (el token) en Firestore muestre un mensaje claro indicando cómo cargarlo.
   - Verificá que `src/js/admin/auth.js`, `categories.js` y `products.js` manejen limpio el caso de `getDb() === null` (cuando todavía no existe `.env`), sin errores no capturados en consola al abrir `/admin.html`.
   - Verificá que la validación de formularios (nombre, precio, categoría, SKU opcional, variantes con foto perezosa) funcione limpia y que no haya referencias a `luana`/`luani`/`cosmética`/`maquillaje` ni problemas de UTF-8/mojibake.
2. **Crear `README.md` en la raíz del proyecto:**
   - Documentación concisa y práctica para **El Titán — Cotillón & Decoración**:
     - Cómo correr localmente (`npm install`, `npm run dev`) — aclarando que sin `.env` levanta con catálogo de demostración.
     - Cómo configurar `.env` a partir de `.env.example` (`VITE_WHATSAPP_NUMBER`, variables `VITE_FIREBASE_*`, `VITE_GITHUB_IMAGES_REPO`, `VITE_GITHUB_IMAGES_BRANCH`, `VITE_ENABLE_STOCK`).
     - Pasos exactos en Firebase Console (publicar `firestore.rules`, crear usuario admin en Auth, crear doc `admins/<UID>`, crear doc `config/github` con `{ token: "..." }` para el repo de imágenes).
     - Cómo publicar en producción (`npm run deploy` → GitHub Pages rama `gh-pages`).
3. **Verificación:**
   - Corré `npm run build` y verificá que genera `dist/index.html` y `dist/admin.html` con código 0.
   - Probá `/admin.html` en navegador (sin `.env`) para confirmar que carga el login estilizado de El Titán, muestra el aviso claro de que falta configurar Firebase y tiene **0 errores JS en consola**.

Criterio de terminado:
- `npm run build` termina con código 0 y genera `dist/index.html` y `dist/admin.html`.
- `/admin.html` carga sin errores en consola sin `.env` y con todos los textos/placeholders adaptados a cotillón y decoración.
- `README.md` creado en la raíz con la guía de configuración y despliegue de El Titán.
- 0 menciones a `luana`, `luani`, `cosmétic`, `cosmetic`, `maquillaje`, `labial` o `rubor` en `admin.html`, `src/js/admin/` y `README.md`.

Reglas:
- No hagas commits de git.
- No toques ningún archivo fuera de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan` ni dentro de `.orquestador/`.
- No modifiques `.gitignore`, `AGENTS.md` ni `PLAN.md`.
- Cuando termines, respondé con un resumen corto: archivos cambiados, qué probaste y resultado de `npm run build`.
