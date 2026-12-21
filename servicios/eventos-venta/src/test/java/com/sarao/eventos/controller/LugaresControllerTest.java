package com.sarao.eventos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.sarao.eventos.SesionDelGateway;
import com.sarao.eventos.config.SecurityConfig;
import com.sarao.eventos.dto.LugarRequest;
import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.exception.LugarDuplicadoException;
import com.sarao.eventos.exception.LugarEnUsoException;
import com.sarao.eventos.service.FormatoImagen;
import com.sarao.eventos.service.GestionLugaresService;
import com.sarao.eventos.service.ImagenEvento;
import com.sarao.eventos.service.LugarConEventos;
import com.sarao.eventos.service.LugarConSusEventos;

// CU-16 Gestionar lugares y CU-10 RF-35, con los permisos de /api/eventos/**
@WebMvcTest(LugaresController.class)
@ActiveProfiles("test")
@Import(SecurityConfig.class)
class LugaresControllerTest {

	private static final String LUGARES = "/api/eventos/lugares";

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private GestionLugaresService gestionLugares;

	@Test
	void elAdministradorYElOrganizadorVenLosLugares() {
		given(gestionLugares.listar()).willReturn(List.of(new LugarConEventos(teatro(), 2)));

		MvcTestResult resultado = mvc.get().uri(LUGARES).with(SesionDelGateway.administrador()).exchange();

		assertThat(resultado).hasStatusOk();
		assertThat(resultado).bodyJson().extractingPath("$[0].idLugar").isEqualTo(3);
		assertThat(resultado).bodyJson().extractingPath("$[0].nombre").isEqualTo("Teatro Municipal");
		assertThat(resultado).bodyJson().extractingPath("$[0].direccion").isEqualTo("Calle Sucre 10");
		assertThat(resultado).bodyJson().extractingPath("$[0].capacidad").isEqualTo(800);
		assertThat(resultado).bodyJson().extractingPath("$[0].tieneImagen").isEqualTo(false);
		assertThat(resultado).bodyJson().extractingPath("$[0].cantidadEventos").isEqualTo(2);
		assertThat(mvc.get().uri(LUGARES).with(SesionDelGateway.sesion(3L, "ORGANIZADOR")).exchange()).hasStatusOk();
	}

