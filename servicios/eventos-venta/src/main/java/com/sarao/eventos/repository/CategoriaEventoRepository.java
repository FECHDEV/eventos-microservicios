package com.sarao.eventos.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sarao.eventos.entity.CategoriaEvento;

public interface CategoriaEventoRepository extends JpaRepository<CategoriaEvento, Long> {

	// CU-05 RF-21
	List<CategoriaEvento> findAllByOrderByNombreAsc();

	boolean existsByNombre(String nombre);
}
