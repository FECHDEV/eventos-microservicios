# Plan: HU-26, `evento` se separa en `lugar`, `categoria_evento` y `postergacion`

Spec: `docs/decisiones.md` → «`evento` se separa en `lugar`, `categoria_evento` y
`postergacion` (19/12/2026)» y los RF nuevos de CU-05 (RF-21 a RF-24), CU-10 (RF-30 a
RF-36) y CU-12 (RF-34 a RF-36). Variante «Cambio a un CU ya cerrado». Solo Eventos y
Venta y el frontend: Seguridad no se toca.

## Tarea 1: entidades y repositorios

- `entity/Lugar` (`lugar`: `id_lugar`, `nombre` único 200, `direccion` 200 nula,
  `capacidad` nula o > 0). `Lugar.nuevo(nombre, direccion, capacidad)`. `@BatchSize`.
- `entity/CategoriaEvento` (`categoria_evento`: `id_categoria`, `nombre` único 50).
  `CategoriaEvento.de(nombre)`. `@BatchSize`.
- `entity/Postergacion` (`postergacion`: `id_postergacion`, `id_evento` FK LAZY,
  `fecha_anterior`, `fecha_nueva`, `fecha_hora`, `id_usuario` sin FK).
- `Evento`: `@ManyToOne lugar` (`id_lugar` NOT NULL), `@ManyToOne categoria`
  (`id_categoria` NOT NULL), sin `fecha_original`. `postergaciones`: `@OneToMany(mappedBy,
  cascade = PERSIST, fetch = EAGER) @OrderBy("idPostergacion") @BatchSize(50)`.
  `registrar(..., Lugar, CategoriaEvento, ...)`, `actualizar(...)` igual.
  `postergar(LocalDate nueva, Long idUsuario, LocalDateTime ahora)` agrega la fila.
  `getFechaOriginal()` = `fecha_anterior` de la primera postergación o `null`.
- `LugarRepository`: `buscarPorNombre(String)` (`lower(nombre) = lower(:nombre)`),
  la misma con `PESSIMISTIC_READ`, `findAllByOrderByNombreAsc()`.
- `CategoriaEventoRepository`: `findAllByOrderByNombreAsc()`, `existsByNombre`.
- `EventoRepository.buscarEnElCatalogo` suma `:idCategoria` (null no filtra) y busca el
  texto en `e.lugar.nombre`.

Pruebas: `EventoEstadoTest.postergarRegistraCadaPostergacion` (CU-12 RF-34, RF-35),
`LugarRepositoryTest` (CU-10 RF-31: nombre sin mayúsculas; único; RF-32 capacidad > 0
en `Lugar.nuevo`), `EventoRepositoryTest.guardaLugarCategoriaYPostergaciones` (RF-34),
`EventoRepositoryTest.catalogoFiltraPorCategoria` (CU-05 RF-22).

**Decisión: colección EAGER con `@BatchSize`.** Los DTO se arman en el controlador,
fuera de la transacción (`open-in-view=false`). Una colección EAGER por lotes carga las
postergaciones de una página entera en una consulta (CU-05 RF-24) y deja a
`getFechaOriginal()` en la entidad, así los DTO que ya la usaban no cambian. Las
consultas con bloqueo no hacen join: el `FOR UPDATE` no alcanza a `lugar`.

## Tarea 2: categorías al arrancar

- `service/CargaDeCategorias implements ApplicationRunner`: inserta las que falten
  (idempotente).

Pruebas: `CategoriasIntegracionTest.seCarganLasSeisAlArrancarYNoSeDuplican` (CU-05
RF-21), `catalogoDeCategoriasEsPublico` (RF-21).

## Tarea 3: lugar y categoría al registrar o editar (CU-10)

- `EventoRequest` suma `@NotNull Long idCategoria`, `direccionLugar` (≤ 200) y
  `capacidadLugar` (`@Min(1)`), opcionales.
- `service/Lugares` (`@Service`): `Lugar resolver(String nombre, String direccion,
  Integer capacidad)` y `List<Lugar> listar()`.
- `service/CreacionDeLugar` (`@Service`): `crear(Lugar)` en `REQUIRES_NEW`.
- `GestionEventosService.registrar/modificar`: valida horario y categoría primero (400
  `idCategoria`, «no existe»), resuelve el lugar al final.
- `GET /api/eventos/lugares` → `List<LugarResponse(idLugar, nombre, direccion,
  capacidad)>` (`LugaresController`, Administrador y Organizador por `/api/eventos/**`).

**Código delicado: dos registros a la vez con el mismo lugar nuevo (RF-34).**

```java
// Lugares.resolver
String limpio = nombre.strip();
Optional<Lugar> existente = lugarRepository.buscarPorNombre(limpio);
if (existente.isPresent()) return existente.get();
try {
    // Vuelve separado: releerlo en MySQL no serviría, la transacción lee su foto anterior
    return creacionDeLugar.crear(Lugar.nuevo(limpio, direccion, capacidad));
} catch (DataIntegrityViolationException otroLoCreo) {
    // El insert esperó al otro en el índice único y chocó: el lugar ya está confirmado.
    // Lectura con bloqueo compartido: lee lo último confirmado, no la foto de esta transacción
    return lugarRepository.buscarPorNombreConBloqueo(limpio).orElseThrow(() -> otroLoCreo);
}
```

El lugar se crea en su propia transacción: si el insert fallara dentro de la del evento,
la sesión de Hibernate quedaría inservible. En MySQL (REPEATABLE READ) la relectura usa
un bloqueo compartido para ver la fila que el otro confirmó. El precio: si el evento
fallara después, el lugar queda creado, y es un lugar válido para el autocompletado.

