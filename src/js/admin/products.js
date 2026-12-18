// ============================================================
// admin/products.js — CRUD de productos, modal, fotos, variantes
// ============================================================
import { getDb, ENABLE_STOCK, GITHUB_IMAGES_REPO, GITHUB_IMAGES_PAGES_BASE } from '../firebase-config.js';
import { categoriesCache } from './categories.js';

// ---------- TOKEN DE GITHUB (fotos) ----------
// Las fotos se guardan en el repo público configurado por VITE_GITHUB_IMAGES_REPO
// (por defecto flitzfa/eltitan-imagenes) y se sirven con GitHub Pages
// (GITHUB_IMAGES_PAGES_BASE, se arma solo desde ese repo, no hay rutas hardcodeadas).
// El token (solo escritura en ese repo) vive en Firestore config/github, campo "token", y las reglas
// solo dejan leerlo a los admins, así no queda público dentro del JS publicado.
const IMAGE_REPO = GITHUB_IMAGES_REPO;
const IMAGE_PAGES_BASE = GITHUB_IMAGES_PAGES_BASE;
const GITHUB_TOKEN_MISSING_MESSAGE =
    `Falta el token de GitHub para subir las fotos. Cargalo en Firestore en config/github con el campo token (repo de imágenes: ${IMAGE_REPO}).`;
let githubToken = null;
async function getGithubToken() {
    const db = getDb();
    if (!githubToken && db) {
        try {
            const snap = await db.collection("config").doc("github").get();
            githubToken = snap.data()?.token || null;
        } catch (err) {
            console.error(GITHUB_TOKEN_MISSING_MESSAGE, err);
            githubToken = null;
        }
    }
    return githubToken;
}

// Aviso visible en el panel (no solo en consola) cuando falta config/github.
function showAdminMessage(text) {
    const region = document.getElementById("admin-message");
    if (!region) {
        alert(text);
        return;
    }
    region.textContent = text;
    region.hidden = false;
    clearTimeout(showAdminMessage.timer);
    showAdminMessage.timer = setTimeout(() => { region.hidden = true; }, 9000);
}

// Escapado mínimo para pintar nombres de productos/variantes con innerHTML.
function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, (char) => ({
        "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
    })[char]);
}
const escapeAttribute = escapeHtml;

// ---------- ESTADO GLOBAL ----------
let productsCache = [];
let variantsList = []; // { name: string, file?: File, imageUrl, imagePreview, imageName }
let editingProductId = null;
let productImageFile = null;
let currentSearch = "";
let currentCategoryFilter = "todos";

// ---------- DOM REFS ----------
const $ = (id) => document.getElementById(id);
const productsList = $("products-list");
const newProductBtn = $("new-product-btn");

// Modal
const productModal = $("product-modal");
const modalTitle = $("modal-title");
const modalClose = $("modal-close");
const modalCancel = $("modal-cancel");
const productForm = $("product-form");
const productEditingId = $("product-editing-id");
const productName = $("product-name");
const productCategory = $("product-category");
const productPrice = $("product-price");
const productImageInput = $("product-image-input");
const productImageText = $("product-image-text");
const productImagePreview = $("product-image-preview");
const productImageImg = $("product-image-img");
const productImageRemove = $("product-image-remove");
const productImageUrl = $("product-image-url");
const addVariantBtn = $("add-variant-btn");
const variantsContainer = $("variants-container");
const productSaveBtn = $("product-save-btn");
const productSku = $("product-sku");
const productStock = $("product-stock");
const stockGroup = $("stock-group");

// ============================================================
//   PRODUCTOS — Listener y renderizado
// ============================================================

