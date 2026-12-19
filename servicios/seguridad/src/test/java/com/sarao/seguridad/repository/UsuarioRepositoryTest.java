package com.sarao.seguridad.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import com.sarao.seguridad.entity.EstadoCuenta;
import com.sarao.seguridad.entity.Rol;
import com.sarao.seguridad.entity.RolPersonal;
import com.sarao.seguridad.entity.Usuario;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UsuarioRepositoryTest {

	private static final LocalDate NACIMIENTO = LocalDate.of(2000, 5, 20);
	private static final LocalDateTime FECHA_REGISTRO = LocalDateTime.of(2026, 9, 12, 11, 0);

	@Autowired
	private TestEntityManager em;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private RolPersonalRepository rolPersonalRepository;

	// En la aplicación las carga CatalogoDeRoles al arrancar; acá, dentro de la transacción del test
	private RolPersonal rol(Rol rol) {
		return rolPersonalRepository.findByCodigo(rol.name()).orElseGet(() -> em.persist(RolPersonal.de(rol)));
	}

	private Usuario administrador(String correo) {
		return Usuario.crearAdministrador("Administrador", "Inicial", correo, "$2a$10$hash", rol(Rol.ADMINISTRADOR),
				FECHA_REGISTRO);
	}

	private Usuario personal(String nombre, String apellido, String correo, Rol rol, LocalDateTime fechaRegistro) {
		return Usuario.crearPersonal(nombre, apellido, correo, "$2a$10$hash", null, rol(rol), null, fechaRegistro);
	}

	private static Usuario cliente(String correo) {
		return Usuario.registrarCliente("Ana", "Rojas", correo, "$2a$10$hash", null, NACIMIENTO, FECHA_REGISTRO);
	}

	@Test
	void guardaYLeeTodasLasColumnas() {
		Long id = em.persistAndGetId(cliente("ana@mail.com"), Long.class);
		em.flush();
		em.clear();

		Usuario leido = usuarioRepository.findById(id).orElseThrow();

		assertThat(leido.getNombre()).isEqualTo("Ana");
		assertThat(leido.getApellido()).isEqualTo("Rojas");
		assertThat(leido.getCorreo()).isEqualTo("ana@mail.com");
		assertThat(leido.getContrasena()).isEqualTo("$2a$10$hash");
		assertThat(leido.getTelefono()).isNull();
		assertThat(leido.getRol()).isEqualTo(Rol.CLIENTE);
		assertThat(leido.getEstado()).isEqualTo(EstadoCuenta.ACTIVA);
		assertThat(leido.getFechaNacimiento()).isEqualTo(NACIMIENTO);
		assertThat(leido.getFechaRegistro()).isEqualTo(FECHA_REGISTRO);
	}

	@Test
	void existsByCorreoDistingueCorreosRegistrados() {
		em.persist(cliente("ana@mail.com"));
		em.flush();
		em.clear();

		assertThat(usuarioRepository.existsByCorreo("ana@mail.com")).isTrue();
		assertThat(usuarioRepository.existsByCorreo("otra@mail.com")).isFalse();
	}

	@Test
	void correoRepetidoSeReconoceComoDuplicado() {
		em.persistAndFlush(cliente("ana@mail.com"));

		assertThatThrownBy(() -> usuarioRepository.saveAndFlush(cliente("ana@mail.com")))
				.isInstanceOfSatisfying(DataIntegrityViolationException.class,
						ex -> assertThat(UsuarioRepository.esCorreoDuplicado(ex)).isTrue());
	}

	@Test
	void datoDemasiadoLargoNoSeConfundeConCorreoDuplicado() {
		Usuario nombreLargo = Usuario.registrarCliente("a".repeat(81), "Rojas", "ana@mail.com", "$2a$10$hash", null,
				NACIMIENTO, FECHA_REGISTRO);

		assertThatThrownBy(() -> usuarioRepository.saveAndFlush(nombreLargo))
				.isInstanceOfSatisfying(DataIntegrityViolationException.class,
						ex -> assertThat(UsuarioRepository.esCorreoDuplicado(ex)).isFalse());
	}

	@Test
	void findByCorreoDevuelveLaCuentaRegistrada() {
		em.persist(cliente("ana@mail.com"));
		em.flush();
		em.clear();

		assertThat(usuarioRepository.findByCorreo("ana@mail.com"))
				.hasValueSatisfying(usuario -> assertThat(usuario.getNombre()).isEqualTo("Ana"));
		assertThat(usuarioRepository.findByCorreo("otra@mail.com")).isEmpty();
	}

	@Test
	void guardarDatosNoReescribeUnaContrasenaCambiadaMientrasTanto() {
		Long id = em.persistAndGetId(cliente("ana@mail.com"), Long.class);
		em.flush();
		em.clear();
		Usuario leida = em.find(Usuario.class, id);
		em.getEntityManager().createNativeQuery("update usuario set contrasena = 'hash-nuevo' where id_usuario = :id")
				.setParameter("id", id).executeUpdate();

		leida.actualizarDatos("Anita", "Rojas", null);
		em.flush();
		em.clear();

		assertThat(em.find(Usuario.class, id).getContrasena()).isEqualTo("hash-nuevo");
	}

	@Test
	void existsByRolIndicaSiHayAlgunAdministrador() {
		// La H2 es compartida: un @SpringBootTest que arrancó antes pudo crear el administrador inicial. El borrado se
		// deshace al terminar el test
		vaciarUsuarios();
		em.persist(cliente("ana@mail.com"));
		em.flush();
		em.clear();
		assertThat(usuarioRepository.existsByRol(Rol.ADMINISTRADOR)).isFalse();

		em.persist(administrador("admin@eventos.com"));
		em.flush();
		em.clear();
		assertThat(usuarioRepository.existsByRol(Rol.ADMINISTRADOR)).isTrue();
	}

	@Test
	void administradorSeGuardaActivoConCorreoNormalizadoYSinFechaDeNacimiento() {
		Long id = em.persistAndGetId(administrador(" Admin@Eventos.com "), Long.class);
		em.flush();
		em.clear();

		Usuario leido = usuarioRepository.findById(id).orElseThrow();

		assertThat(leido.getRol()).isEqualTo(Rol.ADMINISTRADOR);
		assertThat(leido.getEstado()).isEqualTo(EstadoCuenta.ACTIVA);
		assertThat(leido.getCorreo()).isEqualTo("admin@eventos.com");
		assertThat(leido.getNombre()).isEqualTo("Administrador");
		assertThat(leido.getApellido()).isEqualTo("Inicial");
		assertThat(leido.getTelefono()).isNull();
		assertThat(leido.getFechaNacimiento()).isNull();
		assertThat(leido.getFechaRegistro()).isEqualTo(FECHA_REGISTRO);
	}

	@Test
	void cambiarContrasenaReemplazaElHashGuardado() {
		Long id = em.persistAndGetId(cliente("ana@mail.com"), Long.class);
		em.flush();
		em.clear();

		usuarioRepository.findById(id).orElseThrow().cambiarContrasena("$2a$10$hashNuevo");
		em.flush();
		em.clear();

		assertThat(usuarioRepository.findById(id).orElseThrow().getContrasena()).isEqualTo("$2a$10$hashNuevo");
	}

	private static final Pageable TODOS = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "fechaRegistro", "idUsuario"));

	private static Usuario cliente(String nombre, String apellido, String correo, LocalDateTime fechaRegistro) {
		return Usuario.registrarCliente(nombre, apellido, correo, "$2a$10$hash", null, NACIMIENTO, fechaRegistro);
	}

	// La H2 es compartida con los @SpringBootTest: se vacía dentro de la transacción del test, que se deshace al terminar

	private void vaciarUsuarios() {
		em.getEntityManager().createQuery("delete from RecuperacionContrasena").executeUpdate();
		em.getEntityManager().createQuery("delete from Cliente").executeUpdate();
		em.getEntityManager().createQuery("delete from Personal").executeUpdate();
		em.getEntityManager().createQuery("delete from Usuario").executeUpdate();
	}

	private void registrarUsuariosDeBusqueda() {
		em.persist(Usuario.crearAdministrador("Administrador", "Inicial", "admin@eventos.com", "$2a$10$hash",
				rol(Rol.ADMINISTRADOR), LocalDateTime.of(2026, 9, 9, 10, 0)));
		em.persist(cliente("Ana", "Rojas", "ana@mail.com", LocalDateTime.of(2026, 9, 10, 10, 0)));
		em.persist(personal("Beto", "Anaya", "beto@mail.com", Rol.PERSONAL, LocalDateTime.of(2026, 9, 11, 10, 0)));
		Usuario carla = cliente("Carla", "Paz", "carla@mail.com", LocalDateTime.of(2026, 9, 12, 10, 0));
		carla.desactivar();
		em.persist(carla);
		em.persist(cliente("Dani", "Suarez", "dan_i@mail.com", LocalDateTime.of(2026, 9, 13, 10, 0)));
		em.flush();
		em.clear();
	}

	private static List<String> correos(Page<Usuario> pagina) {
		return pagina.getContent().stream().map(Usuario::getCorreo).toList();
	}

	// HU-27: el rol cambia en personal.id_rol; ya no hay cliente que pase al personal (CU-09 RF-25), así que la
	// fecha de nacimiento conservada de este test dejó de tener sentido
	@Test
	void rolYEstadoSeGuardan() {
		Long id = em.persistAndGetId(personal("Beto", "Anaya", "beto@mail.com", Rol.PERSONAL, FECHA_REGISTRO), Long.class);
		em.flush();
		em.clear();

		Usuario beto = usuarioRepository.findById(id).orElseThrow();
		beto.asignarRol(rol(Rol.CONTADOR));
		beto.desactivar();
		em.flush();
		em.clear();

		Usuario leida = usuarioRepository.findById(id).orElseThrow();
		assertThat(leida.getIdUsuario()).isEqualTo(id);
		assertThat(leida.getRol()).isEqualTo(Rol.CONTADOR);
		assertThat(leida.getEstado()).isEqualTo(EstadoCuenta.DESACTIVADA);
		assertThat(leida.estaActiva()).isFalse();

		leida.activar();
		em.flush();
		em.clear();
		assertThat(usuarioRepository.findById(id).orElseThrow().estaActiva()).isTrue();
	}

	@Test
	void administradoresActivosConBloqueoExcluyeLosDesactivadosYLosOtrosRolesYVienenOrdenadosPorId() {
		vaciarUsuarios();
		Long primero = em.persistAndGetId(administrador("uno@eventos.com"), Long.class);
		Long segundo = em.persistAndGetId(administrador("dos@eventos.com"), Long.class);
		Usuario desactivado = administrador("tres@eventos.com");
		desactivado.desactivar();
		em.persist(desactivado);
		em.persist(cliente("ana@mail.com"));
		em.flush();
		em.clear();

		assertThat(usuarioRepository.findConBloqueoByRolAndEstadoOrderByIdUsuario(Rol.ADMINISTRADOR, EstadoCuenta.ACTIVA))
				.extracting(Usuario::getIdUsuario).containsExactly(primero, segundo);
	}

	@Test
	void buscarSinFiltrosDevuelveTodosDelRegistroMasRecienteAlMasAntiguoPorPaginas() {
		vaciarUsuarios();
		registrarUsuariosDeBusqueda();
		Sort orden = Sort.by(Sort.Direction.DESC, "fechaRegistro", "idUsuario");

		Page<Usuario> primera = usuarioRepository.buscar(null, null, null, null, PageRequest.of(0, 2, orden));
		Page<Usuario> tercera = usuarioRepository.buscar(null, null, null, null, PageRequest.of(2, 2, orden));

		assertThat(correos(primera)).containsExactly("dan_i@mail.com", "carla@mail.com");
		assertThat(correos(tercera)).containsExactly("admin@eventos.com");
		assertThat(primera.getTotalElements()).isEqualTo(5);
		assertThat(primera.getTotalPages()).isEqualTo(3);
		assertThat(correos(usuarioRepository.buscar(null, null, null, null, PageRequest.of(7, 2, orden)))).isEmpty();
	}

	@Test
	void buscarCombinaRolEstadoYTextoEnCorreoNombreYApellido() {
		vaciarUsuarios();
		registrarUsuariosDeBusqueda();

		assertThat(correos(usuarioRepository.buscar(Rol.CLIENTE, null, null, null, TODOS)))
				.containsExactly("dan_i@mail.com", "carla@mail.com", "ana@mail.com");
		assertThat(correos(usuarioRepository.buscar(Rol.CLIENTE, null, EstadoCuenta.ACTIVA, null, TODOS)))
				.containsExactly("dan_i@mail.com", "ana@mail.com");
		// "Ana" por nombre y correo, "Anaya" por apellido: la columna se compara en minúsculas
		assertThat(correos(usuarioRepository.buscar(null, null, null, "%ana%", TODOS)))
				.containsExactly("beto@mail.com", "ana@mail.com");
		assertThat(correos(usuarioRepository.buscar(Rol.PERSONAL, null, null, "%ana%", TODOS))).containsExactly("beto@mail.com");
		assertThat(correos(usuarioRepository.buscar(null, null, EstadoCuenta.DESACTIVADA, "%ana%", TODOS))).isEmpty();
	}

	// CU-09 RF-27
	@Test
	void buscarSeparaAlPersonalDeLosClientes() {
		vaciarUsuarios();
		registrarUsuariosDeBusqueda();

		assertThat(correos(usuarioRepository.buscar(null, true, null, null, TODOS)))
				.containsExactly("beto@mail.com", "admin@eventos.com");
		assertThat(correos(usuarioRepository.buscar(null, false, null, null, TODOS)))
				.containsExactly("dan_i@mail.com", "carla@mail.com", "ana@mail.com");
	}

	// CU-09 RF-34. HU-27: reemplaza al índice idx_usuario_rol_estado, porque el rol pasó de usuario a personal.id_rol
	@Test
	void laTablaPersonalTieneUnIndicePorRol() {
		// El bloqueo de administradores activos busca por rol: sin índice, MySQL bloquea en cada operación de CU-09
		// todas las filas de personal que recorre, y un alta de personal o un cambio de rol quedan esperando
		java.util.List<?> columnas = em.getEntityManager().createNativeQuery("""
				select column_name from information_schema.index_columns
				where upper(table_name) = 'PERSONAL' and upper(index_name) = 'IDX_PERSONAL_ROL'
				order by ordinal_position
				""").getResultList();

		assertThat(columnas).extracting(columna -> String.valueOf(columna).toLowerCase(java.util.Locale.ROOT))
				.containsExactly("id_rol");
	}

	@Test
	void comodinesEscapadosDelTextoSeBuscanLiteralmente() {
		vaciarUsuarios();
		registrarUsuariosDeBusqueda();

		// Sin el escape, "n_" también encontraría "ana" y "anaya"
		assertThat(correos(usuarioRepository.buscar(null, null, null, "%n!_%", TODOS))).containsExactly("dan_i@mail.com");
		assertThat(correos(usuarioRepository.buscar(null, null, null, "%!%%", TODOS))).isEmpty();
	}

	// --- HU-27: usuario se separa en cliente, personal y rol ---

	private Number contar(String sql, Object id) {
		return (Number) em.getEntityManager().createNativeQuery(sql).setParameter("id", id).getSingleResult();
	}

	// CU-01 RF-18
	@Test
	void unClienteGuardaSuFechaEnClienteYNoTieneFilaEnPersonal() {
		Long id = em.persistAndGetId(cliente("ana@mail.com"), Long.class);
		em.flush();
		em.clear();

		assertThat(contar("select count(*) from cliente where id_usuario = :id", id).intValue()).isEqualTo(1);
		assertThat(contar("select count(*) from personal where id_usuario = :id", id).intValue()).isZero();
		assertThat(em.getEntityManager()
				.createNativeQuery("select fecha_nacimiento from cliente where id_usuario = :id").setParameter("id", id)
				.getSingleResult().toString()).isEqualTo("2000-05-20");
	}

	// CU-09 RF-29
	@Test
	void unEmpleadoGuardaRolFechaYQuienLoDioDeAltaYNoTieneFilaEnCliente() {
		Long idAdmin = em.persistAndGetId(administrador("admin@eventos.com"), Long.class);
		Usuario alta = Usuario.crearPersonal("Mariela", "Suárez", "mariela@mail.com", "$2a$10$hash", null,
				rol(Rol.CONTADOR), em.find(Usuario.class, idAdmin), FECHA_REGISTRO);
		Long id = em.persistAndGetId(alta, Long.class);
		em.flush();
		em.clear();

		Object[] fila = (Object[]) em.getEntityManager().createNativeQuery("""
				select r.codigo, p.id_usuario_alta, p.fecha_alta from personal p join rol r on r.id_rol = p.id_rol
				where p.id_usuario = :id""").setParameter("id", id).getSingleResult();
		assertThat(fila[0]).isEqualTo("CONTADOR");
		assertThat(((Number) fila[1]).longValue()).isEqualTo(idAdmin);
		assertThat(fila[2]).isNotNull();
		assertThat(contar("select count(*) from cliente where id_usuario = :id", id).intValue()).isZero();
		Usuario leida = usuarioRepository.findById(id).orElseThrow();
		assertThat(leida.getPersonal().getUsuarioAlta().getIdUsuario()).isEqualTo(idAdmin);
		assertThat(leida.getPersonal().getFechaAlta()).isEqualTo(FECHA_REGISTRO);
	}

	// CU-09 RF-32
	@Test
	void elAdministradorInicialNoTieneQuienLoDioDeAlta() {
		Long id = em.persistAndGetId(administrador("admin@eventos.com"), Long.class);
		em.flush();
		em.clear();

		assertThat(contar("select count(*) from personal where id_usuario = :id and id_usuario_alta is null", id)
				.intValue()).isEqualTo(1);
	}

	// CU-09 RF-30
	@Test
	void cambiarElRolActualizaPersonalSinCambiarElIdUsuario() {
		Long id = em.persistAndGetId(personal("Beto", "Anaya", "beto@mail.com", Rol.PERSONAL, FECHA_REGISTRO), Long.class);
		em.flush();
		em.clear();

		usuarioRepository.findById(id).orElseThrow().asignarRol(rol(Rol.ORGANIZADOR));
		em.flush();
		em.clear();

		assertThat(em.getEntityManager().createNativeQuery(
				"select r.codigo from personal p join rol r on r.id_rol = p.id_rol where p.id_usuario = :id")
				.setParameter("id", id).getSingleResult()).isEqualTo("ORGANIZADOR");
		assertThat(contar("select count(*) from usuario where id_usuario = :id", id).intValue()).isEqualTo(1);
	}

	// CU-09 RF-25: el cliente no tiene rol del personal que cambiar
	@Test
	void aUnClienteNoSeLeAsignaUnRolDelPersonal() {
		Usuario ana = cliente("ana@mail.com");

		assertThatThrownBy(() -> ana.asignarRol(rol(Rol.PERSONAL))).isInstanceOf(IllegalStateException.class);
		assertThat(ana.getRol()).isEqualTo(Rol.CLIENTE);
	}

	// HU-27: la tabla usuario pierde rol y fecha_nacimiento
	@Test
	void laTablaUsuarioYaNoTieneRolNiFechaDeNacimiento() {
		@SuppressWarnings("unchecked")
		List<Object> columnas = em.getEntityManager().createNativeQuery("""
				select lower(column_name) from information_schema.columns where upper(table_name) = 'USUARIO'
				""").getResultList();

		assertThat(columnas).containsExactlyInAnyOrder("id_usuario", "nombre", "apellido", "correo", "contrasena",
				"telefono", "estado", "fecha_registro");
	}

	// CU-09 RF-31
	@Test
	void elCodigoDelRolEsUnico() {
		rol(Rol.CONTADOR);
		em.flush();

		assertThatThrownBy(() -> {
			em.persist(RolPersonal.de(Rol.CONTADOR));
			em.flush();
		}).isInstanceOf(org.hibernate.exception.ConstraintViolationException.class);
	}

	@Test
	void cuentasPorIdYClientesParaReporteNoMezclanAlPersonal() {
		vaciarUsuarios();
		registrarUsuariosDeBusqueda();
		List<Long> ids = usuarioRepository.findAll().stream().map(Usuario::getIdUsuario).toList();
		em.clear();

		assertThat(usuarioRepository.cuentasPorId(ids)).hasSize(5);
		assertThat(usuarioRepository.clientesParaReporte(null, null)).extracting(Usuario::getCorreo)
				.containsExactly("ana@mail.com", "carla@mail.com", "dan_i@mail.com");
	}

	// Una consulta para la página y otra para el total: cliente, personal y rol vienen en la misma, sin N+1
	@Test
	void buscarYLasConsultasEnLoteNoHacenUnaConsultaPorFila() {
		vaciarUsuarios();
		registrarUsuariosDeBusqueda();
		List<Long> ids = usuarioRepository.findAll().stream().map(Usuario::getIdUsuario).toList();
		em.clear();
		org.hibernate.stat.Statistics estadisticas = em.getEntityManager().getEntityManagerFactory()
				.unwrap(org.hibernate.SessionFactory.class).getStatistics();
		estadisticas.setStatisticsEnabled(true);
		try {
			estadisticas.clear();
			List<Rol> roles = usuarioRepository.buscar(null, null, null, null, TODOS).getContent().stream()
					.map(Usuario::getRol).toList();
			assertThat(roles).hasSize(5);
			assertThat(estadisticas.getPrepareStatementCount()).isLessThanOrEqualTo(2);

			em.clear();
			estadisticas.clear();
			usuarioRepository.cuentasPorId(ids).forEach(Usuario::getRol);
			usuarioRepository.clientesParaReporte(null, null).forEach(Usuario::getFechaNacimiento);
			assertThat(estadisticas.getPrepareStatementCount()).isEqualTo(2);
		} finally {
			estadisticas.setStatisticsEnabled(false);
		}
	}
}