Pruebas: `LugaresTest.usaElLugarExistenteSinCambiarlo/creaElLugarNuevo/
usaElLugarQueOtroCreoAlMismoTiempo/unChoqueQueNoEsPorElNombreSePropaga` (RF-31, RF-32,
RF-34), `GestionEventosServiceTest.registrarConUnaCategoriaQueNoExisteEs400/
registrarAsociaLaCategoriaYElLugar/modificarCambiaElLugarYLaCategoria` (RF-30, RF-31), `GestionEventosIntegracionTest.elMismoLugarConOtrasMayusculasEsElMismo` (RF-31, RF-32,
RF-35), `dosRegistrosALaVezConElMismoLugarNuevoCreanUnoSolo` (RF-34, cuatro hilos),
`laCapacidadDelLugarNoLimitaLosTipos` (RF-33), `unaCategoriaInexistenteNoGuardaNada`
(RF-30), `EventosControllerTest.registrarSinDatosIndicaLosCampos` (RF-30),
`unaCapacidadDeLugarNoPositivaEsDatosInvalidos` (RF-32), `LugarRepositoryTest` (RF-31,
RF-32, RF-34, RF-35), `LugaresControllerTest` (RF-35 y permisos).

## Tarea 4: postergar registra quién (CU-12)

- `GestionEstadoEventosService.postergar(Long idEvento, Long idUsuario,
  PostergacionRequest)`; el controlador pasa `@AuthenticationPrincipal Long`.
- `EventoResponse` suma `idCategoria`, `categoria` y `postergaciones:
  List<PostergacionResponse(fechaAnterior, fechaNueva, fechaHora, idUsuario)>`.

Pruebas: `GestionEstadoEventosServiceTest.postergarRegistraQuienYCuando` y
`unaPostergacionRechazadaNoQuedaRegistrada` (RF-34),
`EstadoEventoIntegracionTest.postergaDosVecesYVuelveAActivar` (RF-34 a RF-36),
`EventosControllerTest.laFichaMuestraElHistorialDePostergaciones` (RF-35, RF-36),
`EventoRepositoryTest.guardaLasPostergacionesConElEvento` (RF-34, RF-35).

## Tarea 5: catálogo (CU-05)

- `GET /api/catalogo/categorias` → `List<CategoriaResponse(idCategoria, nombre)>`.
- `GET /api/catalogo?categoria=` filtra. `EventoCatalogoResumenResponse`,
  `EventoCatalogoResponse` y `EventoResumenResponse` suman `idCategoria` y `categoria`.

Pruebas: `CatalogoIntegracionTest.filtraPorCategoria` (RF-21 a RF-23),
`CatalogoControllerTest.listaLasCategoriasSinSesion` (RF-21), `pasaLaCategoriaAlServicio`
y `unaCategoriaQueNoEsUnNumeroSeRechaza` (RF-22), `listaSinSesionConLosDatosDeCadaTarjeta`
(RF-23), `EventoRepositoryTest.elCatalogoFiltraPorCategoria` (RF-22),
`PostergacionesPorLotesTest.unaPaginaNoHaceUnaConsultaPorEvento` (RF-24, cuenta las
sentencias con las estadísticas de Hibernate), `CategoriasIntegracionTest` (RF-21).

## Tarea 6: frontend

- Modelos: `Lugar`, `Categoria`, `Postergacion`; `Evento` y `EventoDelCatalogo` suman
  `idCategoria`, `categoria`, `postergaciones`.
- `EventosService.lugares` y `CatalogoService.categorias` con `httpResource`.
- Formulario del evento: input con `datalist` de lugares, dirección y capacidad solo si
  el lugar es nuevo, `select` de categoría (Signal Forms, campo obligatorio).
- Catálogo: `select` de categoría en los filtros, en la URL (`categoria`).
- Ficha del evento: historial de postergaciones.

Pruebas Vitest: `formulario-de-evento.spec` (categoría obligatoria, lugar nuevo vs.
existente), `datos-evento.page.spec` (envía `idCategoria`), `catalogo.page.spec` (filtro
en la URL), `evento.page.spec` (historial), servicios (URL de lugares y categorías).

## Tarea 7: scripts

- `scripts/demostracion/eventos.json` suma `categoria`; `cargar.py` pide
  `/catalogo/categorias` y manda `idCategoria`. `prueba-completa.sh` igual.

## Resultado

19/12/2026, rama `feature/hu-26-lugar-categoria-postergacion`.

- **Eventos y Venta:** `./mvnw -q -B test` en verde, **414 pruebas** (antes 385), 0
  fallas.
- **Frontend:** `npx ng test --watch=false` en verde, **938 pruebas** en 68 archivos.
  `npx ng build` compila; da tres avisos de presupuesto de estilos
  (`catalogo.page.scss`, `evento-del-catalogo.page.scss`, `reportes.page.scss`) que ya
  daba `main` con los mismos tamaños: no los agrega esta historia.
- **Gateway:** sin cambios (las rutas nuevas caen en `/api/eventos/**` y
  `/api/catalogo/**`), no se corrió su suite.
- **Scripts:** `eventos.json` suma la categoría de cada evento, `cargar.py` y
  `prueba-completa.sh` mandan `idCategoria` leído de `/api/catalogo/categorias`.
  Sintaxis revisada (`bash -n`, `py_compile`); no se corrieron contra un servidor.
- **Pendiente antes del PR:** `/code-review`, `/security-review` (endpoint público de
  categorías), `web-design-guidelines` sobre el formulario y la prueba manual contra
  MySQL con `eventos_db` creada de cero.
