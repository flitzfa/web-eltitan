import { PRODUCTS, CATEGORIES, getDb, FIREBASE_CONFIG_MISSING, WHATSAPP_NUMBER, ENABLE_STOCK, GITHUB_IMAGES_PAGES_BASE, GITHUB_IMAGES_CDN_BASE, GITHUB_IMAGES_RAW_BASE } from './firebase-config.js';
import { DEMO_PRODUCTS, DEMO_CATEGORIES } from './demo-catalog.js';
import { addToCart, announce, copyText, decrementProductInCart, getProductCartQuantity } from './cart.js';

const currency = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 0 });
const focusableSelector = 'a[href], button:not([disabled]), select:not([disabled]), input:not([disabled]), [tabindex]:not([tabindex="-1"])';
const PRODUCTS_PER_PAGE = 24;
const MAX_AUTO_LOADS = 1;
// Pequeña espera para que se vean los skeletons antes del catálogo de ejemplo
const DEMO_LOAD_DELAY = 280;
const fallbackImage = 'https://images.unsplash.com/photo-1530103862676-de8c9debad1d?auto=format&fit=crop&q=80&w=800';

let currentCategory = 'todos';
let currentSearch = '';
let currentSort = 'default';
let productsLimit = PRODUCTS_PER_PAGE;
let renderedCount = 0;
let autoLoadsUsed = 0;
let loadMoreObserver = null;
let currentSortedProducts = [];
let productsLoaded = false;
let productsError = null;
let unsubscribeProducts = null;
let unsubscribeCategories = null;
// true cuando el catálogo viene de DEMO_PRODUCTS (no hay Firebase configurado)
let demoMode = false;
let demoTimer = null;
let activeProduct = null;
let activeVariant = '';
let activeQuantity = 1;
let pendingProductId = '';
let quickViewLastFocus = null;
let quickViewCloseTimer = null;

function makeElement(tag, className, text) {
    const element = document.createElement(tag);
    if (className) element.className = className;
    if (text !== undefined) element.textContent = text;
    return element;
}

