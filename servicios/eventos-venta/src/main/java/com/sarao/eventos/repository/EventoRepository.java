package com.sarao.eventos.repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sarao.eventos.entity.EstadoEvento;
import com.sarao.eventos.entity.Evento;
import jakarta.persistence.LockModeType;

public interface EventoRepository extends JpaRepository<Evento, Long> {

	// Un estado null no filtra; el orden llega en la paginación
	@Query("select e from Evento e where (:estado is null or e.estado = :estado)")
	Page<Evento> buscar(@Param("estado") EstadoEvento estado, Pageable paginacion);

	// CU-05: la regla de Evento.seMuestraEnElCatalogo en JPQL, para paginar en la base. Un evento sigue visible hasta
	// su fin: hoy si termina el mismo día, mañana si cruza la medianoche, y los de ayer que cruzan la medianoche hasta
	// su hora de fin de hoy. El patrón llega en minúsculas y escapado con '!'; null no filtra, igual que las fechas y la
	// categoría (RF-22)
	@Query("""
			select e from Evento e
			where e.estado in :estados
			  and (e.fecha > :hoy
			    or (e.fecha = :hoy and (e.horaFin < e.horaInicio or e.horaFin > :hora))
			    or (e.fecha = :ayer and e.horaFin < e.horaInicio and e.horaFin > :hora))
			  and (:patron is null
			    or lower(e.nombre) like :patron escape '!'
			    or lower(e.lugar.nombre) like :patron escape '!')
			  and (:desde is null or e.fecha >= :desde)
			  and (:hasta is null or e.fecha <= :hasta)
			  and (:idCategoria is null or e.categoria.idCategoria = :idCategoria)
			""")
	Page<Evento> buscarEnElCatalogo(@Param("estados") Collection<EstadoEvento> estados, @Param("hoy") LocalDate hoy,
			@Param("ayer") LocalDate ayer, @Param("hora") LocalTime hora, @Param("patron") String patron,
			@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta, @Param("idCategoria") Long idCategoria,
			Pageable paginacion);

	// Candidatos del cierre automático (CU-12 RF-20): solo los ids, porque cada evento se vuelve a leer con bloqueo
	// antes de cerrarle la venta. El fin exacto lo decide Evento.termino, que depende de si el evento cruza la
	// medianoche; acotar por fecha evita traer los eventos futuros
	@Query("select e.idEvento from Evento e where e.ventaAbierta = true and e.fecha <= :limite")
	List<Long> idsConLaVentaAbiertaHasta(@Param("limite") LocalDate limite);

	// Las operaciones que escriben un evento se serializan: sin esto, la que termina última reescribe todas las
	// columnas, incluida una imagen que la otra acaba de reemplazar y cuyo archivo ya se borró
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Evento> findConBloqueoByIdEvento(Long idEvento);

	// CU-15: validar lee el evento con un bloqueo compartido. Las validaciones no se esperan entre sí, pero una
	// cancelación o una postergación en curso (que lo toma con el exclusivo) se confirma antes y la validación la ve
	@Lock(LockModeType.PESSIMISTIC_READ)
	Optional<Evento> findConBloqueoCompartidoByIdEvento(Long idEvento);

	// CU-15 RF-2: los candidatos a validar; el servicio deja los que siguen en curso (Evento.admiteValidacion)
	List<Evento> findByEstadoAndFechaBetweenOrderByFechaAscHoraInicioAsc(EstadoEvento estado, LocalDate desde,
			LocalDate hasta);

	// CU-14 RF-2: los eventos del filtro. Un borrador no vende
	List<Evento> findByEstadoNotOrderByFechaDescHoraInicioDesc(EstadoEvento estado);

	// CU-13 RF-2: los cancelados, del más reciente al más antiguo
	List<Evento> findByEstadoOrderByFechaDescHoraInicioDesc(EstadoEvento estado);

	// CU-16 RF-1: cuántos eventos usa cada lugar, en una sola consulta. Los lugares sin eventos no aparecen
	@Query("select e.lugar.idLugar, count(e) from Evento e group by e.lugar.idLugar")
	List<Object[]> contarPorLugar();

	// CU-16 RF-7
	long countByLugarIdLugar(Long idLugar);

	// CU-16 RF-2: los eventos del lugar, del más reciente al más antiguo
	List<Evento> findByLugarIdLugarOrderByFechaDescHoraInicioDesc(Long idLugar);
}
