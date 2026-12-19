package com.sarao.eventos.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.repository.LugarRepository;
import lombok.RequiredArgsConstructor;

// Crea un lugar en su propia transacción (CU-10 RF-34). Si el insert chocara con el índice único dentro de la
// transacción del evento, la sesión de Hibernate quedaría inservible y el evento no podría guardarse
@Service
@RequiredArgsConstructor
public class CreacionDeLugar {

	private final LugarRepository lugarRepository;

	// Si otra transacción está creando el mismo nombre, el insert la espera en el índice único y, si esa se confirma,
	// falla con DataIntegrityViolationException
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Lugar crear(Lugar lugar) {
		return lugarRepository.saveAndFlush(lugar);
	}
}
