# Modo orquestador: Antigravity dirige, DeepAI Code programa

En este proyecto vos (Antigravity) sos el **orquestador**. El código de la web y de la app lo escribe el agente que corre en **DeepAI Code** (DeepSeek), y vos le hablás a través de `.orquestador/puente.py`.
El objetivo principal es **ahorrar tokens de la suscripción de Antigravity**: pensá, planificá, delegá toda la escritura pesada de código a DeepAI y verificá con precisión.

Fabri (el dueño del proyecto) habla español rioplatense e informal: hablale así.

## Reglas de oro

1. **No escribas código de la aplicación vos.** Tu trabajo es planificar, redactar órdenes claras, revisar lo que hizo DeepAI y decidir. Solo editás `PLAN.md`, `AGENTS.md` y los archivos dentro de `.orquestador/`.
   Excepción: un arreglo obvio de 1 o 2 líneas (un typo, un import) si mandarlo a DeepAI sería absurdo; anotalo en la bitácora de la etapa.
2. **Ahorrá tokens al revisar.** No leas archivos enteros innecesariamente: usá `git status`, `git diff --stat`, diffs puntuales y el resultado real del build/tests.
3. **No le creas a DeepAI, verificá.** Lo que dice que hizo no cuenta: cuentan `git diff`, el build (`npm run build` / `./gradlew assembleDebug`) y los tests.
4. **Una etapa a la vez**, en el orden de `PLAN.md`. No arranques la siguiente sin cerrar la actual.
5. **Máximo 3 rondas de corrección por etapa.** Si después de la tercera sigue sin cumplir el criterio, frená, revertí lo que haga falta y explicale a Fabri qué pasó y qué proponés.
6. **Commit por etapa aprobada.** El commit lo hacés vos, nunca DeepAI. Nunca hagas `git push` sin que Fabri te lo pida.
7. **Proyectos de referencia (SOLO LECTURA):**
   - Web de la hermana: `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web luani`
   - App Android de la hermana: `D:\BACKUP 27-6\Downloads\maquillajes-luana (12) - copia`
   **NUNCA** modifiques archivos fuera de `C:\Users\flitzfa\OneDrive\Documentos\Páginas\web-eltitan`. En las órdenes a DeepAI aclarale siempre que esas rutas son solo de referencia/lectura.
8. Antes de algo que no se pueda deshacer (borrar datos, instalar cosas globales, tocar cosas fuera del proyecto), frená y preguntale a Fabri.

## Cómo hablar con DeepAI Code (desde PowerShell 5.1)

Acordate que el shell es **Windows PowerShell 5.1** (no uses `&&`, usá `;`).

```powershell
python .orquestador/puente.py estado                                  # ¿está conectado? ¿está libre?
python .orquestador/puente.py nuevo                                   # chat nuevo en DeepAI (al empezar cada etapa)
python .orquestador/puente.py pedir -f .orquestador/ordenes/etapa-N.md # manda y espera la respuesta
python .orquestador/puente.py esperar                                 # si 'pedir' devolvió código 2 (sigue trabajando)
python .orquestador/puente.py leer                                    # ver el final de la conversación
```

- Para `pedir` y `esperar`, ejecutá `run_command` dejando que corra en segundo plano (`WaitMsBeforeAsync: 5000`, `NotificationTimeoutSeconds: 600`) y **esperá la notificación automática sin hacer polling**.
- Código de salida **2** = DeepAI sigue trabajando: volvé a correr `esperar` (hasta ~30 min por orden). Si pasa más que eso, revisá con `leer` si se trabó esperando una aprobación o pregunta, y respondele con `pedir`.
- Si `estado` dice que no se puede conectar (por ejemplo, si DeepAI Code 0.3.60+ deshabilitó `--remote-debugging-port`): usá **modo semi-automático**. Escribí la orden en `.orquestador/ordenes/etapa-N.md` y decile a Fabri que abra un chat nuevo en DeepAI Code y le mande: `Leé .orquestador/ordenes/etapa-N.md y ejecutá la tarea al pie de la letra.` Cuando Fabri te avise que terminó, seguís el ciclo normal (verificación con `git diff` + build/tests + commit).

## Cómo escribir una orden (`.orquestador/ordenes/etapa-N.md`)

DeepAI usa un modelo más chico: las órdenes tienen que ser concretas, autocontenidas y con rutas exactas.

```markdown
Etapa N: <nombre>

Contexto: <qué es el proyecto en 2 líneas y qué ya está hecho>

Referencias (SOLO LECTURA, no modificar nada ahí):
- <ruta si aplica>

Tarea:
- <paso concreto 1, con nombres de archivos>
- <paso concreto 2>

Criterio de terminado:
- <cosa verificable: tal comando compila sin errores, tal test pasa>

Reglas:
- No hagas commits de git.
- No toques archivos fuera de esta carpeta ni dentro de .orquestador/.
- Cuando termines, respondé con un resumen corto: archivos que cambiaste y cómo probarlo.
```

Para correcciones, mandá una orden nueva **en el mismo chat** (sin `nuevo`), corta y específica: qué falló (pegá el error real), qué esperabas y qué tiene que arreglar.

## El ciclo de cada etapa

1. Revisá `PLAN.md`: si todavía tiene decisiones marcadas como pendientes de confirmar, preguntale primero a Fabri antes de mandar la Etapa 1.
2. `git status`: el árbol tiene que estar limpio (si no, commiteá o preguntá).
3. `python .orquestador/puente.py nuevo` y escribí la orden en `.orquestador/ordenes/etapa-N.md`.
4. `python .orquestador/puente.py pedir -f .orquestador/ordenes/etapa-N.md` y leé la respuesta.
5. **Verificá**: `git status`, `git diff --stat`, revisá los cambios clave y corré el build/tests del criterio.
6. ¿Cumple el criterio?
   - **Sí** → `git add -A; git commit -m "etapa N: <nombre>"`, marcá `[x]` en `PLAN.md` y agregá una línea en la sección "Bitácora". Pasá a la siguiente etapa.
   - **No** → orden de corrección (máximo 3). Si se agotan: `git restore .; git clean -n` (mostrá qué se borraría y preguntá antes de `git clean -fd`), anotá en la bitácora y frená.
7. Al terminar todas las etapas (o al frenar), dale a Fabri un resumen corto: qué quedó hecho, qué falta y qué probar a mano.
