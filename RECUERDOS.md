# RECUERDOS.md — Cuaderno Policial (zeustata)

## 🛡️ Hito v1.8.2 (build 38 · 2026-12-26) — Blindaje Anti-Sobrescritura en `NotebookStore`
- **Protección frente a fallos puntuales de `AndroidKeyStore` (`NotebookStore.java`):** Si existe `cuaderno_policial_v1.enc` (o el heredado `cuaderno_policial_v1.json`) con datos y falla la lectura/descifrado, `load()` marca `loadFailed = true` y **retorna sin llamar a `save()`**, y `save()` bloquea cualquier sobrescritura vacía mientras el archivo siga intacto en disco. Reforzado además el renombrado atómico `.tmp -> archivo` antes de borrar el destino.
- **Test unitario (`NotebookStoreTest.java`):** Añadido `doesNotOverwriteExistingUnreadableFileWithEmptyStore()` verificando que los bytes originales en disco nunca se pierden.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.8.2.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a Telegram.

## 🛡️ Hito v1.8.1 (build 37 · 2026-12-22) — Blindaje de Ciberseguridad
- **Cifrado en reposo AES-256-GCM + `AndroidKeyStore` (`NotebookStore.java`):** Migración transparente automática de `cuaderno_policial_v1.json` a `cuaderno_policial_v1.enc` (con borrado seguro del archivo plano heredado), manteniendo compatibilidad 100 % con los tests unitarios JVM.
- **Protección de pantalla (`AppPreferences.java`):** `isFlagSecureEnabled()` activado a `true` por defecto.
- **Actualizador blindado (`UpdateChecker.java`):** Validación estricta HTTPS + lista blanca de dominios GitHub oficiales (`isTrustedUpdateUrl`).
- **Visor de Aula (`Visor_Aula_CuadernoPolicial.html`):** Añadida cabecera CSP estricta 100 % offline (`default-src 'none'`).
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.8.1.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a Telegram.

> **Regla específica de proyecto (2026-12-16):** Proyecto de uso exclusivo de Lendo (igual que `identificacion` y `Calendario_Turnos`): tras compilar y pasar tests con éxito, se puede subir directamente a GitHub OTA y enviar APK a Telegram sin espera intermedia.

