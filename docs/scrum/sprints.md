# Sprints

Defensa final: 02/12/2026. Entrega de las observaciones de la defensa: 21/12/2026. Cada sprint anota su resultado al cerrar, porque de
acá sale la documentación final.

**Cambio de fecha (12/11/2026):** la entrega pasó del 09/12 al 02/12, el día de la defensa final. Como
los sprints 1 a 4 terminaron antes de lo previsto (HU-22, la última, el 12/11), el sprint 5 se adelanta y
empieza el 13/11.

**Replanificación (13/11/2026):** el plan reparte el rango del 30/10 al 25/11 entre los sprints 1 a 4,
con los días según el esfuerzo y el riesgo de cada uno, y deja la última semana para el sprint 5. Las fechas de la tabla son
las del plan; lo que se trabajó cada día es lo real, tomado de git, y está en el resultado de cada sprint.
La estimación del Product Backlog es en puntos de historia (128 en total).

| Sprint | Fechas | Objetivo |
|---|---|---|
| 1 | 30/10 a 05/11 | Repositorio, Docker, CI, gateway y Seguridad, con la complejidad de la contraseña |
| 2 | 06/11 a 11/11 | Eventos y Venta: catálogo, gestión de eventos, reservas y entradas |
| 3 | 12/11 a 18/11 | Notificaciones y Pagos con Libélula; compra de punta a punta |
| 4 | 19/11 a 25/11 | Acceso, reportes, devoluciones, despliegue en el VPS nuevo y pruebas |
| 5 | 26/11 a 02/12 | Documentación de perfil con Scrum, correcciones y defensa final |
| 6 | 19/12 a 21/12 | Observaciones de la defensa: normalizar `evento` y `usuario` |

---

## Sprint 1 (30/10 a 05/11)

**Objetivo:** un usuario se registra, inicia sesión y gestiona su cuenta a través
del gateway, con el sistema levantado en Docker y el CI en verde.

**Backlog:** HU-01 a HU-09.

**Nota:** CU-03 envía un correo y Notificaciones llega en el sprint 3. Hasta
entonces, Seguridad usa el simulador de correo.

**Resultado:** HU-01 a HU-09 hechas el 30/10/2026. El sitio funciona en Docker: registro, inicio
de sesión, recuperación, datos personales y gestión de usuarios, por nginx y el gateway. Seguridad
con 232 pruebas, gateway con 8 y frontend con 900.

**Pendientes para las próximas historias** (de las revisiones del sprint):

- **HU-18 (resuelto):** al vencer la reserva, la pantalla deja de consultar el pago y no muestra un
  pago tardío.
- **HU-19 (resuelto):** el lector de QR reintenta sin pausa tras un error del servidor.
- **HU-22:** en el VPS, `EVENTOS_SITIO_URL` con el dominio real y `EVENTOS_CORREO_PROVEEDOR=smtp`:
  sin ellos, los enlaces apuntan a localhost o el simulador queda activo sin avisar.
- **HU-22 (resuelto):** `EVENTOS_PAGO_PROVEEDOR` es obligatorio en Docker: sin él, el compose no
  arranca. En el VPS va `libelula`.
- **Con Libélula:** la tarea de cada minuto consulta al proveedor por cada cobro abandonado durante
  24 horas: medir su costo en el VPS.
