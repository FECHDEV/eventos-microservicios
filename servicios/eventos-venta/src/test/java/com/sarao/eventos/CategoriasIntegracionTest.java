package com.sarao.eventos;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.sarao.eventos.entity.CategoriaEvento;
import com.sarao.eventos.repository.CategoriaEventoRepository;
import com.sarao.eventos.service.CargaDeCategorias;

// CU-05 RF-21: las categorías fijas se cargan al arrancar, en el orden de la decisión (así Concierto es la 1)
@SpringBootTest
@ActiveProfiles("test")
class CategoriasIntegracionTest {

	@Autowired
	private CategoriaEventoRepository categoriaRepository;

	@Autowired
	private CargaDeCategorias cargaDeCategorias;

	@Test
	void seCarganLasSeisAlArrancarYNoSeDuplican() {
		cargaDeCategorias.run(new DefaultApplicationArguments());

		assertThat(categoriaRepository.findAll()).extracting(CategoriaEvento::getNombre)
				.containsExactlyInAnyOrderElementsOf(CategoriaEvento.FIJAS);
		assertThat(categoriaRepository.findById(1L)).get().extracting(CategoriaEvento::getNombre)
				.isEqualTo("Concierto");
	}
}
