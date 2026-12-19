# HU-27: `usuario` se separa en `cliente`, `personal` y `rol`

Spec: `docs/decisiones.md` → «`usuario` se separa en `cliente`, `personal` y `rol` (19/12/2026)» y
«Roles del personal (25/11/2026)»; criterios nuevos CU-01 RF-18, CU-02 RF-24, CU-04 RF-18 y CU-09
RF-29 a RF-35. Variante «Cambio a un CU ya cerrado» de `docs/flujo-sdd.md`. Solo el servicio
Seguridad: Eventos y Venta, Pagos, Notificaciones, el gateway y el frontend no cambian, porque la
API, el JWT y las rutas `/interno` devuelven lo mismo.

## Tareas

1. **Entidades** (`entity/`).
   - `Usuario`: pierde `rol` y `fecha_nacimiento` (y el índice `idx_usuario_rol_estado`). Suma
     `@OneToOne(mappedBy = "usuario", cascade = ALL)` hacia `Cliente` y `Personal`. `getRol()` y
     `getFechaNacimiento()` se calculan de ellos, así los DTO no cambian. `esDelPersonal()`.
     Fábricas: `registrarCliente(...)` (igual que antes, crea el `Cliente`),
     `crearAdministrador(..., RolPersonal administrador, fecha)` y
     `crearPersonal(..., RolPersonal rol, Usuario usuarioAlta, fecha)`. `asignarRol(RolPersonal)`
     solo para el personal.
   - `Cliente` (tabla `cliente`): `id_usuario` con `@OneToOne` + `@MapsId`, `fecha_nacimiento`
     NOT NULL.
   - `Personal` (tabla `personal`, índice `idx_personal_rol` sobre `id_rol`): `id_usuario` con
     `@MapsId`, `id_rol` (`@ManyToOne` a `RolPersonal`), `fecha_alta`, `id_usuario_alta`
     (`@ManyToOne` a `Usuario`, nulo solo para el Administrador inicial).
   - `RolPersonal` (tabla `rol`): `id_rol`, `codigo` (único, texto y no `@Enumerated`, para que
     MySQL no lo cree como `enum(...)`), `nombre`. `RolPersonal.de(Rol)` y `comoRol()`.
   - `Rol` (enum) se conserva para la lógica y la autorización, con el nombre visible de cada
     código. CLIENTE no es una fila de `rol`.
   - Pruebas (`UsuarioRepositoryTest`): `unClienteGuardaSuFechaEnClienteYNoTieneFilaEnPersonal`
     (CU-01 RF-18), `unEmpleadoGuardaRolFechaYQuienLoDioDeAltaYNoTieneFilaEnCliente` (CU-09
     RF-29), `cambiarElRolActualizaPersonalSinCambiarElIdUsuario` (RF-30),
     `elCodigoDelRolEsUnico` (RF-31), `elAdministradorInicialNoTieneQuienLoDioDeAlta` (RF-32),
     `aUnClienteNoSeLeAsignaUnRolDelPersonal` (RF-25), `laTablaUsuarioYaNoTieneRolNiFechaDeNacimiento`,
     `laTablaPersonalTieneUnIndicePorRol` (RF-34).

2. **Repositorios** (`repository/`).
   - `RolPersonalRepository`: `findByCodigo(String)` y `obtener(Rol)`, que falla si falta la fila.
   - `UsuarioRepository`: `buscar(...)` y `findConBloqueoByRolAndEstadoOrderByIdUsuario(...)`
     quedan como métodos `default` con la misma firma, sobre consultas nuevas por código
     (`buscarPorCodigo`, `bloquearPorRolYEstado`). `existsByRol` pasa a `existePersonalConRol`.
     `cuentasPorId(ids)` reemplaza a `findAllById` en `/interno/usuarios/lote`. Las listas traen
     `cliente`, `personal` y `rol` con `join fetch`: el lado inverso de un `@OneToOne` se carga
     siempre, y sin el `join fetch` sería una consulta más por fila.
   - Pruebas: las de búsqueda y bloqueo existentes, más
     `cuentasPorIdYClientesParaReporteNoMezclanAlPersonal` y
     `buscarYLasConsultasEnLoteNoHacenUnaConsultaPorFila` (cuenta las sentencias con las
     estadísticas de Hibernate).

3. **Servicios.**
   - `CatalogoDeRoles` (`ApplicationRunner`, `@Order(1)`): inserta las filas de `rol` que falten.
     `AdministradorInicial` pasa a `@Order(2)` y crea `usuario` + `personal` ADMINISTRADOR con
     `id_usuario_alta` nulo.
   - `GestionUsuariosService.darDeAlta(Long idAdministrador, AltaPersonalRequest)`: el
     Administrador de la sesión queda como `id_usuario_alta`. `cambiarRol` actualiza
     `personal.id_rol`.
   - `UsuariosController.darDeAlta` toma el `@AuthenticationPrincipal`. La API no cambia.
   - Pruebas: `AdministradorInicialTest`, `GestionUsuariosServiceTest` (RF-29, RF-30) y la clase
     nueva `ClientePersonalRolIntegracionTest`: `elRegistroCreaUsuarioYClienteSinFilaEnPersonal`
     (CU-01 RF-18), `elAltaCreaUsuarioYPersonalConQuienYCuandoLoDioDeAltaSinFilaEnCliente`
     (RF-29), `cambiarElRolActualizaPersonalYConservaElIdUsuario` (RF-30),
     `laTablaRolTieneLasCuatroFilasFijasYVolverACargarlaNoDuplica` (RF-31),
     `elAdministradorInicialEsPersonalAdministradorSinQuienLoDioDeAlta` (RF-32),
     `unAltaQueFallaAlGuardarElPersonalNoDejaUnaCuentaSinRol` y
     `ningunaCuentaEsClienteYPersonalNiNinguno` (RF-33),
     `laApiYLasRutasInternasDevuelvenLosMismosCampos` (RF-35, CU-02 RF-24, CU-04 RF-18).

