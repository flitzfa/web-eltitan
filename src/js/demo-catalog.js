// ============================================================
// demo-catalog.js — Catálogo de ejemplo para el modo demostración
// El Titán · Cotillón & Decoración
//
// Se usa SOLO cuando no hay credenciales de Firebase en .env
// (FIREBASE_CONFIG_MISSING === true). Con Firebase configurado el
// catálogo sale 100% de Firestore y estos datos no se tocan.
//
// Las fotos son SVG en data-uri (globos, guirnaldas, velas, cortina,
// vasos y banderín) para que no haya ninguna imagen rota y el sitio
// se vea lindo recién clonado, sin tocar nada.
// ============================================================

const svgImage = (inner, background) => {
    const svg =
        `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 560 680" width="560" height="680">` +
        `<rect width="560" height="680" fill="${background}"/>` +
        inner +
        `</svg>`;
    return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
};

// Globos metalizados: racimo de globos en dorado, fucsia y violeta.
const balloonsSvg = svgImage(
    '<g fill="none" stroke="#d97706" stroke-width="2.5" stroke-linecap="round">' +
    '<path d="M120 470 Q170 380 236 300"/>' +
    '<path d="M280 500 Q282 390 286 290"/>' +
    '<path d="M430 470 Q400 380 336 300"/>' +
    '</g>' +
    '<g transform="translate(236 210) rotate(-6)">' +
    '<ellipse cx="0" cy="0" rx="88" ry="108" fill="#d97706"/>' +
    '<ellipse cx="-26" cy="-34" rx="22" ry="30" fill="#ffffff" opacity="0.35"/>' +
    '<path d="M-15 104 L0 126 L15 104 Z" fill="#b45309"/>' +
    '</g>' +
    '<g transform="translate(286 200)">' +
    '<ellipse cx="0" cy="0" rx="96" ry="118" fill="#e11d68"/>' +
    '<ellipse cx="-28" cy="-38" rx="24" ry="34" fill="#ffffff" opacity="0.3"/>' +
    '<path d="M-16 114 L0 138 L16 114 Z" fill="#be1256"/>' +
    '</g>' +
    '<g transform="translate(336 210) rotate(6)">' +
    '<ellipse cx="0" cy="0" rx="84" ry="104" fill="#7c3aed"/>' +
    '<ellipse cx="-24" cy="-32" rx="20" ry="28" fill="#ffffff" opacity="0.3"/>' +
    '<path d="M-14 100 L0 122 L14 100 Z" fill="#6d28d9"/>' +
    '</g>' +
    '<g fill="#e11d68">' +
    '<circle cx="150" cy="120" r="6"/>' +
    '<circle cx="430" cy="150" r="6"/>' +
    '<circle cx="480" cy="330" r="5"/>' +
    '<circle cx="90" cy="330" r="5"/>' +
    '</g>',
    '#fff2e8'
);

// Guirnalda "Feliz Cumpleaños" colgada con banderines.
const garlandSvg = svgImage(
    '<path d="M0 200 Q280 330 560 200" fill="none" stroke="#4a3f52" stroke-width="3" opacity="0.5"/>' +
    '<g font-family="Georgia, serif" font-size="30" font-weight="700" text-anchor="middle">' +
    '<g transform="translate(120 282) rotate(-7)"><rect x="-45" y="-30" width="90" height="70" rx="8" fill="#e11d68"/><text y="12" fill="#fff">Feliz</text></g>' +
    '<g transform="translate(230 306) rotate(-3)"><rect x="-62" y="-30" width="124" height="70" rx="8" fill="#d97706"/><text y="12" fill="#fff">Cumple</text></g>' +
    '<g transform="translate(348 306) rotate(3)"><rect x="-66" y="-30" width="132" height="70" rx="8" fill="#7c3aed"/><text y="12" fill="#fff">Años</text></g>' +
    '<g transform="translate(456 282) rotate(7)"><rect x="-52" y="-30" width="104" height="70" rx="8" fill="#e11d68"/><text y="12" fill="#fff">¡Fiesta!</text></g>' +
    '</g>' +
    '<g fill="#d97706">' +
    '<circle cx="80" cy="450" r="28"/>' +
    '<circle cx="480" cy="470" r="34"/>' +
    '<circle cx="280" cy="520" r="18"/>' +
    '</g>' +
    '<g fill="#e11d68">' +
    '<circle cx="380" cy="450" r="22"/>' +
    '<circle cx="160" cy="530" r="16"/>' +
    '</g>',
    '#fef3c7'
);