## Hito v1.8.0 (build 36 · 2026-12-16) — Exportar Un Solo Tutorial Interactivo (.html) + Modo Estudio Genérico
- **Privacidad por tutorial (`MainActivity.java`):** nueva opción **`🖥️ Tutorial interactivo Windows (.html) — Solo este tutorial`** en `↗ Exportar`, que genera un único archivo `.html` autocontenido exclusivamente con ese tutorial y sus fotos (comprimidas Full HD), sin incluir el resto de tus libretas.
- **Modo Estudio genérico:** sustituida la referencia residual a `EuroCop` por *"¿Recuerdas qué hace este punto o paso?"*.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.8.0.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.7.0 (build 35 · 2026-12-16) — Blindaje Completo: Reordenar Páginas + Auto-Reajuste de Pines + Compresión Full HD en Visor de Aula
- **Reordenar páginas (`NoteModel.swapSlides`, `MainActivity.renderPhotoStrip`):** botones `◀ Mover` y `Mover ▶` en la barra de páginas para intercalar cualquier página en el orden deseado.
- **Reajuste automático de saltos de pines (`NoteModel.java`):** al mover o borrar páginas, todos los pines con salto (`ts`) se reindexan automáticamente para no dejar nunca un enlace roto.
- **Visor de Aula `.html` optimizado (`MainActivity.compressImageForAulaHtml`):** las fotos incrustadas se escalan a máximo `1920 px` (Full HD) y JPEG 82 %, manteniendo nitidez perfecta en 70" con un peso ~5× menor.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.7.0.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.6.4 (build 34 · 2026-12-16) — Fecha y Hora Automática en el Archivo del Visor de Aula
- **Nombre con fecha y hora (`MainActivity.java`):** el archivo exportado para el aula pasa a nombrarse `CuadernoPolicial_Aula_dd-MM-yyyy_HH-mm.html` para reconocer al instante la última versión en Telegram, Descargas o pendrive.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.6.4.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.6.3 (build 33 · 2026-12-16) — Visor de Aula en 1 Único Archivo `.html` Autocontenido (Doble Clic y Listo)
- **Cero pasos intermedios (`MainActivity.java`, `Visor_Aula_CuadernoPolicial.html`):** **`🖥️ Enviar Visor de Aula (1 archivo .html)`** incrusta automáticamente todas las libretas, tutoriales, fotos (Base64), trazos y pines dentro de un único archivo **`CuadernoPolicial_Aula.html`**. Al hacer doble clic en Windows (o en la pantalla táctil de 70") se abre directo en tus Libretas sin descomprimir ni buscar ningún `.zip`.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.6.3.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.6.2 (build 32 · 2026-12-16) — Pack Todo-en-Uno en el .ZIP (Visor de Aula + LEEME)
- **Visor y guía incluidos en cada copia (`app/src/main/assets/Visor_Aula_CuadernoPolicial.html`, `NotebookStore.java`, `MainActivity.java`):** cada vez que se guarda o comparte `CuadernoPolicial_Backup.zip`, se incluyen automáticamente dentro `Visor_Aula_CuadernoPolicial.html` y `LEEME_COMO_ABRIR.txt` con instrucciones paso a paso para cualquier compañero sin conocimientos informáticos.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.6.2.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.6.1 (build 31 · 2026-12-16) — Envío Directo del .ZIP al Visor de Aula (1 Toque)
- **Compartir directo (`MainActivity.shareBackupZipDirectly`):** nueva opción **`🖥️ Enviar al Visor de Aula (.zip · Compartir)`** en el menú `⋮` que empaqueta `CuadernoPolicial_Backup.zip` y abre directamente el selector de compartir de Android (Telegram, correo, etc.) en 1 toque.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.6.1.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.6.0 (build 30 · 2026-12-16) — Modo Aula y Estudio a Pantalla Completa y Solo Lectura
- **Pantalla completa sin distracciones (`activity_main.xml`, `MainActivity.java`):** al entrar en `▶ Aula` o `👁 Estudio` se ocultan la cabecera del tutorial, la barra de herramientas de edición y los botones `+ Página` / `🗑 Borrar pág.`, dejando el lienzo ampliado a pantalla completa con un único botón claro **`✕ Salir de Aula`** / **`✕ Salir de Estudio`**.
- **Pines blindados en solo lectura:** en modo Aula o Estudio, la ventana emergente de los pines no muestra `Editar` ni `Quitar pin` (solo la explicación y `➡ Ir a página N` / `Cerrar`).
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.6.0.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.9 (build 29 · 2026-12-16) — Página en Blanco Real 16:9 (`1920×1080`)
- **Hoja blanca panorámica (`MainActivity.java`):** la opción `⬜ Página en blanco (16:9)` genera un lienzo blanco puro `#FFFFFF` en formato `16:9` (`1920×1080`) con zoom reseteado, pines y trazos independientes.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.9.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.8 (build 28 · 2026-12-16) — «+ Nueva página» (En blanco / Galería / Cámara) + Confirmación al Guardar
- **Selector completo de nueva página (`activity_main.xml`, `MainActivity.showPhotoSourceDialog`):** el botón superior pasa a `+ Nueva página` y ofrece `⬜ Página en blanco (cuadrícula)` (`__BLANK__` con sus propios trazos y pines independientes), `🖼 Elegir foto de la galería` y `📷 Hacer foto con la cámara`.
- **Confirmación al guardar (`MainActivity.java`):** pulsar `Guardar` ahora abre un diálogo de confirmación (`¿Quieres guardar los cambios de este tutorial?`) antes de guardar.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.8.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.7 (build 27 · 2026-12-16) — Ventanas Emergentes Dark-Glass Redondeadas (Ley 14)
- **Tema global de diálogos (`bg_dialog_dark_glass.xml`, `themes.xml`):** sustituidos todos los `AlertDialog` grises/cuadrados por defecto de Android por `CuadernoDialogTheme` (fondo azul noche `#0D1526`, esquinas redondeadas `22dp`, borde cristal `#2C4366`, botones positivos en dorado policial y neutros en azul cielo).
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.7.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.6 (build 26 · 2026-12-16) — Renombrado y Borrado de Tutoriales por Pulsación Larga
- **Pulsación larga en lista de tutoriales (`NoteAdapter.java`, `MainActivity.showRenameTutorialDialog`):** manteniendo pulsado cualquier tutorial dentro de una libreta se abre el diálogo para renombrarlo (con teclado automático compatible con Honor Magic-Pencil) o eliminarlo con confirmación.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.6.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.5 (build 25 · 2026-12-16) — Jerarquía Libreta → Tutoriales → Páginas
- **Renombrado de nivel intermedio (`activity_main.xml`, `MainActivity.java`, `NotebookAdapter.java`, `NoteAdapter.java`):** dentro de cada libreta, `+ Nueva página` pasa a `+ Nuevo tutorial`, `← Páginas` a `← Tutoriales`, el contador muestra `1 tutorial / N tutoriales` y cada tutorial contiene sus `Páginas` (`📄 Pág. 1`, `+ Página`, `➡ Ir a Página N`).
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.5.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.4 (build 24 · 2026-12-16) — Renombrado «Diapositivas» a «Páginas»
- **Terminología unificada (`MainActivity.java`):** sustituidas todas las etiquetas visibles de `Diapositiva` / `Diap.` por `Página` / `Pág.` (`📄 Pág. 1`, `+ Página`, `🗑 Borrar pág. N`, `➡ Ir a Página N`, mensajes toast y diálogos).
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.4.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.3 (build 23 · 2026-12-16) — Edición y Borrado de Libretas por Pulsación Larga
- **Pulsación larga en estantería (`NotebookAdapter.java`, `MainActivity.showEditNotebookDialog`):** manteniendo pulsada cualquier libreta se abre el diálogo para editar su nombre, descripción y color (con teclado automático compatible con lápiz) o eliminarla con confirmación.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.3.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.2 (build 22 · 2026-12-16) — Teclado Automático con Lápiz (Honor Magic-Pencil)
- **Soporte de teclado en diálogos (`MainActivity.attachStylusKeyboardSupport`):** en `Nueva libreta`, `Nuevo punto` y `Editar punto` se desactiva `autoHandwritingEnabled` (API 34+), se activa `SOFT_INPUT_STATE_ALWAYS_VISIBLE` y se fuerza `InputMethodManager.showSoftInput()` al abrir el diálogo y al tocar el campo con el lápiz.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.2.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.1 (build 21 · 2026-12-16) — Eliminación de Carpeta Preinstalada EuroCop
- **Arranque limpio (`NotebookStore.java`):** eliminado `seedDefaults()` que creaba automáticamente la libreta `EuroCop Police` (`area_eurocop_police`) y su nota de ejemplo. Añadida limpieza automática segura `removePreinstalledEurocopIfUnused()` para borrarla también en instalaciones existentes si solo contiene la nota de ejemplo sin fotos ni apuntes propios.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.1.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.5.0 (build 20 · 2026-12-16) — Acción Configurable por Pin + Panel Visual de Herramientas
- **Acción independiente por pin (`DrawingCanvasView.java`, `MainActivity.java`):** añadido campo `targetSlide` (`-1` = solo texto explicativo por defecto; `0..N-1` = salto directo a la diapositiva elegida, persistido como `"ts"` en JSON). Al crear o editar un pin, el desplegable **"Al pulsar este pin:"** permite elegir entre `💬 Solo mostrar texto explicativo` o `➡ Ir a Diapositiva 1 / 2 / 3…`. El botón `➡ Ir a diapositiva N` solo aparece en los pines configurados para saltar.
- **Panel visual moderno de herramientas (`MainActivity.showCreationToolsMenu`):** sustituido el `PopupMenu` básico de Android por un panel oscuro tipo tarjetas con icono resaltado por color, título, descripción breve de cada herramienta y marca visual `· ACTIVA` en la herramienta seleccionada.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.5.0.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.4.0 (build 19 · 2026-12-16) — Pines y Trazos 100 % Independientes por Diapositiva
- **Aislamiento total por diapositiva (`NoteModel.java`, `MainActivity.java`):** añadidos `slideStrokes` y `slidePins` (retrocompatibles con `strokesJson`/`pinsJson` en la Diapositiva 1). Al añadir una nueva diapositiva o cambiar entre `Diap. 1`, `Diap. 2`, `Diap. 3`…, cada diapositiva guarda y carga exclusivamente sus propios trazos y pines `① ② ③`.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.4.0.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.3.1 (build 16 · 2026-12-16) — Pines como Diapositivas Interactivas (Emergente sin salir de la foto)
- **Flujo de presentación en pines (`MainActivity.showPinDetailDialogInternal`):** al tocar cualquier pin `① ② ③` muestra el texto emergente sin saltar a la pestaña de Texto; ofrece **`Quitar pin`**, **`Editar`** y, si la página tiene varias fotos (`Foto 2`, `Foto 3`…), muestra el botón directo **`➡ Ir a diapositiva N`** (o **`⬅ Volver a diapositiva 1`**) para avanzar como presentación.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.3.1.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.3.0 (build 15 · 2026-12-16) — Desplegable de Creación tipo Office (`PopupMenu`)
- **Barra ultralimpia (`activity_main.xml`, `MainActivity.java`):** sustituidos los 8 botones individuales de creación por un único botón desplegable tipo Microsoft Office (**`btn_pen_tools_menu`**, ej. `◯ Rodear ▾`) que muestra siempre la herramienta activa y despliega `PopupMenu` con las 9 herramientas (`① Pin`, `◯ Rodear`, `✎ Libre`, `▭ Recuadro`, `△ Triángulo`, `↗ Flecha`, `⬛ Tapar LOPD`, `🖍 Subrayar`, `⌫ Goma`).
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.3.0.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.2.1 (build 14 · 2026-12-16) — Separación Ergonómica Aula/Estudio vs Creación
- **Franja dedicada `AULA / ESTUDIO:` (`activity_main.xml`):** sacados **`▶ Clase`** y **`👁 Repaso`** de la barra de herramientas de Creación del lápiz a su propia fila dedicada encima del lienzo (cumpliendo Ley 11).
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.2.1.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial` y enviado a `@lendo_IA_Bot`.

## Hito v1.2.0 (build 13 · 2026-12-16) — Formador PRO (Modo Clase con Puntero Láser + Modo Repaso Activo)
- **Modo Clase / Puntero Láser (`DrawingCanvasView.java`, `activity_main.xml`, `MainActivity.java`):** botón **`▶ Clase` (`🔴 Láser ON`)** que convierte el Honor Magic-Pencil o dedo en un puntero láser rojo luminoso con estela que se desvanece automáticamente en `1,8 s` sin ensuciar los apuntes.
- **Modo Repaso Activo (`MainActivity.java`, `activity_main.xml`):** botón **`👁 Repaso` (`👁 Repaso ON`)** que intercepta los toques en pines `① ② ③` preguntando si recuerdas el paso antes de pulsar **`👁 Revelar explicación`**.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.2.0.apk` + `CuadernoPolicial_latest.apk`), `version.json` OTA en `zeustata/Cuaderno_Policial`, enviado a `@lendo_IA_Bot` y sincronizado en Bóveda Drive.

