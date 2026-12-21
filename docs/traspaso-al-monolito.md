# Traspaso al sistema en capas: observaciones de la defensa (HU-26 y HU-27)

Este archivo es para la sesión que trabaje en la versión sin microservicios. Ahí hay que hacer
los mismos cambios a la base de datos que se hicieron acá entre el 19/12 y el 21/12/2026. No
depende de nada más de este repositorio: tiene todo lo que hace falta.

**Origen.** En la defensa del 02/12/2026, el jurado observó que «de la tabla evento o usuario se
puede sacar otras tres tablas». Se hicieron las dos separaciones.

**Decisiones del usuario:**
- La capacidad del lugar es solo informativa.
- Las categorías son una lista fija.
- Cada historia vale 5 puntos.

**Diferencias con el sistema en capas.** Acá cada servicio tiene su base, así que las
referencias a otra base son un id sin llave foránea; por ejemplo, `postergacion.id_usuario`. En
el sistema en capas todo está en una sola base, así que esas referencias pasan a ser llaves
foráneas reales (`@ManyToOne Usuario`). Tampoco aplican las rutas `/interno` ni la clave de
servicio.

---

## HU-27: `usuario` se separa en `cliente`, `personal` y `rol`

**Esquema:**

| Tabla | Columnas |
|---|---|
| `usuario` | Queda igual, pero **pierde** `rol` y `fecha_nacimiento`. |
| `cliente` | `id_usuario` (PK y FK a `usuario`, 1 a 1) y `fecha_nacimiento` (not null). |
| `personal` | `id_usuario` (PK y FK a `usuario`, 1 a 1), `id_rol` (FK a `rol`, not null), `fecha_alta` (not null) e `id_usuario_alta` (FK a `usuario`; es nulo solo para el Administrador inicial). Lleva el índice `idx_personal_rol(id_rol)`. |
| `rol` | `id_rol` (autoincremental), `codigo` (varchar(20), único) y `nombre` (varchar(60)). |

Cada usuario está **exactamente en una** de las tablas `cliente` y `personal`, nunca en las dos
ni en ninguna.

**Modelado JPA (sin `@Inheritance`):**
- `Cliente` y `Personal` usan `@Id Long idUsuario` y `@MapsId @OneToOne(fetch = LAZY, optional = false)
  @JoinColumn(name = "id_usuario") Usuario usuario`.
- La clase de la tabla `rol` se llama `RolPersonal`. Su `codigo` es un **String, no `@Enumerated`**:
  Hibernate lo crearía como un `enum(...)` de MySQL, y `ddl-auto=update` no lo amplía después.
- **El enum Java `Rol` se conserva** como código para la lógica y la autorización.
  `RolPersonal.comoRol()` hace `Rol.valueOf(codigo)`.
- `Usuario` sigue respondiendo `getRol()` y `getFechaNacimiento()`, pero los calcula a partir de
  `cliente` o de `personal`. Así no cambian el JWT, la autorización ni las respuestas de la API.
- Cambiar el rol (CU-09) es actualizar `personal.id_rol`. El `id_usuario` no cambia nunca.

**Carga inicial.** Al arrancar, un `ApplicationRunner` con `@Order(1)` carga los cuatro roles del
personal **antes** que el Administrador inicial. Es idempotente: solo inserta las filas que
faltan.

| Código | Nombre |
|---|---|
| ADMINISTRADOR | Administrador |
| ORGANIZADOR | Organizador de eventos |
| CONTADOR | Contador |
| PERSONAL | Control de acceso |

El Administrador inicial queda en `personal`, con `id_usuario_alta` en NULL.

**Lugares del código que hay que tocar:**
- El registro (CU-01) crea un `usuario` más su `cliente`.
- El alta del personal (CU-09) crea un `usuario` más su `personal`, con el admin que lo dio de alta.
- Las consultas con bloqueo de CU-09 (por ejemplo, «quedan administradores activos») ahora pasan
  por `personal` y `rol`. El índice `idx_personal_rol` evita que bloqueen toda la tabla.
- CU-04 (editar el perfil): la fecha de nacimiento **sigue sin poder editarse**.
- Los scripts de datos de demostración y la carga inicial deben insertar en las tablas nuevas.

**Criterios nuevos (EARS):** CU-01 RF-18, CU-02 RF-24, CU-04 RF-18 y CU-09 RF-29 a RF-35. Son:
- un usuario está en exactamente una de las dos tablas;
- los roles se leen de la tabla `rol`;
- el registro de quién dio de alta y cuándo;
- el cambio de rol sin cambiar el id.

---

## HU-26: `evento` se separa en `lugar`, `categoria_evento` y `postergacion`

