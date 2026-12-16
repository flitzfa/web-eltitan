# PLAN DEL PROYECTO — El Titán (Cotillón y Decoración)

## Proyecto

**Qué es:** Ecosistema e-commerce costo $0 para **El Titán** (venta de artículos de cotillón, decoración, fiestas y eventos), compuesto por:
1. **Web catálogo + Panel admin web (PWA)** en la raíz del repo: basada en la arquitectura de `web luani` (Vanilla JS ES Modules + CSS nativo modular + Vite + `vite-plugin-pwa` + Firebase Firestore/Auth + carrito por WhatsApp + imágenes en GitHub Pages).
2. **App Android de gestión** en `app-android/`: basada en `maquillajes-luana` (Kotlin + Jetpack Compose + MVVM + Firebase Firestore/Auth + subida de imágenes a GitHub + gestión de productos, categorías y ventas con parser de pedidos de WhatsApp).

**Referencias (SOLO LECTURA):**
- Web de referencia: `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web luani`
- App de referencia: `D:\BACKUP 27-6\Downloads\maquillajes-luana (12) - copia`

## Decisiones confirmadas

- [x] **Nombre comercial:** **El Titán** (subtítulo: *Cotillón & Decoración*).
- [x] **Paleta de colores / estética:** Alegre, moderna y luminosa para que resalten las fotos de productos: fondo crema/marfil suave (`#fffbf7`), superficies blancas (`#ffffff`), tinta oscura (`#1f1a24`), acento principal coral-fucsia festivo (`#e11d68`), acento secundario dorado cálido (`#d97706`) y detalles violeta (`#7c3aed`).
- [x] **Estructura del repo:** Web en la raíz (`index.html`, `admin.html`, `src/`, `public/`, `vite.config.js`, `package.json`) para `npm run deploy` directo a `gh-pages`; App Android en `app-android/`.
- [x] **Servicios (Firebase, GitHub Pages, WhatsApp):** Arrancamos con `.env.example` y placeholders configurables (`VITE_GITHUB_IMAGES_REPO`, `VITE_WHATSAPP_NUMBER`, Firebase) para conectar los servicios reales cuando Fabri los cree.

## Etapas

### Parte 1: Web catálogo + Panel Admin
- [x] **Etapa 1 — Base del proyecto web y estructura**
  - Tarea: armar la estructura Vite + PWA + `index.html` + `admin.html` + `firestore.rules` + `.env.example` + `package.json` + `vite.config.js` en la raíz tomando como base `web luani`, adaptando nombres, rutas (`base: '/web-eltitan/'`), manifest PWA para "El Titán" y sin referencias a Maquillajes Luana.
  - Terminado cuando: `npm install` y `npm run build` pasan sin errores.
- [x] **Etapa 2 — Identidad visual y diseño para cotillón y decoración**
  - Tarea: adaptar estilos en `src/css/` con la paleta de El Titán (marfil `#fffbf7`, coral-fucsia `#e11d68`, dorado `#d97706`, violeta `#7c3aed`), tipografía, hero, cards, badges, categorías, footer y textos al rubro cotillón/decoración, manteniendo responsive en celular y escritorio.
  - Terminado cuando: `npm run build` pasa y se verifica que no queden textos ni estilos de cosmética/Luana.
- [x] **Etapa 3 — Catálogo, filtros, carrito y pedido por WhatsApp**
  - Tarea: adaptar lógica de `src/js/` (Firestore con manejo limpio si faltan credenciales, búsqueda/categorías, carrusel, lightbox, SKU y carrito con mensaje de WhatsApp formateado para "El Titán").
  - Terminado cuando: `npm run build` pasa y el código no tiene referencias a Luana ni errores de consola al abrir en modo dev.
- [x] **Etapa 4 — Panel de administración web**
  - Tarea: adaptar `admin.html`, `src/css/admin/` y `src/js/admin/` (Auth, CRUD de categorías y productos, subida perezosa de imágenes al repo configurable por `.env` / Firestore config).
  - Terminado cuando: `npm run build` pasa (generando `dist/index.html` y `dist/admin.html`) y el panel carga limpio.