## Hito v1.1.0 (build 12 · 2026-12-16) — Pack Formación Visual (Flecha + Censura LOPD + Manual PDF Oficial)
- **Nuevas herramientas de formación (`DrawingCanvasView.java`, `activity_main.xml`, `MainActivity.java`):**
  - **`↗ Flecha` (`shapeType = "arrow"`):** flecha dorada señalizadora con punta triangular rellena para marcar botones exactos en capturas de EuroCop.
  - **`⬛ Tapar` (`shapeType = "censor"`):** bloque opaco oscuro LOPD para censurar DNIs, matrículas o nombres antes de exportar tutoriales.
- **Manual de Formación Oficial en PDF (`PagePdfExporter.exportTrainingManualToPdf`, `escudo_policia_gijon.png`):** nueva opción **`📘 Manual de Formación (.pdf)`** en `↗ Exportar` que maqueta portada/cabecera institucional azul marino con el **nuevo escudo oficial dorado de la Policía Local de Gijón**, todas las capturas (`CAPTURA PASO 1`, `PASO 2`…) enmarcadas y la explicación paso a paso debajo.
- **Verificado y publicado:** `testDebugUnitTest` + `assembleDebug` OK (`CuadernoPolicial_v1.1.0.apk` + `CuadernoPolicial_latest.apk`), `version.json` actualizado (OTA) y enviado a `@lendo_IA_Bot`.

