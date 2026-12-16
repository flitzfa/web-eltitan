# Orquestador: Antigravity + DeepAI Code (`web-eltitan`)

Antigravity planifica, le da órdenes concretas a DeepAI Code (por ejemplo DeepSeek V4.1 Flash a 0 Theos), revisa el `git diff` + build/tests y avanza por etapas ahorrando tokens de la suscripción.

## Cada vez que lo uses

1. Abrí DeepAI Code **con el puente** (cerrala antes del todo si estaba abierta):
   ```powershell
   powershell -ExecutionPolicy Bypass -File .orquestador\abrir-deepai.ps1
   ```
2. En DeepAI Code:
   - abrí **`C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`** como proyecto,
   - elegí un modelo sin medidor (0 Theos), por ejemplo **DeepSeek V4.1 Flash**,
   - poné el modo de acceso completo / aprobación automática para que no se frene pidiendo permiso.
3. Probá el puente:
   ```powershell
   python .orquestador/puente.py estado
   ```
4. (Opcional) En otra terminal, mirá la conversación en vivo:
   ```powershell
   python .orquestador/puente.py espejo
   ```
5. En Antigravity (en esta carpeta), decile simplemente:
   > "Arrancá el modo orquestador según `AGENTS.md` y `PLAN.md`"

## Si algo no anda

- **"no se pudo mandar"**: en `.orquestador/config.json` probá `"tecla_enviar": "Control+Enter"`.
- **No abre chat nuevo (`puente.py nuevo`)**: corré `python .orquestador/puente.py explorar` y ajustá `rx_nuevo` en `config.json`.
- **No detecta cuándo termina, o lee texto de más**: corré `python .orquestador/puente.py explorar` y pasale al orquestador `logs/explorar.json` y `logs/explorar.png`.
- Todo lo que se mandó y recibió queda en `.orquestador/logs/AAAA-MM-DD.md`.
