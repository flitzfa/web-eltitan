// ============================================================
// main.js — Entry point del catálogo público de El Titán
// ============================================================
import { initCart } from './cart.js';
import { initPublicUI } from './ui.js';
import { signalFirebaseReady } from './firebase-config.js';

// Vite mueve este módulo al <head>, antes que los scripts compat de Firebase del
// <body>. Esperamos a que window.firebase esté disponible (si nunca llega, la app
// igual carga y muestra el estado vacío con un aviso claro en consola).
const MAX_WAIT_ATTEMPTS = 50; // 50 × 100 ms = 5 s

function firebaseSdkReady() {
    const sdk = typeof window !== 'undefined' ? window.firebase : null;
    return Boolean(sdk && sdk.firestore);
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

document.addEventListener('DOMContentLoaded', async () => {
    initCart();
    await waitForFirebase();
    signalFirebaseReady();
    initPublicUI();
});
