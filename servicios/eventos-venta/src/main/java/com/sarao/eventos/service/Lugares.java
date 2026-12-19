package com.sarao.eventos.service;

import java.util.List;
import java.util.Optional;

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

	@Transactional(readOnly = true)
	public List<Lugar> listar() {
		return lugarRepository.findAllByOrderByNombreAsc();
	}

	// Dentro de la transacción del evento: si el evento no se guarda, el lugar nuevo tampoco. La dirección y la
	// capacidad solo se usan si el lugar es nuevo: uno que ya existe conserva sus datos (RF-32)
	@Transactional
	public Lugar resolver(String nombre, String direccion, Integer capacidad) {
		String limpio = nombre.strip();
		Optional<Lugar> existente = lugarRepository.buscarPorNombre(limpio);
		if (existente.isPresent()) {
			return existente.get();
		}
		// Normaliza y valida como cualquier lugar nuevo antes de tocar la base
		Lugar nuevo = Lugar.nuevo(limpio, direccion, capacidad);
		lugarRepository.insertarSiNoExiste(nuevo.getNombre(), nuevo.getDireccion(), nuevo.getCapacidad());
		// RF-34: la lectura con bloqueo ve lo último confirmado (en MySQL, no la foto de la transacción): el lugar
		// recién insertado o el que otro registro creó a la vez
		return lugarRepository.buscarPorNombreConBloqueo(limpio).orElseThrow();
	}
}