**Esquema:**

| Tabla | Columnas |
|---|---|
| `evento` | Pierde el texto del lugar y `fecha_original`. Gana `id_lugar` (FK, not null) e `id_categoria` (FK, not null). |
| `lugar` | `id_lugar`, `nombre` (varchar(200), **único**), `direccion` (varchar(200), opcional) y `capacidad` (int, opcional, mayor que 0 si se indica). |
| `categoria_evento` | `id_categoria` y `nombre` (varchar(50), único). |
| `postergacion` | `id_postergacion`, `id_evento` (FK), `fecha_anterior`, `fecha_nueva`, `fecha_hora` e `id_usuario` (quien postergó; aquí va como FK real a `personal` o a `usuario`, ver «Diagramas de la base de datos»). |

En `Lugar` y `CategoriaEvento` va `@BatchSize(size = 50)`: así los eventos de una página cargan
sus lugares y categorías en una sola consulta.

**Reglas:**
- **Categorías fijas**, cargadas al arrancar con un runner idempotente: Concierto, Teatro, Deporte,
  Conferencia, Feria y Otro. No hay pantalla para administrarlas.
- **El lugar no tiene pantalla propia.** Al registrar o editar un evento se escribe el nombre:
  - Si ya existe uno igual, sin distinguir mayúsculas y sin los espacios de los extremos, se
    reutiliza y **conserva sus datos**: se ignoran la dirección y la capacidad que se hayan
    enviado.
  - Si no existe, se crea en la **misma transacción** que el evento: si el evento no se guarda,
    el lugar tampoco.
- La capacidad es **informativa**: no limita la venta ni la suma de los tipos de entrada.
- **Postergar** inserta una fila en `postergacion`, en la misma transacción que cambia la fecha.
  Con dos postergaciones quedan las dos filas; antes, `fecha_original` perdía la fecha intermedia.
- La API sigue enviando `fechaOriginal`, ahora calculada como la `fecha_anterior` de la primera
  postergación. Así las pantallas existentes no cambian.

**API:**
- `EventoRequest` recibe:
  - `lugar` (nombre);
  - `idCategoria` (obligatorio);
  - `direccionLugar` (opcional, máximo 200);
  - `capacidadLugar` (opcional, mínimo 1).
- Las respuestas agregan `idCategoria`, `categoria` y `postergaciones`. Cada postergación es una
  lista con la fecha anterior, la fecha nueva y la fecha y hora.
- Endpoints nuevos:
  - `GET /api/eventos/lugares`: los lugares ordenados por nombre, para el autocompletado.
  - `GET /api/catalogo/categorias`: público.
  - `GET /api/catalogo?categoria=<id>`: filtro del catálogo.

**Frontend:**
- Formulario del evento:
  - el lugar se escribe en un campo con un `<datalist>` de los lugares existentes, que solo da
    sugerencias;
  - la dirección y la capacidad se piden solo si el lugar es nuevo;
  - la categoría se elige en un `select`.
- Si el lugar ya está registrado, el formulario manda `direccionLugar` y `capacidadLugar` en null.
- Después de guardar, y también ante un 409 de conflicto, se recarga la lista de lugares.
- La lista de eventos tiene una columna «Categoría».
- El catálogo tiene un filtro por categoría que se lee de la URL. Tiene que funcionar aunque la
  lista de categorías llegue después.
- El detalle muestra el historial de postergaciones.

**Criterios nuevos (EARS):** CU-05 RF-21 a RF-24, CU-10 RF-30 a RF-36 y CU-12 RF-34 a RF-36.

### Lo delicado: dos registros simultáneos con el mismo lugar nuevo

Esto se probó con MySQL real. El resultado final fue 60 de 60 registros correctos, con 0
deadlocks (5 rondas de 12 registros simultáneos). Lo que **no** sirve:

- **`REQUIRES_NEW` para crear el lugar:** usa una segunda conexión y puede agotar el pool.
- **`INSERT ... ON DUPLICATE KEY UPDATE`:** sube el bloqueo compartido a exclusivo, y 8 de 12
  registros terminaron en deadlock (409).
- **Una lectura con bloqueo usando `lower(nombre)`:** no usa el índice, recorre la tabla y choca
  con la fila a medio insertar de otro registro, lo que produce un deadlock.

Lo que funciona es `insert ignore` más una lectura con bloqueo **por igualdad**. La intercalación
`utf8mb4_unicode_ci` ya hace que la igualdad no distinga mayúsculas.

