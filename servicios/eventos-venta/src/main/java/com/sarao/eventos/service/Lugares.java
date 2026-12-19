package com.sarao.eventos.service;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.repository.LugarRepository;
import lombok.RequiredArgsConstructor;

// El lugar de un evento (CU-10 RF-31 a RF-35): se elige uno existente o se escribe uno nuevo, que se crea en ese
// momento. No hay pantalla aparte de lugares
@Service
@RequiredArgsConstructor
public class Lugares {

	private final LugarRepository lugarRepository;
	private final CreacionDeLugar creacionDeLugar;

	@Transactional(readOnly = true)
	public List<Lugar> listar() {
		return lugarRepository.findAllByOrderByNombreAsc();
	}

	// Dentro de la transacción del evento. La dirección y la capacidad solo se usan si el lugar es nuevo: uno que ya
	// existe conserva sus datos (RF-32)
	@Transactional
	public Lugar resolver(String nombre, String direccion, Integer capacidad) {
		String limpio = nombre.strip();
		Optional<Lugar> existente = lugarRepository.buscarPorNombre(limpio);
		if (existente.isPresent()) {
			return existente.get();
		}
		try {
			// Vuelve separado de esta sesión: el evento solo necesita su id para la llave foránea. Releerlo acá no
			// serviría en MySQL, porque esta transacción lee la foto tomada antes de que el lugar existiera
			return creacionDeLugar.crear(Lugar.nuevo(limpio, direccion, capacidad));
		} catch (DataIntegrityViolationException otroLoCreo) {
			// RF-34: otro registro creó el mismo lugar a la vez y ya se confirmó (el insert lo esperó en el índice
			// único). La lectura con bloqueo ve lo último confirmado
			return lugarRepository.buscarPorNombreConBloqueo(limpio).orElseThrow(() -> otroLoCreo);
		}
	}
}
