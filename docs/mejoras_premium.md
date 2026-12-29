# Mejoras «premium» de Kinety Mobile

Fecha: 13 de diciembre de 2026 · Rama: `feat/ios-kmp` · Estado: **sin commit**, todo en el árbol de trabajo.

Este documento resume lo que se hizo sobre la lista de 50 puntos, las decisiones que tomé mientras no estabas, lo que no está probado y lo que te toca hacer a ti.

## 1. Cómo se verificó

No se abrió la app en ningún emulador ni dispositivo, como pediste. Solo se compiló y se corrieron pruebas JVM:

```
./gradlew :shared:testAndroidHostTest :shared:compileKotlinIosArm64 :shared:compileKotlinIosSimulatorArm64 :app:assembleDebug
```

- Resultado: **BUILD SUCCESSFUL**.
- Pruebas: 40 en total, todas en verde. Nuevas en esta tanda:
  - `RelativeTimeAndSearchTest` (6): fechas relativas, búsqueda sin tildes, clasificación de errores.
  - `DeepLinkBusTest` (6): interpretación de enlaces `kinety://app/...` y web.
  - `InboxDisplayTest` (6): separar código y título en la Inbox.
  - `TicketsApiTest` (8): cliente de la API de tickets.
- Backend de Kinety (`C:\Macally\kinety\backend`): `go build ./...` correcto. No se corrió `go test ./...` porque aplica migraciones en la BD remota.

**Todo lo visual está sin revisar en pantalla.** Compila, pero espaciados, colores, animaciones y gestos hay que mirarlos en el dispositivo.

## 2. Qué se hizo, punto por punto

### Identidad (1–7)

| # | Punto | Qué se hizo |
|---|---|---|
| 1 | Tipografía propia | Inter (400/500/600/700) para todo el texto y JetBrains Mono (400/500) para códigos (`KIN-12`, `tkt_…`). Están en `shared/src/commonMain/composeResources/font/`. Ambas tienen licencia OFL, así que se pueden distribuir. |
| 2 | Escala tipográfica cerrada | `ui/theme/Type.kt`: 11 roles (27 / 22 / 19 / 16 / 14 / 12 / 11 sp). Un barrido cambió 173 tamaños sueltos por roles de `MaterialTheme.typography`. Se mantuvieron los textos de 9 sp de las insignias diminutas. |
| 3 | Una familia de íconos | Todo pasó a Material **Outlined**. |
| 4 | Pocos radios y sombras | `ui/theme/KinetyTokens.kt`: `KinetyRadius` (small, card, sheet, dialog, pill), `KinetyElevation` y `KinetySpacing` (zona táctil de 48 y margen de pantalla de 20). |
| 5 | Color solo por función | `KinetySemanticColors` (bug, feature, live, avatares, etc.) a través de `LocalKinetySemantic`, con versión clara y oscura. |
| 6 | Modo oscuro propio | La paleta semántica tiene valores propios para el modo oscuro, no solo invertidos. |
| 7 | Ilustraciones propias | `KinetyIllustrations.kt`: 7 dibujos de línea hechos con Canvas (lista vacía, inbox al día, sin resultados, sin conexión, error, hecho, proyectos). No usan imágenes, así que pesan cero y se adaptan al tema. |

### Movimiento y tacto (8–14)

| # | Qué se hizo |
|---|---|
| 8 | `KinetyHaptics.kt`: `tap`, `toggle`, `confirm`, `reject`, `longPress`, `threshold`. Se usan en la barra inferior, los KPI, los diálogos, los cambios de estado, el gesto de deslizar, el guardado y el envío a Carion. Se pueden apagar en Ajustes → **Vibración** (se guarda en el dispositivo). |
| 9 | `KinetyNavTransitions.kt`: las pestañas principales hacen un fundido con una ligera escala, las pantallas de detalle entran de lado con paralaje y «Nueva issue» sube como una hoja. |
| 10–11 | `KinetyMotion`: duraciones fijas (TAP 90, MICRO 160, STATE 240, SCREEN 340, SHEET 380 ms), curvas propias y resortes `spring` y `bouncy`. |
| 12 | `rememberReduceMotion()` lee la opción del sistema en Android e iOS. Si está activa, las animaciones se vuelven instantáneas o un fundido corto, el brillo de los esqueletos queda fijo y la burbuja de Carion no se anima. |
| 13 | `Modifier.pressScale` y `kinetyClickable`: el elemento se encoge al tocarlo y responde en menos de 100 ms. |
| 14 | `KinetyCelebration.kt`, solo para hitos reales: «Todo al día» cuando terminas la última issue activa en Mi trabajo, y «Proyecto terminado» cuando un proyecto llega al 100 % **mientras lo tienes abierto** (no al entrar a uno que ya estaba terminado). |