## Hito v1.0.0 (build 11 · 2026-12-10) — Lanzamiento Oficial v1.0.0 (Buscador Global + Multi-Foto + Checklist Interactivo)
- **Buscador global desde la Portada (`activity_main.xml`, `MainActivity.java`):** caja `🔍 Buscar en todas las libretas…` en la Estantería que busca al vuelo en todas las libretas y abre cualquier apunte en 1 toque.
- **Varias fotos dentro de la misma página (`NoteModel.java`, `MainActivity.java`):** `photoFiles` (retrocompatible con `imageFileName`) + barra dinámica **`📷 Foto 1 · 📷 Foto 2 · + Otra foto`** sobre el lienzo para procedimientos de varias pantallas.
- **Modo Checklist interactivo (`MainActivity.java`, `activity_main.xml`):** botones **`+ [ ] Paso`** y **`☑ Modo Checklist`** en la vista de Texto que convierten cada línea `[ ]` / `[x]` en filas táctiles grandes con tachado, check verde, háptica y autoguardado.
- **Verificado:** `testDebugUnitTest` + `assembleDebug` OK al 100 % y publicado en `zeustata/Cuaderno_Policial`.

## Hito v0.9.0 (build 10 · 2026-12-10) — Identidad Viva Policía Local de Gijón (Sillitoe + Insignia + Aurora Luminosa)
- **Paleta Policía Local de Gijón (`colors.xml`, `bg_glass_card.xml`, `AmbientAuroraView.java`):** azul marino policial profundo (`#071226`), azul cielo patrulla (`#00B4F0`/`#38BDF8`), carmesí Gijón (`#E11D48`) y dorado insignia (`#FACC15`), con 4 halos de aurora más luminosos y tarjetas cristal con profundidad.
- **Cabecera con identidad (`activity_main.xml`, `bg_badge_circle.xml`, `bg_sillitoe_bar.xml`):** insignia circular del icono con borde dorado junto al título degradado `Cuaderno Policial`, subtítulo *Policía Local de Gijón · Despacho IT* y franja fina de damero policial Sillitoe (`4dp`).
- **Respuesta táctil viva (`NotebookAdapter.java`):** micro-rebote (`scale 0.96 -> 1.0`) y háptica nativa al abrir cada libreta.