function listenProducts() {
    const db = getDb();
    if (!db) {
        productsList.innerHTML = '<p class="empty-state">Firebase no está configurado. Cargá las variables VITE_FIREBASE_* en .env.</p>';
        return;
    }
    db.collection("products").onSnapshot((snapshot) => {
        productsCache = [];
        snapshot.forEach((doc) => {
            const data = doc.data();
            productsCache.push({
                id: doc.id,
                name: data.name || "Sin nombre",
                category: (data.category || "todos").toLowerCase(),
                price: Number(data.price) || 0,
                image: data.image || "",
                variants: data.variants && data.variants.length > 0 ? data.variants : ["Standard"],
                variantImages: data.variantImages || {},
                sku: data.sku || "",
                stock: data.stock !== undefined ? Number(data.stock) : 999,
                paused: Boolean(data.paused),
                outOfStockVariants: Array.isArray(data.outOfStockVariants) ? data.outOfStockVariants : []
            });
        });
        renderProducts();
    }, (error) => {
        console.error("Error al leer productos:", error);
    });
}

function renderProducts() {
    const searchTerm = removeAccents(currentSearch);
    const filteredProducts = productsCache.filter(p => {
        const matchesCategory = currentCategoryFilter === "todos" || p.category === currentCategoryFilter;
        const matchesSearch = !searchTerm || removeAccents(`${p.name} ${p.sku}`).includes(searchTerm);
        return matchesCategory && matchesSearch;
    });

    const countEl = $("admin-products-count");
    if (countEl) {
        countEl.textContent = filteredProducts.length === productsCache.length
            ? `${productsCache.length} productos`
            : `Mostrando ${filteredProducts.length} de ${productsCache.length}`;
    }

    if (productsCache.length === 0) {
        productsList.innerHTML = '<p class="empty-state">No hay productos. Agregá el primero.</p>';
        return;
    }

    if (filteredProducts.length === 0) {
        productsList.innerHTML = '<p class="empty-state">No se encontraron productos con ese filtro.</p>';
        return;
    }

    productsList.innerHTML = filteredProducts.map((p) => {
        const catObj = categoriesCache.find(c => c.name.toLowerCase() === p.category);
        const catIconStr = catObj ? catObj.icon : "📦";
        const variantCount = p.variants ? p.variants.length : 1;
        return `
            <div class="product-admin-card">
                <div class="product-admin-img">
                    ${p.image
                        ? `<img src="${escapeAttribute(p.image)}" alt="${escapeAttribute(p.name)}" loading="lazy">`
                        : `<div class="product-admin-img-placeholder"><i class="fa-solid fa-image"></i></div>`
                    }
                </div>
                <div class="product-admin-info">
                    <h3 class="product-admin-name">${escapeHtml(p.name)}</h3>
                    <p class="product-admin-meta">
                        <span>${escapeHtml(catIconStr)} ${escapeHtml(p.category)}</span>
                        <span class="product-admin-price">$${p.price.toLocaleString('es-AR')}</span>
                    </p>
                    <p class="product-admin-variants">${variantCount} variante${variantCount !== 1 ? 's' : ''}${p.sku ? ' · Ref: ' + escapeHtml(p.sku) : ''}${p.paused ? ' · <strong style="color:#c62828;">Pausado</strong>' : ''}</p>
                </div>
                <div class="product-admin-actions">
                    <button class="btn btn-sm btn-outline" onclick="editProduct('${p.id}')">
                        <i class="fa-solid fa-pen-to-square"></i> Editar
                    </button>
                    <button class="btn btn-sm btn-danger" onclick="deleteProduct('${p.id}')">
                        <i class="fa-solid fa-trash-can"></i>
                    </button>
                </div>
            </div>
        `;
    }).join("");
}

// ============================================================
//   ELIMINAR PRODUCTO
// ============================================================

async function deleteProduct(id) {
    if (!confirm("¿Eliminar este producto definitivamente?")) return;
    const db = getDb();
    if (!db) return;
    try {
        await db.collection("products").doc(id).delete();
    } catch (err) {
        console.error("Error al eliminar producto:", err);
        showAdminMessage("Error al eliminar el producto.");
    }
}

// ============================================================
//   MODAL — Abrir / Cerrar / Reset
// ============================================================

