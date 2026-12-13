# Auditoría de UI/UX · Kinety Mobile

Revisión de la app en iPhone (TestFlight, 12 dic 2026) contra la guía `guia_ux_movil.md`. Se basa en 7 capturas y en el código de `shared/`. Los niveles son los de la guía:

- **B:** base. Sin esto la app se siente rota o la tienda la rechaza.
- **C:** completa.
- **D:** diferencial.

Estado de cada punto: **Hecho**, **Parcial** o **Falta**.

---

## 0. Ya corregido en esta revisión

| Problema | Causa | Arreglo |
|---|---|---|
| Franja vacía abajo en Mi Trabajo, Proyectos, Inbox, Remote Review y Ajustes. La lista se corta antes del borde y deja ver el fondo. | El `Scaffold` reservaba el área segura de abajo (la línea de inicio del iPhone) y recortaba la lista. | Las cinco pantallas solo reservan arriba y a los lados. La lista llega hasta el borde y deja al final el espacio de la barra flotante más el área segura. Archivo: `ui/components/FloatingBarInsets.kt`. |
| Franja blanca debajo de la barra de escribir de Carion. | El área segura se sumaba dos veces: una la hoja y otra la columna. | La hoja va hasta el borde y solo la barra de escribir reserva el área segura, con su mismo color de fondo. |
| Cierre al tocar un campo de texto (sin causa conocida aún). | Hace falta el error exacto. | Al volver a abrir la app aparece el error guardado, con un botón «Copiar error». |

---

## 1. Bloqueantes de tienda (B · Falta)

1. **Eliminar cuenta dentro de la app** (Apple 5.1.1 v, Google Play). No existe ni en la app ni en el backend, que solo tiene `DELETE /api/admin/users/{id}`. Hace falta:
   - Un endpoint para el propio usuario.
   - Una pantalla en Ajustes que explique las consecuencias y el plazo.
   - Un enlace web equivalente.
2. **Iniciar sesión con Apple** (regla 4.8). Hay Google y GitHub, así que Apple exige ofrecer una opción equivalente.
3. **Enlaces legales.** Ajustes no tiene política de privacidad, términos ni versión de la app.
4. **«Restaurar Catálogo Demo Local» visible en Ajustes.** Es una herramienta de desarrollo, así que hay que quitarla de la versión pública o mostrarla solo en compilaciones internas.

## 2. Problemas en toda la app

| # | Hallazgo | Guía | Nivel | Estado |
|---|---|---|---|---|
| G1 | **Tipografía con letras muy separadas en iOS.** Solo `bodyLarge` está definida, con `letterSpacing = 0.5.sp`, y el resto usa los valores de Material. Con la fuente del sistema de iOS el texto se ve «estirado» (búsqueda, chips, filas). Hay 160 `fontSize` sueltos en 22 archivos. Falta una escala de 6 a 8 estilos con roles y sin espaciado extra. | §2 tipografía | B | Parcial |
| G2 | **Nombres distintos para lo mismo:** «Nueva issue» en el menú y «Nuevo Issue» en el formulario; «En curso / Hechas» en las tarjetas y «En progreso / Hecho» en los filtros; «Inbox» en inglés en una app en español; «Cerrar sesión» y «Cerrar Sesión». Hace falta un glosario: uno solo para cada cosa. | §19 | B | Falta |
| G3 | **Barra inferior sin etiquetas.** Cuatro íconos solos, y el cuarto (⌃⌄, «Secciones») no dice qué hace. iOS espera texto bajo cada ícono, o al menos un ícono reconocible (por ejemplo «Más» con ☰). | §3, §2 iconografía | B | Parcial |
| G4 | **El botón de Carion tapa contenido.** El zorro flotante cubre el avatar y la prioridad de la última fila visible. Se resuelve con un espacio a la derecha en la última fila o metiendo Carion dentro de la cápsula. | §2 áreas seguras | C | Parcial |
| G5 | **Accesibilidad.** Hay 67 `contentDescription = null` y ningún `semantics`/`Role`. La prioridad (barras de color) y el punto azul de «no leído» dependen solo del color. | §18 | B | Falta |
| G6 | **Zonas táctiles chicas.** Varios `IconButton` miden 36 dp (barra de Carion, acciones de filas); el mínimo es 44 pt en iOS y 48 dp en Android. | §7 | B | Parcial |
| G7 | **Sin «Reintentar» en ninguna pantalla.** Los errores salen en un snackbar y la pantalla queda vacía. Hacen falta estados de error con su salida (sin conexión, 401, 5xx…). | §13 | B | Falta |
| G8 | **Ruedita en pantalla vacía** al cargar Proyectos, Detalle de issue y Detalle de proyecto. Solo Mi Trabajo tiene skeleton. | §13 | B | Parcial |
| G9 | **Acciones del teclado:** ningún campo define `ImeAction` («Siguiente», «Listo», «Enviar»). | §8 | B | Falta |
| G10 | **Cerrar sesión sin confirmación** desde el menú de secciones. Un toque saca al usuario. | §14 | B | Falta |
| G11 | **Sin «Deshacer»** al archivar notificaciones o cambiar estados; solo hay confirmaciones o nada. | §14 | B | Falta |
| G12 | **Textos dentro del código** (todo está escrito en los `.kt`). | §19 | B | Falta |
| G13 | **Sin reporte de cierres ni analítica** (Crashlytics, Sentry o similar). El diálogo de error de iOS es temporal. | §24 | B | Falta |
| G14 | **Tokens guardados en un archivo DataStore**, no en Keychain (iOS) ni Keystore (Android). | §17 | B | Falta |
| G15 | Pantalla de borde a borde, modo claro y oscuro, temas. | §2 | B | Hecho |