## Hito v0.8.0 (build 9 · 2026-12-10) — Nuevo Icono Luminoso + Barra Encajada 100 % + Backup Local `.zip` con Fotos + Publicación GitHub
- **Barra de herramientas en horizontal (`themes.xml`, `activity_main.xml`):** compactado padding (`9dp`), margen (`4dp`), fuente (`11.5sp`) y etiquetas (`Palma`, `100 %`, `✕ Foto`, `🗑 Borrar`) para que todos los botones casen enteros en una fila en la Honor MagicPad sin recorte.
- **Nuevo icono luminoso (`ic_launcher_cuaderno.png` + `mipmap-anydpi-v26/ic_launcher.xml`):** estética pareja con *Identificación* y *CalendarioDeTurno* (cuaderno táctico azul real con filete dorado, damero policial y lápiz estilizado sobre degradado azul cielo).
- **Copia de seguridad local completa `.zip` (`NotebookStore.java`, `MainActivity.java`):** `exportFullBackupZip()` / `importFullBackupZip()` empaquetan `cuaderno_policial_v1.json` + todas las fotos de `page_images/` en un único `CuadernoPolicial_Backup.zip` local (retrocompatible con `.json`).
- **Repositorio GitHub (`zeustata/Cuaderno_Policial`):** subido exclusivamente código fuente limpio, `version.json` y `CuadernoPolicial_latest.apk` (cero datos personales) para activar el salto de actualización directo en la Honor MagicPad.