function normalizeText(value) {
    return String(value || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
}

function safeString(value, fallback = '') {
    return typeof value === 'string' ? value.trim() || fallback : fallback;
}

function safeUrl(value, fallback = '') {
    if (!value || typeof value !== 'string') return fallback;
    // Las fotos de ejemplo del modo demo son SVG embebidos: no pasan por new URL().href
    // (con rutas relativas las reescribiría) y son seguras por construcción.
    if (/^data:image\/(svg\+xml|png|jpeg|webp);/i.test(value)) return value;
    try {
        const url = new URL(value, window.location.href);
        return ['http:', 'https:'].includes(url.protocol) ? url.href : fallback;
    } catch {
        return fallback;
    }
}

function timestampValue(value) {
    if (value?.toMillis) return value.toMillis();
    if (typeof value === 'number') return value;
    const parsed = Date.parse(value);
    return Number.isNaN(parsed) ? 0 : parsed;
}

function normalizeProduct(doc) {
    const data = doc.data() || {};
    const variants = Array.isArray(data.variants) && data.variants.length
        ? data.variants.map(value => safeString(value)).filter(Boolean)
        : ['Único'];
    const variantImages = {};
    if (data.variantImages && typeof data.variantImages === 'object') {
        Object.entries(data.variantImages).forEach(([key, value]) => {
            const cleanKey = safeString(key);
            const cleanUrl = safeUrl(value);
            if (cleanKey && cleanUrl) variantImages[cleanKey] = cleanUrl;
        });
    }
    const category = safeString(data.category, 'Sin categoría');
    const paused = Boolean(data.paused);
    const outOfStockVariants = Array.isArray(data.outOfStockVariants)
        ? data.outOfStockVariants.map(value => safeString(value)).filter(Boolean)
        : [];
    return {
        id: safeString(doc.id),
        name: safeString(data.name, 'Producto sin nombre'),
        category,
        categoryKey: normalizeText(category),
        price: Math.max(0, Number(data.price) || 0),
        image: safeUrl(data.image, fallbackImage),
        variants,
        variantImages,
        sku: safeString(data.sku),
        stock: data.stock !== undefined ? Number(data.stock) : 999,
        createdAt: timestampValue(data.createdAt),
        paused,
        outOfStockVariants
    };
}

function isVariantOutOfStock(product, variant) {
    if (!product || !Array.isArray(product.outOfStockVariants)) return false;
    return product.outOfStockVariants.includes(variant);
}

function isProductSoldOut(product) {
    if (!product) return true;
    if (ENABLE_STOCK && product.stock <= 0) return true;
    if (Array.isArray(product.variants) && product.variants.length > 0) {
        return product.variants.every(variant => isVariantOutOfStock(product, variant));
    }
    return false;
}

function imageForVariant(product, variant) {
    return safeUrl(product?.variantImages?.[variant], product?.image || fallbackImage);
}

// Las fotos viven en el repo público configurado en .env (VITE_GITHUB_IMAGES_REPO, por defecto
// flitzfa/eltitan-imagenes) servido por GitHub Pages. Si Pages falla, la misma foto se pide a
// jsDelivr y después a raw.githubusercontent, que sirven ese mismo repo.
const IMAGE_REPO_PAGES = GITHUB_IMAGES_PAGES_BASE;

function imageCandidates(value) {
    const url = safeUrl(value);
    if (!url) return [];
    if (!url.startsWith(IMAGE_REPO_PAGES)) return [url];
    const path = url.slice(IMAGE_REPO_PAGES.length);
    return [
        url,
        `${GITHUB_IMAGES_CDN_BASE}${path}`,
        `${GITHUB_IMAGES_RAW_BASE}${path}`
    ];
}

// Ante un error prueba, en orden, las copias de la foto y después las de la foto principal del producto.
function nextImageSource(image, backupUrl) {
    const tried = new Set((image.dataset.triedSources || '').split('\n').filter(Boolean));
    tried.add(image.src);
    const next = [...imageCandidates(image.dataset.originalSrc || image.src), ...imageCandidates(backupUrl)]
        .find(url => !tried.has(url));
    if (next) tried.add(next);
    image.dataset.triedSources = [...tried].join('\n');
    return next || '';
}

function attachImageFallback(image, container, backupUrl = '') {
    image.dataset.originalSrc = image.src;
    image.addEventListener('load', () => container.classList.remove('image-error'));
    image.addEventListener('error', () => {
        const next = nextImageSource(image, backupUrl);
        if (next) {
            image.src = next;
            return;
        }
        container.classList.add('image-error');
        image.removeAttribute('src');
        image.hidden = true;
    });
}

function formatCategoryLabel(name) {
    const cleaned = safeString(name).replace(/,\s*/g, ', ').replace(/\s+/g, ' ');
    if (!cleaned) return '';
    return cleaned.charAt(0).toUpperCase() + cleaned.slice(1);
}

function readStateFromUrl() {
    const params = new URLSearchParams(window.location.search);
    currentSearch = safeString(params.get('buscar'));
    currentCategory = safeString(params.get('categoria'), 'todos');
    currentSort = safeString(params.get('orden'), 'default');
    pendingProductId = safeString(params.get('producto'));
    // ?demo=0 oculta el aviso de vista previa (útil para capturas del catálogo de ejemplo)
    const demoNotice = document.getElementById('catalog-demo-notice');
    if (demoNotice && params.get('demo') === '0') demoNotice.dataset.dismissed = 'true';
    const search = document.getElementById('product-search');
    const sort = document.getElementById('sort-select');
    if (search) search.value = currentSearch;
    if (sort && [...sort.options].some(option => option.value === currentSort)) sort.value = currentSort;
    else currentSort = 'default';
    updateClearSearchButton();
}

function writeStateToUrl() {
    const url = new URL(window.location.href);
    if (currentSearch) url.searchParams.set('buscar', currentSearch); else url.searchParams.delete('buscar');
    if (currentCategory !== 'todos') url.searchParams.set('categoria', currentCategory); else url.searchParams.delete('categoria');
    if (currentSort !== 'default') url.searchParams.set('orden', currentSort); else url.searchParams.delete('orden');
    if (activeProduct?.id) url.searchParams.set('producto', activeProduct.id); else url.searchParams.delete('producto');
    window.history.replaceState({}, '', url);
}

function listenToProducts() {
    unsubscribeProducts?.();
    productsError = null;
    productsLoaded = false;
    renderSkeletons();
    const db = getDb();
    if (!db) {
        // Sin Firestore usamos el catálogo de ejemplo (solo lectura, en memoria).
        loadDemoCatalog();
        return;
    }
    demoMode = false;
    const demoIds = new Set(DEMO_PRODUCTS.map(product => product.id));
    unsubscribeProducts = db.collection('products').onSnapshot(snapshot => {
        PRODUCTS.length = 0;
        snapshot.forEach(doc => {
            if (demoIds.has(doc.id)) return;
            const product = normalizeProduct(doc);
            if (!product.paused) PRODUCTS.push(product);
        });
        productsLoaded = true;
        productsError = null;
        toggleDemoNotice(false);
        applyFilters();
        renderNewArrivals();
        renderHeroProduct();
        openPendingProduct();
    }, error => {
        console.error('Error al leer productos de Firebase:', error);
        productsLoaded = true;
        productsError = error;
        renderProductsState();
    });
}

function openPendingProduct() {
    if (!pendingProductId) return;
    const targetProduct = PRODUCTS.find(item => item.id === pendingProductId);
    pendingProductId = '';
    if (targetProduct) openQuickView(targetProduct);
}

// Catálogo de ejemplo cuando no hay Firebase configurado (.env vacío): así el sitio
// se ve completo recién clonado y se puede probar filtros y carrito sin backend.
function loadDemoCatalog() {
    demoTimer = window.setTimeout(() => {
        demoMode = true;
        PRODUCTS.length = 0;
        DEMO_PRODUCTS.forEach(item => PRODUCTS.push(normalizeProduct({ id: item.id, data: () => item })));
        if (!CATEGORIES.length) {
            DEMO_CATEGORIES.forEach(item => CATEGORIES.push({ ...item }));
        }
        productsLoaded = true;
        productsError = null;
        toggleDemoNotice(true);
        renderCategoryFilters();
        applyFilters();
        renderNewArrivals();
        renderHeroProduct();
        openPendingProduct();
    }, DEMO_LOAD_DELAY);
}

function listenToCategories() {
    unsubscribeCategories?.();
    const db = getDb();
    if (!db) {
        // En modo demo las categorías salen de DEMO_CATEGORIES (las carga loadDemoCatalog).
        if (demoMode || !FIREBASE_CONFIG_MISSING) renderCategoryFilters();
        return;
    }
    unsubscribeCategories = db.collection('categories').onSnapshot(snapshot => {
        CATEGORIES.length = 0;
        snapshot.forEach(doc => {
            const data = doc.data() || {};
            CATEGORIES.push({ id: safeString(doc.id), name: safeString(data.name, 'Sin nombre'), icon: safeString(data.icon) });
        });
        renderCategoryFilters();
    }, error => {
        console.error('Error al leer categorías de Firebase:', error);
        renderCategoryFilters();
    });
}

function toggleDemoNotice(visible) {
    const notice = document.getElementById('catalog-demo-notice');
    if (!notice) return;
    notice.hidden = !visible || notice.dataset.dismissed === 'true';
}

function createCategoryButton(label, value, toneIndex = null) {
    const button = makeElement('button', 'category-tab', label);
    button.type = 'button';
    button.setAttribute('role', 'tab');
    button.dataset.category = value;
    if (toneIndex !== null) button.dataset.tone = String(toneIndex);
    button.setAttribute('aria-selected', String(normalizeText(currentCategory) === normalizeText(value)));
    button.addEventListener('click', () => {
        currentCategory = value;
        resetPagination();
        renderCategoryFilters(true);
        applyFilters();
        writeStateToUrl();
    });
    return button;
}

function revealActiveCategory(container, active, smooth = false) {
    if (!active || active === container.firstElementChild) {
        container.scrollTo({ left: 0, behavior: smooth ? 'smooth' : 'auto' });
        return;
    }

    const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const maxScroll = Math.max(0, container.scrollWidth - container.clientWidth);
    const containerRect = container.getBoundingClientRect();
    const activeRect = active.getBoundingClientRect();
    const activeLeft = activeRect.left - containerRect.left + container.scrollLeft;
    let target = activeLeft - (container.clientWidth - activeRect.width) / 2;
    const previous = active.previousElementSibling;

    if (previous) {
        const comfortableInset = 8;
        const previousRect = previous.getBoundingClientRect();
        const previousLeft = previousRect.left - containerRect.left + container.scrollLeft;
        const previousLeftAtTarget = previousLeft - target;
        if (previousLeftAtTarget < comfortableInset && previousLeftAtTarget + previousRect.width > 0) {
            target = previousLeft - comfortableInset;
        }
    }

    container.scrollTo({
        left: Math.max(0, Math.min(target, maxScroll)),
        behavior: smooth && !prefersReducedMotion ? 'smooth' : 'auto'
    });
}

function renderCategoryFilters(smooth = false) {
    const container = document.getElementById('filters-container');
    if (!container) return;
    const fragment = document.createDocumentFragment();
    fragment.append(createCategoryButton('Todos', 'todos', null));
    CATEGORIES.forEach((category, index) => {
        fragment.append(createCategoryButton(formatCategoryLabel(category.name), category.name, index % 8));
    });
    container.replaceChildren(fragment);
    const active = container.querySelector('[aria-selected="true"]');
    requestAnimationFrame(() => revealActiveCategory(container, active, smooth));
}

function sortProducts(products) {
    const sorted = [...products];
    if (currentSort === 'name-asc') return sorted.sort((a, b) => a.name.localeCompare(b.name, 'es', { sensitivity: 'base' }));
    if (currentSort === 'name-desc') return sorted.sort((a, b) => b.name.localeCompare(a.name, 'es', { sensitivity: 'base' }));
    if (currentSort === 'price-asc') return sorted.sort((a, b) => a.price - b.price);
    if (currentSort === 'price-desc') return sorted.sort((a, b) => b.price - a.price);
    return sorted.sort((a, b) => b.createdAt - a.createdAt);
}

function applyFilters() {
    const search = normalizeText(currentSearch);
    const category = normalizeText(currentCategory);
    const filtered = PRODUCTS.filter(product => {
        const matchesCategory = category === 'todos' || product.categoryKey === category;
        const searchable = normalizeText(`${product.name} ${product.sku} ${product.variants.join(' ')}`);
        return matchesCategory && searchable.includes(search);
    });
    currentSortedProducts = sortProducts(filtered);
    renderProductsState();
}

function updateCatalogSummary(count) {
    const summary = document.getElementById('catalog-summary');
    if (!summary) return;
    if (!productsLoaded || productsError) {
        summary.textContent = '';
        return;
    }
    const details = [];
    if (currentSearch) details.push(`para “${currentSearch}”`);
    if (currentCategory !== 'todos') details.push(`en ${formatCategoryLabel(currentCategory)}`);
    summary.textContent = `${count} ${count === 1 ? 'producto' : 'productos'}${details.length ? ` ${details.join(' ')}` : ''}`;
}

function createState(title, body, actionLabel, action) {
    const state = makeElement('div', 'catalog-state');
    state.append(makeElement('span', 'catalog-state-mark', 'ET'), makeElement('h3', '', title), makeElement('p', '', body));
    if (actionLabel && action) {
        const button = makeElement('button', 'button button--quiet', actionLabel);
        button.type = 'button';
        button.addEventListener('click', action);
        state.append(button);
    }
    return state;
}

function renderProductsState() {
    const grid = document.getElementById('products-grid');
    const loadMore = document.getElementById('load-more-container');
    if (!grid || !loadMore) return;
    grid.setAttribute('aria-busy', 'false');
    grid.removeAttribute('aria-label');
    loadMore.replaceChildren();

    if (productsError) {
        grid.replaceChildren(createState('No pudimos cargar el catálogo', 'Revisá tu conexión e intentá nuevamente.', 'Volver a intentar', listenToProducts));
        updateCatalogSummary(0);
        return;
    }
    if (!productsLoaded) return;
    if (!PRODUCTS.length) {
        grid.replaceChildren(createState('Todavía no hay productos', 'Cuando El Titán cargue globos, velas y decoración desde el panel, van a aparecer acá. Mientras tanto, escribinos por WhatsApp y te armamos el pedido.'));
        updateCatalogSummary(0);
        return;
    }
    if (!currentSortedProducts.length) {
        const clear = () => {
            currentSearch = '';
            currentCategory = 'todos';
            resetPagination();
            const search = document.getElementById('product-search');
            if (search) search.value = '';
            updateClearSearchButton();
            renderCategoryFilters();
            applyFilters();
            writeStateToUrl();
        };
        grid.replaceChildren(createState('No encontramos productos', 'Probá con otra búsqueda (globos, velas, cotillón) o elegí otra categoría.', 'Ver todo', clear));
        updateCatalogSummary(0);
        return;
    }

    renderProducts();
    updateCatalogSummary(currentSortedProducts.length);
}

function updateProductCardAction(slot, product) {
    const soldOut = isProductSoldOut(product);
    const inCartQty = getProductCartQuantity(product.id);
    const singleVariant = product.variants.length <= 1;

    if (!soldOut && singleVariant && inCartQty > 0) {
        const stepper = makeElement('div', 'card-qty-stepper');
        const dec = makeElement('button', 'card-qty-btn', '−');
        dec.type = 'button';
        dec.setAttribute('aria-label', `Quitar una unidad de ${product.name}`);
        dec.addEventListener('click', () => decrementProductInCart(product.id, product.variants[0]));

        const val = makeElement('span', 'card-qty-value', String(inCartQty));
        val.setAttribute('aria-label', `En el pedido: ${inCartQty}`);

        const inc = makeElement('button', 'card-qty-btn', '+');
        inc.type = 'button';
        inc.setAttribute('aria-label', `Sumar una unidad de ${product.name}`);
        inc.addEventListener('click', () => addToCart(product, product.variants[0], imageForVariant(product, product.variants[0]), 1));

        stepper.append(dec, val, inc);
        slot.replaceChildren(stepper);
        return;
    }

    const button = makeElement('button', 'product-action');
    button.type = 'button';
    button.disabled = soldOut;
    button.classList.toggle('is-in-cart', !soldOut && inCartQty > 0);
    if (soldOut) {
        button.textContent = 'Agotado';
    } else if (inCartQty > 0) {
        button.textContent = `En el pedido (${inCartQty}) · Elegir`;
    } else {
        button.textContent = singleVariant ? 'Agregar' : 'Elegir opción';
    }
    button.addEventListener('click', () => {
        if (!singleVariant) openQuickView(product);
        else addToCart(product, product.variants[0], imageForVariant(product, product.variants[0]), 1);
    });
    slot.replaceChildren(button);
}

function syncProductCardsCartState() {
    document.querySelectorAll('.product-card[data-product-id]').forEach(card => {
        const product = PRODUCTS.find(item => item.id === card.dataset.productId);
        const slot = card.querySelector('.product-action-slot');
        if (product && slot) updateProductCardAction(slot, product);
    });
}

function createProductCard(product) {
    const card = makeElement('article', 'product-card');
    card.id = `product-${product.id}`;
    card.dataset.productId = product.id;

    const mediaButton = makeElement('button', 'product-media');
    mediaButton.type = 'button';
    mediaButton.setAttribute('aria-label', `Ver ${product.name}`);
    const fallback = makeElement('span', 'image-fallback', 'El Titán');
    fallback.setAttribute('aria-hidden', 'true');
    const image = document.createElement('img');
    image.src = imageForVariant(product, product.variants[0]);
    image.alt = product.name;
    image.width = 560;
    image.height = 680;
    image.loading = 'lazy';
    image.decoding = 'async';
    attachImageFallback(image, mediaButton, product.image);
    mediaButton.append(fallback, image);
    mediaButton.addEventListener('click', () => openQuickView(product));

    const info = makeElement('div', 'product-info');
    const titleButton = makeElement('button', 'product-name', product.name);
    titleButton.type = 'button';
    titleButton.title = product.name;
    titleButton.addEventListener('click', () => openQuickView(product));
    info.append(titleButton);

    const price = makeElement('strong', 'product-price', currency.format(product.price));
    info.append(price);

    const hasVariants = product.variants.length > 1;
    const metaLine = makeElement('span', 'product-meta-line', hasVariants ? `${product.variants.length} opciones` : '\u00a0');
    if (!hasVariants) metaLine.setAttribute('aria-hidden', 'true');
    info.append(metaLine);

    const actionSlot = makeElement('div', 'product-action-slot');
    updateProductCardAction(actionSlot, product);

    card.append(mediaButton, info, actionSlot);
    return card;
}

function resetPagination() {
    productsLimit = PRODUCTS_PER_PAGE;
    renderedCount = 0;
    autoLoadsUsed = 0;
    loadMoreObserver?.disconnect();
    loadMoreObserver = null;
}

function renderProducts(append = false) {
    const grid = document.getElementById('products-grid');
    const loadMore = document.getElementById('load-more-container');
    if (!grid || !loadMore) return;

    loadMoreObserver?.disconnect();
    loadMoreObserver = null;

    const total = currentSortedProducts.length;
    const targetCount = Math.min(productsLimit, total);
    const startIndex = append ? renderedCount : 0;

    const fragment = document.createDocumentFragment();
    currentSortedProducts.slice(startIndex, targetCount).forEach(product => {
        fragment.append(createProductCard(product));
    });

    if (append) grid.append(fragment);
    else grid.replaceChildren(fragment);

    renderedCount = targetCount;

    if (renderedCount >= total) {
        loadMore.replaceChildren();
        return;
    }

    const remaining = total - renderedCount;
    const nextBatch = Math.min(PRODUCTS_PER_PAGE, remaining);

    const wrapper = makeElement('div', 'load-more-panel');
    const status = makeElement('p', 'load-more-status', `Mostrando ${renderedCount} de ${total} productos`);
    const progress = makeElement('div', 'load-more-progress');
    progress.setAttribute('aria-hidden', 'true');
    const bar = makeElement('span');
    bar.style.width = `${Math.round((renderedCount / total) * 100)}%`;
    progress.append(bar);

    const actions = makeElement('div', 'load-more-actions');
    const moreButton = makeElement('button', 'button load-more-button', `Ver ${nextBatch} productos más`);
    moreButton.type = 'button';
    moreButton.addEventListener('click', () => {
        productsLimit += PRODUCTS_PER_PAGE;
        renderProducts(true);
    });
    actions.append(moreButton);

    if (remaining > PRODUCTS_PER_PAGE) {
        const allButton = makeElement('button', 'load-more-all', `Ver los ${remaining} restantes`);
        allButton.type = 'button';
        allButton.addEventListener('click', () => {
            productsLimit = total;
            renderProducts(true);
        });
        actions.append(allButton);
    }

    wrapper.append(status, progress, actions);
    loadMore.replaceChildren(wrapper);

    if (autoLoadsUsed < MAX_AUTO_LOADS && 'IntersectionObserver' in window) {
        loadMoreObserver = new IntersectionObserver(entries => {
            if (!entries.some(entry => entry.isIntersecting)) return;
            loadMoreObserver?.disconnect();
            loadMoreObserver = null;
            autoLoadsUsed += 1;
            productsLimit += PRODUCTS_PER_PAGE;
            renderProducts(true);
        }, { rootMargin: '220px 0px' });
        loadMoreObserver.observe(wrapper);
    }
}

function renderSkeletons() {
    const grid = document.getElementById('products-grid');
    if (!grid) return;
    grid.setAttribute('aria-busy', 'true');
    grid.setAttribute('aria-label', 'Cargando productos…');
    const fragment = document.createDocumentFragment();
    for (let index = 0; index < 6; index += 1) {
        const skeleton = makeElement('div', 'skeleton-card');
        skeleton.setAttribute('aria-hidden', 'true');
        skeleton.append(makeElement('div', 'skeleton-image'), makeElement('div', 'skeleton-line skeleton-line--wide'), makeElement('div', 'skeleton-line'));
        fragment.append(skeleton);
    }
    grid.replaceChildren(fragment);
}

function createArrival(product) {
    const button = makeElement('button', 'arrival-card');
    button.type = 'button';
    button.setAttribute('aria-label', `Ver ${product.name}`);
    const media = makeElement('span', 'arrival-media');
    const fallback = makeElement('span', 'image-fallback', 'ET');
    fallback.setAttribute('aria-hidden', 'true');
    const image = document.createElement('img');
    image.src = imageForVariant(product, product.variants[0]);
    image.alt = '';
    image.width = 240;
    image.height = 288;
    image.loading = 'lazy';
    attachImageFallback(image, media, product.image);
    media.append(fallback, image);
    const name = makeElement('span', 'arrival-name', product.name);
    const price = makeElement('strong', 'arrival-price', currency.format(product.price));
    button.append(media, name, price);
    button.addEventListener('click', () => openQuickView(product));
    return button;
}

function renderNewArrivals() {
    const section = document.getElementById('nuevos-ingresos');
    const track = document.getElementById('new-arrivals-track');
    if (!section || !track) return;
    const sorted = [...PRODUCTS].sort((a, b) => b.createdAt - a.createdAt);
    const newest = sorted.length > 5 ? sorted.slice(3, 11) : sorted.slice(0, 8);
    section.hidden = newest.length === 0;
    const fragment = document.createDocumentFragment();
    newest.forEach(product => fragment.append(createArrival(product)));
    track.replaceChildren(fragment);
}

function renderHeroProduct() {
    const stage = document.getElementById('hero-stage');
    if (!stage) return;
    const featured = [...PRODUCTS].sort((a, b) => b.createdAt - a.createdAt).slice(0, 3);
    if (!featured.length) {
        stage.hidden = true;
        return;
    }
    stage.hidden = false;

    const fragment = document.createDocumentFragment();
    featured.forEach((product, index) => {
        const card = makeElement('button', 'hero-stage-card');
        card.type = 'button';
        card.setAttribute('aria-label', `Ver ${product.name}`);

        const media = makeElement('span', 'hero-stage-media');
        const fallback = makeElement('span', 'image-fallback', 'El Titán');
        fallback.setAttribute('aria-hidden', 'true');
        const image = document.createElement('img');
        image.src = imageForVariant(product, product.variants[0]);
        image.alt = product.name;
        image.width = 560;
        image.height = 700;
        if (index === 0) image.fetchPriority = 'high';
        attachImageFallback(image, media, product.image);
        media.append(fallback, image);

        const meta = makeElement('span', 'hero-stage-meta');
        meta.append(
            makeElement('span', 'hero-stage-name', product.name),
            makeElement('strong', 'hero-stage-price', currency.format(product.price))
        );

        card.append(media, meta);
        card.addEventListener('click', () => openQuickView(product));
        fragment.append(card);
    });
    stage.replaceChildren(fragment);
}

function updateQuickViewImage() {
    const image = document.getElementById('quick-view-image');
    const media = image?.closest('.quick-view-media');
    if (!image || !media || !activeProduct) return;
    const nextSrc = imageForVariant(activeProduct, activeVariant);
    image.hidden = false;
    media.classList.remove('image-error');
    delete image.dataset.triedSources;
    if (image.getAttribute('src') !== nextSrc) {
        image.classList.add('is-switching');
        image.onload = () => image.classList.remove('is-switching');
        image.src = nextSrc;
    } else {
        image.classList.remove('is-switching');
    }
    image.dataset.originalSrc = nextSrc;
    image.alt = `${activeProduct.name}${activeVariant ? `, ${activeVariant}` : ''}`;
    image.onerror = () => {
        const next = nextImageSource(image, activeProduct.image);
        if (next) {
            image.src = next;
            return;
        }
        media.classList.add('image-error');
        image.classList.remove('is-switching');
        image.hidden = true;
    };
    document.getElementById('quick-view-selection').textContent = activeProduct.variants.length > 1
        ? `Opción seleccionada: ${activeVariant}${isVariantOutOfStock(activeProduct, activeVariant) ? ' (Sin stock)' : ''}`
        : '';
    updateQuickViewActionButton();
}

function updateQuickViewActionButton() {
    const addButton = document.getElementById('quick-view-add');
    const qtyControl = document.getElementById('quick-view-qty-control');
    const qtyValue = document.getElementById('quick-view-qty');
    const qtyDec = document.getElementById('quick-view-qty-dec');
    if (!addButton || !activeProduct) return;
    const unavailable = isProductSoldOut(activeProduct) || isVariantOutOfStock(activeProduct, activeVariant);
    addButton.disabled = unavailable;
    if (qtyControl) qtyControl.hidden = unavailable;
    if (qtyValue) qtyValue.textContent = String(activeQuantity);
    if (qtyDec) qtyDec.disabled = activeQuantity <= 1;
    addButton.textContent = unavailable
        ? (activeProduct.variants.length > 1 ? 'Variante sin stock' : 'Agotado')
        : (activeQuantity > 1 ? `Agregar ${activeQuantity} al pedido` : 'Agregar al pedido');
}

function renderVariantOptions(product) {
    const fieldset = document.getElementById('quick-view-variants');
    const container = document.getElementById('quick-view-variant-options');
    if (!fieldset || !container) return;
    fieldset.hidden = product.variants.length <= 1;
    const fragment = document.createDocumentFragment();
    product.variants.forEach(variant => {
        const outOfStock = isVariantOutOfStock(product, variant);
        const button = makeElement(
            'button',
            outOfStock ? 'variant-option is-out-of-stock' : 'variant-option',
            outOfStock ? `${variant} · Sin stock` : variant
        );
        button.type = 'button';
        button.setAttribute('role', 'radio');
        button.setAttribute('aria-checked', String(variant === activeVariant));
        button.addEventListener('click', () => {
            activeVariant = variant;
            activeQuantity = 1;
            container.querySelectorAll('.variant-option').forEach(option => option.setAttribute('aria-checked', String(option === button)));
            updateQuickViewImage();
        });
        fragment.append(button);
    });
    container.replaceChildren(fragment);
}

function setBackdrop(open) {
    const backdrop = document.getElementById('modal-backdrop');
    if (!backdrop) return;
    backdrop.hidden = !open;
    requestAnimationFrame(() => backdrop.classList.toggle('is-visible', open));
}

function openQuickView(product) {
    const modal = document.getElementById('quick-view');
    if (!modal) return;
    window.clearTimeout(quickViewCloseTimer);
    activeProduct = product;
    activeQuantity = 1;
    activeVariant = product.variants.find(variant => !isVariantOutOfStock(product, variant))
        || product.variants[0]
        || 'Único';
    quickViewLastFocus = document.activeElement;
    document.getElementById('quick-view-category').textContent = formatCategoryLabel(product.category);
    document.getElementById('quick-view-title').textContent = product.name;
    document.getElementById('quick-view-price').textContent = currency.format(product.price);
    renderVariantOptions(product);
    updateQuickViewImage();
    writeStateToUrl();
    modal.hidden = false;
    modal.setAttribute('aria-hidden', 'false');
    document.body.classList.add('modal-open');
    setBackdrop(true);
    requestAnimationFrame(() => {
        modal.classList.add('is-open');
        document.getElementById('quick-view-close')?.focus();
    });
}

function closeQuickView() {
    const modal = document.getElementById('quick-view');
    if (!modal || modal.hidden) return;
    activeProduct = null;
    writeStateToUrl();
    modal.classList.remove('is-open');
    modal.setAttribute('aria-hidden', 'true');
    setBackdrop(false);
    quickViewCloseTimer = window.setTimeout(() => {
        modal.hidden = true;
        document.body.classList.remove('modal-open');
    }, 240);
    quickViewLastFocus?.focus?.();
}

function trapQuickViewFocus(event) {
    const modal = document.getElementById('quick-view');
    if (event.key === 'Escape') {
        closeQuickView();
        return;
    }
    if (event.key !== 'Tab') return;
    const focusable = [...modal.querySelectorAll(focusableSelector)].filter(el => !el.hidden && el.offsetParent !== null);
    const first = focusable[0];
    const last = focusable.at(-1);
    if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
    }
}

