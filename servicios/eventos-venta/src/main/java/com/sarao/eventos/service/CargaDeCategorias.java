package com.sarao.eventos.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sarao.eventos.entity.CategoriaEvento;
import com.sarao.eventos.repository.CategoriaEventoRepository;
import lombok.RequiredArgsConstructor;

// Las categorías fijas (CU-05 RF-21), cargadas al arrancar. Idempotente: solo inserta las que falten
@Component
@RequiredArgsConstructor
public class CargaDeCategorias implements ApplicationRunner {

	private final CategoriaEventoRepository categoriaRepository;

	@Override
	@Transactional
	public void run(ApplicationArguments argumentos) {
		for (String nombre : CategoriaEvento.FIJAS) {
			if (!categoriaRepository.existsByNombre(nombre)) {
				categoriaRepository.save(CategoriaEvento.de(nombre));
			}
		}
	}
}
