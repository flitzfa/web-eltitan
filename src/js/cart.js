import { WHATSAPP_NUMBER } from './firebase-config.js';

// Clave propia de El Titán (v1). La clave genérica 'cart' se lee una sola vez para no perder pedidos.
const STORAGE_KEY = 'eltitan_cart_v1';
const LEGACY_STORAGE_KEYS = ['cart'];
const currency = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 0 });
const focusableSelector = 'a[href], button:not([disabled]), select:not([disabled]), input:not([disabled]), [tabindex]:not([tabindex="-1"])';

let cart = loadCart();
let drawer;
let backdrop;
let confirmModal;
let lastFocusedElement = null;
let confirmLastFocus = null;
let drawerCloseTimer = null;
let confirmCloseTimer = null;

function safeText(value, fallback = '') {
    return typeof value === 'string' ? value : fallback;
}

function safeImageUrl(value) {
    if (!value || typeof value !== 'string') return '';
    if (/^data:image\/(svg\+xml|png|jpeg|webp);/i.test(value)) return value;
    try {
        const url = new URL(value, window.location.href);
        return ['http:', 'https:'].includes(url.protocol) ? url.href : '';
    } catch {
        return '';
    }
}

function normalizeCartItem(item) {
    if (!item || typeof item !== 'object') return null;
    const quantity = Math.max(1, Math.floor(Number(item.quantity) || 1));
    const price = Math.max(0, Number(item.price) || 0);
    return {
        id: safeText(item.id),
        name: safeText(item.name, 'Producto'),
        price,
        variant: safeText(item.variant, 'Único'),
        quantity,
        sku: safeText(item.sku),
        image: safeImageUrl(item.image)
    };
}

function loadCart() {
    try {
        const stored = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]');
        if (Array.isArray(stored) && stored.length) return stored.map(normalizeCartItem).filter(Boolean);
        // Migración: si todavía no hay pedido con la clave de El Titán, rescatamos el anterior.
        for (const legacyKey of LEGACY_STORAGE_KEYS) {
            const legacy = JSON.parse(localStorage.getItem(legacyKey) || '[]');
            if (Array.isArray(legacy) && legacy.length) {
                const migrated = legacy.map(normalizeCartItem).filter(Boolean);
                localStorage.setItem(STORAGE_KEY, JSON.stringify(migrated));
                localStorage.removeItem(legacyKey);
                return migrated;
            }
        }
        return Array.isArray(stored) ? stored.map(normalizeCartItem).filter(Boolean) : [];
    } catch (error) {
        console.warn('No se pudo recuperar el pedido guardado.', error);
        return [];
    }
}

function saveCart() {
    try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(cart));
    } catch (error) {
        console.warn('No se pudo guardar el pedido en este dispositivo.', error);
        announce('No pudimos guardar el pedido en este dispositivo.');
    }
    renderCart();
}

function makeElement(tag, className, text) {
    const element = document.createElement(tag);
    if (className) element.className = className;
    if (text !== undefined) element.textContent = text;
    return element;
}

function announce(message) {
    const region = document.getElementById('toast-region');
    if (!region) return;
    const toast = makeElement('div', 'toast', message);
    region.replaceChildren(toast);
    window.setTimeout(() => toast.remove(), 2600);
}