function openModal(editing = false) {
    productModal.style.display = "flex";
    document.body.style.overflow = "hidden";
    if (!editing) {
        resetProductForm();
    }
}

function closeModal() {
    productModal.style.display = "none";
    document.body.style.overflow = "";
    resetProductForm();
}

function resetProductForm() {
    productForm.reset();
    productEditingId.value = "";
    editingProductId = null;
    productImageFile = null;
    productImageUrl.value = "";
    productImagePreview.style.display = "none";
    productImageImg.src = "";
    productImageText.textContent = "Seleccionar imagen";
    variantsList = [];
    variantsContainer.innerHTML = "";
    modalTitle.innerHTML = '<i class="fa-solid fa-pen"></i> Agregar Producto';
    productSaveBtn.innerHTML = '<i class="fa-solid fa-floppy-disk"></i> Guardar Producto';
    productSaveBtn.disabled = false;
    productSku.value = "";
    productStock.value = "";
    // Controlar visibilidad del campo stock según feature toggle
    if (stockGroup) {
        stockGroup.style.display = ENABLE_STOCK ? 'flex' : 'none';
    }
}

modalClose.addEventListener("click", closeModal);
modalCancel.addEventListener("click", closeModal);
productModal.addEventListener("click", (e) => {
    if (e.target === productModal) closeModal();
});

// Nuevo producto
newProductBtn.addEventListener("click", () => openModal(false));

// ============================================================
//   IMAGEN PRINCIPAL
// ============================================================

productImageInput.addEventListener("change", (e) => {
    const file = e.target.files[0];
    if (!file) return;
    productImageFile = file;
    // Mostrar preview local inmediato
    const reader = new FileReader();
    reader.onload = (ev) => {
        productImageImg.src = ev.target.result;
        productImagePreview.style.display = "block";
        productImageText.textContent = file.name;
    };
    reader.readAsDataURL(file);
    // Marcar como pendiente de subida — se subirá al guardar el formulario
    productImageUrl.value = "local_pending";
});

productImageRemove.addEventListener("click", () => {
    productImageInput.value = "";
    productImageFile = null;
    productImageUrl.value = "";
    productImagePreview.style.display = "none";
    productImageImg.src = "";
    productImageText.textContent = "Seleccionar imagen";
});

// ============================================================
//   VARIANTES — Gestión dinámica
// ============================================================

function renderVariants() {
    if (variantsList.length === 0) {
        variantsContainer.innerHTML = '<p class="text-muted">Sin variantes: el producto va como "Único". Podés agregar "Dorado", "Fucsia", "Kit 10", etc.</p>';
        return;
    }

    variantsContainer.innerHTML = variantsList.map((v, index) => `
        <div class="variant-row" data-index="${index}">
            <div class="variant-row-main">
                <input type="text" class="form-input variant-name-input" value="${escapeAttribute(v.name)}" placeholder="Nombre de la variante (ej: Dorado, Fucsia)" data-index="${index}">
                <button type="button" class="btn-icon btn-icon--danger" onclick="removeVariant(${index})" title="Quitar variante">
                    <i class="fa-solid fa-xmark"></i>
                </button>
            </div>
            <div class="variant-image-row">
                <label class="variant-image-label">Foto para <strong>${escapeHtml(v.name || "esta variante")}</strong></label>
                <div class="file-upload-wrapper file-upload-wrapper--sm">
                    <input type="file" accept="image/*" class="file-input variant-file-input" data-index="${index}" ${v.uploading ? 'disabled' : ''}>
                    <label class="file-label file-label--sm" for="">
                        <i class="fa-solid fa-cloud-arrow-up"></i>
                        <span>${escapeHtml(v.imageName || "Seleccionar foto")}</span>
                    </label>
                </div>
                ${v.imagePreview
                    ? `<div class="image-preview image-preview--sm" style="display:flex;">
                        <img src="${escapeAttribute(v.imagePreview)}" alt="Preview variante">
                       </div>`
                    : ""
                }
                <input type="hidden" class="variant-image-url" value="${escapeAttribute(v.imageUrl || "")}">
            </div>
        </div>
    `).join("");

    // Asignar event listeners a los inputs de nombre
    document.querySelectorAll(".variant-name-input").forEach((input) => {
        input.addEventListener("input", (e) => {
            const idx = parseInt(e.target.dataset.index);
            variantsList[idx].name = e.target.value;
            // Actualizar label de foto
            const label = e.target.closest(".variant-row").querySelector(".variant-image-label strong");
            if (label) label.textContent = e.target.value || "variante";
        });
    });

    // Asignar event listeners a los file inputs de variante
    document.querySelectorAll(".variant-file-input").forEach((input) => {
        // Actualizar el atributo for del label asociado
        const row = input.closest(".variant-row");
        const label = row.querySelector(".file-label");
        const uniqueId = `variant-file-${Date.now()}-${Math.random().toString(36).substr(2, 5)}`;
        input.id = uniqueId;
        label.setAttribute("for", uniqueId);

        input.addEventListener("change", handleVariantFileUpload);
    });
}