### Parte 2: App Android de gestión (`app-android/`)
- [x] **Etapa 5 — Base del proyecto Android y rebranding**
  - Tarea: portar la estructura de `maquillajes-luana` a `app-android/` cambiando `applicationId` (`com.eltitan.admin`), nombre de app ("El Titán Admin"), tema/colores con la paleta de El Titán, strings y `.env.example` (sin hardcodear datos de Luana).
  - Terminado cuando: `.\gradlew.bat assembleDebug` en `app-android/` compila sin errores (o se verifica sintaxis/Gradle si falta SDK).
- [x] **Etapa 6 — Integración Firebase, GitHub Images y Ventas/WhatsApp**
  - Tarea: adaptar `FirebaseConfigManager`, `GitHubImageStore` (repo configurable para El Titán), `WhatsAppOrderParser` (formato de pedido de El Titán) y `AppUpdater`.
  - Terminado cuando: compilación y tests unitarios pasan sin referencias a Luana.

## Bitácora

- **Etapa 1 (aprobada):** Base web Vite + PWA + catálogo + panel admin portada a `web-eltitan` (traída desde worktree `deepai-code/implement-etapa-1`), íconos ET en `public/`, `VITE_GITHUB_IMAGES_REPO` configurable y fix de carga del SDK de Firebase sin `.env`. `npm run build` OK (`dist/index.html` y `dist/admin.html`). Queda 1 comentario CSS (`src/css/main.css:613`) que se limpia en Etapa 2.
- **Etapa 2 (aprobada):** Nueva identidad visual de El Titán (`#fffbf7`, `#e11d68`, `#d97706`, `#7c3aed`, `#1f1a24`) aplicada a catálogo y panel admin, hero con confeti en CSS puro, microcopy de cotillón y decoración, 0 menciones a Luana/cosmética, 0 mojibake, `npm run build` OK (304ms).
- **Etapa 3 (aprobada):** Modo demo automático sin `.env` (`src/js/demo-catalog.js`, 7 productos de cotillón con SVGs propios y banner de vista previa), carrito con `eltitan_cart_v1`, mensaje WhatsApp de El Titán con fallback copiable si falta `VITE_WHATSAPP_NUMBER`. 0 menciones a Luana/cosmética, 0 mojibake, `npm run build` OK (366ms).
- **Etapa 4 (aprobada):** Panel admin pulido para cotillón/decoración (`admin.html`, `src/js/admin/*`, `dashboard.css`), fix de `waitForFirebase()` sin `.env`, validaciones y aviso claro de `config/github`, más `README.md` completo. 0 menciones a Luana/cosmética, 0 mojibake, `npm run build` OK (373ms). Parte 1 (Web) cerrada.
- **Etapa 5 (aprobada):** Proyecto Android portado a `app-android/` (62 archivos limpios), paquete `com.eltitan.admin`, `app_name = El Titán Admin`, paleta de El Titán, credenciales movidas a `.env`/`BuildConfig`, 0 menciones a Luana/cosmética. `.\gradlew.bat assembleDebug` BUILD SUCCESSFUL (`app-debug.apk` generado). Queda resolver classpath de `testDebugUnitTest` en Etapa 6.
- **Etapa 6 (aprobada — cierre del plan):** `FirebaseConfigManager`, `GitHubImageStore`, `AppUpdater` y `WhatsAppOrderParser` alineados a El Titán (formato exacto de `src/js/cart.js`, repos configurables por `.env`/`BuildConfig`), script `app-android/scripts/test-unitarios.ps1` para correr `testDebugUnitTest` en ruta ASCII sin el bug de `@argfile` en `Páginas`, y `app-android/README.md`. *(Nota: DeepAI se cortó por saturación en el último ajuste del regex; el orquestador cerró el fix de grupos en `WhatsAppOrderParser.kt`, el cableado de `BuildConfig` en `GitHubImageStore.kt`/`AppUpdater.kt` y `app-android/README.md`.)* `assembleDebug` OK + `testDebugUnitTest` OK + 0 menciones a Luana/cosmética.