## 3. Pantalla por pantalla

### Mi Trabajo (Feed)
- **Hecho:** skeleton al cargar, deslizar para refrescar, búsqueda con contador («98 issues»), agrupado por estado, chips de proyecto.
- **Tarjetas de conteo y chips de filtro repetidos (C).** Las cuatro tarjetas (Backlog 8, Por hacer 9…) y los chips (Todas, Backlog, Por hacer…) muestran lo mismo. Conviene que las tarjetas sean el filtro, al tocarlas, y quitar una de las dos filas. Así se ganan unos 100 pt de pantalla.
- **Tres botones redondos sin nombre (B).** Arriba hay vista, sincronizar y «+». «Sincronizar» sobra porque ya existe deslizar para refrescar. «+» debería decir «Nueva issue» o quedar como único botón principal.
- **Fila de issue (B).**
  - Hay dos círculos que confunden: a la izquierda el estado (punteado) y a la derecha el avatar vacío, que significa «sin asignar». El de la derecha debería verse como «sin asignar» (persona punteada).
  - El ícono de tipo (✦ / ◎) no se entiende sin leyenda.
  - El título se corta en una línea. Mejor permitir dos.
- **Búsqueda (C).** No tolera tildes ni errores y no resalta el término. Tampoco hay estado «sin resultados» con la opción «Quitar filtros».

### Proyectos
- **Hecho:** tarjeta de progreso global y lista de proyectos con avance.
- **Proyectos vacíos (C).** Muestran «0 de 0 completadas · 0 %» y una barra vacía. Deberían decir «Sin issues todavía» y ofrecer «Crear la primera».
- **«+» sin contexto (B).** No queda claro si crea un proyecto o una issue.
- **Falta deslizar para refrescar (B).** Solo Mi Trabajo e Inbox lo tienen.
- **Carga (B).** Muestra una ruedita en lugar del skeleton de las tarjetas.

### Menú de secciones
- **Cambio de espacio de trabajo (C).** Se hace con flechas ‹ › y «1/2». Si hay más espacios, no se ven sus nombres. Es mejor una lista en hoja inferior con el actual marcado.
- **Ícono ⚙︎ de filtros (☷) sin nombre (B).**
- **«Cerrar sesión» sin confirmación (B, ver G10).**
- **Elemento activo resaltado (Hecho).**

