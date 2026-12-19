package com.sarao.eventos.entity;

import static com.sarao.eventos.DatosDePrueba.concierto;
import static com.sarao.eventos.DatosDePrueba.lugar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class EntradaTest {

	private static final LocalDateTime AHORA = LocalDateTime.of(2026, 9, 22, 20, 0);

	private static Reserva reserva() {
		TipoEntrada general = TipoEntrada.registrar(Evento.registrar(1L, "Noche de jazz", null,
				LocalDate.of(2026, 10, 4), LocalTime.of(22, 0), LocalTime.of(3, 0), lugar("Teatro Municipal"), concierto(), null, null),
				"General", new BigDecimal("50"), 100);
		return Reserva.crear(7L, general, 2, AHORA);
	}

	private static Entrada emitida() {
		return Entrada.emitir(reserva(), 30L, "codigo-de-prueba", AHORA);
	}

	@Test
	void seEmiteActivaConElTipoYElClienteDeLaReserva() {
		Reserva reserva = reserva();

		Entrada entrada = Entrada.emitir(reserva, 30L, "codigo-de-prueba", AHORA);

		assertThat(entrada.getReserva()).isSameAs(reserva);
		assertThat(entrada.getTipoEntrada()).isSameAs(reserva.getTipoEntrada());
		assertThat(entrada.getIdCliente()).isEqualTo(7L);
		assertThat(entrada.getIdPago()).isEqualTo(30L);
		assertThat(entrada.getCodigoQrEntrada()).isEqualTo("codigo-de-prueba");
		assertThat(entrada.getEstado()).isEqualTo(EstadoEntrada.ACTIVA);
		assertThat(entrada.getFechaEmision()).isEqualTo(AHORA);
	}

	// CU-08 RF-9: el código se muestra solo si puede servir para entrar: activa y de un evento no cancelado. Uno
	// postergado conserva la validez de sus entradas (CLAUDE.md → Postergación)
	@Test
	void muestraSuCodigoSoloSiPuedeServir() {
		assertThat(emitida().muestraSuCodigo()).isTrue();

		for (EstadoEntrada estado : List.of(EstadoEntrada.UTILIZADA, EstadoEntrada.DEVUELTA)) {
			Entrada usada = emitida();
			ReflectionTestUtils.setField(usada, "estado", estado);
			assertThat(usada.muestraSuCodigo()).as(estado.name()).isFalse();
		}

		Entrada deCancelado = emitida();
		deCancelado.getTipoEntrada().getEvento().cancelar();
		assertThat(deCancelado.muestraSuCodigo()).isFalse();

		Entrada dePostergado = emitida();
		dePostergado.getTipoEntrada().getEvento().postergar(LocalDate.of(2026, 11, 8), 1L, java.time.LocalDateTime.of(2026, 9, 1, 8, 0));
		assertThat(dePostergado.muestraSuCodigo()).isTrue();
	}

	// CU-15 RF-8: vigente desde el día del evento hasta su fin, al día siguiente si cruza la medianoche
	@Test
	void esVigenteDesdeElDiaDelEventoHastaSuFin() {
		Entrada entrada = emitida();
		Evento evento = entrada.getTipoEntrada().getEvento();
		ReflectionTestUtils.setField(evento, "estado", EstadoEvento.ACTIVO);

		assertThat(entrada.verificarVigencia(LocalDateTime.of(2026, 10, 3, 23, 59))).isFalse();
		assertThat(entrada.verificarVigencia(LocalDateTime.of(2026, 10, 4, 0, 0))).isTrue();
		assertThat(entrada.verificarVigencia(LocalDateTime.of(2026, 10, 5, 2, 59))).isTrue();
		assertThat(entrada.verificarVigencia(LocalDateTime.of(2026, 10, 5, 3, 0))).isFalse();

		ReflectionTestUtils.setField(evento, "estado", EstadoEvento.POSTERGADO);
		assertThat(entrada.verificarVigencia(LocalDateTime.of(2026, 10, 4, 22, 0))).isFalse();
	}

	// CU-15 paso 5: solo una activa pasa a utilizada
	@Test
	void soloUnaActivaSeMarcaUtilizada() {
		Entrada entrada = emitida();
		entrada.marcarUtilizada();
		assertThat(entrada.getEstado()).isEqualTo(EstadoEntrada.UTILIZADA);
		assertThatThrownBy(entrada::marcarUtilizada)
				.isInstanceOf(IllegalStateException.class);

		Entrada devuelta = emitida();
		ReflectionTestUtils.setField(devuelta, "estado", EstadoEntrada.DEVUELTA);
		assertThat(devuelta.verificarVigencia(LocalDateTime.of(2026, 10, 4, 22, 0))).isFalse();
		assertThatThrownBy(devuelta::marcarUtilizada)
				.isInstanceOf(IllegalStateException.class);
	}
}