// Velas bengala con chispas.
const sparklersSvg = svgImage(
    '<g stroke="#d97706" stroke-width="9" stroke-linecap="round">' +
    '<path d="M170 560 L212 300"/>' +
    '<path d="M280 590 L286 330"/>' +
    '<path d="M392 560 L356 300"/>' +
    '</g>' +
    '<g fill="#e11d68">' +
    '<circle cx="212" cy="290" r="7"/>' +
    '<circle cx="286" cy="318" r="7"/>' +
    '<circle cx="356" cy="290" r="7"/>' +
    '</g>' +
    '<g stroke="#e11d68" stroke-width="4" stroke-linecap="round">' +
    '<path d="M212 290 L228 250"/><path d="M212 290 L196 252"/><path d="M212 290 L212 240"/>' +
    '<path d="M286 318 L302 280"/><path d="M286 318 L270 282"/><path d="M286 318 L288 268"/>' +
    '<path d="M356 290 L372 250"/><path d="M356 290 L340 252"/><path d="M356 290 L358 238"/>' +
    '</g>' +
    '<g fill="#d97706">' +
    '<circle cx="212" cy="214" r="13"/><circle cx="240" cy="238" r="7"/><circle cx="190" cy="236" r="7"/>' +
    '<circle cx="286" cy="248" r="13"/><circle cx="314" cy="272" r="7"/><circle cx="262" cy="268" r="7"/>' +
    '<circle cx="356" cy="214" r="13"/><circle cx="384" cy="238" r="7"/><circle cx="334" cy="232" r="7"/>' +
    '</g>' +
    '<g fill="#ffffff" opacity="0.8">' +
    '<circle cx="212" cy="214" r="4"/><circle cx="286" cy="248" r="4"/><circle cx="356" cy="214" r="4"/>' +
    '</g>',
    '#23192d'
);

// Cortina metalizada con brillos.
const curtainSvg = svgImage(
    '<defs><linearGradient id="c" x1="0" y1="0" x2="1" y2="1">' +
    '<stop offset="0" stop-color="#e11d68"/><stop offset="0.45" stop-color="#d97706"/><stop offset="1" stop-color="#7c3aed"/>' +
    '</linearGradient></defs>' +
    '<g fill="none" stroke="url(#c)" stroke-width="12">' +
    '<path d="M60 90 Q80 380 60 620"/>' +
    '<path d="M140 90 Q160 380 140 620"/>' +
    '<path d="M220 90 Q240 380 220 620"/>' +
    '<path d="M300 90 Q320 380 300 620"/>' +
    '<path d="M380 90 Q400 380 380 620"/>' +
    '<path d="M460 90 Q480 380 460 620"/>' +
    '</g>' +
    '<g fill="#ffffff" opacity="0.75">' +
    '<circle cx="70" cy="240" r="4"/><circle cx="150" cy="420" r="4"/><circle cx="230" cy="180" r="4"/>' +
    '<circle cx="310" cy="480" r="4"/><circle cx="390" cy="300" r="4"/><circle cx="470" cy="560" r="4"/>' +
    '</g>' +
    '<rect x="0" y="72" width="560" height="12" fill="#d97706"/>',
    '#1f1a24'
);

// Vasos descartables pastel apilados.
const cupsSvg = svgImage(
    '<g>' +
    '<path d="M150 300 L250 300 L234 500 L166 500 Z" fill="#f9a8d4"/>' +
    '<ellipse cx="200" cy="300" rx="50" ry="10" fill="#fbcfe8"/>' +
    '<path d="M310 280 L410 280 L394 480 L326 480 Z" fill="#fcd34d"/>' +
    '<ellipse cx="360" cy="280" rx="50" ry="10" fill="#fde68a"/>' +
    '<path d="M230 380 L330 380 L314 580 L246 580 Z" fill="#c4b5fd"/>' +
    '<ellipse cx="280" cy="380" rx="50" ry="10" fill="#ddd6fe"/>' +
    '</g>' +
    '<g fill="#1f1a24" opacity="0.12">' +
    '<circle cx="220" cy="380" r="5"/><circle cx="380" cy="360" r="5"/><circle cx="300" cy="470" r="5"/>' +
    '</g>' +
    '<g fill="#e11d68"><circle cx="120" cy="200" r="8"/><circle cx="450" cy="220" r="8"/></g>',
    '#fffbf7'
);

// Banderín de triángulos multicolor.
const bannerSvg = svgImage(
    '<path d="M40 160 Q280 260 520 160" fill="none" stroke="#4a3f52" stroke-width="3" opacity="0.5"/>' +
    '<g>' +
    '<path d="M76 186 L152 200 L112 300 Z" fill="#e11d68"/>' +
    '<path d="M166 200 L240 214 L200 312 Z" fill="#d97706"/>' +
    '<path d="M256 212 L330 214 L290 318 Z" fill="#7c3aed"/>' +
    '<path d="M344 204 L418 196 L380 300 Z" fill="#e11d68"/>' +
    '<path d="M430 186 L508 162 L468 272 Z" fill="#d97706"/>' +
    '</g>' +
    '<g fill="none" stroke="#7c3aed" stroke-width="6">' +
    '<path d="M120 500 Q180 460 240 500 Q300 540 360 500 Q420 460 470 496"/>' +
    '</g>' +
    '<g fill="#e11d68"><circle cx="140" cy="420" r="9"/><circle cx="300" cy="430" r="9"/><circle cx="430" cy="410" r="9"/></g>',
    '#f3e8ff'
);

