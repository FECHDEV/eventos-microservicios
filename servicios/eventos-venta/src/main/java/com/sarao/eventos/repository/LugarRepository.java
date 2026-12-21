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

	// CU-10 RF-34: lectura con bloqueo, que en MySQL lee lo último confirmado y no la foto de la transacción. Para
	// encontrar el lugar recién insertado o el que otra transacción acaba de crear. Por igualdad y no con lower(): así
	// usa el índice único y bloquea solo esa fila. Con lower() recorría la tabla, chocaba con la fila a medio insertar
	// de otro registro y MySQL cortaba a los dos por deadlock. La intercalación de la base (utf8mb4_unicode_ci) ya no
	// distingue mayúsculas en la igualdad
	@Lock(LockModeType.PESSIMISTIC_READ)
	@Query("select l from Lugar l where l.nombre = :nombre")
	Optional<Lugar> buscarPorNombreConBloqueo(@Param("nombre") String nombre);

	// CU-10 RF-34: crea el lugar dentro de la transacción del evento, sin una segunda conexión. Si otra transacción
	// está creando el mismo nombre, el insert la espera en el índice único; si esa se confirma, el duplicado se ignora
	// y sus datos quedan. Es «insert ignore» y no «on duplicate key update»: este último sube el bloqueo compartido a
	// exclusivo y, con varios registros a la vez, MySQL los corta por deadlock. «ignore» también callaría un valor
	// demasiado largo, pero el nombre, la dirección y la capacidad llegan validados (EventoRequest y Lugar.nuevo)
	@Modifying(flushAutomatically = true)
	@Query(nativeQuery = true, value = """
			insert ignore into lugar (nombre, direccion, capacidad) values (:nombre, :direccion, :capacidad)
			""")
	int insertarSiNoExiste(@Param("nombre") String nombre, @Param("direccion") String direccion,
			@Param("capacidad") Integer capacidad);

	// CU-10 RF-35 y CU-16 RF-1
	List<Lugar> findAllByOrderByNombreAsc();

	// CU-16 RF-4: otro lugar, distinto del que se edita, con el mismo nombre sin distinguir mayúsculas. El índice
	// único cubre la carrera entre dos altas a la vez
	@Query("select count(l) > 0 from Lugar l where lower(l.nombre) = lower(:nombre) and l.idLugar <> :idLugar")
	boolean existeOtroConNombre(@Param("nombre") String nombre, @Param("idLugar") Long idLugar);

	// CU-16: editar, cambiar la imagen o borrar toman la fila con bloqueo, así dos cambios del mismo lugar se esperan.
	// Un evento que se guarda con este lugar espera también: su llave foránea lee la fila con un bloqueo compartido
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Lugar> findConBloqueoByIdLugar(Long idLugar);
}
