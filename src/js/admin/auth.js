// ============================================================
// admin/auth.js — Autenticación del panel de administración
// ============================================================
import { getDb, FIREBASE_CONFIG_MISSING, initFirebaseIfReady } from '../firebase-config.js';
import { initCategories } from './categories.js';
import { initProducts } from './products.js';

// Si falta la configuración de Firebase (o el SDK no cargó) avisamos en el formulario
// en vez de romper el módulo entero. auth() sólo se crea si la app de Firebase existe:
// llamarlo sin app tira "No Firebase App '[DEFAULT]' has been created".
const firebaseSdk = typeof window !== 'undefined' ? window.firebase : null;

// admin/main.js ya llama a signalFirebaseReady(), pero lo repetimos acá: initializeApp es
// idempotente y así el panel muestra el aviso correcto aunque el orden de carga cambie.
initFirebaseIfReady();

const hasFirebaseApp = Boolean(firebaseSdk && firebaseSdk.apps && firebaseSdk.apps.length);
const auth = hasFirebaseApp ? firebaseSdk.auth() : null;
const db = getDb();

// ---------- ESTADO GLOBAL ----------
let currentUser = null;

// ---------- DOM REFS ----------
const $ = (id) => document.getElementById(id);
const loginSection = $("login-section");
const adminPanel = $("admin-panel");
const loginForm = $("login-form");
const loginEmail = $("login-email");
const loginPassword = $("login-password");
const loginError = $("login-error");
const loginBtn = $("login-btn");
const logoutBtn = $("logout-btn");
const adminUserEmail = $("admin-user-email");

// ============================================================
//   AUTH — Login / Logout / Observador
// ============================================================

function showLogin() {
    loginSection.style.display = "flex";
    adminPanel.style.display = "none";
}

function showPanel(user) {
    loginSection.style.display = "none";
    adminPanel.style.display = "block";
    adminUserEmail.textContent = user.email;
}

function initAdmin() {
    if (!db) return;
    initCategories(); // listenCategories + populateCategorySelect
    initProducts();   // listenProducts
}

function showConfigError() {
    if (!loginError) return;
    loginError.textContent = FIREBASE_CONFIG_MISSING
        ? "Firebase no está configurado todavía. Copiá .env.example a .env, cargá las variables VITE_FIREBASE_* de tu proyecto y recargá el panel (la guía completa está en el README)."
        : "No se pudo cargar el SDK de Firebase. Revisá tu conexión a internet y recargá el panel.";
    loginError.style.display = "block";
    if (loginBtn) loginBtn.disabled = true;
    if (loginEmail) loginEmail.disabled = true;
    if (loginPassword) loginPassword.disabled = true;
}

function getAuthErrorMessage(code) {
    const messages = {
        "auth/user-not-found": "No existe una cuenta con este correo.",
        "auth/wrong-password": "Contraseña incorrecta.",
        "auth/invalid-email": "Correo electrónico inválido.",
        "auth/invalid-credential": "Credenciales inválidas. Verificá tus datos.",
        "auth/too-many-requests": "Demasiados intentos. Esperá un momento y volvé a intentar.",
        "auth/network-request-failed": "Error de conexión. Revisá tu internet."
    };
    return messages[code] || "Error al iniciar sesión. Intentá de nuevo.";
}

// Solo entran las cuentas que tienen un documento en admins/{uid} (ver firestore.rules)
async function isAdmin(user) {
    if (!db) return false;
    try {
        return (await db.collection("admins").doc(user.uid).get()).exists;
    } catch {
        return false;
    }
}

// Sin Firebase/Auth no hay login posible: mostramos el error y no iniciamos sesión.
function showConfigErrorState() {
    // Si el SDK cargó pero faltan credenciales, avisamos también en consola con el detalle.
    if (FIREBASE_CONFIG_MISSING) {
        console.warn("[El Titán] Panel sin Firebase: revisá VITE_FIREBASE_* en el archivo .env.");
    }
    showLogin();
    showConfigError();
}

if (!auth || !db) {
    showConfigErrorState();
} else {
    startAuthObserver();
}

// Observador de estado de autenticación
function startAuthObserver() {
    auth.onAuthStateChanged(async (user) => {
        if (user && !(await isAdmin(user))) {
            await auth.signOut();
            loginError.textContent = "Esta cuenta no tiene permiso para usar el panel.";
            loginError.style.display = "block";
            loginBtn.disabled = false;
            loginBtn.innerHTML = '<span>Iniciar sesión</span> <i class="fa-solid fa-arrow-right-to-bracket"></i>';
            return;
        }
        if (user) {
            currentUser = user;
            showPanel(user);
            initAdmin();
        } else {
            currentUser = null;
            showLogin();
        }
    });

    // Login
    loginForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        loginBtn.disabled = true;
        loginBtn.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i> Ingresando...';
        loginError.style.display = "none";

        try {
            await auth.signInWithEmailAndPassword(loginEmail.value.trim(), loginPassword.value);
            loginForm.reset();
        } catch (err) {
            loginError.textContent = getAuthErrorMessage(err.code);
            loginError.style.display = "block";
            loginBtn.disabled = false;
            loginBtn.innerHTML = '<span>Iniciar sesión</span> <i class="fa-solid fa-arrow-right-to-bracket"></i>';
        }
    });

    // Logout
    logoutBtn.addEventListener("click", async () => {
        try {
            await auth.signOut();
        } catch (err) {
            console.error("Error al cerrar sesión:", err);
        }
    });
}