function handleVariantFileUpload(e) {
    const input = e.target;
    const index = parseInt(input.dataset.index);
    const file = input.files[0];
    if (!file) return;

    const v = variantsList[index];
    if (!v) return;

    // Guardar el archivo para subirlo al guardar el formulario
    v.file = file;

    // Preview local (no se sube todavía)
    const reader = new FileReader();
    reader.onload = (ev) => {
        v.imagePreview = ev.target.result;
        v.imageName = file.name;
        renderVariants();
    };
    reader.readAsDataURL(file);
}

addVariantBtn.addEventListener("click", () => {
    variantsList.push({ name: "", imageUrl: "", imagePreview: "", imageName: "", uploading: false });
    renderVariants();
});

function removeVariant(index) {
    variantsList.splice(index, 1);
    renderVariants();
}

// ============================================================
//   SUBIDA DE FOTOS A GITHUB
// ============================================================

// Cualquier foto (PNG, fotos enormes del celu...) pasa a un JPEG de hasta 1600px que todos los navegadores muestran.
async function toWebJpeg(file, maxSide = 1600) {
    const bitmap = await createImageBitmap(file);
    const scale = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height));
    const canvas = document.createElement("canvas");
    canvas.width = Math.round(bitmap.width * scale);
    canvas.height = Math.round(bitmap.height * scale);
    canvas.getContext("2d").drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    const blob = await new Promise(resolve => canvas.toBlob(resolve, "image/jpeg", 0.85));
    const dataUrl = await new Promise(resolve => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.readAsDataURL(blob);
    });
    return dataUrl.split(",")[1];
}

async function uploadImage(file) {
    try {
        const token = await getGithubToken();
        if (!token) {
            console.error(GITHUB_TOKEN_MISSING_MESSAGE);
            showAdminMessage(GITHUB_TOKEN_MISSING_MESSAGE);
            return null;
        }
        const path = `p/product-${crypto.randomUUID()}.jpg`;
        const body = JSON.stringify({ message: `Foto ${path}`, content: await toWebJpeg(file) });
        for (let attempt = 0; attempt < 4; attempt++) {
            const response = await fetch(`https://api.github.com/repos/${IMAGE_REPO}/contents/${path}`, {
                method: "PUT",
                headers: { Authorization: `Bearer ${token}`, Accept: "application/vnd.github+json" },
                body
            });
            if (response.ok) return IMAGE_PAGES_BASE + path;
            // 409: otro commit entró al mismo tiempo; se reintenta
            if (response.status !== 409 && response.status < 500) {
                console.error("GitHub error:", response.status, await response.text());
                return null;
            }
            await new Promise(resolve => setTimeout(resolve, 1500 * (attempt + 1)));
        }
        return null;
    } catch (err) {
        console.error("Subida de foto fallida:", err);
        return null;
    }
}