### Pulido de pantallas (15–24)

| # | Qué se hizo |
|---|---|
| 15 | Esqueletos con brillo (`SkeletonList`, `SkeletonCard`) en Mi trabajo, Inbox, Proyectos, Detalle de proyecto, Detalle de issue, Nueva issue y Revisión remota. |
| 16 | `KinetyEmptyState` con ilustración, texto que explica y una acción («Crear issue», «Quitar filtros», «Nuevo proyecto»…). |
| 17 | `KinetyErrorState` clasifica el error (sin conexión, tiempo agotado, sesión vencida, sin permiso, no encontrado, mantenimiento…) y siempre ofrece **Reintentar**. |
| 18 | «Deshacer» en la barra inferior de avisos para: cambiar el estado de una issue (Mi trabajo y Detalle), archivar o marcar como leída en la Inbox y «Marcar todo como leído». |
| 19 | `RelativeTime.kt`: «ahora», «hace 5 min», «ayer», «hace 4 días», «12 dic». Se usa en issues, comentarios, actividad, versiones e Inbox. |
| 20 | La Inbox separa el código (en mono) del título. Las referencias `tkt_…` que escribe Carion se muestran como chip «Ticket · xxxx» y lo abren al tocarlas. |
| 21 | Una acción principal con verbo: «Nueva issue» en Mi trabajo, y un botón fijo **Crear issue / Guardar cambios** sobre el teclado en el formulario. |
| 22 | Glosario aplicado: «la issue», estados Backlog / Por hacer / En progreso / Hecho / Cancelado, Inbox, Soporte, Mi trabajo, Cerrar sesión, «Promover a issue». |
| 23 | Avatares con iniciales y un color estable por nombre. «Sin asignar» se muestra con un aro punteado y un ícono, y se anuncia así al lector de pantalla. |
| 24 | La barra inferior tiene íconos y nombres (Inbox, Mi trabajo, Proyectos, Más). Las listas tienen margen inferior para que el zorro de Carion no tape contenido. |

### Fluidez (25–30)

| # | Qué se hizo |
|---|---|
| 25 | Mi trabajo, Inbox, Proyectos y Detalle de issue muestran primero lo guardado y luego refrescan. «Actualizado hace…» aparece con `UpdatedAgoLabel`. |
| 26 | Cambios optimistas con vuelta atrás: el estado de una issue cambia al instante y, si el servidor lo rechaza, vuelve y avisa («No se pudo cambiar el estado. Volvió a X.»). Lo mismo con archivar y leer en la Inbox. |
| 27 | Precarga: el detalle de issue abre con los datos en caché al instante, sin esperar a la red. No se agregó precarga especulativa al desplazarse. |
| 28 | Listas con `key` estable y `animateItem()`. Se quitaron animaciones infinitas costosas (la burbuja de Carion ahora gira lento y se detiene con «reducir movimiento»). **No se midió en un dispositivo.** |
| 29 | No se cambió el arranque. No se agregó trabajo extra al iniciar, salvo las fuentes, que vienen empaquetadas. **No se midió.** |
| 30 | `KinetyOfflineBanner` explica qué pasa sin conexión y cuántos cambios hay pendientes de sincronizar. |

### Integración con el sistema (36–42)

