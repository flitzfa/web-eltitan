Etapa 3: Catálogo, filtros, carrito y pedido por WhatsApp

Contexto:
Estamos construyendo **El Titán** (*Cotillón & Decoración*), e-commerce costo $0 (Vite + Vanilla JS ES Modules + Firebase).
Ya están aprobadas la Etapa 1 (base web/PWA) y la Etapa 2 (identidad visual de El Titán). Ahora toca pulir y dejar 100% funcional la lógica del catálogo público (`src/js/firebase-config.js`, `src/js/main.js`, `src/js/ui.js`, `src/js/cart.js`).

IMPORTANTE: Trabajá directamente en `master` en `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`. No uses worktree ni toques archivos fuera de esta carpeta.

Tarea:
1. **Revisar y asegurar el flujo del catálogo (`src/js/main.js`, `src/js/ui.js`, `src/js/firebase-config.js`):**
   - Verificá que la carga desde Firestore (categorías y productos), la búsqueda por nombre/SKU, el filtrado por categoría, el ordenamiento, el carrusel de novedades ("Recién llegados") y el lightbox de imágenes funcionen sin errores de consola.
   - **Modo demostración automático cuando no hay `.env` de Firebase:** si Firebase no está configurado (`isFirebaseConfigured === false`), en vez de dejar el catálogo vacío, cargá un set chico de **6 a 8 productos de ejemplo de cotillón y decoración** en memoria (por ejemplo: *Set de Globos Metalizados Dorado y Fucsia*, *Guirnalda Feliz Cumpleaños*, *Velas Bengala x6*, *Cortina Metalizada 2x1m*, *Vasos Descartables Pastel x20*, *Banderín Triángulos Multicolor*, con sus categorías: `Globos`, `Decoración`, `Velas`, `Descartables`, SKUs tipo `ET-001`, precios en ARS y placeholders SVG/data-uri lindos para que no haya imágenes rotas).
   - Mostrá un aviso discreto arriba del catálogo SOLO en modo demo (ej.: *"Vista previa con productos de ejemplo — conectá Firebase en `.env` para ver tu catálogo real"*). Cuando sí haya credenciales de Firebase en `.env`, usá 100% Firestore sin tocar los datos demo.
2. **Carrito y pedido por WhatsApp (`src/js/cart.js`):**
   - Revisá que la clave de `localStorage` sea propia de El Titán (por ejemplo `eltitan_cart_v1`, sin restos de nombres anteriores).
   - Verificá que el mensaje de WhatsApp quede prolijo y fácil de parsear después por la app Android:
     - Saludo: `¡Hola *El Titán*! 🎈 Quiero hacer el siguiente pedido:`
     - Lista numerada o con viñetas claras por producto: cantidad, nombre, `(Ref: SKU)` si tiene SKU, y subtotal.
     - Total final en formato ARS claro (`*Total estimado: $...*`).
   - Si falta `VITE_WHATSAPP_NUMBER` en `.env`, en vez de abrir `https://wa.me/?text=...` roto o sin aviso, abrí igual el texto copiable o mostrá un aviso claro en la UI (o permití copiar el pedido al portapapeles como fallback si no hay número configurado).
3. **Limpieza y verificación:**
   - Revisá todos los archivos de `src/js/` (excluyendo `src/js/admin/` que se toca en Etapa 4) para asegurar 0 referencias a Luana/cosmética/tonos/maquillaje y 0 errores de encoding (UTF-8 sin BOM, sin mojibake).
   - Corré `npm run build` y probá la página en modo preview/dev (o headless) verificando 0 errores JS en consola al cargar sin `.env`, filtrar categorías, abrir lightbox y agregar/quitar del carrito.

Criterio de terminado:
- `npm run build` termina con código 0 y genera `dist/index.html` y `dist/admin.html`.
- Sin `.env`, el catálogo muestra los productos demo de cotillón y decoración sin imágenes rotas y con 0 errores en consola; el carrito agrega/actualiza/elimina ítems y arma el mensaje de WhatsApp de El Titán.
- 0 menciones a `luana`, `luani`, `cosmétic`, `cosmetic` o `maquillaje` en `src/js/`.

Reglas:
- No hagas commits de git.
- No toques ningún archivo fuera de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan` ni dentro de `.orquestador/`.
- No modifiques `.gitignore`, `AGENTS.md` ni `PLAN.md`.
- Cuando termines, respondé con un resumen corto: archivos cambiados, qué probaste y resultado de `npm run build`.
