#!/usr/bin/env python
"""
puente.py - conecta Antigravity con la app DeepAI Code.

La app tiene que estar abierta con el puerto de depuracion activado
(usa abrir-deepai.ps1). El script se conecta a la ventana, escribe
ordenes en el chat, espera a que el agente termine y devuelve la respuesta.

Comandos:
  estado                      -> dice si esta conectado y si DeepAI esta trabajando
  enviar  [texto] [-f arch]   -> manda una orden (texto, archivo, o "-" para stdin)
  esperar [--max S]           -> espera a que DeepAI termine e imprime la respuesta
  pedir   [texto] [-f arch]   -> enviar + esperar en un solo paso (el que usa el orquestador)
  leer    [--chars N]         -> muestra el final de la conversacion visible
  espejo                      -> va mostrando la conversacion en vivo (para vos)
  nuevo                       -> intenta abrir un chat nuevo en DeepAI Code
  explorar                    -> guarda captura + mapa de botones (para ajustar el puente)

Codigos de salida: 0 = listo, 2 = DeepAI sigue trabajando (llamar 'esperar' de nuevo), 1 = error.
"""
import argparse
import json
import re
import secrets
import sys
import time
from datetime import datetime
from pathlib import Path

for _s in (sys.stdout, sys.stderr):
    try:
        _s.reconfigure(encoding="utf-8", errors="replace")
    except Exception:
        pass

try:
    from playwright.sync_api import sync_playwright
except ImportError:
    sys.exit("Falta Playwright. Instalalo con:  pip install playwright")

AQUI = Path(__file__).resolve().parent
LOGS = AQUI / "logs"
ESTADO = AQUI / "estado.json"
CONFIG = AQUI / "config.json"

DEFAULTS = {
    "cdp_url": "http://127.0.0.1:9223",
    "url_app": "deepai-code://",
    # donde se escribe el mensaje
    "selector_composer": 'textarea:visible, [contenteditable="true"]:visible, [role="textbox"]:visible',
    # contenedor de la conversacion (vacio = autodetectar)
    "selector_chat": "",
    "tecla_enviar": "Enter",
    # texto/aria-label de botones que indican que el agente esta trabajando
    "rx_ocupado": r"\b(stop|detener|parar|interrupt|interrumpir|abort|cancel generation)\b",
    "rx_enviar": r"\b(send|enviar|submit)\b",
    "rx_nuevo": r"(new (thread|chat|session|task)|nuevo (hilo|chat)|nueva (sesi|conversa|tarea))",
    "segundos_quieto": 15,
    "segundos_arranque": 45,
    "max_chars_salida": 12000,
}


def cargar_config():
    cfg = dict(DEFAULTS)
    if CONFIG.exists():
        try:
            cfg.update(json.loads(CONFIG.read_text(encoding="utf-8")))
        except Exception as e:
            print(f"[aviso] config.json invalido, uso valores por defecto ({e})", file=sys.stderr)
    return cfg


CFG = cargar_config()

# --- JavaScript que corre dentro de la ventana de DeepAI Code -------------

JS_TEXTO_CHAT = r"""
([selComposer, selChat]) => {
  if (selChat) {
    const el = document.querySelector(selChat);
    if (el) return el.innerText;
  }
  const vis = el => { const r = el.getBoundingClientRect(); return r.width > 0 && r.height > 0; };
  const sel = selComposer.replace(/:visible/g, '');
  const comps = [...document.querySelectorAll(sel)].filter(vis);
  comps.sort((a, b) => a.getBoundingClientRect().top - b.getBoundingClientRect().top);
  const comp = comps[comps.length - 1];
  let cx = window.innerWidth * 0.6, ctop = window.innerHeight;
  if (comp) { const r = comp.getBoundingClientRect(); cx = r.left + r.width / 2; ctop = r.top; }
  let best = null, bestArea = 0;
  for (const el of document.querySelectorAll('*')) {
    const cs = getComputedStyle(el);
    if (!/(auto|scroll)/.test(cs.overflowY)) continue;
    const r = el.getBoundingClientRect();
    if (r.width < 200 || r.height < 100) continue;
    if (cx < r.left || cx > r.right) continue;
    if (r.top >= ctop) continue;
    const area = r.width * r.height;
    if (area > bestArea) { best = el; bestArea = area; }
  }
  return (best || document.querySelector('main') || document.body).innerText;
}
"""

