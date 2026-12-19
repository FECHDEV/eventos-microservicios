package com.sarao.eventos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.repository.LugarRepository;

// CU-10 RF-31, RF-32 y RF-34
@ExtendWith(MockitoExtension.class)
class LugaresTest {

	@Mock
	private LugarRepository lugarRepository;

	private Lugares lugares;

	@BeforeEach
	void crear() {
		lugares = new Lugares(lugarRepository);
	}

	// RF-31 y RF-32: uno que ya existe se usa tal cual, sin tocar sus datos ni crear otro
	@Test
	void usaElLugarExistenteSinCambiarlo() {
		Lugar teatro = Lugar.nuevo("Teatro Municipal", "Calle Sucre 10", 800);
		given(lugarRepository.buscarPorNombre("teatro municipal")).willReturn(Optional.of(teatro));

		Lugar resuelto = lugares.resolver("  teatro municipal ", "Otra dirección", 5);

		assertThat(resuelto).isSameAs(teatro);
		then(lugarRepository).should(never()).insertarSiNoExiste(any(), any(), any());
	}

	// RF-31 y RF-32: uno nuevo se inserta con el nombre recortado, la dirección normalizada y la capacidad, y se lee
	// con bloqueo
	@Test
	void creaElLugarNuevo() {
		Lugar estadio = Lugar.nuevo("Estadio", "Av. Grigotá", 40_000);
		given(lugarRepository.buscarPorNombre("Estadio")).willReturn(Optional.empty());
		given(lugarRepository.buscarPorNombreConBloqueo("Estadio")).willReturn(Optional.of(estadio));

		Lugar resuelto = lugares.resolver(" Estadio ", " Av. Grigotá ", 40_000);

		then(lugarRepository).should().insertarSiNoExiste("Estadio", "Av. Grigotá", 40_000);
		assertThat(resuelto).isSameAs(estadio);
	}

	// RF-34: si otro registro lo creó a la vez, el insert no falla (on duplicate key) y la lectura con bloqueo
	// devuelve el del otro
	@Test
	void usaElLugarQueOtroCreoAlMismoTiempo() {
		Lugar delOtro = Lugar.nuevo("Estadio", null, null);
		given(lugarRepository.buscarPorNombre("Estadio")).willReturn(Optional.empty());
		given(lugarRepository.buscarPorNombreConBloqueo("Estadio")).willReturn(Optional.of(delOtro));

		assertThat(lugares.resolver("Estadio", null, null)).isSameAs(delOtro);
	}

	// RF-32: una capacidad inválida se rechaza antes de tocar la base
	@Test
	void unaCapacidadInvalidaNoLlegaALaBase() {
		given(lugarRepository.buscarPorNombre("Estadio")).willReturn(Optional.empty());

		assertThatThrownBy(() -> lugares.resolver("Estadio", null, 0)).isInstanceOf(IllegalArgumentException.class);
		then(lugarRepository).should(never()).insertarSiNoExiste(any(), any(), any());
	}
}