## Hito v0.7.1 (build 8 · 2026-12-10) — Resaltado Luminoso Directo en Línea + Comprobador de Actualizaciones GitHub
- **Fix «Ir al texto» (`MainActivity.java`):** sustituido el borde temporal que cambiaba de amarillo a azul por un resaltado luminoso dorado (`BackgroundColorSpan #55FACC15` + `ForegroundColorSpan #FEF08A` + negrita) aplicado directamente sobre la línea exacta `1. ...` del pin, limpiado al volver al Lápiz.
- **Auto-aviso de actualizaciones (`data/UpdateChecker.java`, `version.json`, `AndroidManifest.xml`, `.gitignore`):** habilitado permiso `INTERNET` estrictamente para leer `version.json` por HTTPS desde `zeustata/Cuaderno_Policial` (tus apuntes y fotos siguen 100 % locales en la tablet). Comprobación silenciosa al arrancar + opción manual `⋮ > Buscar actualizaciones`.

## Hito v0.7.0 (build 7 · 2026-12-10) — Upgrade Visual Liquid Glass + Respiración Luminosa de Pines + Halo de Enfoque en Texto
- **Aurora Líquida y Cristal (`ui/AmbientAuroraView.java`, `bg_glass_card.xml`, `MainActivity.java`):** añadida aurora ambiental de 3 halos animados detrás de la Estantería de Libretas y la Lista de Páginas (pausada automáticamente en `onPause()` y al entrar al editor), título `Cuaderno Policial` con degradado azul cielo → blanco cristal → dorado, y tarjetas con gradiente cristal.
- **Pines `① ② ③` con respiración luminosa (`DrawingCanvasView.java`):** doble halo concéntrico azul/dorado animado con pulsación suave (solo activo cuando hay pines visibles y pausado al salir).
- **Halo luminoso al saltar «Ir al texto» (`bg_input_focus_glow.xml`, `MainActivity.java`):** al pulsar *«Ir al texto»* desde un pin, además de resaltar la línea exacta `1.`, muestra la franja **`✨ Punto N enfocado`** y enciende un borde luminoso dorado temporal en el editor.

## Hito v0.6.0 (build 6 · 2026-12-10) — Fix Dedo en Palma OFF + Herramientas Geométricas (`◯ Rodear`, `✎ Libre`, `▭ Recuadro` / `△ Triángulo`)
- **Fix pintura con el dedo en Honor MagicPad (`DrawingCanvasView.java`):** eliminado el filtro `event.getSize() > 0.35f` que bloqueaba dedos normales en el driver táctil de la Honor MagicPad cuando `Palma` estaba en `OFF`. Ahora `Palma: OFF` permite pintar con dedo y lápiz, y `Palma: ON (Solo lápiz)` filtra estrictamente por `TOOL_TYPE_STYLUS`.
- **Herramientas geométricas con cometido claro (`DrawingCanvasView.java`, `MainActivity.java`, `activity_main.xml`):**
  - **Azul (`◯ Rodear`):** dibuja un círculo u óvalo perfecto en tiempo real al arrastrar.
  - **Blanco (`✎ Libre`):** trazo libre a mano alzada.
  - **Rojo (`▭ Recuadro` ↔ `△ Triángulo`):** dibuja un rectángulo perfecto o un triángulo perfecto alternando al tocar el botón rojo.
  - Persistido `shapeType` (`"s"`) en JSON, goma compatible con formas geométricas y resaltado visual de la herramienta activa.