### Carion AI
- **Hecho:** sugerencias de inicio, modo «AUTO» explicado, historial, chat nuevo, adjuntar imagen, comandos con «/».
- **IDs técnicos en las respuestas (B, §19).** Carion lista `tkt_db0ceaf8421c4c11a8a49211` y otros 18 IDs como texto. Deberían ser enlaces con el título del ticket, o al menos con su código corto. Se puede ajustar en el formato de respuesta del agente (backend) o en `CarionMarkdown`, convirtiendo `tkt_…` en un chip tocable.
- **Respuestas largas (C).** No hay «ver más» y la lista de tickets llena la pantalla.
- **Botón de enviar sin estado (B).** Se ve igual vacío que con texto: debería verse deshabilitado cuando no hay nada que enviar.
- **Barra de escribir (B).** Los botones «/» e imagen miden 36 dp (G6), y el teclado no tiene «Enviar» (G9).

### Inbox
- **Hecho:** filtros con conteo (Todas, No leídas, Archivadas), marcar todo como leído y deslizar para refrescar.
- **Sin fecha ni hora (B, §9).** No se sabe si un ticket es de hoy o de hace un mes. Falta «hace 5 min» o «ayer».
- **Títulos crudos (C).** «[REV-9DE504] r6tr6e (2 incidencias)» mezcla el código con el título. Mejor separarlos: código en pequeño y título limpio.
- **Etiquetas repetidas (C).** «Nuevo ticket» y «TICKET» dicen lo mismo en cada fila.
- **Archivar (C, §7, §14).** El botón de archivar no tiene nombre ni «Deshacer». Además, falta deslizar para archivar con su alternativa visible.
- **Ícono ✓✓ de «marcar todo como leído» sin texto (B).** Tampoco pide confirmación ni ofrece «Deshacer».
- **Notificación tocada (B).** Hay que confirmar que abre la pantalla exacta y se marca como leída.

### Nueva issue / Editar
- **Acción principal oculta (B, §7, §19).** Guardar es solo un ✓ arriba a la derecha. Hace falta un botón con verbo («Crear issue» / «Guardar cambios») que quede siempre visible sobre el teclado y muestre su estado de cargando.
- **Estado inicial (C).** Ofrece «Hecho» y «Cancelado» para una issue nueva. Lo normal es Backlog o Por hacer, y dejar el resto en un «Más».
- **Cambios sin guardar (C, §8).** Al volver atrás se pierde lo escrito sin aviso, y no hay borrador.
- **Teclado (B).** Título → Descripción sin «Siguiente» (G9).
- **Selector de proyecto (C).** Es un menú desplegable. Con muchos proyectos conviene una hoja inferior con búsqueda.
- **Hecho:** etiquetas visibles, prioridad con chips y fecha límite opcional.

### Detalle de issue, Detalle de proyecto, Remote Review y Ajustes (sin captura, revisado en el código)
- **Detalle de issue y de proyecto:**
  - Ruedita en pantalla vacía al cargar (G8).
  - Sin estado de error con reintento (G7).
- **Ajustes:**
  - Falta eliminar cuenta, privacidad, términos, versión y licencias (sección 1).
  - Sobra «Restaurar Catálogo Demo Local».
  - «Sincronizar con Kinety» repite deslizar para refrescar.
- **Remote Review en iPhone:** muestra un aviso de «no disponible». Mejor explicar qué se puede hacer, por ejemplo verlo desde Android o la web.

---

## 4. Orden propuesto

1. **Tienda (bloquea la publicación):** eliminar cuenta, Iniciar sesión con Apple, enlaces legales y versión, y quitar el catálogo demo.
2. **Lo que se ve roto:**
   - Tipografía de iOS (G1).
   - Glosario (G2).
   - Botón «Crear issue» visible.
   - Fechas en Inbox.
   - IDs de Carion como enlaces.
   - Confirmar «Cerrar sesión».
3. **Estados:** skeletons en lugar de la ruedita, error con «Reintentar» y vacíos que expliquen (G7, G8, proyectos vacíos).
4. **Interacción:**
   - Etiquetas en la barra inferior (G3) y la superposición del botón de Carion (G4).
   - Zonas táctiles (G6) y acciones del teclado (G9).
   - Deshacer (G11) y deslizar para refrescar en Proyectos.
5. **Base técnica:** accesibilidad (G5), reporte de cierres y analítica (G13), Keychain (G14) y textos fuera del código (G12).
