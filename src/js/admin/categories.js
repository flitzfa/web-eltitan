// ============================================================
// admin/categories.js — CRUD de categorías en Firestore
// ============================================================
import { getDb } from '../firebase-config.js';

// Array compartido de categorías (reactivo, se exporta para products.js)
export const categoriesCache = [];

// ---------- DOM REFS ----------
const $ = (id) => document.getElementById(id);
const categoryForm = $("category-form");
const catName = $("cat-name");
const catIcon = $("cat-icon");
const categoriesList = $("categories-list");

// Escapado mínimo: las categorías se cargan desde el panel (texto libre).
function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, (char) => ({
        "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
    })[char]);
}

// Aviso visible arriba del panel (además del texto en la lista).
function showAdminMessage(text) {
    const region = $("admin-message");
    if (!region) {
        alert(text);
        return;
    }
    region.textContent = text;
    region.hidden = false;
    clearTimeout(showAdminMessage.timer);
    showAdminMessage.timer = setTimeout(() => { region.hidden = true; }, 9000);
}

const DB_MISSING_MESSAGE = "Firebase no está configurado. Copiá .env.example a .env y cargá las variables VITE_FIREBASE_*.";

// ============================================================
//   LISTENER EN TIEMPO REAL
// ============================================================

function listenCategories() {
    const db = getDb();
    if (!db) {
        categoriesList.innerHTML = `<p class="empty-state">${escapeHtml(DB_MISSING_MESSAGE)}</p>`;
        return;
    }
    db.collection("categories").onSnapshot((snapshot) => {
        categoriesCache.length = 0; // limpiar sin reasignar
        snapshot.forEach((doc) => {
            const data = doc.data();
            categoriesCache.push({
                id: doc.id,
                name: data.name || "Sin nombre",
                icon: data.icon || "✨"
            });
        });
        renderCategories();
        populateCategorySelect();
    }, (error) => {
        console.error("Error al leer categorías:", error);
    });
}

// ============================================================
//   RENDERIZADO
// ============================================================

function renderCategories() {
    if (categoriesCache.length === 0) {
        categoriesList.innerHTML = '<p class="empty-state">Todavía no hay categorías. Empezá con "Globos" 🎈, "Decoración" 🎉 o "Velas" 🕯️.</p>';
        return;
    }

    categoriesList.innerHTML = categoriesCache.map((cat) => `
        <div class="category-item">
            <span class="category-icon">${escapeHtml(cat.icon)}</span>
            <span class="category-name">${escapeHtml(cat.name)}</span>
            <button class="btn-icon btn-icon--danger" onclick="deleteCategory('${escapeHtml(cat.id)}')" title="Eliminar categoría">
                <i class="fa-solid fa-trash-can"></i>
            </button>
        </div>
    `).join("");
}

// ============================================================
//   POPULATE CATEGORY SELECT (dropdown del modal de productos)
// ============================================================

function populateCategorySelect() {
    const select = $("product-category");
    if (select) {
        const currentValue = select.value;
        select.innerHTML = '<option value="">Seleccionar categoría...</option>';
        categoriesCache.forEach((cat) => {
            const option = document.createElement("option");
            option.value = cat.name.toLowerCase();
            option.textContent = `${cat.icon} ${cat.name}`;
            select.appendChild(option);
        });
        if (currentValue) select.value = currentValue;
    }

    const filterSelect = $("admin-category-filter");
    if (filterSelect) {
        const currentFilter = filterSelect.value || "todos";
        filterSelect.innerHTML = '<option value="todos">Todas las categorías</option>';
        categoriesCache.forEach((cat) => {
            const option = document.createElement("option");
            option.value = cat.name.toLowerCase();
            option.textContent = `${cat.icon} ${cat.name}`;
            filterSelect.appendChild(option);
        });
        filterSelect.value = currentFilter;
    }
}

// ============================================================
//   CRUD
// ============================================================

// Crear categoría
categoryForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const name = catName.value.trim();
    const icon = catIcon.value.trim() || "✨";

    if (!name) {
        showAdminMessage("Poné el nombre de la categoría (ej: Globos).");
        catName.focus();
        return;
    }

    if (categoriesCache.some((cat) => cat.name.toLowerCase() === name.toLowerCase())) {
        showAdminMessage(`La categoría "${name}" ya existe.`);
        catName.focus();
        return;
    }

    const db = getDb();
    if (!db) {
        showAdminMessage(DB_MISSING_MESSAGE);
        return;
    }

    try {
        await db.collection("categories").add({ name, icon });
        categoryForm.reset();
    } catch (err) {
        console.error("Error al crear categoría:", err);
        showAdminMessage("No se pudo crear la categoría. Revisá tu sesión y las reglas de Firestore.");
    }
});

// Eliminar categoría
async function deleteCategory(id) {
    if (!confirm("¿Eliminar esta categoría definitivamente?")) return;
    const db = getDb();
    if (!db) return;
    try {
        await db.collection("categories").doc(id).delete();
    } catch (err) {
        console.error("Error al eliminar categoría:", err);
        showAdminMessage("Error al eliminar la categoría.");
    }
}

// ============================================================
//   EXPORT
// ============================================================
export function initCategories() {
    listenCategories();
    // populateCategorySelect ya se llama dentro del snapshot de listenCategories
}

// Exponer funciones globales para onclick=""
window.deleteCategory = deleteCategory;