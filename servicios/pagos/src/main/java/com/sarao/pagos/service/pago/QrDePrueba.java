package com.sarao.pagos.service.pago;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// El QR del simulador, pedido al entorno de prueba de PagosYa (decisiones.md → QR de prueba en el simulador). Es ficticio:
// ningún banco lo cobra, y ese entorno no confirma pagos, así que el resultado lo da siempre el simulador. Sin clave, o si
// falla, no hay QR y el simulador usa el suyo: una caída externa no corta una compra simulada
@Slf4j
@Component
@ConditionalOnProperty(name = "eventos.pago.proveedor", havingValue = "simulador", matchIfMissing = true)
class QrDePrueba {

	// Lo que entra en pago.codigo_qr
	private static final int LARGO_MAXIMO = 1000;

	private final RestClient http;
	private final String url;
	private final String clave;
	private final String urlDelSitio;
	private final JsonMapper json = JsonMapper.builder().build();

	@Autowired
	QrDePrueba(@Value("${eventos.pago.pagosya.url:}") String url, @Value("${eventos.pago.pagosya.clave:}") String clave,
			@Value("${eventos.pago.libelula.url-del-sitio:http://localhost}") String urlDelSitio) {
		this(RestClient.builder().requestFactory(conPlazos()), url, clave, urlDelSitio);
	}

	QrDePrueba(RestClient.Builder builder, String url, String clave, String urlDelSitio) {
		this.http = builder.build();
		this.url = url;
		this.clave = clave;
		this.urlDelSitio = urlDelSitio;
	}

	// Cortos: el Cliente espera la respuesta de «Pagar», y hay un QR de reemplazo
	private static JdkClientHttpRequestFactory conPlazos() {
		JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
		fabrica.setReadTimeout(Duration.ofSeconds(5));
		return fabrica;
	}

	Optional<String> pedir(String referencia, BigDecimal monto) {
		if (clave.isBlank()) {
			return Optional.empty();
		}
		try {
			byte[] respuesta = http.post().uri(url).headers(cabeceras -> cabeceras.setBearerAuth(clave))
					.contentType(MediaType.APPLICATION_JSON).body(Map.of("amount", monto, "currency", "BOB", "order_id",
							referencia, "success_url", urlDelSitio, "cancel_url", urlDelSitio))
					.retrieve().body(byte[].class);
			JsonNode qr = json.readTree(respuesta == null ? new byte[0] : respuesta).path("qr_code");
			if (qr.isString() && !qr.asString().isBlank() && qr.asString().length() <= LARGO_MAXIMO) {
				return Optional.of(qr.asString());
			}
			log.warn("[Pago simulado] El entorno de prueba no devolvió un QR: se usa el del simulador");
		} catch (RestClientException | JacksonException error) {
			// Solo la clase: el mensaje puede traer la respuesta del proveedor
			log.warn("[Pago simulado] El entorno de prueba no respondió bien ({}): se usa el QR del simulador",
					error.getClass().getSimpleName());
		}
		return Optional.empty();
	}
}
