// ============================================================
// admin/main.js — Entry point del panel de administración
// ============================================================
// Vite mueve este módulo al <head>, antes que los scripts compat de Firebase del
// <body> (los <script type="module"> se difieren). Por eso el panel espera a que
// el SDK de Firebase esté disponible: sin credenciales en .env la app no se crea,
// así que esperamos solo al SDK y avisamos de la configuración desde auth.js.
const MAX_WAIT_ATTEMPTS = 50; // 50 × 100 ms = 5 s

function firebaseSdkReady() {
    const sdk = typeof window !== 'undefined' ? window.firebase : null;
    return Boolean(sdk && sdk.auth && typeof sdk.firestore === 'function');
}

function waitForFirebase() {
    if (firebaseSdkReady()) return Promise.resolve(true);
    return new Promise((resolve) => {
        let attempts = 0;
        const timer = setInterval(() => {
            attempts += 1;
            if (firebaseSdkReady()) {
                clearInterval(timer);
                resolve(true);
            } else if (attempts >= MAX_WAIT_ATTEMPTS) {
                clearInterval(timer);
                resolve(false);
            }
        }, 100);
    });
}

async function startAdmin() {
    const sdkReady = await waitForFirebase();
    // Inicializa la app de Firebase si hay credenciales en .env (si faltan, no crea app:
    // auth.js mostrará el mensaje de configuración en el formulario de login).
    const { signalFirebaseReady } = await import('../firebase-config.js');
    const ready = signalFirebaseReady();
    if (!sdkReady || !ready) {
        console.warn('[El Titán] Panel sin Firebase: revisá VITE_FIREBASE_* en .env (mirá el README).');
    }
    // auth.js importa categories.js y products.js internamente y llama a
    // initCategories() e initProducts() solo cuando hay sesión activa.
    await import('./auth.js');
}

startAdmin();