function updateClearSearchButton() {
    const button = document.getElementById('clear-search-btn');
    if (button) button.hidden = !document.getElementById('product-search')?.value;
}

function initCatalogControls() {
    const search = document.getElementById('product-search');
    search?.addEventListener('input', event => {
        currentSearch = event.target.value.trim();
        resetPagination();
        updateClearSearchButton();
        applyFilters();
        writeStateToUrl();
    });
    document.getElementById('clear-search-btn')?.addEventListener('click', () => {
        search.value = '';
        currentSearch = '';
        resetPagination();
        updateClearSearchButton();
        applyFilters();
        writeStateToUrl();
        search.focus();
    });
    document.getElementById('sort-select')?.addEventListener('change', event => {
        currentSort = event.target.value;
        resetPagination();
        applyFilters();
        writeStateToUrl();
    });
}

function handleHorizontalKeyNav(event, selector) {
    if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return;
    const items = [...event.currentTarget.querySelectorAll(selector)];
    const currentIndex = items.indexOf(document.activeElement);
    if (currentIndex === -1 || !items.length) return;
    event.preventDefault();
    let nextIndex = currentIndex;
    if (event.key === 'ArrowRight') nextIndex = (currentIndex + 1) % items.length;
    else if (event.key === 'ArrowLeft') nextIndex = (currentIndex - 1 + items.length) % items.length;
    else if (event.key === 'Home') nextIndex = 0;
    else if (event.key === 'End') nextIndex = items.length - 1;
    items[nextIndex].focus();
    items[nextIndex].click();
}

