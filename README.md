# El Titán — Cotillón & Decoración

E-commerce para pedidos de cotillón, decoración y artículos de fiesta. Se arma el pedido desde el celular y se coordina la entrega por WhatsApp.

- **Web + panel de administración**: Vite + JavaScript (ES Modules), sin frameworks.
- **Datos**: Firebase (Auth + Firestore).
- **Fotos**: un repo público de GitHub servido con GitHub Pages (se suben desde el panel).
- **Costo**: $0 (GitHub Pages + plan gratuito de Firebase).

```
index.html            catálogo público (carrito + pedido por WhatsApp)
admin.html            panel de administración (login, categorías, productos, fotos)
src/js/               módulos: main, ui, cart, demo-catalog, firebase-config
src/js/admin/         panel: main, auth, categories, products
src/css/              estilos del catálogo y del panel
firestore.rules       reglas de seguridad de Firestore
.env.example          plantilla de variables de entorno
```

## 1. Correr el proyecto local

```bash
npm install
npm run dev
```

Abre `http://localhost:5173/web-eltitan/` (catálogo) y `http://localhost:5173/web-eltitan/admin.html` (panel).

**Sin `.env` funciona igual**: el catálogo levanta en *modo demostración* con 7 productos de ejemplo (globos, guirnaldas, velas, cortina, vasos, banderín y kit de fiesta) y avisa arriba del catálogo que son de muestra. El panel muestra el aviso de que falta configurar Firebase.

Otros comandos:

| Comando | Qué hace |
| --- | --- |
| `npm run dev` | Servidor de desarrollo con recarga en vivo |
| `npm run build` | Genera `dist/` (`index.html` + `admin.html`) |
| `npm run preview` | Sirve `dist/` para revisar el build |
| `npm run deploy` | Build + publicación en GitHub Pages (rama `gh-pages`) |

## 2. Configurar `.env`

```bash
cp .env.example .env      # Windows PowerShell: Copy-Item .env.example .env
```

Completá el archivo (las variables de Vite las inyecta en tiempo de build):

| Variable | Para qué |
| --- | --- |
| `VITE_WHATSAPP_NUMBER` | Número del comercio con código de país y área, **sin el 15** (ej: `5491112345678`). Si queda vacío, el pedido se copia para pegarlo a mano. |
| `VITE_FIREBASE_API_KEY` | De la configuración web del proyecto en Firebase Console. |
| `VITE_FIREBASE_AUTH_DOMAIN` | `tu-proyecto.firebaseapp.com`. |
| `VITE_FIREBASE_PROJECT_ID` | Id del proyecto. |
| `VITE_FIREBASE_STORAGE_BUCKET` | `tu-proyecto.appspot.com`. |
| `VITE_FIREBASE_MESSAGING_SENDER_ID` | Opcional, tal cual figura en la consola. |
| `VITE_FIREBASE_APP_ID` | `1:1234567890:web:abc123`. |
| `VITE_GITHUB_IMAGES_REPO` | Repo público de fotos, `dueño/repo` (por defecto `flitzfa/eltitan-imagenes`). |
| `VITE_GITHUB_IMAGES_BRANCH` | Rama del repo de fotos (por defecto `main`). |
| `VITE_ENABLE_STOCK` | `true` para mostrar el campo de stock en el panel; `false` lo oculta. |

> `.env` no se versiona (está en `.gitignore`). Después de tocar el archivo, reiniciá `npm run dev`.

## 3. Configurar Firebase (una sola vez)

