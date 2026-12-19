package com.sarao.eventos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.repository.LugarRepository;

// CU-10 RF-31, RF-32 y RF-34
@ExtendWith(MockitoExtension.class)
class LugaresTest {

	@Mock
	private LugarRepository lugarRepository;

	@Mock
	private CreacionDeLugar creacionDeLugar;

	private Lugares lugares;

	@BeforeEach
	void crear() {
		lugares = new Lugares(lugarRepository, creacionDeLugar);
	}

	// RF-31 y RF-32: uno que ya existe se usa tal cual, sin tocar sus datos ni crear otro
	@Test
	void usaElLugarExistenteSinCambiarlo() {
		Lugar teatro = Lugar.nuevo("Teatro Municipal", "Calle Sucre 10", 800);
		given(lugarRepository.buscarPorNombre("teatro municipal")).willReturn(Optional.of(teatro));

		Lugar resuelto = lugares.resolver("  teatro municipal ", "Otra dirección", 5);

		assertThat(resuelto).isSameAs(teatro);
		assertThat(resuelto.getDireccion()).isEqualTo("Calle Sucre 10");
		assertThat(resuelto.getCapacidad()).isEqualTo(800);
		then(creacionDeLugar).shouldHaveNoInteractions();
	}

	// RF-31 y RF-32: uno nuevo se crea con el nombre recortado, la dirección y la capacidad
	@Test
	void creaElLugarNuevo() {
		given(lugarRepository.buscarPorNombre("Estadio")).willReturn(Optional.empty());
		given(creacionDeLugar.crear(any())).willAnswer(invocacion -> invocacion.getArgument(0));

		Lugar resuelto = lugares.resolver(" Estadio ", "Av. Grigotá", 40_000);

		ArgumentCaptor<Lugar> creado = ArgumentCaptor.forClass(Lugar.class);
		then(creacionDeLugar).should().crear(creado.capture());
		assertThat(creado.getValue().getNombre()).isEqualTo("Estadio");
		assertThat(creado.getValue().getDireccion()).isEqualTo("Av. Grigotá");
		assertThat(creado.getValue().getCapacidad()).isEqualTo(40_000);
		assertThat(resuelto).isSameAs(creado.getValue());
	}

	// RF-34: si otro registro lo creó a la vez, el insert choca con el índice único y se usa el del otro, leído con
	// bloqueo para ver lo último confirmado
	@Test
	void usaElLugarQueOtroCreoAlMismoTiempo() {
		Lugar delOtro = Lugar.nuevo("Estadio", null, null);
		given(lugarRepository.buscarPorNombre("Estadio")).willReturn(Optional.empty());
		given(creacionDeLugar.crear(any())).willThrow(new DataIntegrityViolationException("duplicado"));
		given(lugarRepository.buscarPorNombreConBloqueo("Estadio")).willReturn(Optional.of(delOtro));

		assertThat(lugares.resolver("Estadio", null, null)).isSameAs(delOtro);
	}

	// Si el choque no fue por el nombre (no aparece ningún lugar), el error sigue
	@Test
	void unChoqueQueNoEsPorElNombreSePropaga() {
		DataIntegrityViolationException error = new DataIntegrityViolationException("otro");
		given(lugarRepository.buscarPorNombre("Estadio")).willReturn(Optional.empty());
		given(creacionDeLugar.crear(any())).willThrow(error);
		given(lugarRepository.buscarPorNombreConBloqueo("Estadio")).willReturn(Optional.empty());

		assertThatThrownBy(() -> lugares.resolver("Estadio", null, null)).isSameAs(error);
	}
}