JS_BUSCAR_BOTON = r"""
(rxSrc) => {
  const rx = new RegExp(rxSrc, 'i');
  const vis = el => { const r = el.getBoundingClientRect(); return r.width > 0 && r.height > 0; };
  for (const b of document.querySelectorAll('button, [role="button"]')) {
    if (!vis(b) || b.disabled) continue;
    const t = [b.getAttribute('aria-label'), b.getAttribute('title'),
               b.getAttribute('data-testid'), b.innerText].filter(Boolean).join(' ');
    if (rx.test(t)) return t.trim().slice(0, 80);
  }
  return null;
}
"""

JS_CLICK_BOTON = r"""
(rxSrc) => {
  const rx = new RegExp(rxSrc, 'i');
  const vis = el => { const r = el.getBoundingClientRect(); return r.width > 0 && r.height > 0; };
  for (const b of document.querySelectorAll('button, [role="button"], a')) {
    if (!vis(b) || b.disabled) continue;
    const t = [b.getAttribute('aria-label'), b.getAttribute('title'),
               b.getAttribute('data-testid'), b.innerText].filter(Boolean).join(' ');
    if (rx.test(t)) { b.click(); return t.trim().slice(0, 80); }
  }
  return null;
}
"""

JS_EXPLORAR = r"""
() => {
  const vis = el => { const r = el.getBoundingClientRect(); return r.width > 0 && r.height > 0; };
  const info = el => {
    const r = el.getBoundingClientRect();
    return {
      tag: el.tagName.toLowerCase(),
      role: el.getAttribute('role'),
      aria: el.getAttribute('aria-label'),
      title: el.getAttribute('title'),
      testid: el.getAttribute('data-testid'),
      clase: (el.className && el.className.toString().slice(0, 120)) || null,
      texto: (el.innerText || '').trim().slice(0, 80),
      caja: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
    };
  };
  const botones = [...document.querySelectorAll('button, [role="button"]')].filter(vis).map(info);
  const entradas = [...document.querySelectorAll('textarea, input, [contenteditable="true"], [role="textbox"]')].filter(vis).map(info);
  const scrolls = [...document.querySelectorAll('*')].filter(el => {
    const cs = getComputedStyle(el); const r = el.getBoundingClientRect();
    return /(auto|scroll)/.test(cs.overflowY) && r.width > 150 && r.height > 100;
  }).map(el => ({...info(el), largoTexto: el.innerText.length}));
  return { url: location.href, ventana: [innerWidth, innerHeight], botones, entradas, scrolls };
}
"""

# --- utilidades ----------------------------------------------------------


def log(titulo, cuerpo):
    LOGS.mkdir(exist_ok=True)
    arch = LOGS / f"{datetime.now():%Y-%m-%d}.md"
    with arch.open("a", encoding="utf-8") as f:
        f.write(f"\n## {datetime.now():%H:%M:%S} - {titulo}\n\n{cuerpo}\n")


def guardar_estado(**kw):
    datos = {}
    if ESTADO.exists():
        try:
            datos = json.loads(ESTADO.read_text(encoding="utf-8"))
        except Exception:
            pass
    datos.update(kw)
    ESTADO.write_text(json.dumps(datos, ensure_ascii=False, indent=2), encoding="utf-8")


def leer_estado():
    if ESTADO.exists():
        try:
            return json.loads(ESTADO.read_text(encoding="utf-8"))
        except Exception:
            pass
    return {}


def conectar(p):
    try:
        browser = p.chromium.connect_over_cdp(CFG["cdp_url"], timeout=8000)
    except Exception:
        sys.exit(
            "ERROR: no me pude conectar a DeepAI Code.\n"
            "Abrila con .orquestador/abrir-deepai.ps1 (tiene que estar con el puerto 9223)."
        )
    paginas = [pg for ctx in browser.contexts for pg in ctx.pages]
    for pg in paginas:
        if pg.url.startswith(CFG["url_app"]):
            return pg
    if paginas:
        return paginas[0]
    sys.exit("ERROR: me conecte pero no encontre la ventana del chat de DeepAI Code.")


def cerrar_dialogos(page):
    # un "Show full message" abierto tapa el composer y ensucia el texto leido
    for _ in range(3):
        if not page.locator('[data-slot="dialog-viewport"]').count():
            return
        page.keyboard.press("Escape")
        time.sleep(0.3)


def texto_chat(page):
    cerrar_dialogos(page)
    return page.evaluate(JS_TEXTO_CHAT, [CFG["selector_composer"], CFG["selector_chat"]])