1. Entrá a [Firebase Console](https://console.firebase.google.com/), creá un proyecto y dentro agregá una **app web**. Copiá los valores de `firebaseConfig` al `.env` (las variables `VITE_FIREBASE_*`).
2. **Firestore Database** → *Crear base de datos* (modo producción).
3. **Reglas**: abrí *Firestore Database → Reglas*, pegá el contenido de [`firestore.rules`](firestore.rules) y tocá **Publicar** (o `npx firebase-tools deploy --only firestore:rules`).
   - El catálogo (`products`, `categories`) lo lee cualquiera; escribir solo puede un admin.
   - Un **admin** es una cuenta con un documento `admins/<UID>`.
4. **Authentication** → *Comenzar* → habilitá el método **Correo electrónico/Contraseña** y creá el usuario del comercio en la pestaña *Users*.
5. Copiá el **UID** de ese usuario y creá en Firestore el documento `admins/<UID>` con cualquier campo (por ejemplo `{ "email": "..." }`). Sin ese documento la cuenta puede loguearse pero el panel la rechaza.
6. Creá el documento `config/github` con el campo `token`: un token de GitHub con permiso de escritura **solo** sobre el repo de imágenes (Settings → Developer settings → *Fine-grained tokens* → *Contents: Read and write*).
   - `config/github` → `{ "token": "github_pat_..." }`.
   - Las reglas dejan leer ese documento únicamente a los admins, así el token no queda en el JS publicado.
   - Si falta, el panel avisa "Falta el token de GitHub para subir las fotos" al guardar un producto con imagen.

Listo: entrá a `/admin.html`, iniciá sesión y cargá categorías (`Globos 🎈`, `Decoración 🎉`, `Velas 🕯️`, `Descartables 🥤`, `Cotillón 🎊`) y después los productos con su precio, código (ej: `ET-001`) y variantes (ej: `Dorado`, `Fucsia`).

### Repo de imágenes

Creá un repo público (por ejemplo `eltitan-imagenes`) con GitHub Pages activado en la rama `main` (Settings → Pages). El panel sube cada foto como `p/product-<uuid>.jpg` y el catálogo la sirve desde `https://<dueño>.github.io/<repo>/p/...`.

## 4. Publicar en producción

El sitio se publica en GitHub Pages desde la rama `gh-pages`:

```bash
npm run deploy
```

Eso compila (`dist/`) y la sube con `gh-pages`. La primera vez:

1. En GitHub, *Settings → Pages*: origen **Deploy from a branch**, rama `gh-pages`, carpeta `/ (root)`.
2. La URL queda `https://<usuario>.github.io/web-eltitan/` (el proyecto usa `base: '/web-eltitan/'` en `vite.config.js`; si el repo se llama distinto, actualizá ese valor y el `start_url` del manifest).
3. Si no tenés remoto configurado: `git remote add origin https://github.com/<usuario>/web-eltitan.git`.

Cada `npm run deploy` republica. Las variables se leen en tiempo de build: para cambiar el número de WhatsApp o las credenciales, editá `.env` y volvé a deployar.

## 5. Probar el pedido por WhatsApp

1. Agregá productos al carrito y abrí **Mi pedido**.
2. Con `VITE_WHATSAPP_NUMBER` cargado, **Enviar pedido por WhatsApp** abre la app con el mensaje armado:

```
¡Hola *El Titán*! 🎈 Quiero hacer el siguiente pedido:

1. 2 × *Set de Globos Metalizados* (Ref: ET-001) (Dorado): $ 25.000
2. 1 × *Velas Bengala x6* (Ref: ET-003): $ 3.200

*Total estimado: $ 28.200*

*Entrega:* ...
*Pago:* ...
```

3. Sin número configurado, el botón copia el pedido; si el navegador bloquea el portapapeles, el panel muestra el texto listo para copiar a mano.

## 6. Problemas frecuentes

- **"Firebase sin configurar" en consola / catálogo de ejemplo**: falta `.env` o alguna variable `VITE_FIREBASE_*`. Revisá el archivo y reiniciá `npm run dev` (o rehacé el build).
- **El panel dice que la cuenta no tiene permiso**: falta el documento `admins/<UID>` o las reglas no están publicadas.
- **"No pudimos subir la foto"**: falta `config/github` → `{ token }`, el token no tiene permiso de escritura o GitHub Pages del repo de imágenes no está activo.
- **404 al refrescar en GitHub Pages**: el sitio se sirve bajo `/web-eltitan/`; si cambiás el nombre del repo, actualizá `base` en `vite.config.js`.