// Antifaz y matasuegras para cumpleaños infantiles.
const partyKitSvg = svgImage(
    '<g transform="rotate(-12 280 250)">' +
    '<path d="M120 210 Q200 150 280 210 Q360 150 440 210 Q400 300 280 290 Q160 300 120 210 Z" fill="#7c3aed"/>' +
    '<ellipse cx="208" cy="228" rx="30" ry="20" fill="#fffbf7"/>' +
    '<ellipse cx="352" cy="228" rx="30" ry="20" fill="#fffbf7"/>' +
    '<circle cx="208" cy="230" r="9" fill="#1f1a24"/>' +
    '<circle cx="352" cy="230" r="9" fill="#1f1a24"/>' +
    '</g>' +
    '<g transform="rotate(10 280 480)">' +
    '<path d="M220 530 L340 530 Q330 420 280 380 Q230 420 220 530 Z" fill="#d97706"/>' +
    '<path d="M280 380 Q250 330 286 300 Q320 330 290 382 Z" fill="#e11d68"/>' +
    '</g>' +
    '<g fill="#fcd34d"><circle cx="120" cy="420" r="10"/><circle cx="452" cy="380" r="10"/><circle cx="90" cy="520" r="8"/></g>',
    '#ffe4ee'
);

// Productos de ejemplo: 7 artículos de cotillón y decoración (precios en ARS).
export const DEMO_PRODUCTS = [
    {
        id: 'demo-globos-metalizados',
        name: 'Set de Globos Metalizados Dorado y Fucsia',
        category: 'Globos',
        price: 12500,
        sku: 'ET-001',
        variants: ['Kit 10', 'Kit 20', 'Kit 30'],
        image: balloonsSvg,
        createdAt: Date.UTC(2026, 0, 18, 14)
    },
    {
        id: 'demo-guirnalda-cumple',
        name: 'Guirnalda Feliz Cumpleaños',
        category: 'Decoración',
        price: 4800,
        sku: 'ET-002',
        variants: ['Único'],
        image: garlandSvg,
        createdAt: Date.UTC(2026, 0, 17, 11)
    },
    {
        id: 'demo-velas-bengala',
        name: 'Velas Bengala x6',
        category: 'Velas',
        price: 3200,
        sku: 'ET-003',
        variants: ['Único'],
        image: sparklersSvg,
        createdAt: Date.UTC(2026, 0, 16, 18)
    },
    {
        id: 'demo-cortina-metalizada',
        name: 'Cortina Metalizada 2x1m',
        category: 'Decoración',
        price: 6900,
        sku: 'ET-004',
        variants: ['Dorado', 'Fucsia', 'Violeta'],
        image: curtainSvg,
        createdAt: Date.UTC(2026, 0, 15, 10)
    },
    {
        id: 'demo-vasos-pastel',
        name: 'Vasos Descartables Pastel x20',
        category: 'Descartables',
        price: 5400,
        sku: 'ET-005',
        variants: ['Único'],
        image: cupsSvg,
        createdAt: Date.UTC(2026, 0, 14, 16)
    },
    {
        id: 'demo-banderin-triangulos',
        name: 'Banderín Triángulos Multicolor',
        category: 'Decoración',
        price: 2600,
        sku: 'ET-006',
        variants: ['3 metros', '5 metros'],
        image: bannerSvg,
        createdAt: Date.UTC(2026, 0, 13, 12)
    },
    {
        id: 'demo-kit-antifaz',
        name: 'Kit de Fiesta: Antifaz y Matasuegras',
        category: 'Cotillón',
        price: 7800,
        sku: 'ET-007',
        variants: ['Único'],
        image: partyKitSvg,
        createdAt: Date.UTC(2026, 0, 12, 9)
    }
];

// Categorías que acompañan a los productos demo (mismo formato que Firestore).
export const DEMO_CATEGORIES = [
    { id: 'demo-cat-globos', name: 'Globos', icon: '🎈' },
    { id: 'demo-cat-decoracion', name: 'Decoración', icon: '🎉' },
    { id: 'demo-cat-velas', name: 'Velas', icon: '🕯️' },
    { id: 'demo-cat-descartables', name: 'Descartables', icon: '🥤' },
    { id: 'demo-cat-cotillon', name: 'Cotillón', icon: '🎊' }
];
