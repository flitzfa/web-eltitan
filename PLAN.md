# PLAN DEL PROYECTO — El Titán (Cotillón y Decoración)

## Proyecto

**Qué es:** Ecosistema e-commerce costo $0 para el emprendimiento de la mamá de Fabri (venta de artículos de cotillón, decoración, fiestas, etc.), compuesto por:
1. **Web catálogo + Panel admin web (PWA):** basada en la arquitectura de `web luani` (Vanilla JS ES Modules + CSS nativo modular + Vite + `vite-plugin-pwa` + Firebase Firestore/Auth + carrito por WhatsApp + imágenes en GitHub Pages).
2. **App Android de gestión:** basada en `maquillajes-luana` (Kotlin + Jetpack Compose + MVVM + Firebase Firestore/Auth + subida de imágenes a GitHub + gestión de productos, categorías y ventas con parser de pedidos de WhatsApp).

**Referencias (SOLO LECTURA):**
- Web de referencia: `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web luani`
- App de referencia: `D:\BACKUP 27-6\Downloads\maquillajes-luana (12) - copia`

## Decisiones pendientes antes de arrancar (COMPLETAR con Fabri)

- [ ] **Nombre comercial y texto del hero:** ¿"El Titán", "Cotillón El Titán" u otro?
- [ ] **Paleta de colores / estética:** ¿qué colores y estilo visual quiere tu mamá para cotillón y decoración? (ej. festivo/alegre, pastel elegante, dorado/negro, etc.)
- [ ] **Estructura del repo:** ¿todo junto en `web-eltitan` con subcarpetas `web/` y `app/`, o la web en la raíz y la app en una carpeta aparte?
- [ ] **Servicios (Firebase, GitHub Pages, WhatsApp):** confirmar si ya tiene proyecto de Firebase nuevo, repo de imágenes en GitHub y número de WhatsApp (o si arrancamos con `.env.example` / placeholders y lo conectamos al final).

## Etapas propuestas (borrador — ajustar tras confirmar con Fabri)

### Parte 1: Web catálogo + Panel Admin
- [ ] **Etapa 1 — Base del proyecto web y estructura**
  - Tarea: armar la estructura Vite + PWA + `index.html` + `admin.html` + `firestore.rules` + `.env.example` tomando como base `web luani`, adaptando nombres, rutas (`base: '/web-eltitan/'`), manifest PWA y sacando cualquier referencia a Maquillajes Luana.
  - Terminado cuando: `npm install` y `npm run build` pasan sin errores.
- [ ] **Etapa 2 — Identidad visual y diseño para cotillón y decoración**
  - Tarea: adaptar paleta de colores, tipografía, hero, cards, categorías y textos al rubro cotillón/decoración (según estilo elegido por Fabri y su mamá), manteniendo responsive impecable en celular y escritorio.
  - Terminado cuando: `npm run build` pasa y Fabri da el OK visual en `npm run dev`.
- [ ] **Etapa 3 — Catálogo, filtros, carrito y pedido por WhatsApp**
  - Tarea: adaptar lógica de Firestore, búsqueda/categorías, carrusel, lightbox, SKU y carrito con mensaje de WhatsApp formateado para El Titán.
  - Terminado cuando: `npm run build` pasa y flujo completo funciona con datos de prueba / Firebase.
- [ ] **Etapa 4 — Panel de administración web**
  - Tarea: adaptar `admin.html` y módulos `src/js/admin/` (Auth, CRUD de categorías y productos, subida perezosa de imágenes al repo de imágenes de El Titán).
  - Terminado cuando: `npm run build` pasa y el flujo de login + alta/edición funciona.

### Parte 2: App Android de gestión
- [ ] **Etapa 5 — Base del proyecto Android y rebranding**
  - Tarea: portar la estructura de `maquillajes-luana` cambiando `applicationId`, nombre de app, paquete/recursos, íconos, tema/colores y `.env.example` (sin hardcodear datos de Luana).
  - Terminado cuando: `./gradlew assembleDebug` compila sin errores.
- [ ] **Etapa 6 — Integración Firebase, GitHub Images y Ventas/WhatsApp**
  - Tarea: adaptar `FirebaseConfigManager`, `GitHubImageStore` (al repo nuevo de El Titán), `WhatsAppOrderParser` (al formato de mensaje de la web nueva) y `AppUpdater`.
  - Terminado cuando: `./gradlew assembleDebug` + tests unitarios pasan y el APK se instala y conecta correctamente.

## Bitácora

- _Se completará automáticamente a medida que se apruebe cada etapa._
