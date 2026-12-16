Etapa 1: Base del proyecto web y estructura

Contexto:
Estamos construyendo **El Titán** (Cotillón & Decoración), un e-commerce costo $0 (catálogo público + panel admin web como PWA con Vite, Vanilla JS ES Modules, CSS modular y Firebase).
El repositorio `web-eltitan` está recién inicializado y todavía no tiene código de la web.

Referencias (SOLO LECTURA — NO modificar absolutamente nada ahí):
- `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web luani`

Tarea:
Tomando como base la arquitectura y los archivos de `web luani`, creá la estructura base del proyecto web en la raíz de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`:
1. `package.json`:
   - `name`: `"web-eltitan"`
   - Mismos scripts (`dev`, `build`, `preview`, `deploy`) y mismas devDependencies (`gh-pages`, `vite`, `vite-plugin-pwa`).
   - Actualizá las URLs de `repository`/`bugs`/`homepage` a `flitzfa/web-eltitan`.
2. `vite.config.js`:
   - `base: '/web-eltitan/'`
   - `VitePWA` con manifest para **El Titán**:
     - `name: 'El Titán — Cotillón & Decoración'`
     - `short_name: 'El Titán'`
     - `description: 'Catálogo de cotillón, decoración y artículos para fiestas'`
     - `theme_color: '#fffbf7'`
     - `background_color: '#fffbf7'`
     - `start_url: '/web-eltitan/'`
     - Mismos `icons` (`android-chrome-192x192.png`, `android-chrome-512x512.png`).
   - `build.rollupOptions.input`: `main: 'index.html'`, `admin: 'admin.html'`.
3. `.env.example`:
   - Basado en el de `web luani`, agregando `VITE_GITHUB_IMAGES_REPO="flitzfa/eltitan-imagenes"` y `VITE_GITHUB_IMAGES_BRANCH="main"` para que el repo de imágenes no quede hardcodeado en el código.
4. `firestore.rules` y `firebase.json`:
   - Copiados y adaptados de `web luani` (revisando que no mencionen Luana).
5. `index.html`, `admin.html` y toda la estructura inicial de `src/` (`src/css/...` y `src/js/...`):
   - Portá los archivos de `web luani` a la raíz de `web-eltitan`, reemplazando todos los títulos, metadatos, textos visibles y referencias de "Maquillajes Luana" / "Luana" / `web-luani` / `luana-imagenes` por **El Titán** / `web-eltitan` / `import.meta.env.VITE_GITHUB_IMAGES_REPO || 'flitzfa/eltitan-imagenes'`.
   - En `src/js/firebase-config.js`, asegurá que si faltan variables de `.env` (por ejemplo en pruebas locales sin Firebase configurado aún), la app no rompa la compilación ni tire un crash sin mensaje claro.
6. `public/`:
   - Generá íconos placeholder prolijos para El Titán (favicon SVG/PNG y `android-chrome-192x192.png`, `android-chrome-512x512.png`, `apple-touch-icon.png`, `favicon-32x32.png`, `favicon-16x16.png`, `favicon.ico`) con las iniciales "ET" sobre fondo coral-fucsia `#e11d68` y texto blanco/dorado (podés generarlos con un script rápido de Node/Python y borrar el script temporal al terminar).
7. Corré `npm install` y `npm run build` para comprobar que todo compila limpio.

Criterio de terminado:
- `npm run build` termina con código 0 y genera `dist/index.html` y `dist/admin.html`.
- No queda ninguna mención a `luana`, `luani`, `cosmética` o `maquillaje` en `index.html`, `admin.html`, `vite.config.js`, `package.json`, ni en `src/`.

Reglas:
- No hagas commits de git.
- No toques ningún archivo fuera de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan` ni dentro de `.orquestador/`.
- No modifiques `.gitignore`, `AGENTS.md` ni `PLAN.md`.
- Cuando termines, respondé con un resumen corto: archivos creados y resultado de `npm run build`.