4. **Scripts.** `scripts/demostracion/cargar.py` insertaba clientes con SQL en `usuario.rol` y
   `fecha_nacimiento`: ahora inserta `usuario` + `cliente` en una transacción, y filtra por las
   tablas nuevas. `scripts/instalar-servidor.sh` contaba administradores por `usuario.rol`: ahora
   por `personal` y `rol`. `cuentas-de-prueba.sh`, `datos-de-demostracion.sh`,
   `prueba-completa.sh` y `mysql/crear-bases.sh` no cambian (usan la API o solo el correo).

## Lo delicado

**Una cuenta es cliente o personal, nunca las dos ni ninguna.** Las fábricas de `Usuario` crean
siempre una sola de las dos, y la cascada las guarda en la misma transacción que la fila de
`usuario`. El registro y el alta siguen sin `@Transactional` propio (el hash BCrypt no retiene una
conexión): la transacción es la de `saveAndFlush`.

```java
public static Usuario crearPersonal(String nombre, String apellido, String correo, String contrasenaHash,
		String telefono, RolPersonal rol, Usuario usuarioAlta, LocalDateTime fechaRegistro) {
	Usuario usuario = new Usuario();
	// ... datos comunes ...
	usuario.estado = EstadoCuenta.ACTIVA;
	usuario.personal = Personal.de(usuario, rol, usuarioAlta, fechaRegistro);
	return usuario;
}

@OneToOne(mappedBy = "usuario", cascade = CascadeType.ALL)
private Personal personal;
```

**Bloqueo de los administradores activos (CU-09 RF-15, RF-19).** Se bloquean las filas de
`usuario` de los administradores (y las de `personal`, si MySQL bloquea las dos tablas del join),
en orden de id. El rol se busca en una subconsulta, que MySQL no bloquea: así la fila
ADMINISTRADOR de la tabla `rol` no queda tomada y un alta de personal no la espera. Sin
`join fetch`: `cliente` y `personal` se cargan después, en consultas aparte, y con
`READ_COMMITTED` ven lo que dejó la operación que se esperó; el filtro `esAdministradorActivo` del
servicio vuelve a mirar cada fila con esos datos.

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("""
		select u from Usuario u join u.personal p
		where p.rol.idRol = (select r.idRol from RolPersonal r where r.codigo = :codigo)
		  and u.estado = :estado
		order by u.idUsuario
		""")
List<Usuario> bloquearPorRolYEstado(@Param("codigo") String codigo, @Param("estado") EstadoCuenta estado);
```

El índice `idx_usuario_rol_estado` se reemplaza por `idx_personal_rol` sobre `personal(id_rol)`,
con el mismo motivo: sin él, el bloqueo recorre y bloquea toda la tabla.

**Contratos.** `IdentidadResponse`, `UsuarioResponse`, `UsuarioResumenResponse`,
`CuentaInternaResponse`, `ContactoResponse` y `FechaNacimientoResponse` no cambian: leen
`getRol()` y `getFechaNacimiento()`, que devuelven lo mismo que las columnas de antes. El JWT
lleva `sub`, `iat`, `exp` y `hc`, sin rol: tampoco cambia.

## Decisiones

- **Se conserva el enum `Rol`:** la autorización, los DTO y los `@RequestParam` lo siguen usando,
  y sus códigos son los de `rol.codigo`. La entidad de la tabla `rol` se llama `RolPersonal` para
  no chocar con el enum.
- **CU-04 no cambia de comportamiento:** la fecha de nacimiento sigue sin modificarse
  (`decisiones.md` → «Datos personales (CU-04)»); solo se lee de `cliente`.
- **Base existente:** se crea `seguridad_db` de cero, como dice la decisión (sin migraciones).

## Revisiones

`/code-review` y `/security-review` antes del PR, según `docs/flujo-sdd.md` (CU de Seguridad).

## Resultado

- **Suite de `seguridad`:** 267 pruebas en verde (eran 250), contadas en
  `target/surefire-reports`: 0 fallas, 0 errores, 0 omitidas. Son 17 nuevas.
- **Pruebas que cambiaron, con su motivo:**
  - `UsuarioRepositoryTest.rolYEstadoSeGuardanYLaFechaDeNacimientoSeConserva` pasa a
    `rolYEstadoSeGuardan`: un cliente ya no pasa al personal (CU-09 RF-25), así que la fecha
    conservada no tiene caso. Ahora cambia el rol de un empleado y verifica el mismo id.
  - `laTablaUsuarioTieneUnIndicePorRolYEstado` pasa a `laTablaPersonalTieneUnIndicePorRol`: el
    rol se mudó a `personal.id_rol`.
  - `GestionUsuariosServiceTest.unClienteNoSeDaDeAlta` ya no prepara el cifrado: el rol CLIENTE se
    rechaza antes de cifrar.
  - El resto solo se adaptó a las fábricas nuevas (`RolPersonal` y quién da de alta) y a
    `darDeAlta(idAdministrador, ...)`, sin cambiar lo que verifican.
- **Contratos:** `laApiYLasRutasInternasDevuelvenLosMismosCampos` fija los campos de
  `/api/cuenta/datos-personales`, `/interno/sesiones`, `/interno/usuarios/{id}/fecha-nacimiento`,
  `/contacto`, `/lote` y `/clientes`. Las pruebas de contrato que ya existían siguen sin cambios.
- **Sin probar todavía:** MySQL en Docker con la base creada de cero, `prueba-completa.sh` y los
  datos de demostración; `/code-review` y `/security-review` antes del PR.