## Hito v0.5.0 (build 5 · 2026-12-10) — Fix Zoom 2 Dedos Directo + Subrayador Recto + Exportar (PDF/DOCX/TXT) + Dictado por Voz
- **Fix Zoom con 2 dedos (`DrawingCanvasView.java`):** sustituido `ScaleGestureDetector` por cálculo geométrico directo de distancia (`Math.hypot`) y foco entre ambos dedos (1x hasta 5x + paneo simultáneo sin lag ni bloqueos).
- **Subrayador en línea recta (`DrawingCanvasView.java`):** en modo subrayador amarillo, cada trazo se ajusta automáticamente a una línea recta (horizontal exacta si la inclinación es pequeña).
- **Exportación unificada (`PagePdfExporter.java`, `MainActivity.java`, `file_paths.xml`):** sustituido el botón `PDF` por **`↗ Exportar`** con selector de formato (**PDF**, **Word `.docx`**, **Texto `.txt`**) y destino (**Compartir** vía `FileProvider` en `cacheDir/exports/` o **Guardar como…** vía SAF, cero permisos de almacenamiento).
- **Dictado por voz (`MainActivity.java`):** añadido `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` (`es-ES`, sin permisos extra) tanto en el diálogo de crear/editar pines **`① Pin`** como en el botón **`🎤`** de la barra superior para dictar texto.

## Hito v0.4.0 (build 4 · 2026-12-10) — Zoom 2 Dedos (Pinch-to-Zoom) + Exportación Completa a PDF A4
- **Zoom y desplazamiento sobre fotos/hojas (`DrawingCanvasView.java`):** `ScaleGestureDetector` (1x hasta 4,5x) + paneo fluido con 2 dedos + transformación inversa de coordenadas (`screenToCanvasX/Y`) para dibujar con el Magic-Pencil y colocar/pulsar pines `① ② ③` con precisión milimétrica a cualquier nivel de zoom + botón **`🔍 100 %`** para restaurar el encuadre.
- **Exportación a PDF A4 (`PagePdfExporter.java`, `MainActivity.java`, `activity_main.xml`):** botón **`📄 PDF`** que genera un documento A4 nativo (`PdfDocument`, cero permisos de almacenamiento, 100 % offline) combinando cabecera, snapshot en alta resolución de la foto + trazos del lápiz + pines `① ② ③`, y debajo todas las explicaciones de texto con paginación automática.

## Hito v0.3.0 (build 3 · 2026-12-10) — Simbiosis Foto + Lápiz + Texto (Pines Interactivos ① ② ③) y Mapa Rápido Limpio
- **Mapa rápido de EuroCop (`NotebookStore.java`):** limpiado el encabezado a **`Resumen de bloques principales:`** (omitiendo *"para orientarte en el despacho"*), con migración automática en `migrateLegacyStarterNote()` para notas ya existentes.
- **Pines numerados interactivos (`DrawingCanvasView.java`, `NoteModel.java`, `MainActivity.java`, `activity_main.xml`):**
  - Botón **`① Pin`** en la barra del lápiz: al tocar sobre cualquier punto de la foto/hoja coloca una insignia circular numerada (`①`, `②`, `③`…) con coordenadas normalizadas (`pinsJson`) y sincroniza automáticamente la línea `1. <explicación>` en la pestaña **Texto**.
  - Al tocar cualquier `①` en la foto (desde cualquier herramienta) se muestra su explicación al instante con botón **«Ir al texto»** (cambia a `⌨️ Texto` y resalta directamente la línea `1.`), **«Editar»** y **«Quitar pin»**.