```java
// LugarRepository
@Query("select l from Lugar l where lower(l.nombre) = lower(:nombre)")
Optional<Lugar> buscarPorNombre(@Param("nombre") String nombre);

@Lock(LockModeType.PESSIMISTIC_READ)
@Query("select l from Lugar l where l.nombre = :nombre")
Optional<Lugar> buscarPorNombreConBloqueo(@Param("nombre") String nombre);

@Modifying(flushAutomatically = true)
@Query(nativeQuery = true, value = """
        insert ignore into lugar (nombre, direccion, capacidad) values (:nombre, :direccion, :capacidad)
        """)
int insertarSiNoExiste(@Param("nombre") String nombre, @Param("direccion") String direccion,
        @Param("capacidad") Integer capacidad);

// Lugares.resolver, @Transactional y llamado dentro de la transacción del evento
String limpio = nombre.strip();
Optional<Lugar> existente = lugarRepository.buscarPorNombre(limpio);
if (existente.isPresent()) return existente.get();
Lugar nuevo = Lugar.nuevo(limpio, direccion, capacidad); // valida capacidad >= 1 y normaliza la dirección
lugarRepository.insertarSiNoExiste(nuevo.getNombre(), nuevo.getDireccion(), nuevo.getCapacidad());
return lugarRepository.buscarPorNombreConBloqueo(limpio).orElseThrow();
```

`insert ignore` también callaría un valor demasiado largo. Por eso el nombre, la dirección y la
capacidad tienen que llegar ya validados, con `@Size` y `@Min` en el request y con `Lugar.nuevo`.

---

## Pruebas y despliegue

- **Pruebas sobre H2 en el perfil `test`.** Hay que usar una base H2 distinta por cada contexto
  de Spring, por ejemplo `jdbc:h2:mem:<nombre>_${random.uuid};MODE=MySQL;...`. Si no, un
  `@DataJpaTest` vuelve a crear la base compartida, borra los roles cargados y otras pruebas
  fallan con «Falta el rol ADMINISTRADOR en la tabla rol».
- **No hay migraciones** (`ddl-auto=update`): una base existente se **recrea desde cero** y
  después se cargan los datos de demostración.
- **Comprobaciones después de cargar los datos:**
  - cada usuario está en una sola de las tablas `cliente` y `personal`;
  - todos los eventos tienen lugar y categoría;
  - un lugar escrito con otras mayúsculas o con espacios en los extremos reutiliza el que ya
    existe;
  - dos postergaciones dejan dos filas.

---

## Diagramas de la base de datos

El usuario eligió este formato el 19/12/2026 para **todo** diagrama de la base de datos o de las tablas
(modelo lógico, modelo físico o cualquier otro). Ejemplo: `docs/modelo-de-datos.svg` de este repositorio.

- **Cuadros pequeños en una grilla casi cuadrada**, de unas 4 columnas, no todos hacia abajo. Las tablas
  relacionadas van cerca.
- **Cada tabla:** un encabezado con el nombre en negrita, centrado, y debajo una fila por columna. Cada
  fila tiene la marca a la izquierda (`PK`, `FK`, `UQ`, o `PK FK` si la llave primaria también es
  foránea), el nombre de la columna (en negrita si es la PK) y el tipo de MySQL alineado a la derecha, en
  gris, con `?` si admite nulo (`VARCHAR(200) ?`).
- **Un color por base de datos**, en el encabezado, el borde y las marcas: azul `#E3ECFA` / `#4A6FA5`
  (`seguridad_db`), verde `#E4F3E8` / `#3F8A57` (`eventos_db`) y naranja `#FBEEDC` / `#B7791F` (`pagos_db`),
  con una leyenda arriba a la derecha. El texto es `#1F2933`, los tipos `#7B8794` y las líneas `#7B8794`.
  El sistema en capas tiene una sola base, así que allá va todo en azul y sin leyenda. Sin colores por
  módulo.
- **Relaciones:** líneas en ángulo recto, con la multiplicidad en cada punta (`1`, `0..1`, `0..*`).
  Cuando hay dos relaciones entre las mismas tablas, cada línea lleva el nombre de su columna en cursiva,
  por ejemplo `id_usuario` e `id_usuario_alta` entre `usuario` y `personal`.
- **Título** «Modelo de datos — Sarao» y una línea debajo: «PK clave primaria · FK clave foránea · UQ
  único · ? admite nulo».
- **El modelo lógico** es el mismo diagrama sin los tipos, con la línea «PK clave primaria · FK clave
  foránea · UQ único».
- **El modelo conceptual** usa la misma grilla y los mismos colores, con cuadros de solo el nombre de la
  entidad (Usuario, Tipo de entrada, …) y el nombre de cada relación en cursiva sobre la línea («hace»,
  «genera», «valida»), además de la multiplicidad.
