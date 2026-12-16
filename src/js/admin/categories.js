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

// ============================================================
//   LISTENER EN TIEMPO REAL
// ============================================================

function listenCategories() {
    const db = getDb();
    if (!db) {
        categoriesList.innerHTML = '<p class="empty-state">Firebase no está configurado. Cargá las variables VITE_FIREBASE_* en .env.</p>';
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
        categoriesList.innerHTML = '<p class="empty-state">No hay categorías todavía. Creá la primera ☝️</p>';
        return;
    }

    categoriesList.innerHTML = categoriesCache.map((cat) => `
        <div class="category-item">
            <span class="category-icon">${cat.icon}</span>
            <span class="category-name">${cat.name}</span>
            <button class="btn-icon btn-icon--danger" onclick="deleteCategory('${cat.id}')" title="Eliminar categoría">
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

    if (!name) return;

    const db = getDb();
    if (!db) {
        alert("Firebase no está configurado. Cargá las variables VITE_FIREBASE_* en .env.");
        return;
    }

    try {
        await db.collection("categories").add({ name, icon });
        categoryForm.reset();
    } catch (err) {
        console.error("Error al crear categoría:", err);
        alert("Error al crear la categoría.");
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
        alert("Error al eliminar la categoría.");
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