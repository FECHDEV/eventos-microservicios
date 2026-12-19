package com.sarao.eventos.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import com.sarao.eventos.entity.Lugar;

// CU-10 RF-31 a RF-35
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LugarRepositoryTest {

	@Autowired
	private TestEntityManager em;

	@Autowired
	private LugarRepository lugarRepository;

	// RF-31: sin distinguir mayúsculas
	@Test
	void buscaPorNombreSinDistinguirMayusculas() {
		Lugar teatro = em.persist(Lugar.nuevo("  Teatro Municipal ", "Calle Sucre 10", 800));
		em.flush();
		em.clear();

		assertThat(lugarRepository.buscarPorNombre("teatro MUNICIPAL")).get().extracting(Lugar::getIdLugar)
				.isEqualTo(teatro.getIdLugar());
		// Con bloqueo es por igualdad, para usar el índice único: en MySQL la intercalación de la base tampoco distingue
		// mayúsculas, pero H2 sí
		assertThat(lugarRepository.buscarPorNombreConBloqueo("Teatro Municipal")).isPresent();
		assertThat(lugarRepository.buscarPorNombre("Teatro")).isEmpty();
		Lugar leido = lugarRepository.findById(teatro.getIdLugar()).orElseThrow();
		assertThat(leido.getNombre()).isEqualTo("Teatro Municipal");
		assertThat(leido.getDireccion()).isEqualTo("Calle Sucre 10");
		assertThat(leido.getCapacidad()).isEqualTo(800);
	}

	// RF-34: el nombre es único en la base
	@Test
	void elNombreEsUnico() {
		lugarRepository.saveAndFlush(Lugar.nuevo("Estadio", null, null));

		assertThatThrownBy(() -> lugarRepository.saveAndFlush(Lugar.nuevo("Estadio", null, null)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// RF-34: insertar un lugar que ya existe no falla ni duplica, y conserva sus datos. Es lo que deja crear el lugar
	// dentro de la transacción del evento, sin una segunda conexión
	@Test
	void insertarSiNoExisteNoDuplicaNiPisaLosDatos() {
		assertThat(lugarRepository.insertarSiNoExiste("Estadio", "Av. Grigotá", 40_000)).isPositive();
		lugarRepository.insertarSiNoExiste("Estadio", "Otra", 5);
		em.clear();

		assertThat(lugarRepository.findAll()).singleElement().satisfies(lugar -> {
			assertThat(lugar.getNombre()).isEqualTo("Estadio");
			assertThat(lugar.getDireccion()).isEqualTo("Av. Grigotá");
			assertThat(lugar.getCapacidad()).isEqualTo(40_000);
		});
	}

	// RF-32: la capacidad, si se indica, es mayor que 0; una dirección en blanco queda vacía
	@Test
	void capacidadMayorQueCeroYDireccionEnBlancoVacia() {
		assertThatThrownBy(() -> Lugar.nuevo("Salón", null, 0)).isInstanceOf(IllegalArgumentException.class);
		assertThat(Lugar.nuevo("Salón", "  ", null).getDireccion()).isNull();
		assertThat(Lugar.nuevo("Salón", null, null).getCapacidad()).isNull();
	}

	// RF-35: ordenados por nombre
	@Test
	void listaOrdenadaPorNombre() {
		em.persist(Lugar.nuevo("Teatro", null, null));
		em.persist(Lugar.nuevo("Coliseo", null, null));
		em.flush();

		assertThat(lugarRepository.findAllByOrderByNombreAsc()).extracting(Lugar::getNombre)
				.containsExactly("Coliseo", "Teatro");
	}
}