function initQuickView() {
    const modal = document.getElementById('quick-view');
    document.getElementById('quick-view-close')?.addEventListener('click', closeQuickView);
    document.getElementById('modal-backdrop')?.addEventListener('click', closeQuickView);
    document.getElementById('quick-view-qty-dec')?.addEventListener('click', () => {
        if (activeQuantity > 1) {
            activeQuantity -= 1;
            updateQuickViewActionButton();
        }
    });
    document.getElementById('quick-view-qty-inc')?.addEventListener('click', () => {
        if (activeQuantity < 99) {
            activeQuantity += 1;
            updateQuickViewActionButton();
        }
    });
    document.getElementById('quick-view-add')?.addEventListener('click', () => {
        if (!activeProduct) return;
        if (isProductSoldOut(activeProduct) || isVariantOutOfStock(activeProduct, activeVariant)) return;
        addToCart(activeProduct, activeVariant, imageForVariant(activeProduct, activeVariant), activeQuantity);
        activeQuantity = 1;
        if (activeProduct.variants.length > 1) {
            updateQuickViewActionButton();
        } else {
            closeQuickView();
        }
    });
    document.getElementById('quick-view-share')?.addEventListener('click', () => {
        if (!activeProduct) return;
        const url = new URL(window.location.href);
        url.searchParams.set('producto', activeProduct.id);
        copyText(url.href).then(() => {
            announce('Enlace del producto copiado.');
        }).catch(() => {
            announce('No se pudo copiar el enlace.');
        });
    });
    document.getElementById('quick-view-variant-options')?.addEventListener('keydown', event => {
        handleHorizontalKeyNav(event, '.variant-option');
    });
    document.getElementById('filters-container')?.addEventListener('keydown', event => {
        handleHorizontalKeyNav(event, '.category-tab');
    });
    window.addEventListener('eltitan:cart-changed', syncProductCardsCartState);
    modal?.addEventListener('keydown', trapQuickViewFocus);
}

