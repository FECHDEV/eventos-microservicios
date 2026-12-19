package com.sarao.seguridad.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sarao.seguridad.entity.Rol;
import com.sarao.seguridad.entity.RolPersonal;

public interface RolPersonalRepository extends JpaRepository<RolPersonal, Long> {

	Optional<RolPersonal> findByCodigo(String codigo);

	// Las cuatro filas se cargan al arrancar (CatalogoDeRoles): si falta una, el despliegue está roto
	default RolPersonal obtener(Rol rol) {
		return findByCodigo(rol.name())
				.orElseThrow(() -> new IllegalStateException("Falta el rol " + rol + " en la tabla rol"));
	}
}