- **A dónde va cada línea de un usuario:** a la tabla que corresponde a quien hace la acción, no a
  `usuario`. Las columnas de quien compra (`reserva`, `entrada`, `pago`) van a `cliente`, y las de quien
  trabaja (`evento`, `postergacion`, `acceso`, `reporte`) van a `personal`. Comparten el mismo
  `id_usuario`, así que es correcto, y muestra por qué se separó `usuario`. Solo `personal.id_usuario_alta`
  va a `usuario`. En el sistema en capas conviene que la llave foránea real apunte también a `cliente` o a
  `personal` (`@ManyToOne Cliente` / `Personal`): así la base impide, por ejemplo, una reserva de alguien
  del personal. Si se deja apuntando a `usuario`, el diagrama tiene que mostrar `usuario`, porque se arma
  desde el esquema real.
- **Líneas punteadas:** acá marcan las referencias a otra base (un id sin llave foránea). En el sistema en
  capas no hay ninguna: todas las líneas son continuas y se quita esa parte de la leyenda.
- **Revisar columna por columna contra el `mysqldump`.** El primer diagrama de este repositorio omitía
  `entrada.id_reserva` (y su línea `reserva` 1 – 0..* `entrada`) y tres columnas de `pago`.
- **Sin `visita_pagina`:** el contador de visitas no se relaciona con las demás tablas, y el documento lo
  aclara en el texto.
- Se arma desde el esquema real de la base (`mysqldump --no-data`), no desde las entidades.

Las multiplicidades de las tablas nuevas:

| Relación | Multiplicidad |
|---|---|
| `usuario` – `cliente` | 1 – 0..1 |
| `usuario` – `personal` (`id_usuario`) | 1 – 0..1 |
| `usuario` – `personal` (`id_usuario_alta`, quien lo dio de alta) | 0..1 – 0..* |
| `rol` – `personal` | 1 – 0..* |
| `lugar` – `evento` | 1 – 0..* |
| `categoria_evento` – `evento` | 1 – 0..* |
| `evento` – `postergacion` | 1 – 0..* |
| `personal` – `postergacion` | 1 – 0..* |

En el sistema en capas, todas las relaciones son llaves foráneas reales, así que la marca `FK` es exacta
en todas las columnas que apuntan a otra tabla.

---

## HU-28: módulo Lugares (21/12/2026)

Después de separar `lugar`, se agregó un caso de uso propio, **CU-16 «Gestionar lugares»**, para el
Administrador y el Organizador. Criterios: `docs/criterios-aceptacion/CU-16.md`; decisión:
`docs/decisiones.md` → «Módulo Lugares».

- **`lugar` suma `imagen`** (varchar(50), puede ser nula): el nombre del archivo, con las mismas reglas
  que la imagen del evento (JPG, PNG o WebP por su contenido, hasta 2 MB). Hibernate la agrega sin
  recrear la base.
- **Lista** (`GET /api/eventos/lugares`) ordenada por nombre, con `tieneImagen` y `cantidadEventos`
  (una consulta `group by` para todos). El buscador filtra en la pantalla por nombre o dirección, sin
  distinguir mayúsculas ni tildes.
- **Ficha** (`GET /api/eventos/lugares/{id}`): datos, imagen y eventos del lugar, del más reciente al más
  antiguo.
- **Alta y edición** (`POST` y `PUT`): nombre obligatorio y único sin distinguir mayúsculas (409
  `LUGAR_DUPLICADO`, también si salta el índice único), dirección hasta 200 y capacidad mayor que 0.
  Editar toma la fila con bloqueo. Renombrar cambia el nombre en todos sus eventos.
- **Borrado** (`DELETE`): solo si ningún evento lo usa (409 `LUGAR_EN_USO`, con `cantidadEventos`); la
  llave foránea de `evento` cubre a uno que se guarde a la vez. Borra también la imagen, después de
  confirmar la transacción.
- **Imagen:** `POST`, `DELETE` y `GET /api/eventos/lugares/{id}/imagen`, y pública en
  `/api/catalogo/lugares/{id}/imagen`. La validación y el borrado del archivo sobrante se comparten con
  el evento (`ImagenesSubidas`).
- **Detalle público del evento** (CU-05 RF-25): suma `idLugar`, `direccionLugar`, `capacidadLugar` y
  `lugarTieneImagen`, y la pantalla muestra una sección «Lugar».
- **Frontend:** rutas `/lugares`, `/lugares/nuevo` y `/lugares/:id`, acceso en el panel y páginas
  `LUGARES`, `NUEVO_LUGAR` y `FICHA_DE_LUGAR` en el contador de visitas.
