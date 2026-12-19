package com.sarao.eventos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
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

	// CU-10 RF-34: crea el lugar dentro de la transacción del evento, sin una segunda conexión. Si otra transacción
	// está creando el mismo nombre, el insert la espera en el índice único; si esa se confirma, no falla ni pisa sus
	// datos. Solo el nombre duplicado se ignora: cualquier otro error sigue
	@Modifying(flushAutomatically = true)
	@Query(nativeQuery = true, value = """
			insert into lugar (nombre, direccion, capacidad) values (:nombre, :direccion, :capacidad)
			on duplicate key update id_lugar = id_lugar
			""")
	int insertarSiNoExiste(@Param("nombre") String nombre, @Param("direccion") String direccion,
			@Param("capacidad") Integer capacidad);

	// CU-10 RF-35
	List<Lugar> findAllByOrderByNombreAsc();
}
