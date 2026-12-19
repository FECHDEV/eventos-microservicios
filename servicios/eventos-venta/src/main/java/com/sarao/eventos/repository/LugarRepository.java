package com.sarao.eventos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sarao.eventos.entity.Lugar;
import jakarta.persistence.LockModeType;

public interface LugarRepository extends JpaRepository<Lugar, Long> {

	// CU-10 RF-31: el mismo nombre sin distinguir mayúsculas es el mismo lugar. El nombre llega sin espacios en los
	// extremos
	@Query("select l from Lugar l where lower(l.nombre) = lower(:nombre)")
	Optional<Lugar> buscarPorNombre(@Param("nombre") String nombre);

	// CU-10 RF-34: la misma búsqueda como lectura con bloqueo, que en MySQL lee lo último confirmado y no la foto de la
	// transacción. Para encontrar el lugar que otra transacción acaba de crear
	@Lock(LockModeType.PESSIMISTIC_READ)
	@Query("select l from Lugar l where lower(l.nombre) = lower(:nombre)")
	Optional<Lugar> buscarPorNombreConBloqueo(@Param("nombre") String nombre);

	// CU-10 RF-35
	List<Lugar> findAllByOrderByNombreAsc();
}