| # | Qué se hizo |
|---|---|
| 36 | Push enriquecido: **no implementado**, porque el backend solo tiene push web (VAPID). Ver la sección 5 para lo que hace falta. Los toques en notificaciones ya pueden navegar usando `DeepLinkBus`. |
| 37 | Widget Android «Mis issues» (Jetpack Glance 1.1.1). Muestra las issues activas, abre cada una al tocarla, se actualiza cada 30 min y después de cada sincronización. El widget iOS no se hizo (ver la sección 5). |
| 38 | Atajos del ícono: Android (`res/xml/shortcuts.xml`) e iOS (`UIApplicationShortcutItems` en `Info.plist`) con Nueva issue, Inbox y Carion. |
| 39 | Compartir: «Compartir enlace» en el menú ⋮ del detalle de issue, usando la hoja nativa del sistema. |
| 40 | Enlaces: `kinety://app/issue/{id}`, `/project/{id}`, `/ticket/{id}`, `/new-issue?project=ID`, `/carion` y `/inbox`, más los enlaces web `https://kinety.app/{espacio}/project/{clave}`, `/issues?issue=`, `/inbox` y `/carion`. Si llegan antes de iniciar sesión, esperan en cola hasta que entras. |
| 41 | Menú con pulsación larga: en Mi trabajo (abrir y mover a otro estado), en la Inbox (abrir, marcar como leída, archivar) y en Proyectos (abrir, «Nueva issue en este proyecto»). |
| 42 | Deslizar en la Inbox para archivar o marcar como leída. Siempre hay una alternativa visible (botón de archivar) y acciones para el lector de pantalla. |

### Accesibilidad (43–46)

| # | Qué se hizo |
|---|---|
| 43 | Textos con roles de tipografía y contenedores con `heightIn(min)` en lugar de altos fijos, para que crezcan con el tamaño de letra del sistema. **No se probó al 200 %.** |
| 44 | Descripciones en los botones de solo ícono, encabezados marcados como tales, filas con semántica agrupada y las insignias de la barra leídas en voz («Inbox, 3 sin leer»). |
| 45 | Zonas táctiles de 44–48 dp en la barra, los botones de cabecera, Carion (barra «/», adjuntar, enviar, valorar), los selectores y los botones de búsqueda. |
| 46 | El color nunca es la única señal: los chips seleccionados llevan ✓, los KPI activos llevan ✓ y borde, lo no leído usa punto y negrita, lo «En vivo» tiene texto y las insignias de bug y prioridad tienen descripción. |

## 3. Cambios por pantalla (lo que vas a notar al probar)

- **Mi trabajo**
  - Ya no está la fila de chips de estado: **los KPI son ahora el filtro** (toca «En progreso» para ver solo esas). Cuando hay un filtro aparece «Filtrando por … · Quitar filtros».
  - Desde aquí ya no se puede filtrar por Cancelado.
  - El botón de sincronizar desapareció: se actualiza deslizando hacia abajo.
- **Detalle de issue**
  - El lápiz edita. El nuevo menú ⋮ tiene «Compartir enlace», «Ver historial de cambios» y «Eliminar issue».
  - Se quitó el «(Toca)» de las etiquetas.
  - Cambiar el estado muestra «Ahora está en X · Deshacer».
- **Nueva / Editar issue**
  - Se cierra con ✕ y, si hay cambios sin guardar, pregunta «¿Descartar?», también con el gesto «atrás».
  - Al crear, solo se ven Backlog y Por hacer, más un botón «Más estados».
  - El proyecto se elige en una hoja inferior, con búsqueda cuando hay más de 6.
  - El ✓ de la barra superior se cambió por el botón fijo de abajo.
- **Detalle de proyecto**
  - Tiene esqueleto de carga, un estado «No encontramos este proyecto» con Reintentar, estados vacíos con acción, búsqueda resaltada y la celebración al llegar al 100 %.
- **Inbox**
  - Las acciones son optimistas y se pueden deshacer, se puede deslizar y hay menú con pulsación larga.
  - «Marcar todo como leído» tiene texto, y hay estados vacíos «Estás al día» y «Nada archivado».
- **Proyectos**
  - El «+» crea un **proyecto** y se llama «Nuevo proyecto».
  - Con pulsación larga aparece «Nueva issue en este proyecto».
- **Ajustes**
  - Interruptor de Vibración.
  - Sección «Acerca de» con la versión, Términos y Privacidad.
  - Cerrar sesión pide confirmación.
  - «Restaurar catálogo demo» queda oculto con la constante `SHOW_DEMO_RESET = false`.
- **Revisión remota**
  - Esqueleto de carga, etiqueta «En vivo» con texto y estados de error.
- **Carion**
  - El botón de enviar cambia de color cuando hay algo que enviar.
  - La tecla «Enviar» del teclado manda el mensaje.
  - Las respuestas largas se recortan y se abren con «Ver más».
  - Los botones son más grandes.
- **Barra inferior**
  - El cuarto botón es **Más**: abre el menú de secciones y queda marcado mientras estás en Ajustes, Revisión o Soporte.
- **Cerrar sesión** (desde el menú Más): pide confirmación.

## 4. Tickets (Soporte)