function initConnectionStatus() {
    const status = document.getElementById('connection-status');
    if (!status) return;
    const update = () => { status.hidden = navigator.onLine; };
    window.addEventListener('online', update);
    window.addEventListener('offline', update);
    update();
}

function initWhatsAppLinks() {
    // Sin VITE_WHATSAPP_NUMBER el enlace quedaría roto: lo ocultamos y el pedido se copia.
    const links = ['header-whatsapp-link', 'footer-whatsapp-link', 'hero-whatsapp-link']
        .map(id => document.getElementById(id))
        .filter(Boolean);
    if (!WHATSAPP_NUMBER) {
        links.forEach(link => {
            link.hidden = true;
            link.setAttribute('aria-hidden', 'true');
        });
        return;
    }
    const url = `https://wa.me/${WHATSAPP_NUMBER}?text=${encodeURIComponent('¡Hola El Titán! Quería hacer una consulta.')}`;
    links.forEach(link => { link.href = url; });
}

// Mensajes del modo demo (sin Firebase): explica por qué no hay catálogo real todavía.
function initDemoNotice() {
    const notice = document.getElementById('catalog-demo-notice');
    if (!notice) return;
    const dismiss = notice.querySelector('.catalog-demo-dismiss');
    dismiss?.addEventListener('click', () => {
        notice.hidden = true;
        notice.dataset.dismissed = 'true';
    });
}

