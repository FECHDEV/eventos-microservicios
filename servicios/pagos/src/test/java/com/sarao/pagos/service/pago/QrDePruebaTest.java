package com.sarao.pagos.service.pago;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

// decisiones.md → QR de prueba en el simulador. Contra un servidor falso: las pruebas nunca llaman al proveedor
class QrDePruebaTest {

	private static final String URL = "https://prueba.test/cobro";
	private static final BigDecimal MONTO = new BigDecimal("100.00");

	private final RestClient.Builder builder = RestClient.builder();
	private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
	private final QrDePrueba qr = new QrDePrueba(builder, URL, "clave-de-prueba", "https://sarao.site");

	@Test
	void pideElQrYDevuelveSuTexto() {
		servidor.expect(requestTo(URL)).andExpect(header("Authorization", "Bearer clave-de-prueba"))
				.andExpect(jsonPath("$.amount").value(100.0)).andExpect(jsonPath("$.currency").value("BOB"))
				.andExpect(jsonPath("$.order_id").value("SIM-1"))
				.andExpect(jsonPath("$.success_url").value("https://sarao.site"))
				.andRespond(withSuccess("{\"status\":\"pending\",\"qr_code\":\"PRUEBA:1\"}", MediaType.APPLICATION_JSON));

		assertThat(qr.pedir("SIM-1", MONTO)).contains("PRUEBA:1");
		servidor.verify();
	}

	@Test
	void sinClaveNoLlamaAlProveedor() {
		assertThat(new QrDePrueba(builder, URL, "", "https://sarao.site").pedir("SIM-1", MONTO)).isEmpty();
		servidor.verify();
	}

	@Test
	void siElProveedorFallaNoHayQr() {
		servidor.expect(requestTo(URL)).andRespond(withServerError());
		assertThat(qr.pedir("SIM-1", MONTO)).isEmpty();
	}

	@Test
	void unaRespuestaQueNoSirveNoEsUnQr() {
		for (String cuerpo : new String[] { "{}", "no es json", "[]", "{\"qr_code\":\"" + "x".repeat(1001) + "\"}" }) {
			servidor.reset();
			servidor.expect(requestTo(URL)).andRespond(withSuccess(cuerpo, MediaType.APPLICATION_JSON));
			assertThat(qr.pedir("SIM-1", MONTO)).as(cuerpo).isEmpty();
		}
	}
}