// ============================================================
//   GUARDAR PRODUCTO (Crear o Actualizar)
// ============================================================

productForm.addEventListener("submit", async (e) => {
    e.preventDefault();

    const name = productName.value.trim();
    const category = productCategory.value.toLowerCase().trim();
    const price = parseFloat(productPrice.value);

    // SKU opcional: si lo cargan, guardamos el código limpio (ej: ET-001).
    const sku = productSku.value.trim();

    if (!name) {
        showAdminMessage("Poné el nombre del producto (ej: Set de Globos Metalizados).");
        productName.focus();
        return;
    }

    if (!category) {
        showAdminMessage("Elegí una categoría (si no hay ninguna, creala primero arriba).");
        productCategory.focus();
        return;
    }

    if (isNaN(price) || price < 0) {
        showAdminMessage("Cargá un precio válido, sin signos ni letras (ej: 4500).");
        productPrice.focus();
        return;
    }

    // Cada variante necesita nombre: si cargaron foto sin nombre, no se puede asociar.
    const variantWithoutName = variantsList.find((v) => (v.file || v.imageUrl) && !(v.name || "").trim());
    if (variantWithoutName) {
        showAdminMessage("Hay una variante con foto pero sin nombre. Poné uno (ej: Dorado, Fucsia) o sacá esa variante.");
        return;
    }

    const db = getDb();
    if (!db) {
        showAdminMessage("Firebase no está configurado. Cargá las variables VITE_FIREBASE_* en .env.");
        return;
    }

    productSaveBtn.disabled = true;

    try {
        // --- SUBIDA PEREZOSA: Imagen principal ---
        if (productImageFile && productImageUrl.value === "local_pending") {
            productSaveBtn.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i> Subiendo imagen principal...';
            const url = await uploadImage(productImageFile);
            if (url) {
                productImageUrl.value = url;
            } else {
                throw new Error(GITHUB_TOKEN_MISSING_MESSAGE);
            }
        }

        // --- SUBIDA PEREZOSA: Variantes ---
        for (let i = 0; i < variantsList.length; i++) {
            const v = variantsList[i];
            if (v.file && v.name && v.name.trim()) {
                productSaveBtn.innerHTML = `<i class="fa-solid fa-spinner fa-spin"></i> Subiendo variante ${v.name.trim()}...`;
                const url = await uploadImage(v.file);
                if (url) {
                    v.imageUrl = url;
                } else {
                    // Sin token/red no seguimos: el producto quedaría con la foto vieja en Firestore.
                    throw new Error(`${GITHUB_TOKEN_MISSING_MESSAGE} La variante "${v.name.trim()}" quedó sin subir.`);
                }
                // Eliminar la propiedad temporal .file
                delete v.file;
            }
        }

        // --- CONSTRUIR DATOS DEL PRODUCTO ---
        const variants = [];
        const variantImages = {};

        variantsList.forEach((v) => {
            if (v.name && v.name.trim()) {
                const vName = v.name.trim();
                variants.push(vName);
                const url = v.imageUrl || "";
                if (url) {
                    variantImages[vName] = url;
                }
            }
        });

        // Si no hay variantes cargadas, el producto va como "Único" (así lo muestra el catálogo).
        const finalVariants = variants.length > 0 ? variants : ["Standard"];
        const finalImage = productImageUrl.value || "https://images.unsplash.com/photo-1530103862676-de8c9debad1d?auto=format&fit=crop&q=80&w=400";

        // Stock: si ENABLE_STOCK está activo, capturar el valor; si no, usar 999 por defecto
        let stock = 999;
        if (ENABLE_STOCK) {
            const stockValue = parseInt(productStock.value);
            stock = isNaN(stockValue) ? 999 : stockValue;
        }

        const productData = {
            name,
            category,
            price,
            sku,
            stock,
            image: finalImage,
            variants: finalVariants,
            variantImages
        };

        productSaveBtn.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i> Guardando...';

        if (editingProductId) {
            const existing = productsCache.find((p) => p.id === editingProductId);
            if (existing && Array.isArray(existing.outOfStockVariants)) {
                productData.outOfStockVariants = existing.outOfStockVariants.filter((v) => finalVariants.includes(v));
            }
            await db.collection("products").doc(editingProductId).update(productData);
        } else {
            productData.createdAt = Date.now(); // Guardamos el timestamp
            await db.collection("products").add(productData);
        }
        closeModal();
    } catch (err) {
        console.error("Error al guardar producto:", err);
        showAdminMessage(err?.message || "Error al guardar el producto en Firestore.");
        productSaveBtn.disabled = false;
        productSaveBtn.innerHTML = '<i class="fa-solid fa-floppy-disk"></i> Guardar Producto';
    }
});