	@Test
	void sinSesionOConOtroRolNoSeVenNiSeTocan() {
		assertThat(mvc.get().uri(LUGARES).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.get().uri(LUGARES).with(SesionDelGateway.cliente()).exchange())
				.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(mvc.post().uri(LUGARES).with(SesionDelGateway.sesion(5L, "CONTADOR"))
				.contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"X\"}").exchange())
				.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(mvc.delete().uri(LUGARES + "/3").with(SesionDelGateway.cliente()).exchange())
				.hasStatus(HttpStatus.FORBIDDEN);
		then(gestionLugares).shouldHaveNoInteractions();
	}

	// RF-2
	@Test
	void laFichaTraeLosEventosDelLugar() {
		given(gestionLugares.obtener(3L)).willReturn(new LugarConSusEventos(teatro(), List.of()));

		MvcTestResult resultado = mvc.get().uri(LUGARES + "/3").with(SesionDelGateway.administrador()).exchange();

		assertThat(resultado).hasStatusOk();
		assertThat(resultado).bodyJson().extractingPath("$.nombre").isEqualTo("Teatro Municipal");
		assertThat(resultado).bodyJson().extractingPath("$.eventos").asArray().isEmpty();
	}

	// RF-3
	@Test
	void creaUnLugar() {
		given(gestionLugares.crear(new LugarRequest("Teatro Municipal", "Calle Sucre 10", 800))).willReturn(teatro());

		MvcTestResult resultado = enviar(mvc.post().uri(LUGARES),
				"{\"nombre\":\"Teatro Municipal\",\"direccion\":\"Calle Sucre 10\",\"capacidad\":800}");

		assertThat(resultado).hasStatus(HttpStatus.CREATED);
		assertThat(resultado).bodyJson().extractingPath("$.idLugar").isEqualTo(3);
		assertThat(resultado).bodyJson().extractingPath("$.cantidadEventos").isEqualTo(0);
	}

	// RF-3: nombre obligatorio, hasta 200 caracteres; capacidad mayor que 0
	@Test
	void rechazaDatosInvalidos() {
		assertThat(enviar(mvc.post().uri(LUGARES), "{\"nombre\":\"  \"}")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(enviar(mvc.post().uri(LUGARES), "{\"nombre\":\"" + "a".repeat(201) + "\"}"))
				.hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(enviar(mvc.post().uri(LUGARES), "{\"nombre\":\"Teatro\",\"capacidad\":0}"))
				.hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(enviar(mvc.post().uri(LUGARES), "{\"nombre\":\"Teatro\",\"direccion\":\"" + "a".repeat(201) + "\"}"))
				.hasStatus(HttpStatus.BAD_REQUEST);
		then(gestionLugares).shouldHaveNoInteractions();
	}

	// RF-4 y RF-5
	@Test
	void editaUnLugarYAvisaSiElNombreYaExiste() {
		given(gestionLugares.editar(eq(3L), any())).willReturn(teatro());
		given(gestionLugares.cantidadEventos(3L)).willReturn(4L);

		MvcTestResult resultado = enviar(mvc.put().uri(LUGARES + "/3"), "{\"nombre\":\"Teatro Municipal\"}");

		assertThat(resultado).hasStatusOk();
		assertThat(resultado).bodyJson().extractingPath("$.cantidadEventos").isEqualTo(4);

		given(gestionLugares.editar(eq(4L), any())).willThrow(new LugarDuplicadoException());
		MvcTestResult duplicado = enviar(mvc.put().uri(LUGARES + "/4"), "{\"nombre\":\"Teatro Municipal\"}");
		assertThat(duplicado).hasStatus(HttpStatus.CONFLICT);
		assertThat(duplicado).bodyJson().extractingPath("$.codigo").isEqualTo("LUGAR_DUPLICADO");
	}

	// RF-6 y RF-7
	@Test
	void borraUnLugarSinEventosYAvisaSiLoUsanEventos() {
		assertThat(mvc.delete().uri(LUGARES + "/3").with(SesionDelGateway.administrador()).exchange())
				.hasStatus(HttpStatus.NO_CONTENT);
		then(gestionLugares).should().borrar(3L);

		willThrow(new LugarEnUsoException(2)).given(gestionLugares).borrar(4L);
		MvcTestResult enUso = mvc.delete().uri(LUGARES + "/4").with(SesionDelGateway.administrador()).exchange();
		assertThat(enUso).hasStatus(HttpStatus.CONFLICT);
		assertThat(enUso).bodyJson().extractingPath("$.codigo").isEqualTo("LUGAR_EN_USO");
		assertThat(enUso).bodyJson().extractingPath("$.cantidadEventos").isEqualTo(2);
	}

	// RF-8
	@Test
	void subeYSirveLaImagen() {
		byte[] png = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A };
		given(gestionLugares.cambiarImagen(3L, png)).willReturn(teatro());
		given(gestionLugares.leerImagen(3L)).willReturn(new ImagenEvento(png, FormatoImagen.PNG));

		MvcTestResult subida = mvc.post().uri(LUGARES + "/3/imagen")
				.multipart().file(new MockMultipartFile("imagen", "foto.png", "image/png", png))
				.with(SesionDelGateway.sesion(3L, "ORGANIZADOR")).exchange();
		MvcTestResult lectura = mvc.get().uri(LUGARES + "/3/imagen").with(SesionDelGateway.administrador()).exchange();

		assertThat(subida).hasStatusOk();
		assertThat(lectura).hasStatusOk().hasContentType(MediaType.IMAGE_PNG);
		assertThat(lectura.getResponse().getContentAsByteArray()).isEqualTo(png);
	}

	private MvcTestResult enviar(MockMvcTester.MockMvcRequestBuilder pedido, String cuerpo) {
		return pedido.with(SesionDelGateway.administrador()).contentType(MediaType.APPLICATION_JSON).content(cuerpo)
				.exchange();
	}

	private static Lugar teatro() {
		Lugar teatro = Lugar.nuevo("Teatro Municipal", "Calle Sucre 10", 800);
		ReflectionTestUtils.setField(teatro, "idLugar", 3L);
		return teatro;
	}
}