- **HU-22 (resuelto):** límite de frecuencia en nginx para `/api/visitas` y `/api/pagos/aviso`.
- **HU-22 (resuelto):** healthchecks en compose (#19) y la IP real detrás de Caddy
  (`docker-compose.nube.yml`). En el servidor va siempre con Caddy: sin él, un cliente por IPv6
  llega con IP interna y puede inventar su IP.
- **Sin historia (resuelto, #18 y #21):** un 401 en una pestaña borra la sesión de las demás, y
  cerrar sesión no se propaga entre pestañas. Viene del sistema base.

---

## Sprint 2 (06/11 a 11/11)

**Objetivo:** el catálogo es público, el Administrador gestiona sus eventos y el Cliente reserva y
consulta sus entradas, en un servicio propio de Eventos y Venta.

**Backlog:** HU-10 a HU-16.

**Resultado:** HU-10 a HU-16 hechas el 31/10/2026, antes de la fecha prevista. Eventos y Venta en
Docker: gestión de eventos, catálogo, contador de visitas, reservas con el último cupo probado con
concurrencia contra MySQL, y consulta de entradas. Eventos y Venta con 325 pruebas, Seguridad con
233, gateway con 13 y frontend con 905.

**Límite conocido:** la compra llega hasta la reserva. El aviso de la pantalla de reserva sigue
hasta HU-18, y las pantallas de entradas se probaron sin entradas reales, porque las emite el pago.

---

## Sprint 3 (12/11 a 18/11)

**Objetivo:** el Cliente paga su reserva con QR y recibe sus entradas por correo, con los correos
desde un servicio propio de Notificaciones y el pago desde un servicio propio de Pagos.

**Backlog:** HU-17 y HU-18.

**Resultado:** HU-17 y HU-18 hechas, antes de la fecha prevista.

- **HU-17**, el 31/10/2026: Notificaciones manda los tres correos desde el servidor de correo propio
  en Docker, sin que una falla de correo afecte la compra.
- **HU-18**, el 02/11/2026: pago, verificación, pago tardío, entradas y correos con el simulador, y
  la conciliación cada minuto (#13). El adaptador de Libélula (#14) lee el QR con zxing y recibe el
  aviso de pago. Se probó con un pago real de Bs 0,01: compra confirmada y correos recibidos.

Pagos con 63 pruebas, Eventos y Venta con 341, Seguridad con 238, Notificaciones con 21, gateway con 15 y
frontend con 906 (CI del cierre del sprint, #14).

---

## Sprint 4 (19/11 a 25/11)

**Objetivo:** el Personal autorizado valida entradas en la puerta, el Administrador saca reportes y
registra devoluciones, y el sistema queda publicado en el VPS nuevo.

**Backlog:** HU-19 a HU-22.

**Avance:**

- **HU-19, HU-20 y HU-21 hechas el 02/11/2026**, antes de la fecha prevista, probadas por el usuario
  en el navegador:
  - validación de entradas con la cámara (#15);
  - cinco reportes filtrables, exportables a PDF y Excel, y enviados por correo al dominio propio
    (#16);
  - devoluciones de compras y entradas de eventos cancelados (#17). CU-13 pasó de Pagos a Eventos y
    Venta.
- **Mejoras fuera de las historias:**
  - el 06/11/2026: la sesión se comparte entre pestañas (#18), un cliente interno común con
    healthchecks en compose (#19) y la prueba de punta a punta en Docker
    `scripts/prueba-completa.sh` (#20), que pasa 34 de 34;
  - el 10/11/2026: iniciar sesión con la sesión abierta lleva al destino, y cerrar sesión borra la
    sesión guardada (#21).
- **HU-22 hecha el 12/11/2026.** El 10/11/2026 quedó lista la preparación (#22): proveedor de pago
  obligatorio, límites en nginx, HTTPS con Caddy y el despliegue de un comando. El 12/11/2026 se
  desplegó en un VPS Ubuntu 26.10 de 2 CPU y 3,4 GB, y el usuario lo probó por HTTPS:
  - una compra real de Bs 0,01 con Libélula, confirmada sola, con los correos de detalle y de
    entradas en el buzón del cliente;
  - la validación de la entrada con la cámara del celular;
  - el reporte de ventas en PDF y Excel, enviado a dos buzones del dominio propio.

  El primer arranque falló: con MySQL 8.0.46, el `set -eu` de `mysql/crear-bases.sh` cortaba el
  script de la imagen. Se corrigió en `main` con un subshell.

Eventos y Venta con 380 pruebas, Seguridad con 239, Pagos con 64, Notificaciones con 23, gateway con
17 y frontend con 921 (CI del cierre del sprint, 12/11).

---

## Sprint 5 (26/11 a 02/12)

**Objetivo:** la documentación del proyecto queda completa: perfil, Sprint 0, los cuatro sprints de
desarrollo y los artefactos de todo el proyecto, a partir del código, de git y de este registro.

**Backlog:** HU-23. Después de la predefensa del 25/11 se suman HU-24 y HU-25.

**Resultado:** HU-23 hecha el 14/11/2026, antes de la fecha prevista. El documento se trabajó el 12/11
(perfil, Sprint 0 y Sprint 1), el 13/11 (revisión, estimación en puntos y Sprints 2 y 3) y el 14/11
(Sprint 4, artefactos, conclusiones, recomendaciones, bibliografía y anexos), y se revisó sprint por
sprint contra el código, git y el CI. Queda la defensa final del 02/12.

**Predefensa (25/11/2026):** las observaciones fueron que los roles no se entendían con solo leerlos,
que el Cliente no se veía como un rol del personal, que faltaban roles (un Contador solo para los
reportes) y que el sistema tenía que presentarse con datos, como si una empresa ya lo usara. Se
decidió con el usuario (`docs/decisiones.md` → «Roles del personal»):

- **HU-24:** cinco roles fijos. Administrador (todo), Organizador de eventos (CU-10 a 12), Contador
  (CU-14), Control de acceso (CU-15, antes «Personal autorizado») y Cliente, que deja de mostrarse
  como rol del personal. El Administrador da de alta al personal con una contraseña inicial, y el
  cambio de rol es solo entre roles del personal. La pantalla de usuarios separa Personal y Clientes
  y explica qué hace cada rol; el panel muestra el rol de cada persona y solo sus accesos.
- **HU-25:** `scripts/datos-de-demostracion.sh` carga personal, unos 60 clientes, 12 eventos con
  afiches propios, cientos de compras repartidas en semanas, accesos de los eventos realizados, un
  evento cancelado con devoluciones, uno postergado, reportes del Contador y el contador de visitas.
  `scripts/cuentas-de-prueba.sh` deja una cuenta de prueba por rol, con su buzón.

---

## Sprint 6 (19/12 a 21/12)

**Objetivo:** atender la observación de la defensa final del 02/12: de las tablas `evento` y `usuario`
se pueden sacar otras tablas.

**Backlog:** HU-26 y HU-27, 5 puntos cada una (10 en el sprint, 151 en el proyecto), decididas con el usuario el 19/12/2026 (`docs/decisiones.md` → «`evento` se
separa en `lugar`, `categoria_evento` y `postergacion`» y «`usuario` se separa en `cliente`, `personal`
y `rol`»). La segunda reemplaza la decisión de la tabla única `usuario`.

**Resultado:** las dos historias hechas el 19/12/2026, en paralelo, una por servicio:

- **HU-26, Eventos y Venta (#26):** `lugar` (nombre único, dirección y capacidad informativa),
  `categoria_evento` (seis categorías fijas) y `postergacion` (una fila por postergación, con quién y
  cuándo). `evento` cambia el lugar en texto por `id_lugar`, suma `id_categoria` y pierde
  `fecha_original`, que la API sigue mandando, calculada desde la primera postergación. El
  formulario del evento elige el lugar con autocompletado o crea uno nuevo, el catálogo filtra por
  categoría y la ficha muestra el historial de postergaciones.
- **HU-27, Seguridad (#25):** `usuario` queda con lo común y el inicio de sesión; `cliente` y
  `personal` comparten su `id_usuario` en 1 a 1; `rol` guarda los cuatro roles del personal. El alta
  de personal registra quién la hizo, y el cambio de rol actualiza `personal.id_rol` sin tocar el id.
  La API pública, el JWT y las rutas `/interno` no cambiaron.
- **Prueba de punta a punta** con las dos historias juntas, en Docker con MySQL real: 39 comprobaciones
  bien. Las tres de buzones no se pudieron correr porque la sesión no tenía el servidor de correo, así
  que los correos quedan para el VPS. La postergación doble y la reutilización de un lugar escrito
  distinto se probaron a mano contra MySQL.
- En el CI, Seguridad falló una vez por el orden de las pruebas: un contexto de `@DataJpaTest`
  recreaba la base H2 compartida y borraba los roles cargados. Se resolvió con una base H2 por
  contexto, como ya hacía Eventos y Venta.

Eventos y Venta con 414 pruebas, Seguridad con 267 y frontend con 938 (CI de los PR, 19/12).

**Documento final:** actualizado el 19/12 con el Sprint 6 (RF-61 a RF-65, diagrama de clases, secuencias
de CU-10 y CU-12, capturas, burndown y burnup) y con el diseño de datos de las 16 tablas, armado desde el
esquema real de MySQL. El 20/12 se revisaron los modelos de datos contra el `mysqldump` (faltaban
`entrada.id_reserva` y tres columnas de `pago`) y se rehicieron los tres en el mismo formato: 194 páginas.

**HU-28, módulo Lugares (21/12, 5 puntos, 15 en el sprint y 156 en el proyecto):** con `lugar` aparte, un
lugar mal escrito no se podía corregir ni borrar. Se agregó CU-16 (lista con buscador y cantidad de
eventos, ficha con imagen y eventos del lugar, alta, edición, y borrado solo sin eventos) y el detalle
público del evento muestra la dirección, la capacidad y la imagen del lugar (CU-05 RF-25). `lugar` suma la
columna `imagen`, que Hibernate agrega sin recrear la base. Eventos y Venta con 429 pruebas y frontend con
970; probado además contra MySQL real (alta, duplicado, renombre visto desde el evento, borrado bloqueado
y permitido, imagen pública y 403 para un cliente). El mismo día se levantó en local sin recrear la base
(Hibernate agregó `lugar.imagen`) y el documento final sumó HU-28 en el Sprint 6: CU-16, RF-66 a RF-70,
diagrama de clases y de secuencia, tres capturas, 156 puntos y los modelos de datos con `lugar.imagen`
(203 páginas).

**Correos (19/12):** la prueba de punta a punta, con el servidor de correo local, pasó sus 42 comprobaciones,
con las tres de buzones (recuperación, detalle de compra y entradas, y reporte). En el Sarao local, con los
datos de demostración sobre la base nueva, llegaron la recuperación y un reporte con PDF y Excel.