function createCartItem(item, index) {
    const row = makeElement('article', 'cart-item');

    const media = makeElement('div', 'cart-item-media');
    const fallback = makeElement('span', 'cart-item-fallback', 'ET');
    fallback.setAttribute('aria-hidden', 'true');
    media.append(fallback);
    if (item.image) {
        const image = document.createElement('img');
        image.src = item.image;
        image.alt = '';
        image.width = 80;
        image.height = 96;
        image.loading = 'lazy';
        image.addEventListener('error', () => image.remove(), { once: true });
        media.append(image);
    }

    const details = makeElement('div', 'cart-item-details');
    const topRow = makeElement('div', 'cart-item-top');
    const title = makeElement('h3', '', item.name);
    const price = makeElement('strong', 'cart-item-price', currency.format(item.price * item.quantity));
    topRow.append(title, price);
    const metaParts = [];
    if (item.variant && item.variant !== 'Único') metaParts.push(item.variant);
    const meta = makeElement('p', 'cart-item-meta', metaParts.join(' · '));

    const controls = makeElement('div', 'cart-item-controls');
    const quantity = makeElement('div', 'quantity-control');
    const decrease = makeElement('button', '', '−');
    decrease.type = 'button';
    decrease.setAttribute('aria-label', `Quitar una unidad de ${item.name}`);
    decrease.addEventListener('click', () => changeQuantity(index, -1));
    const amount = makeElement('span', '', String(item.quantity));
    amount.setAttribute('aria-label', `Cantidad: ${item.quantity}`);
    const increase = makeElement('button', '', '+');
    increase.type = 'button';
    increase.setAttribute('aria-label', `Agregar una unidad de ${item.name}`);
    increase.addEventListener('click', () => changeQuantity(index, 1));
    quantity.append(decrease, amount, increase);

    const remove = makeElement('button', 'cart-item-remove', 'Eliminar');
    remove.type = 'button';
    remove.addEventListener('click', () => removeFromCart(index));
    controls.append(quantity, remove);
    details.append(topRow);
    if (meta.textContent) details.append(meta);
    details.append(controls);

    row.append(media, details);
    return row;
}

function getProductCartQuantity(productId) {
    if (!productId) return 0;
    return cart.reduce((sum, item) => (item.id === productId ? sum + item.quantity : sum), 0);
}

function copyText(value) {
    if (navigator.clipboard?.writeText) {
        return navigator.clipboard.writeText(value);
    }
    return new Promise((resolve, reject) => {
        const area = document.createElement('textarea');
        area.value = value;
        area.setAttribute('readonly', '');
        area.style.position = 'fixed';
        area.style.opacity = '0';
        document.body.append(area);
        area.select();
        const ok = document.execCommand('copy');
        area.remove();
        if (ok) resolve();
        else reject(new Error('copy_failed'));
    });
}

function renderCart() {
    const count = document.getElementById('cart-count');
    const items = document.getElementById('cart-items');
    const total = document.getElementById('cart-total-price');
    const clearButton = document.getElementById('clear-cart-btn');
    const options = document.getElementById('cart-options');
    const checkout = document.getElementById('checkout-btn');
    if (!count || !items || !total) return;

    const itemCount = cart.reduce((sum, item) => sum + item.quantity, 0);
    const totalPrice = cart.reduce((sum, item) => sum + item.price * item.quantity, 0);
    count.textContent = String(itemCount);
    count.setAttribute('aria-label', `${itemCount} ${itemCount === 1 ? 'producto' : 'productos'}`);
    count.closest('.cart-trigger')?.classList.toggle('has-items', itemCount > 0);
    total.textContent = currency.format(totalPrice);
    clearButton.hidden = cart.length === 0;
    options.hidden = cart.length === 0;
    checkout.disabled = cart.length === 0;
    // Sin WhatsApp configurado los botones copian el pedido en vez de abrir un wa.me roto.
    syncCheckoutLabels();
    syncOrderPreview();

    if (cart.length === 0) {
        const empty = makeElement('div', 'cart-empty');
        const mark = makeElement('span', 'cart-empty-mark', 'ET');
        mark.setAttribute('aria-hidden', 'true');
        empty.append(mark, makeElement('h3', '', 'Tu pedido está vacío'), makeElement('p', '', 'Sumá productos del catálogo para empezar.'));
        const back = makeElement('button', 'button button--quiet', 'Seguir mirando');
        back.type = 'button';
        back.addEventListener('click', closeCart);
        empty.append(back);
        items.replaceChildren(empty);
        window.dispatchEvent(new CustomEvent('eltitan:cart-changed'));
        return;
    }

    const fragment = document.createDocumentFragment();
    cart.forEach((item, index) => fragment.append(createCartItem(item, index)));
    items.replaceChildren(fragment);
    window.dispatchEvent(new CustomEvent('eltitan:cart-changed'));
}

