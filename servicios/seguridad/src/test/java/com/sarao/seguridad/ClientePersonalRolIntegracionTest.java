package com.sarao.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.jayway.jsonpath.JsonPath;

import com.sarao.seguridad.entity.Rol;
import com.sarao.seguridad.entity.RolPersonal;
import com.sarao.seguridad.entity.Usuario;
import com.sarao.seguridad.repository.UsuarioRepository;
import com.sarao.seguridad.service.AdministradorInicial;
import com.sarao.seguridad.service.CatalogoDeRoles;

// HU-27: usuario se separa en cliente, personal y rol, sin cambiar la API, el JWT ni las rutas /interno
// (decisiones.md → usuario se separa en cliente, personal y rol)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClientePersonalRolIntegracionTest {

	private static final String CLAVE = "clave-de-pruebas";
	private static final String ADMIN = "admin@eventos.test";
	private static final String CLIENTA = "hu27.clienta@mail.com";
	private static final String EMPLEADA = "hu27.empleada@mail.com";
	private static final String FALLIDA = "hu27.fallida@mail.com";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private CatalogoDeRoles catalogoDeRoles;

	@Autowired
	private AdministradorInicial administradorInicial;

	@Autowired
	private JdbcTemplate jdbc;

	private Long idAdmin;

	@BeforeEach
	void prepararRolesYAdministrador() {
		// La H2 es compartida y otro contexto pudo recrearla: los dos arranques son idempotentes
		catalogoDeRoles.run(new DefaultApplicationArguments());
		administradorInicial.run(new DefaultApplicationArguments());
		idAdmin = usuarioRepository.findByCorreo(ADMIN).orElseThrow().getIdUsuario();
	}

	@AfterEach
	void limpiar() {
		Stream.of(CLIENTA, EMPLEADA, FALLIDA)
				.forEach(correo -> usuarioRepository.findByCorreo(correo).ifPresent(usuarioRepository::delete));
	}

	private Long registrarClienta() {
		assertThat(mvc.post().uri("/api/auth/registro").contentType(MediaType.APPLICATION_JSON).content("""
				{"nombre":"Clara","apellido":"Vaca","correo":"%s","contrasena":"Secreta12","fechaNacimiento":"1999-03-04"}
				""".formatted(CLIENTA)).exchange()).hasStatus(HttpStatus.CREATED);
		return usuarioRepository.findByCorreo(CLIENTA).orElseThrow().getIdUsuario();
	}

	private String token(String correo, String contrasena) throws Exception {
		MvcTestResult sesion = mvc.post().uri("/api/auth/inicio-sesion").contentType(MediaType.APPLICATION_JSON)
				.content("{\"correo\":\"%s\",\"contrasena\":\"%s\"}".formatted(correo, contrasena)).exchange();
		assertThat(sesion).hasStatus(HttpStatus.OK);
		return JsonPath.read(sesion.getResponse().getContentAsString(), "$.token");
	}

	private Long darDeAltaEmpleada(String rol) throws Exception {
		MvcTestResult alta = mvc.post().uri("/api/usuarios").with(SesionDelGateway.sesion(mvc, token(ADMIN, "Clave-admin-1")))
				.contentType(MediaType.APPLICATION_JSON).content("""
						{"nombre":"Elena","apellido":"Paz","correo":"%s","contrasena":"Inicial123","rol":"%s"}
						""".formatted(EMPLEADA, rol)).exchange();
		assertThat(alta).hasStatus(HttpStatus.CREATED);
		return ((Number) JsonPath.read(alta.getResponse().getContentAsString(), "$.idUsuario")).longValue();
	}

	private int filas(String tabla, Long idUsuario) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabla + " WHERE id_usuario = ?", Integer.class, idUsuario);
	}

	private static Map<String, Object> json(MvcTestResult resultado, String ruta) throws Exception {
		return JsonPath.read(resultado.getResponse().getContentAsString(), ruta);
	}

	// CU-01 RF-18
	@Test
	void elRegistroCreaUsuarioYClienteSinFilaEnPersonal() {
		Long id = registrarClienta();

		assertThat(filas("cliente", id)).isEqualTo(1);
		assertThat(filas("personal", id)).isZero();
		assertThat(jdbc.queryForObject("SELECT fecha_nacimiento FROM cliente WHERE id_usuario = ?", String.class, id))
				.isEqualTo("1999-03-04");
	}

	// CU-09 RF-29
	@Test
	void elAltaCreaUsuarioYPersonalConQuienYCuandoLoDioDeAltaSinFilaEnCliente() throws Exception {
		Long id = darDeAltaEmpleada("CONTADOR");

		Map<String, Object> fila = jdbc.queryForMap("""
				SELECT r.codigo, p.id_usuario_alta, p.fecha_alta FROM personal p JOIN rol r ON r.id_rol = p.id_rol
				WHERE p.id_usuario = ?""", id);
		assertThat(fila.get("codigo")).isEqualTo("CONTADOR");
		assertThat(((Number) fila.get("id_usuario_alta")).longValue()).isEqualTo(idAdmin);
		assertThat(fila.get("fecha_alta")).isNotNull();
		assertThat(filas("cliente", id)).isZero();
	}

	// CU-09 RF-30
	@Test
	void cambiarElRolActualizaPersonalYConservaElIdUsuario() throws Exception {
		Long id = darDeAltaEmpleada("PERSONAL");

		MvcTestResult cambio = mvc.put().uri("/api/usuarios/{id}/rol", id)
				.with(SesionDelGateway.sesion(mvc, token(ADMIN, "Clave-admin-1"))).contentType(MediaType.APPLICATION_JSON)
				.content("{\"rol\":\"ORGANIZADOR\"}").exchange();

		assertThat(cambio).hasStatus(HttpStatus.OK);
		assertThat(cambio).bodyJson().extractingPath("$.idUsuario").asNumber().isEqualTo(id.intValue());
		assertThat(usuarioRepository.findByCorreo(EMPLEADA).orElseThrow().getIdUsuario()).isEqualTo(id);
		assertThat(jdbc.queryForObject(
				"SELECT r.codigo FROM personal p JOIN rol r ON r.id_rol = p.id_rol WHERE p.id_usuario = ?", String.class, id))
				.isEqualTo("ORGANIZADOR");
	}

	// CU-09 RF-31
	@Test
	void laTablaRolTieneLasCuatroFilasFijasYVolverACargarlaNoDuplica() {
		catalogoDeRoles.run(new DefaultApplicationArguments());

		assertThat(jdbc.queryForList("SELECT codigo, nombre FROM rol ORDER BY codigo")).containsExactly(
				Map.of("codigo", "ADMINISTRADOR", "nombre", "Administrador"),
				Map.of("codigo", "CONTADOR", "nombre", "Contador"),
				Map.of("codigo", "ORGANIZADOR", "nombre", "Organizador de eventos"),
				Map.of("codigo", "PERSONAL", "nombre", "Control de acceso"));
	}

	// CU-09 RF-32
	@Test
	void elAdministradorInicialEsPersonalAdministradorSinQuienLoDioDeAlta() {
		Map<String, Object> fila = jdbc.queryForMap("""
				SELECT r.codigo, p.id_usuario_alta FROM personal p JOIN rol r ON r.id_rol = p.id_rol
				WHERE p.id_usuario = ?""", idAdmin);

		assertThat(fila.get("codigo")).isEqualTo("ADMINISTRADOR");
		assertThat(fila.get("id_usuario_alta")).isNull();
		assertThat(filas("cliente", idAdmin)).isZero();
	}

	// CU-09 RF-33: usuario y personal van en la misma transacción. Si personal falla, tampoco queda el usuario
	@Test
	void unAltaQueFallaAlGuardarElPersonalNoDejaUnaCuentaSinRol() {
		RolPersonal inexistente = RolPersonal.de(Rol.CONTADOR);
		ReflectionTestUtils.setField(inexistente, "idRol", 999_999L);
		Usuario cuenta = Usuario.crearPersonal("Fallida", "Paz", FALLIDA, "$2a$10$hash", null, inexistente, null,
				LocalDateTime.now());

		assertThatThrownBy(() -> usuarioRepository.saveAndFlush(cuenta)).isInstanceOf(DataIntegrityViolationException.class);

		assertThat(usuarioRepository.existsByCorreo(FALLIDA)).isFalse();
	}

	// CU-01 RF-18 y CU-09 RF-33: ninguna cuenta es las dos cosas ni ninguna
	@Test
	void ningunaCuentaEsClienteYPersonalNiNinguno() throws Exception {
		registrarClienta();
		darDeAltaEmpleada("ORGANIZADOR");

		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM usuario u
				WHERE (SELECT COUNT(*) FROM cliente c WHERE c.id_usuario = u.id_usuario)
					+ (SELECT COUNT(*) FROM personal p WHERE p.id_usuario = u.id_usuario) <> 1""", Integer.class)).isZero();
	}

	// CU-09 RF-35, CU-02 RF-24 y CU-04 RF-18. Contrato: la API pública, /interno/sesiones (y por eso el gateway y el JWT)
	// y las rutas que llaman Eventos y Venta y Notificaciones devuelven los mismos campos que antes de HU-27
	@Test
	void laApiYLasRutasInternasDevuelvenLosMismosCampos() throws Exception {
		Long idClienta = registrarClienta();
		Long idEmpleada = darDeAltaEmpleada("CONTADOR");
		String tokenClienta = token(CLIENTA, "Secreta12");

		MvcTestResult datos = mvc.get().uri("/api/cuenta/datos-personales").with(SesionDelGateway.sesion(mvc, tokenClienta))
				.exchange();
		assertThat(json(datos, "$")).containsOnlyKeys("idUsuario", "nombre", "apellido", "correo", "telefono",
				"fechaNacimiento", "rol", "estado", "fechaRegistro");
		assertThat(json(datos, "$")).containsEntry("rol", "CLIENTE").containsEntry("fechaNacimiento", "1999-03-04");

		MvcTestResult sesionClienta = mvc.post().uri("/interno/sesiones").header("X-Clave-Servicio", CLAVE)
				.contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"%s\"}".formatted(tokenClienta)).exchange();
		assertThat(json(sesionClienta, "$")).containsOnlyKeys("idUsuario", "rol").containsEntry("rol", "CLIENTE");
		MvcTestResult sesionEmpleada = mvc.post().uri("/interno/sesiones").header("X-Clave-Servicio", CLAVE)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"%s\"}".formatted(token(EMPLEADA, "Inicial123"))).exchange();
		assertThat(json(sesionEmpleada, "$")).containsOnlyKeys("idUsuario", "rol").containsEntry("rol", "CONTADOR");
		MvcTestResult datosEmpleada = mvc.get().uri("/api/cuenta/datos-personales")
				.with(SesionDelGateway.sesion(mvc, token(EMPLEADA, "Inicial123"))).exchange();
		assertThat(datosEmpleada).bodyJson().extractingPath("$.rol").isEqualTo("CONTADOR");
		assertThat(datosEmpleada).bodyJson().extractingPath("$.fechaNacimiento").isNull();

		MvcTestResult fecha = mvc.get().uri("/interno/usuarios/{id}/fecha-nacimiento", idClienta)
				.header("X-Clave-Servicio", CLAVE).exchange();
		assertThat(json(fecha, "$")).containsOnlyKeys("fechaNacimiento").containsEntry("fechaNacimiento", "1999-03-04");
		// El personal no tiene fecha de nacimiento: igual que antes, no hay nada que responder
		assertThat(mvc.get().uri("/interno/usuarios/{id}/fecha-nacimiento", idEmpleada).header("X-Clave-Servicio", CLAVE)
				.exchange()).hasStatus(HttpStatus.NOT_FOUND);

		MvcTestResult contacto = mvc.get().uri("/interno/usuarios/{id}/contacto", idEmpleada)
				.header("X-Clave-Servicio", CLAVE).exchange();
		assertThat(json(contacto, "$")).containsOnlyKeys("correo", "nombre");

		MvcTestResult lote = mvc.post().uri("/interno/usuarios/lote").header("X-Clave-Servicio", CLAVE)
				.contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[%d,%d]}".formatted(idClienta, idEmpleada))
				.exchange();
		assertThat(lote).bodyJson().extractingPath("$.length()").isEqualTo(2);
		assertThat(json(lote, "$[0]")).containsOnlyKeys("idUsuario", "nombre", "apellido", "correo", "telefono",
				"fechaRegistro", "estado");

		MvcTestResult clientes = mvc.get().uri("/interno/usuarios/clientes").header("X-Clave-Servicio", CLAVE).exchange();
		assertThat(clientes).bodyJson().extractingPath("$[*].correo").asArray().contains(CLIENTA)
				.doesNotContain(EMPLEADA, ADMIN);
	}
}