- **Móvil**
  - Pantallas nuevas: lista de tickets por app conectada y detalle con respuesta en texto. Se entra desde Más → **Soporte**, desde la Inbox y desde los chips `tkt_…` de Carion.
  - Las notificaciones guardan `ticketId` y `appId`. La base local pasó de la versión 3 a la 4 (solo agrega columnas, no borra datos).
- **Backend Kinety**
  - Nuevo `GET /api/tickets/{ticketId}`, que acepta un UUID o `tkt_…`. Reutiliza el detalle por app, así que se mantiene el permiso `tickets:view` del espacio.
  - Está en `backend/internal/http/tickets.go` y `server.go`, con su entrada `v1.18.0` en `internalChangelogData.ts`.
  - **Hay que desplegarlo** para que los chips de Carion y los enlaces a tickets funcionen.
- **Límites conocidos**
  - Se cargan 50 tickets por app, sin «cargar más».
  - Los adjuntos no se abren y las respuestas son solo texto.
  - El asignado se muestra como «Tú» u «Otro miembro».
  - Si el plan llega a su límite (402), el móvil no muestra cómo mejorar el plan.

## 5. Lo que te toca a ti

1. **Probar en el dispositivo.** Todo lo de la sección 3, en Android y en iOS, con la letra grande y con «reducir movimiento» activado.
2. **Desplegar el backend** con el endpoint de tickets.
3. **App Links de Android.** Publicar `https://kinety.app/.well-known/assetlinks.json` con el paquete `com.seally.kinety` y el SHA-256 de la llave de firma. Incluir también la de Play App Signing.
4. **Universal Links de iOS.**
   - Activar Associated Domains (`applinks:kinety.app`) en el App ID y regenerar el perfil.
   - Agregar `iosApp/iosApp/iosApp.entitlements` y referenciarlo en `project.yml`.
   - Publicar `https://kinety.app/.well-known/apple-app-site-association` con las rutas `/*/project/*`, `/*/issues`, `/*/inbox` y `/*/carion`.
   - El esquema `kinety://` ya funciona sin nada de esto.
5. **Widget iOS.**
   - Crear el App Group `group.com.seally.kinety` y la extensión WidgetKit, con su propio App ID y perfil.
   - Escribir las issues activas en el contenedor compartido desde `SyncHooks.onSynced`.
   - Configurar el perfil/signing de la extensión en Xcode Cloud.
6. **Push nativo (36).**
   - Backend: tabla de tokens de dispositivo, un endpoint para registrarlos y un envío FCM/APNs leyendo `push_outbox`.
   - Android: Firebase y el permiso `POST_NOTIFICATIONS`.
   - iOS: el permiso de Push y una llave APNs.
   - Al tocar la notificación, abrir con `DeepLinkBus.emit("kinety://app/issue/…")`.
7. **Web (opcional).** Hacer que `/{espacio}/issues?issue={id}` abra esa issue, para que los enlaces compartidos lleguen directo. Hoy llevan a la lista de issues.
8. **Commit.** Todo está sin commit en `feat/ios-kmp`. Propuesta de commits atómicos:
   1. tokens, tipografía e íconos;
   2. componentes de estado e interacción;
   3. pantallas;
   4. tickets;
   5. integración con el sistema;
   6. pruebas y documentación.

## 6. Archivos clave nuevos

- **Tema:** `ui/theme/KinetyTokens.kt`, `KinetyHaptics.kt`, `Type.kt`.
- **Componentes:** `ui/components/KinetyStates.kt`, `KinetyInteractions.kt`, `KinetyCelebration.kt`, `KinetyIllustrations.kt`.
- **Navegación:** `ui/navigation/KinetyNavTransitions.kt`.
- **Plataforma:** `platform/RelativeTime.kt`, `SearchText.kt`, `WebLinks.kt`, `SyncHooks.kt`.
- **Enlaces:** `DeepLinkBus.kt`.
- **Tickets:** `ui/screens/tickets/*`, `data/model/Ticket.kt`, `data/remote/TicketsApiClient.kt`.
- **Android:** `app/.../widget/MyIssuesWidget.kt`, `res/xml/shortcuts.xml`, `res/xml/my_issues_widget_info.xml`.
- **Dependencias nuevas:**
  - `org.jetbrains.compose.ui:ui-backhandler` 1.10.3, para el «atrás» en el formulario.
  - Glance 1.1.1, para el widget.