def ocupado(page):
    return page.evaluate(JS_BUSCAR_BOTON, CFG["rx_ocupado"])


def recortar(txt):
    n = CFG["max_chars_salida"]
    if len(txt) > n:
        return f"[... recortado, el texto completo esta en .orquestador/logs ...]\n{txt[-n:]}"
    return txt


def extraer_respuesta(texto, marca_fin, base=""):
    if marca_fin:
        i = texto.rfind(marca_fin)
        if i >= 0:
            return texto[i + len(marca_fin):].strip()
    k = 0
    lim = min(len(base), len(texto))
    while k < lim and base[k] == texto[k]:
        k += 1
    return texto[k:].strip()


def leer_orden(args):
    if args.archivo:
        if args.archivo == "-":
            return sys.stdin.read()
        return Path(args.archivo).read_text(encoding="utf-8")
    if args.texto:
        return " ".join(args.texto)
    if not sys.stdin.isatty():
        return sys.stdin.read()
    sys.exit("ERROR: no me pasaste ninguna orden (texto, -f archivo, o stdin).")


# --- acciones --------------------------------------------------------------


def accion_enviar(page, orden, forzar=False):
    orden = orden.strip()
    if not orden:
        sys.exit("ERROR: la orden esta vacia.")
    if not forzar:
        o = ocupado(page)
        if o:
            sys.exit(f"ERROR: DeepAI Code todavia esta trabajando (veo el boton '{o}'). "
                     "Usa 'esperar' primero, o --forzar.")

    marca = secrets.token_hex(3)
    marca_ini, marca_fin = f"[orden {marca}]", f"[fin orden {marca}]"
    mensaje = f"{marca_ini}\n{orden}\n{marca_fin}"
    base = texto_chat(page)

    comp = page.locator(CFG["selector_composer"]).last
    try:
        comp.wait_for(state="visible", timeout=5000)
    except Exception:
        sys.exit("ERROR: no encontre el cuadro para escribir. Corre 'explorar' y pasale el resultado al orquestador.")
    cerrar_dialogos(page)
    comp.click()
    try:
        comp.fill(mensaje)
    except Exception:
        page.keyboard.press("Control+A")
        page.keyboard.insert_text(mensaje)
    time.sleep(0.4)
    page.keyboard.press(CFG["tecla_enviar"])

    # comprobar que se mando: el cuadro se vacia o aparece la marca en el chat
    enviado = False
    for _ in range(12):
        time.sleep(0.5)
        try:
            actual = comp.evaluate("el => (el.value !== undefined ? el.value : el.innerText) || ''", timeout=1000)
            vacio = len(actual.strip()) < 5
        except Exception:
            vacio = False
        if vacio or marca_fin in texto_chat(page):
            enviado = True
            break
    if not enviado:
        clic = page.evaluate(JS_CLICK_BOTON, CFG["rx_enviar"])
        time.sleep(1)
        enviado = bool(clic) and marca_fin in texto_chat(page)
    if not enviado:
        sys.exit("ERROR: escribi la orden pero no se pudo mandar. Proba cambiar 'tecla_enviar' en config.json "
                 "(por ejemplo a 'Control+Enter') o corre 'explorar'.")

    guardar_estado(marca_fin=marca_fin, base=base[-4000:], enviado=datetime.now().isoformat())
    log(f"orden {marca}", orden)
    return marca_fin


def accion_esperar(page, max_s, quieto_s):
    est = leer_estado()
    marca_fin = est.get("marca_fin", "")
    base = est.get("base", "")
    t0 = time.time()
    ult = texto_chat(page)
    ult_cambio = time.time()
    actividad = bool(ocupado(page))
    while time.time() - t0 < max_s:
        time.sleep(1)
        txt = texto_chat(page)
        o = ocupado(page)
        if txt != ult:
            ult, ult_cambio, actividad = txt, time.time(), True
        if o:
            actividad = True
            continue
        if not actividad and time.time() - t0 < CFG["segundos_arranque"]:
            continue
        if time.time() - ult_cambio >= quieto_s:
            resp = extraer_respuesta(ult, marca_fin, base)
            log("respuesta de DeepAI", resp)
            return True, resp
    return False, extraer_respuesta(ult, marca_fin, base)


