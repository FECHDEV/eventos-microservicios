package com.sarao.eventos.repository;

import static com.sarao.eventos.DatosDePrueba.concierto;
import static com.sarao.eventos.DatosDePrueba.lugar;
import static com.sarao.eventos.DatosDePrueba.persistir;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import com.sarao.eventos.entity.CategoriaEvento;
import com.sarao.eventos.entity.Evento;

// CU-05 RF-24: una página de eventos carga sus lugares, sus categorías y sus postergaciones por lotes, no una consulta
// por evento
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PostergacionesPorLotesTest {

	@Autowired
	private TestEntityManager em;

	@Autowired
	private EventoRepository eventoRepository;

	@Test
	void unaPaginaNoHaceUnaConsultaPorEvento() {
		for (int i = 0; i < 10; i++) {
			Evento evento = Evento.registrar(1L, "Evento " + i, null, LocalDate.of(2026, 10, 1 + i),
					LocalTime.of(20, 0), LocalTime.of(23, 0), lugar("Lugar " + i),
					i % 2 == 0 ? concierto() : CategoriaEvento.de("Teatro"), null, null);
			persistir(em, evento);
			evento.activar();
			evento.postergar(LocalDate.of(2026, 11, 1 + i), 1L, LocalDateTime.of(2026, 9, 1, 8, 0));
		}
		em.flush();
		em.clear();
		Statistics estadisticas = em.getEntityManager().getEntityManagerFactory().unwrap(SessionFactory.class)
				.getStatistics();
		estadisticas.clear();

		List<Evento> pagina = eventoRepository.buscar(null, PageRequest.of(0, 20, Sort.by("fecha"))).getContent();

		assertThat(pagina).hasSize(10).allSatisfy(evento -> {
			assertThat(evento.getFechaOriginal()).isNotNull();
			assertThat(evento.getLugar().getNombre()).startsWith("Lugar");
		});
		// La página, más un lote de lugares, uno de categorías y uno de postergaciones. Sin lotes serían más de 20
		assertThat(estadisticas.getPrepareStatementCount()).isLessThanOrEqualTo(5);
	}
}