// ============================================================
//   EDITAR PRODUCTO — Cargar datos en el formulario
// ============================================================

function editProduct(id) {
    const product = productsCache.find((p) => p.id === id);
    if (!product) return;

    editingProductId = id;
    productEditingId.value = id;
    modalTitle.innerHTML = '<i class="fa-solid fa-pen-to-square"></i> Editar Producto';
    productSaveBtn.innerHTML = '<i class="fa-solid fa-floppy-disk"></i> Actualizar Producto';

    productName.value = product.name;
    productSku.value = product.sku || "";
    productCategory.value = product.category.toLowerCase();
    productPrice.value = product.price;

    // Stock
    if (ENABLE_STOCK && product.stock !== undefined) {
        productStock.value = product.stock;
    }

    // Imagen
    if (product.image) {
        productImageUrl.value = product.image;
        productImageImg.src = product.image;
        productImagePreview.style.display = "block";
        productImageText.textContent = "Imagen actual";
    }

    // Variantes
    variantsList = [];
    if (product.variants && product.variants.length > 0) {
        product.variants.forEach((vName) => {
            if (vName === "Standard" && product.variants.length === 1 && !product.variantImages) {
                // Variante por defecto, no la cargamos si no tiene imagen asociada
                return;
            }
            const vImage = product.variantImages ? product.variantImages[vName] : "";
            variantsList.push({
                name: vName,
                imageUrl: vImage || "",
                imagePreview: vImage || "",
                imageName: vImage ? "Foto actual" : "",
                uploading: false
            });
        });
    }

    openModal(true);
    renderVariants();
}

// ============================================================
//   BUSCADOR DE PRODUCTOS
// ============================================================

function removeAccents(str) {
    return (str || "").toString().normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
}

function handleAdminSearch(event) {
    currentSearch = event.target.value.trim();
    const clearBtn = document.getElementById("admin-clear-search-btn");
    if (clearBtn) {
        clearBtn.style.display = event.target.value.length > 0 ? "inline-flex" : "none";
    }
    renderProducts();
}

function clearAdminSearch() {
    const searchInput = document.getElementById("admin-product-search");
    const clearBtn = document.getElementById("admin-clear-search-btn");
    if (searchInput) {
        searchInput.value = "";
    }
    if (clearBtn) {
        clearBtn.style.display = "none";
    }
    currentSearch = "";
    renderProducts();
}

function handleAdminCategoryFilter(event) {
    currentCategoryFilter = event.target.value || "todos";
    renderProducts();
}

// ============================================================
//   EXPORTS
// ============================================================

export function initProducts() {
    listenProducts();
}

// ============================================================
//   EXPONER FUNCIONES GLOBALES (para onclick en HTML)
// ============================================================
window.deleteProduct = deleteProduct;
window.editProduct = editProduct;
window.removeVariant = removeVariant;
window.handleAdminSearch = handleAdminSearch;
window.clearAdminSearch = clearAdminSearch;
window.handleAdminCategoryFilter = handleAdminCategoryFilter;