def imprimir_resultado(listo, resp):
    if listo:
        print("=== DeepAI Code termino. Respuesta: ===")
        print(recortar(resp) or "(no pude leer texto nuevo; revisa los cambios con git diff)")
        return 0
    print("=== DeepAI Code SIGUE TRABAJANDO (se acabo el tiempo de espera). "
          "Volve a correr: python .orquestador/puente.py esperar ===")
    print("Lo ultimo que se ve hasta ahora:")
    print(recortar(resp)[-3000:])
    return 2


def main():
    ap = argparse.ArgumentParser(description="Puente entre Antigravity y DeepAI Code")
    sub = ap.add_subparsers(dest="cmd", required=True)

    sub.add_parser("estado")
    for nombre in ("enviar", "pedir"):
        sp = sub.add_parser(nombre)
        sp.add_argument("texto", nargs="*")
        sp.add_argument("-f", "--archivo")
        sp.add_argument("--forzar", action="store_true")
        if nombre == "pedir":
            sp.add_argument("--max", type=int, default=540)
            sp.add_argument("--quieto", type=int, default=CFG["segundos_quieto"])
    sp = sub.add_parser("esperar")
    sp.add_argument("--max", type=int, default=540)
    sp.add_argument("--quieto", type=int, default=CFG["segundos_quieto"])
    sp = sub.add_parser("leer")
    sp.add_argument("--chars", type=int, default=6000)
    sub.add_parser("espejo")
    sub.add_parser("nuevo")
    sub.add_parser("explorar")
    args = ap.parse_args()

    with sync_playwright() as p:
        page = conectar(p)

        if args.cmd == "estado":
            o = ocupado(page)
            print(f"Conectado a: {page.title()} ({page.url})")
            print(f"DeepAI Code esta {'TRABAJANDO (boton: ' + o + ')' if o else 'libre'}")
            return 0

        if args.cmd == "enviar":
            accion_enviar(page, leer_orden(args), args.forzar)
            print("Orden enviada. Usa 'esperar' para leer la respuesta.")
            return 0

        if args.cmd == "pedir":
            accion_enviar(page, leer_orden(args), args.forzar)
            print("Orden enviada, esperando a DeepAI Code...", flush=True)
            return imprimir_resultado(*accion_esperar(page, args.max, args.quieto))

        if args.cmd == "esperar":
            return imprimir_resultado(*accion_esperar(page, args.max, args.quieto))

        if args.cmd == "leer":
            print(texto_chat(page)[-args.chars:])
            return 0

        if args.cmd == "nuevo":
            t = page.evaluate(JS_CLICK_BOTON, CFG["rx_nuevo"])
            if t:
                time.sleep(1.5)
                print(f"Abri un chat nuevo (boton: {t}).")
                return 0
            print("No encontre el boton de chat nuevo. Abrilo a mano o ajusta 'rx_nuevo' en config.json.")
            return 1

        if args.cmd == "explorar":
            LOGS.mkdir(exist_ok=True)
            datos = page.evaluate(JS_EXPLORAR)
            (LOGS / "explorar.json").write_text(json.dumps(datos, ensure_ascii=False, indent=2), encoding="utf-8")
            page.screenshot(path=str(LOGS / "explorar.png"))
            print(f"Guarde {LOGS / 'explorar.json'} y {LOGS / 'explorar.png'}")
            print(f"Botones visibles: {len(datos['botones'])} | entradas: {len(datos['entradas'])} | "
                  f"zonas con scroll: {len(datos['scrolls'])}")
            return 0

        if args.cmd == "espejo":
            print("Espejo de DeepAI Code (Ctrl+C para salir)\n" + "-" * 60, flush=True)
            prev = texto_chat(page)
            print(prev[-3000:], flush=True)
            estaba_ocupado = None
            try:
                while True:
                    time.sleep(1)
                    txt = texto_chat(page)
                    o = bool(ocupado(page))
                    if o != estaba_ocupado:
                        print(f"\n[{datetime.now():%H:%M:%S}] {'>>> DeepAI trabajando...' if o else '>>> DeepAI libre'}",
                              flush=True)
                        estaba_ocupado = o
                    if txt != prev:
                        if txt.startswith(prev):
                            print(txt[len(prev):], end="", flush=True)
                        else:
                            k = 0
                            while k < min(len(prev), len(txt)) and prev[k] == txt[k]:
                                k += 1
                            print(f"\n[{datetime.now():%H:%M:%S}] ---\n{txt[k:][-3000:]}", flush=True)
                        prev = txt
            except KeyboardInterrupt:
                print("\nEspejo cerrado.")
            return 0


if __name__ == "__main__":
    sys.exit(main() or 0)
