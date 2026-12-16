Etapa 2: Identidad visual y diseño para cotillón y decoración

Contexto:
Estamos construyendo **El Titán** (*Cotillón & Decoración*), un e-commerce costo $0 (catálogo público + panel admin web como PWA con Vite).
En la Etapa 1 ya quedó portada la base de `web luani` a `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan` y `npm run build` pasa sin errores, pero los estilos CSS todavía conservan la paleta lila/ciruela de cosmética (`#faf8fb`, `#a61e56`, `#1e1320`).

IMPORTANTE: Trabajá directamente en el checkout actual (`C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`), no hace falta modificar nada fuera de esta carpeta.

Tarea:
Rediseñá la identidad visual de **El Titán** para que se sienta festiva, luminosa, moderna y comercial (ideal para cotillón, globos, velas, descartables y decoración de fiestas), aplicando cambios en `src/css/main.css`, `src/css/admin/base/admin-variables.css`, `src/css/admin/components/*.css`, `index.html` y `admin.html`:
1. **Paleta de colores en `src/css/main.css` (`:root`) y `src/css/admin/base/admin-variables.css` (`:root`):**
   - Fondo principal marfil cálido: `--bg: #fffbf7` (y `--color-cream: #fffbf7`).
   - Superficies: `--surface: #ffffff`, `--surface-subtle: #fff2e8` (o `#fdf3ec`).
   - Tinta principal y secundaria: `--ink: #1f1a24`, `--ink-secondary: #4a3f52`, `--muted: #6e6276`.
   - Acento principal coral-fucsia festivo: `--accent: #e11d68`, `--accent-hover: #be1256`, `--accent-soft: #ffe4ee`.
   - Acento secundario dorado cálido: `--gold: #d97706`, `--gold-soft: #fef3c7` (usalo en detalles sutiles: badges destacados, subrayados/bordes, acentos festivos).
   - Acento terciario violeta suave: `--violet: #7c3aed`, `--violet-soft: #f3e8ff` (para etiquetas/pills secundarias o estados).
   - Bandas oscuras / footer: `--band-dark: #23192d`, `--footer-dark: #17101f`.
   - Actualizá cualquier color hardcodeado (`rgba(166, 30, 86, ...)`, `#faf8fb`, `#a61e56`, `#f2edf4`, etc.) en `src/css/main.css` y `src/css/admin/` para que todo sea 100% coherente con la nueva paleta y mantenga buen contraste WCAG AA.
2. **Hero, secciones y microcopy de `index.html`:**
   - Revisá el hero, subtítulos, badges, textos de búsqueda, mensajes de estado vacío y footer para que hablen genuinamente de **El Titán — Cotillón & Decoración** (cumpleaños, eventos, globos, decoración, fiestas, pedidos por WhatsApp).
   - Agregá un detalle visual festivo sutil y elegante en el hero (por ejemplo un degradado cálido suave con toques coral/dorado/violeta o patrón sutil de confeti en CSS puro, sin recargar ni perder legibilidad).
   - Asegurate de que las cards de productos dejen que la foto sea la protagonista, con buena jerarquía para título, SKU, precio y botón de sumar al carrito.
3. **Panel admin (`admin.html` y `src/css/admin/`):**
   - Alinear `admin-variables.css`, `login.css` y `dashboard.css` con la paleta de El Titán (`#fffbf7`, `#e11d68`, `#d97706`, `#1f1a24`).
4. **Limpieza:**
   - Eliminá el comentario residual de `src/css/main.css` línea 613 (`/* Category Tabs: soft cosmetic... */`) y verificá que no quede ninguna palabra de cosmética/maquillaje/Luana en HTML ni CSS.
5. **Verificación:**
   - Corré `npm run build` y verificá que compila limpio sin errores.

Criterio de terminado:
- `npm run build` termina con código 0 y genera `dist/index.html` y `dist/admin.html`.
- 0 menciones a `luana`, `luani`, `cosmétic`, `cosmetic` o `maquillaje` en `index.html`, `admin.html` y `src/`.
- Las variables de color en `src/css/main.css` y `src/css/admin/base/admin-variables.css` reflejan la paleta de El Titán (`#fffbf7`, `#e11d68`, `#d97706`, `#1f1a24`).

Reglas:
- No hagas commits de git.
- No toques ningún archivo fuera de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan` ni dentro de `.orquestador/`.
- No modifiques `.gitignore`, `AGENTS.md` ni `PLAN.md`.
- Cuando termines, respondé con un resumen corto: archivos cambiados, qué cambiaste en lo visual y resultado de `npm run build`.
