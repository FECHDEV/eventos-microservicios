package com.sarao.eventos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.sarao.eventos.dto.LugarRequest;
import com.sarao.eventos.entity.CategoriaEvento;
import com.sarao.eventos.entity.Evento;
import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.exception.ImagenInvalidaException;
import com.sarao.eventos.exception.ImagenNoEncontradaException;
import com.sarao.eventos.exception.LugarDuplicadoException;
import com.sarao.eventos.exception.LugarEnUsoException;
import com.sarao.eventos.exception.LugarNoEncontradoException;

// CU-16 Gestionar lugares, sobre H2
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ GestionLugaresService.class, ImagenesSubidas.class, AlmacenImagenes.class })
class GestionLugaresServiceTest {

	@Autowired
	private TestEntityManager em;

	@Autowired
	private GestionLugaresService servicio;

	private CategoriaEvento concierto;

	@BeforeEach
	void preparar() {
		concierto = em.persist(CategoriaEvento.de("Concierto pruebas"));
	}

	// RF-1: por nombre, con la cantidad de eventos de cada uno
	@Test
	void listaLosLugaresConCuantosEventosLosUsan() {
		Lugar teatro = em.persist(Lugar.nuevo("Teatro", null, null));
		em.persist(Lugar.nuevo("Coliseo", null, null));
		evento("Uno", teatro);
		evento("Dos", teatro);
		em.flush();

		assertThat(servicio.listar()).extracting(fila -> fila.lugar().getNombre(), LugarConEventos::cantidadEventos)
				.containsExactly(org.assertj.core.groups.Tuple.tuple("Coliseo", 0L),
						org.assertj.core.groups.Tuple.tuple("Teatro", 2L));
	}

	// RF-2: la ficha trae los eventos del lugar, del más reciente al más antiguo
	@Test
	void laFichaTraeLosEventosDelLugar() {
		Lugar teatro = em.persist(Lugar.nuevo("Teatro", null, null));
		Lugar otro = em.persist(Lugar.nuevo("Otro", null, null));
		evento("Antes", teatro, LocalDate.of(2027, 1, 10));
		evento("Después", teatro, LocalDate.of(2027, 3, 10));
		evento("Ajeno", otro, LocalDate.of(2027, 2, 10));
		em.flush();

		LugarConSusEventos ficha = servicio.obtener(teatro.getIdLugar());

		assertThat(ficha.lugar().getNombre()).isEqualTo("Teatro");
		assertThat(ficha.eventos()).extracting(Evento::getNombre).containsExactly("Después", "Antes");
		assertThatThrownBy(() -> servicio.obtener(999L)).isInstanceOf(LugarNoEncontradoException.class);
	}

	// RF-3 y RF-4
	@Test
	void creaUnLugarYNoRepiteElNombre() {
		Lugar creado = servicio.crear(new LugarRequest("  Coliseo R1 ", " Av. Busch ", 5000));

		assertThat(creado.getIdLugar()).isNotNull();
		assertThat(creado.getNombre()).isEqualTo("Coliseo R1");
		assertThat(creado.getDireccion()).isEqualTo("Av. Busch");
		assertThat(creado.getCapacidad()).isEqualTo(5000);
		assertThatThrownBy(() -> servicio.crear(new LugarRequest("coliseo r1", null, null)))
				.isInstanceOf(LugarDuplicadoException.class);
	}

	// RF-5: los eventos ven los datos nuevos; el nombre no puede ser el de otro lugar, pero sí el propio con otras
	// mayúsculas
	@Test
	void editaElLugarYLosEventosVenLosDatosNuevos() {
		Lugar teatro = em.persist(Lugar.nuevo("Teatro", null, null));
		em.persist(Lugar.nuevo("Coliseo", null, null));
		Evento evento = evento("Uno", teatro);
		em.flush();

		servicio.editar(teatro.getIdLugar(), new LugarRequest("TEATRO Municipal", "Calle Sucre 10", 800));
		em.flush();
		em.clear();

		Evento leido = em.find(Evento.class, evento.getIdEvento());
		assertThat(leido.getLugar().getNombre()).isEqualTo("TEATRO Municipal");
		assertThat(leido.getLugar().getDireccion()).isEqualTo("Calle Sucre 10");
		assertThat(leido.getLugar().getCapacidad()).isEqualTo(800);
		assertThat(servicio.editar(teatro.getIdLugar(), new LugarRequest("teatro municipal", null, null)).getNombre())
				.isEqualTo("teatro municipal");
		assertThatThrownBy(() -> servicio.editar(teatro.getIdLugar(), new LugarRequest("COLISEO", null, null)))
				.isInstanceOf(LugarDuplicadoException.class);
		assertThatThrownBy(() -> servicio.editar(999L, new LugarRequest("X", null, null)))
				.isInstanceOf(LugarNoEncontradoException.class);
	}

	// RF-6 y RF-7
	@Test
	void soloBorraUnLugarQueNingunEventoUsa() {
		Lugar libre = em.persist(Lugar.nuevo("Libre", null, null));
		Lugar usado = em.persist(Lugar.nuevo("Usado", null, null));
		evento("Uno", usado);
		evento("Dos", usado);
		em.flush();

		servicio.borrar(libre.getIdLugar());

		assertThat(em.find(Lugar.class, libre.getIdLugar())).isNull();
		assertThatThrownBy(() -> servicio.borrar(usado.getIdLugar())).isInstanceOf(LugarEnUsoException.class)
				.satisfies(e -> assertThat(((LugarEnUsoException) e).propiedades()).containsEntry("cantidadEventos", 2L));
		assertThatThrownBy(() -> servicio.borrar(999L)).isInstanceOf(LugarNoEncontradoException.class);
	}

	// RF-8 y RF-9: con las reglas de la imagen del evento
	@Test
	void subeLeeYQuitaLaImagen() {
		Lugar teatro = em.persist(Lugar.nuevo("Teatro", null, null));
		em.flush();
		Long id = teatro.getIdLugar();

		assertThatThrownBy(() -> servicio.leerImagen(id)).isInstanceOf(ImagenNoEncontradaException.class)
				.hasMessage("El lugar no tiene imagen.");
		assertThatThrownBy(() -> servicio.cambiarImagen(id, new byte[] { 1, 2, 3 }))
				.isInstanceOf(ImagenInvalidaException.class);

		assertThat(servicio.cambiarImagen(id, FormatoImagenTest.PNG).tieneImagen()).isTrue();
		ImagenEvento imagen = servicio.leerImagen(id);
		assertThat(imagen.formato()).isEqualTo(FormatoImagen.PNG);
		assertThat(imagen.contenido()).isEqualTo(FormatoImagenTest.PNG);

		assertThat(servicio.quitarImagen(id).tieneImagen()).isFalse();
		assertThatThrownBy(() -> servicio.leerImagen(id)).isInstanceOf(ImagenNoEncontradaException.class);
	}

	private Evento evento(String nombre, Lugar lugar) {
		return evento(nombre, lugar, LocalDate.of(2027, 1, 10));
	}

	private Evento evento(String nombre, Lugar lugar, LocalDate fecha) {
		return em.persist(Evento.registrar(1L, nombre, null, fecha, LocalTime.of(20, 0), LocalTime.of(23, 0), lugar,
				concierto, null, null));
	}
}