function addToCart(product, variant = 'Único', image = '', quantity = 1) {
    if (!product) return;
    const qty = Math.max(1, Math.min(99, Math.floor(Number(quantity) || 1)));
    const selectedVariant = safeText(variant, 'Único');
    const existing = cart.find(item => item.id === product.id && item.variant === selectedVariant);
    if (existing) {
        existing.quantity += qty;
        if (!existing.image) existing.image = safeImageUrl(image || product.image);
    } else {
        cart.push(normalizeCartItem({
            id: product.id,
            name: product.name,
            price: product.price,
            variant: selectedVariant,
            quantity: qty,
            sku: product.sku,
            image: image || product.image
        }));
    }
    saveCart();
    const variantSuffix = selectedVariant !== 'Único' ? ` (${selectedVariant})` : '';
    announce(qty > 1
        ? `Se agregaron ${qty} × ${product.name}${variantSuffix} al pedido.`
        : `${product.name}${variantSuffix} se agregó al pedido.`);
}

function decrementProductInCart(productId, variant = 'Único') {
    const selectedVariant = safeText(variant, 'Único');
    const index = cart.findIndex(item => item.id === productId && item.variant === selectedVariant);
    if (index === -1) return;
    changeQuantity(index, -1);
}

function changeQuantity(index, amount) {
    if (!cart[index]) return;
    cart[index].quantity += amount;
    if (cart[index].quantity <= 0) cart.splice(index, 1);
    saveCart();
}

function removeFromCart(index) {
    if (!cart[index]) return;
    const [removed] = cart.splice(index, 1);
    saveCart();
    announce(`${removed.name} se eliminó del pedido.`);
}

function openConfirmClear() {
    if (!cart.length || !confirmModal) return;
    window.clearTimeout(confirmCloseTimer);
    confirmLastFocus = document.activeElement;
    confirmModal.hidden = false;
    confirmModal.setAttribute('aria-hidden', 'false');
    requestAnimationFrame(() => {
        confirmModal.classList.add('is-open');
        document.getElementById('confirm-cancel')?.focus();
    });
}

function closeConfirmClear(restoreFocus = true) {
    if (!confirmModal || confirmModal.hidden) return;
    confirmModal.classList.remove('is-open');
    confirmModal.setAttribute('aria-hidden', 'true');
    confirmCloseTimer = window.setTimeout(() => {
        confirmModal.hidden = true;
    }, 200);
    if (restoreFocus) confirmLastFocus?.focus?.();
}

function confirmClearCart() {
    cart = [];
    saveCart();
    closeConfirmClear(false);
    document.getElementById('cart-close')?.focus();
    announce('El pedido quedó vacío.');
}