## Hito v0.2.0 (build 2 · 2026-12-10) — Rediseño Intuitivo en 3 Pantallas + Lápiz (Honor Magic-Pencil) + Foto Anotada
- **Motivo del cambio (Feedback Lendo):** `v0.1.0` concentraba demasiados paneles y filtros en una sola vista y no aprovechaba el **Honor Magic-Pencil** de su Honor MagicPad ni permitía hacer fotos de pantallas/lugares para rodear y apuntar encima.
- **Flujo ultra sencillo en 3 pantallas (`activity_main.xml`, `MainActivity.java`, `NotebookAdapter.java`):**
  1. **Estantería de Libretas (`screen_shelf`):** tarjetas grandes y limpias estilo libreta (3 columnas en tablet, 2 en móvil) con *EuroCop Police* + botón **`+ Nueva libreta`**.
  2. **Páginas de la Libreta (`screen_pages`):** buscador rápido, lista clara con badges (`📷 Foto`, `✏️ Lápiz`, `⌨️ Texto`) y botón **`+ Nueva página`**.
  3. **La Página (`screen_editor`):** alternancia en 1 toque entre **`✏️ Lápiz`** y **`⌨️ Texto`**, con autoguardado al volver atrás.
- **Lienzo para Honor Magic-Pencil (`ui/DrawingCanvasView.java`):**
  - Trazos suaves Bézier (`quadTo`), 3 colores de boli (Azul, Blanco, Rojo), **Subrayador amarillo** semitransparente, **Goma** por trazo (no borra la foto), **Deshacer (`↩`)**, fondos **Cuadrícula / Rayado / Liso** y botón **`✋ Palma: ON (Solo lápiz)`** (`TOOL_TYPE_STYLUS`) para apoyar la mano cómodamente.
  - Trazos guardados en JSON normalizado (`0..1`) en `NoteModel.strokesJson`.
- **Foto de fondo para rodear y anotar (`FileProvider` + `file_paths.xml`):**
  - Botón **`📷 Foto`** con cámara directa (`TakePicture`) o galería (`GetContent`), guardado en privado en `filesDir/page_images/` sin permisos de almacenamiento y manteniendo `INTERNET` eliminado (`tools:node="remove"`).

## Hito v0.1.0 (build 1 · 2026-12-10) — Base Modular Tablet + EuroCop Police (100 % Offline)
- **Carpeta:** `C:\Users\NUC\Downloads\IA\Cuaderno_Policial` (aislada del resto de proyectos).
- **Arquitectura:** Android nativo Java (`compileSdk 36`, `minSdk 24`, `targetSdk 36`, `com.zeustata.cuadernopolicial`).
- **Privacidad 100 % Offline:** `AndroidManifest.xml` elimina explícitamente `INTERNET`, `ACCESS_NETWORK_STATE`, `WRITE_EXTERNAL_STORAGE` y `READ_EXTERNAL_STORAGE` mediante `tools:node="remove"`, con `allowBackup="false"` y `FLAG_SECURE` configurable en el menú `⋮`.
- **Interfaz Liquid Glass adaptativa para Tablet (`layout-sw600dp/activity_main.xml` + `layout/activity_main.xml`):**
  - En tablet (`>= 600dp`): vista en **2 paneles simultáneos** (izquierda: áreas, buscador instantáneo, submódulos y lista de apuntes; derecha: editor amplio con barra rápida `+ Paso`, `+ [ ] Tarea`, `+ Ruta ▸`, `+ ⚠ Aviso`, `+ Separador`).
  - En móvil (`< 600dp`): vista en 1 panel con conmutación limpia y botón `← Volver`.
- **Modularidad extensible:**
  - Precargado el área **EuroCop Police** con sus 7 submódulos (*Administración y Permisos*, *Tráfico y Euro-OTD*, *SIGEM-092*, *Atestados y Judicial*, *Turnos e Inventario*, *EuroCop Mobile*, *Incidencias y Trucos*) y un apunte inicial fijado con el mapa rápido.
  - Botones **`+ Área`** y **`+ Módulo`** para ir añadiendo cualquier materia nueva del despacho informático con su color propio sin tocar código.
- **Copia de seguridad y exportación:** Almacenamiento atómico local (`cuaderno_policial_v1.json`), respaldo/restauración `.json` y exportación de apuntes a `.txt` mediante SAF (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`) sin permisos de almacenamiento.
