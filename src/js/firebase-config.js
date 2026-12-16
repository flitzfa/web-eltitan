// ============================================================
// firebase-config.js — Configuración de Firebase y datos globales
// El Titán · Cotillón & Decoración
// ============================================================

const env = import.meta.env || {};

// Número de WhatsApp del comercio, con código de país y área sin el 15.
export const WHATSAPP_NUMBER = (env.VITE_WHATSAPP_NUMBER || '').trim();

// Configuración de Firebase (se toma de .env / .env.local)
const firebaseConfig = {
    apiKey: env.VITE_FIREBASE_API_KEY,
    authDomain: env.VITE_FIREBASE_AUTH_DOMAIN,
    projectId: env.VITE_FIREBASE_PROJECT_ID,
    storageBucket: env.VITE_FIREBASE_STORAGE_BUCKET,
    messagingSenderId: env.VITE_FIREBASE_MESSAGING_SENDER_ID,
    appId: env.VITE_FIREBASE_APP_ID
};

// Repo público de GitHub donde viven las fotos (configurable desde .env).
const cleanValue = (value) => (typeof value === 'string' ? value.trim() : '');

// "flitzfa/eltitan-imagenes" → dueño y nombre del repo
function splitRepo(fullName) {
    const [owner, name] = cleanValue(fullName).replace(/^\/+|\/+$/g, '').split('/');
    return { owner: owner || 'flitzfa', name: name || 'eltitan-imagenes' };
}

export const GITHUB_IMAGES_REPO = cleanValue(env.VITE_GITHUB_IMAGES_REPO) || 'flitzfa/eltitan-imagenes';
export const GITHUB_IMAGES_BRANCH = cleanValue(env.VITE_GITHUB_IMAGES_BRANCH) || 'main';

const imagesRepo = splitRepo(GITHUB_IMAGES_REPO);

// Base de GitHub Pages y copias de respaldo (jsDelivr / raw) para las fotos del catálogo.
export const GITHUB_IMAGES_PAGES_BASE = `https://${imagesRepo.owner}.github.io/${imagesRepo.name}/`;
export const GITHUB_IMAGES_CDN_BASE = `https://cdn.jsdelivr.net/gh/${GITHUB_IMAGES_REPO}@${GITHUB_IMAGES_BRANCH}/`;
export const GITHUB_IMAGES_RAW_BASE = `https://raw.githubusercontent.com/${GITHUB_IMAGES_REPO}/${GITHUB_IMAGES_BRANCH}/`;

// Feature Toggle: Stock Management
export const ENABLE_STOCK = env.VITE_ENABLE_STOCK === 'true';

// Array dinámico para alojar los productos traídos de Firestore
export const PRODUCTS = [];

// Variable para alojar las categorías de Firestore
export const CATEGORIES = [];

// ------------------------------------------------------------
// Firebase: si faltan variables en .env no rompemos la app.
// Se avisa con un mensaje claro en consola y los módulos
// siguen compilando / funcionando sin catálogo en vivo.
// ------------------------------------------------------------
const requiredKeys = [
    'VITE_FIREBASE_API_KEY',
    'VITE_FIREBASE_AUTH_DOMAIN',
    'VITE_FIREBASE_PROJECT_ID',
    'VITE_FIREBASE_APP_ID'
];
const missingKeys = requiredKeys.filter((key) => !cleanValue(env[key]));

// true cuando faltan credenciales en .env: el catálogo público entra en modo demostración
// con DEMO_PRODUCTS / DEMO_CATEGORIES y el panel muestra el mensaje de configuración.
export const FIREBASE_CONFIG_MISSING = missingKeys.length > 0;

// Placeholders para que createApp/initializeApp nunca reciba valores undefined
const safeFirebaseConfig = Object.fromEntries(
    Object.entries(firebaseConfig).map(([key, value]) => [key, cleanValue(value) || `missing-${key}`])
);

const CONFIG_WARNING =
    '[El Titán] Firebase sin configurar: faltan las variables VITE_FIREBASE_* en .env. ' +
    'El catálogo y el panel admin van a mostrar un estado vacío hasta que se completen ' +
    '(copiá .env.example a .env y cargá los datos del proyecto de Firebase).';

let configWarningShown = false;

function warnMissingConfig() {
    if (configWarningShown || missingKeys.length === 0) return;
    configWarningShown = true;
    console.warn(`${CONFIG_WARNING} Faltan: ${missingKeys.join(', ')}.`);
}

function sdkLoaded() {
    return typeof window !== 'undefined' && Boolean(window.firebase);
}

// Con credenciales en .env inicializamos la app apenas el SDK esté (acá o en
// signalFirebaseReady), aunque este módulo se evalúe antes que los scripts compat del
// <body>: si no, la app quedaría creada después por el SDK sin config y sin proyecto.
function shouldInitAppOnLoad() {
    return missingKeys.length === 0 && sdkLoaded();
}

function firebaseApp() {
    const sdk = typeof window !== 'undefined' ? window.firebase : null;
    return sdk && sdk.apps && sdk.apps.length ? sdk.app() : null;
}

// Inicializa la app de Firebase (solo una vez, compatible con múltiples módulos).
// Se llama desde main.js cuando los scripts compat ya cargaron y desde acá
// si el SDK ya estaba disponible al importar este módulo.
export function initFirebaseIfReady() {
    if (!sdkLoaded()) return false;
    if (!window.firebase.apps.length) {
        // Sin credenciales no creamos la app: el panel muestra el mensaje de configuración.
        if (missingKeys.length > 0) {
            warnMissingConfig();
            return false;
        }
        try {
            window.firebase.initializeApp(safeFirebaseConfig);
        } catch (error) {
            console.error('[El Titán] No se pudo inicializar Firebase. Revisá las variables VITE_FIREBASE_* en .env.', error);
            return false;
        }
    }
    return true;
}

// Si el SDK ya estaba disponible al importar este módulo, arrancamos ahí mismo
// (en el catálogo es el caso habitual: ui.js importa este módulo desde el <head>).
if (shouldInitAppOnLoad()) {
    initFirebaseIfReady();
}

// db se resuelve en vivo con getDb(): nunca queda undefined/null por el orden en que
// cargan los scripts compat de Firebase (el módulo puede evaluarse antes que el SDK).
export function getDb() {
    if (!sdkLoaded()) return null;
    try {
        return firebaseApp() ? window.firebase.firestore() : null;
    } catch (error) {
        console.error('[El Titán] No se pudo crear la conexión con Firestore.', error);
        return null;
    }
}

// Habilitar persistencia offline de Firestore (con soporte multi-pestaña)
function enableOfflinePersistence() {
    const instance = getDb();
    if (!instance) return;
    instance.enablePersistence({ synchronizeTabs: true })
        .catch((err) => {
            if (err.code == 'failed-precondition') {
                console.warn('La persistencia falló: múltiples pestañas abiertas.');
            } else if (err.code == 'unimplemented') {
                console.warn('El navegador no soporta persistencia de Firestore.');
            }
        });
}

// Llamado por main.js / admin/main.js cuando los scripts compat de Firebase ya cargaron.
export function signalFirebaseReady() {
    if (!sdkLoaded()) {
        console.warn('[El Titán] El SDK de Firebase no está cargado en esta página (¿bloqueador de anuncios o sin conexión?).');
        warnMissingConfig();
        return false;
    }
    const ready = initFirebaseIfReady();
    if (ready) enableOfflinePersistence();
    return ready;
}