function trapConfirmFocus(event) {
    if (event.key === 'Escape') {
        event.stopPropagation();
        closeConfirmClear();
        return;
    }
    if (event.key !== 'Tab') return;
    const focusable = [...confirmModal.querySelectorAll(focusableSelector)].filter(el => !el.hidden && el.offsetParent !== null);
    if (!focusable.length) return;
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

function clearCart() {
    if (!cart.length) return;
    openConfirmClear();
}

function setOverlay(open) {
    if (!backdrop) return;
    backdrop.hidden = !open;
    requestAnimationFrame(() => backdrop.classList.toggle('is-visible', open));
}

function openCart() {
    if (!drawer || !drawer.hidden) return;
    window.clearTimeout(drawerCloseTimer);
    lastFocusedElement = document.activeElement;
    drawer.hidden = false;
    drawer.setAttribute('aria-hidden', 'false');
    document.body.classList.add('modal-open');
    setOverlay(true);
    requestAnimationFrame(() => {
        drawer.classList.add('is-open');
        drawer.querySelector('#cart-close')?.focus();
    });
}

function closeCart() {
    if (!drawer || drawer.hidden) return;
    drawer.classList.remove('is-open');
    drawer.setAttribute('aria-hidden', 'true');
    setOverlay(false);
    drawerCloseTimer = window.setTimeout(() => {
        drawer.hidden = true;
        document.body.classList.remove('modal-open');
    }, 240);
    lastFocusedElement?.focus?.({ preventScroll: true });
}

function trapFocus(event) {
    if (event.key === 'Escape') {
        closeCart();
        return;
    }
    if (event.key !== 'Tab') return;
    const focusable = [...drawer.querySelectorAll(focusableSelector)].filter(el => !el.hidden && el.offsetParent !== null);
    if (!focusable.length) return;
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

function updatePaymentInfo() {
    const payment = document.getElementById('payment-method');
    const info = document.getElementById('transfer-info');
    if (payment && info) info.hidden = payment.value !== 'Transferencia';
}

// Mensaje pensado para leerse bien en WhatsApp y para que la app Android lo pueda parsear:
// un renglón por producto con cantidad, nombre, referencia y subtotal, y el total marcado.
function buildOrderMessage() {
    const delivery = document.getElementById('delivery-method')?.value || 'A coordinar';
    const payment = document.getElementById('payment-method')?.value || 'A coordinar';
    let total = 0;
    const lines = ['¡Hola *El Titán*! Quiero hacer el siguiente pedido:', ''];
    cart.forEach((item, index) => {
        const subtotal = item.price * item.quantity;
        total += subtotal;
        const reference = item.sku ? ` (Ref: ${item.sku})` : '';
        const variant = item.variant && item.variant !== 'Único' ? ` (${item.variant})` : '';
        lines.push(`${index + 1}. ${item.quantity} × *${item.name}*${reference}${variant}: ${currency.format(subtotal)}`);
    });
    lines.push('', `*Total estimado: ${currency.format(total)}*`, '', `*Entrega:* ${delivery}`, `*Pago:* ${payment}`);
    if (payment === 'Transferencia') lines.push('Adjunto el comprobante de la transferencia en este chat.');
    if (!WHATSAPP_NUMBER) lines.push('', '_Escribí al comercio para confirmar la entrega._');
    return lines.join('\n');
}

// Sin número de WhatsApp no abrimos un wa.me roto: copiamos el pedido y, además, lo
// mostramos en un cuadro de texto para que se pueda copiar a mano si el portapapeles falla.
function showOrderPreview() {
    const preview = document.getElementById('order-preview');
    if (!preview) return false;
    preview.open = true;
    const text = document.getElementById('order-preview-text');
    text?.focus?.({ preventScroll: true });
    text?.scrollIntoView?.({ block: 'nearest' });
    return true;
}

function syncOrderPreview() {
    const text = document.getElementById('order-preview-text');
    if (!text) return;
    text.value = cart.length ? buildOrderMessage() : '';
    if (!cart.length) {
        const preview = document.getElementById('order-preview');
        if (preview) preview.open = false;
    }
}

function sendOrderWithoutNumber(message) {
    announce('Falta configurar el WhatsApp del comercio: copiamos tu pedido para que lo pegues en la app.');
    copyText(message)
        .then(() => announce('Pedido copiado. Nos falta configurar el número de WhatsApp del comercio (VITE_WHATSAPP_NUMBER).'))
        .catch(() => {
            showOrderPreview();
            announce('No pudimos copiar el pedido: te lo dejamos listo para copiar a mano.');
        });
}

function sendWhatsAppOrder() {
    if (!cart.length) {
        announce('Sumá al menos un producto para continuar.');
        return;
    }
    const message = buildOrderMessage();
    if (!WHATSAPP_NUMBER) {
        sendOrderWithoutNumber(message);
        return;
    }
    window.open(`https://wa.me/${WHATSAPP_NUMBER}?text=${encodeURIComponent(message)}`, '_blank', 'noopener');
}

// Botón "Copiar pedido" del carrito: sirve con o sin número configurado.
function copyOrderMessage() {
    if (!cart.length) {
        announce('Sumá al menos un producto para continuar.');
        return;
    }
    copyText(buildOrderMessage())
        .then(() => announce('Pedido copiado. Ya lo podés pegar en WhatsApp.'))
        .catch(() => {
            showOrderPreview();
            announce('No pudimos copiar el pedido: te lo dejamos listo para copiar a mano.');
        });
}

// Ajusta los botones del pie del carrito según haya o no número de WhatsApp configurado.
function syncCheckoutLabels() {
    const checkout = document.getElementById('checkout-btn');
    const copyButton = document.getElementById('copy-order-btn');
    if (checkout) {
        checkout.dataset.mode = WHATSAPP_NUMBER ? 'send' : 'copy';
        if (!WHATSAPP_NUMBER) checkout.textContent = 'Copiar pedido';
        else checkout.textContent = 'Enviar pedido por WhatsApp';
    }
    if (copyButton) copyButton.hidden = !WHATSAPP_NUMBER;
}

function initCustomCartSelects() {
    const selects = [...document.querySelectorAll('.cart-select')];
    if (!selects.length) return;

    const closeAll = (except = null) => {
        selects.forEach(wrap => {
            if (wrap === except) return;
            const trigger = wrap.querySelector('.cart-select-trigger');
            const menu = wrap.querySelector('.cart-select-menu');
            wrap.classList.remove('is-open');
            trigger?.setAttribute('aria-expanded', 'false');
            if (menu) menu.hidden = true;
        });
    };

    selects.forEach(wrap => {
        const trigger = wrap.querySelector('.cart-select-trigger');
        const menu = wrap.querySelector('.cart-select-menu');
        const hiddenInput = document.getElementById(wrap.dataset.selectTarget);
        const labelSpan = trigger?.querySelector('span');
        const options = [...wrap.querySelectorAll('.cart-select-option')];
        if (!trigger || !menu || !hiddenInput) return;

        // Solo responde a un clic completo (click), nunca a mousedown ni al texto del título.
        trigger.addEventListener('click', event => {
            event.stopPropagation();
            const willOpen = menu.hidden;
            closeAll(willOpen ? wrap : null);
            wrap.classList.toggle('is-open', willOpen);
            trigger.setAttribute('aria-expanded', String(willOpen));
            menu.hidden = !willOpen;
        });

        options.forEach(option => {
            option.addEventListener('click', event => {
                event.stopPropagation();
                const value = option.dataset.value || '';
                hiddenInput.value = value;
                if (labelSpan) labelSpan.textContent = option.textContent.trim();
                options.forEach(opt => opt.setAttribute('aria-selected', String(opt === option)));
                closeAll();
                hiddenInput.dispatchEvent(new Event('change', { bubbles: true }));
                trigger.focus();
            });
        });
    });

    drawer?.addEventListener('click', event => {
        if (!event.target.closest('.cart-select')) closeAll();
    });
    drawer?.addEventListener('keydown', event => {
        if (event.key === 'Escape' && selects.some(w => w.classList.contains('is-open'))) {
            event.stopPropagation();
            closeAll();
        }
    });
}

function initCart() {
    // Sin número configurado el CSS muestra la pista de .env y el botón principal copia.
    document.documentElement.classList.toggle('no-whatsapp', !WHATSAPP_NUMBER);
    drawer = document.getElementById('cart-modal');
    backdrop = document.getElementById('modal-backdrop');
    confirmModal = document.getElementById('confirm-modal');
    document.getElementById('cart-trigger')?.addEventListener('click', openCart);
    document.getElementById('cart-close')?.addEventListener('click', closeCart);
    document.getElementById('clear-cart-btn')?.addEventListener('click', clearCart);
    document.getElementById('confirm-cancel')?.addEventListener('click', () => closeConfirmClear());
    document.getElementById('confirm-accept')?.addEventListener('click', confirmClearCart);
    confirmModal?.addEventListener('click', event => {
        if (event.target === confirmModal) closeConfirmClear();
    });
    confirmModal?.addEventListener('keydown', trapConfirmFocus);
    document.getElementById('payment-method')?.addEventListener('change', updatePaymentInfo);
    initCustomCartSelects();
    // data-mode lo fija renderCart(): 'send' abre WhatsApp, 'copy' copia el pedido.
    document.getElementById('checkout-btn')?.addEventListener('click', event => {
        if (event.currentTarget.dataset.mode === 'copy') copyOrderMessage();
        else sendWhatsAppOrder();
    });
    document.getElementById('copy-order-btn')?.addEventListener('click', copyOrderMessage);
    document.getElementById('transfer-info')?.addEventListener('click', event => {
        const button = event.target.closest('[data-copy]');
        if (!button) return;
        const value = button.dataset.copy;
        const label = button.dataset.copyLabel || 'Dato';
        copyText(value).then(() => {
            const original = button.textContent;
            button.textContent = 'Copiado';
            announce(`${label} copiado.`);
            window.setTimeout(() => { button.textContent = original; }, 1600);
        }).catch(() => {
            announce(`No se pudo copiar el ${label.toLowerCase()}.`);
        });
    });
    backdrop?.addEventListener('click', closeCart);
    drawer?.addEventListener('keydown', trapFocus);
    window.addEventListener('storage', event => {
        if (event.key !== STORAGE_KEY) return;
        cart = loadCart();
        renderCart();
    });
    renderCart();
    updatePaymentInfo();
}

export { addToCart, announce, closeCart, copyText, decrementProductInCart, getProductCartQuantity, initCart, openCart, renderCart };