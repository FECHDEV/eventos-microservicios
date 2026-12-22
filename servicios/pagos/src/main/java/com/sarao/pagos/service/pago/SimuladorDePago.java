package com.sarao.pagos.service.pago;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

// La implementación por defecto en desarrollo y pruebas (CU-07 RF-22). Guarda los cobros en memoria: tras un reinicio,
// una referencia desconocida sigue pendiente. No tiene página de pago
@Slf4j
@Component
@ConditionalOnProperty(name = "eventos.pago.proveedor", havingValue = "simulador", matchIfMissing = true)
public class SimuladorDePago implements IPago {

	private final Map<String, ResultadoDelCobro> cobros = new ConcurrentHashMap<>();
	private final Clock clock;
	private final QrDePrueba qrDePrueba;

	SimuladorDePago(Clock clock, QrDePrueba qrDePrueba) {
		this.clock = clock;
		this.qrDePrueba = qrDePrueba;
		// Con el simulador, cualquier Cliente puede marcar su pago como hecho: nunca en un servidor público
		log.warn("Pagos usa el simulador: los pagos no son reales. En producción, EVENTOS_PAGO_PROVEEDOR va con el proveedor real");
	}

	@Override
	public CobroGenerado generarCobro(Long idReserva, BigDecimal monto, String concepto) {
		String referencia = "SIM-" + UUID.randomUUID();
		cobros.put(referencia, ResultadoDelCobro.pendiente());
		log.info("[Pago simulado] Cobro {} por Bs {} de la reserva {}: {}", referencia, monto.toPlainString(), idReserva,
				concepto);
		String codigoQr = qrDePrueba.pedir(referencia, monto)
				.orElseGet(() -> "SIMULADOR|" + referencia + "|" + monto.toPlainString());
		return new CobroGenerado(referencia, codigoQr, null);
	}

	@Override
	public ResultadoDelCobro consultar(String referencia) {
		return cobros.getOrDefault(referencia, ResultadoDelCobro.pendiente());
	}

	// Lo que en producción haría el cliente desde la app de su banco. Acepta también un cobro que olvidó al reiniciarse:
	// la referencia llega desde la base y solo para el dueño (PagoService.referenciaParaSimular)
	public void forzar(String referencia, EstadoDelCobro estado) {
		ResultadoDelCobro resultado = switch (estado) {
			case PAGADO -> new ResultadoDelCobro(EstadoDelCobro.PAGADO, LocalDateTime.now(clock));
			case ERROR -> new ResultadoDelCobro(EstadoDelCobro.ERROR, null);
			case PENDIENTE -> throw new IllegalArgumentException("Solo se fuerza un pago o un error");
		};
		cobros.put(referencia, resultado);
	}
}
