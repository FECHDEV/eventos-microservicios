package com.sarao.eventos.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.sarao.eventos.SesionDelGateway;
import com.sarao.eventos.config.SecurityConfig;
import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.service.Lugares;

// CU-10 RF-35: los lugares para el autocompletado del formulario, con los permisos de /api/eventos/**
@WebMvcTest(LugaresController.class)
@ActiveProfiles("test")
@Import(SecurityConfig.class)
class LugaresControllerTest {

	private static final String LUGARES = "/api/eventos/lugares";

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private Lugares lugares;

	@Test
	void elAdministradorYElOrganizadorVenLosLugares() {
		Lugar teatro = Lugar.nuevo("Teatro Municipal", "Calle Sucre 10", 800);
		ReflectionTestUtils.setField(teatro, "idLugar", 3L);
		given(lugares.listar()).willReturn(List.of(teatro));

		MvcTestResult resultado = mvc.get().uri(LUGARES).with(SesionDelGateway.administrador()).exchange();

		assertThat(resultado).hasStatusOk();
		assertThat(resultado).bodyJson().extractingPath("$[0].idLugar").isEqualTo(3);
		assertThat(resultado).bodyJson().extractingPath("$[0].nombre").isEqualTo("Teatro Municipal");
		assertThat(resultado).bodyJson().extractingPath("$[0].direccion").isEqualTo("Calle Sucre 10");
		assertThat(resultado).bodyJson().extractingPath("$[0].capacidad").isEqualTo(800);
		assertThat(mvc.get().uri(LUGARES).with(SesionDelGateway.sesion(3L, "ORGANIZADOR")).exchange()).hasStatusOk();
	}

	@Test
	void sinSesionOConOtroRolNoSeVen() {
		assertThat(mvc.get().uri(LUGARES).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.get().uri(LUGARES).with(SesionDelGateway.cliente()).exchange())
				.hasStatus(HttpStatus.FORBIDDEN);
		then(lugares).shouldHaveNoInteractions();
	}
}