function initArrivalsCarousel() {
    const track = document.getElementById('new-arrivals-track');
    const prev = document.getElementById('arrivals-prev');
    const next = document.getElementById('arrivals-next');
    if (!track || !prev || !next) return;

    const updateButtons = () => {
        const maxScroll = Math.max(0, track.scrollWidth - track.clientWidth);
        prev.disabled = track.scrollLeft <= 4;
        next.disabled = track.scrollLeft >= maxScroll - 4;
        track.classList.toggle('has-more-right', track.scrollLeft < maxScroll - 8);
    };

    const scrollStep = direction => {
        const amount = Math.max(240, Math.round(track.clientWidth * 0.72));
        track.scrollBy({ left: direction * amount, behavior: 'smooth' });
    };

    prev.addEventListener('click', () => scrollStep(-1));
    next.addEventListener('click', () => scrollStep(1));
    track.addEventListener('scroll', updateButtons, { passive: true });
    window.addEventListener('resize', updateButtons, { passive: true });

    const observer = new MutationObserver(() => requestAnimationFrame(updateButtons));
    observer.observe(track, { childList: true });
    updateButtons();
}

function initHeaderScroll() {
    const header = document.getElementById('main-header');
    if (!header) return;
    const update = () => header.classList.toggle('is-scrolled', window.scrollY > 12);
    window.addEventListener('scroll', update, { passive: true });
    update();
}

// Marca el <body> cuando el catálogo corre con productos de ejemplo: el CSS muestra
// ahí el aviso discreto (.catalog-demo-notice) y las pistas de configuración.
function markDemoHint() {
    if (FIREBASE_CONFIG_MISSING) document.documentElement.classList.add('is-demo');
}

function initPublicUI() {
    readStateFromUrl();
    markDemoHint();
    initDemoNotice();
    renderCategoryFilters();
    initCatalogControls();
    initQuickView();
    initArrivalsCarousel();
    initConnectionStatus();
    initWhatsAppLinks();
    initHeaderScroll();
    listenToProducts();
    listenToCategories();
}

export { initPublicUI, listenToCategories, listenToProducts, renderSkeletons };
