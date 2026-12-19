package com.sarao.seguridad.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sarao.seguridad.entity.EstadoCuenta;
import com.sarao.seguridad.entity.Rol;
import com.sarao.seguridad.entity.Usuario;
import jakarta.persistence.LockModeType;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	boolean existsByCorreo(String correo);

	Optional<Usuario> findByCorreo(String correo);

	// El rol vive en personal.id_rol (decisiones.md → usuario se separa en cliente, personal y rol)
	@Query("select count(p) > 0 from Personal p where p.rol.codigo = :codigo")
	boolean existePersonalConRol(@Param("codigo") String codigo);

	default boolean existsByRol(Rol rol) {
		return rol == Rol.CLIENTE ? existeCliente() : existePersonalConRol(rol.name());
	}

	@Query("select count(c) > 0 from Cliente c")
	boolean existeCliente();

	// Bloquea las filas de usuario (y de personal) de los administradores, siempre en el mismo orden: dos operaciones de
	// CU-09 simultáneas se esperan, y la segunda cuenta los administradores que dejó la primera (decisiones.md →
	// Gestión de usuarios). El rol se busca en una subconsulta, que MySQL no bloquea: así la fila de la tabla rol no
	// queda tomada y un alta de personal no espera por ella. Sin join fetch: cliente y personal se leen después, en
	// consultas aparte, que ya ven lo que dejó la operación que se esperó
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select u from Usuario u join u.personal p
			where p.rol.idRol = (select r.idRol from RolPersonal r where r.codigo = :codigo)
			  and u.estado = :estado
			order by u.idUsuario
			""")
	List<Usuario> bloquearPorRolYEstado(@Param("codigo") String codigo, @Param("estado") EstadoCuenta estado);

	default List<Usuario> findConBloqueoByRolAndEstadoOrderByIdUsuario(Rol rol, EstadoCuenta estado) {
		if (!rol.esDelPersonal()) {
			throw new IllegalArgumentException("Solo se bloquean roles del personal");
		}
		return bloquearPorRolYEstado(rol.name(), estado);
	}

	// Un null no filtra; personal separa al personal de los clientes (CU-09 RF-27). El texto llega como patrón LIKE en
	// minúsculas con '!' como escape: la barra invertida también escapa dentro de los literales de MySQL. Cliente,
	// personal y rol vienen en la misma consulta, sin una consulta más por fila
	@Query(value = """
			select u from Usuario u left join fetch u.cliente c left join fetch u.personal p left join fetch p.rol r
			where (:codigo is null or (:codigo = 'CLIENTE' and c.idUsuario is not null) or r.codigo = :codigo)
				and (:personal is null
					or (:personal = true and p.idUsuario is not null)
					or (:personal = false and c.idUsuario is not null))
				and (:estado is null or u.estado = :estado)
				and (:texto is null or lower(u.correo) like :texto escape '!' or lower(u.nombre) like :texto escape '!'
					or lower(u.apellido) like :texto escape '!')
			""", countQuery = """
			select count(u) from Usuario u left join u.cliente c left join u.personal p left join p.rol r
			where (:codigo is null or (:codigo = 'CLIENTE' and c.idUsuario is not null) or r.codigo = :codigo)
				and (:personal is null
					or (:personal = true and p.idUsuario is not null)
					or (:personal = false and c.idUsuario is not null))
				and (:estado is null or u.estado = :estado)
				and (:texto is null or lower(u.correo) like :texto escape '!' or lower(u.nombre) like :texto escape '!'
					or lower(u.apellido) like :texto escape '!')
			""")
	Page<Usuario> buscarPorCodigo(@Param("codigo") String codigo, @Param("personal") Boolean personal,
			@Param("estado") EstadoCuenta estado, @Param("texto") String texto, Pageable paginacion);

	default Page<Usuario> buscar(Rol rol, Boolean personal, EstadoCuenta estado, String texto, Pageable paginacion) {
		return buscarPorCodigo(rol == null ? null : rol.name(), personal, estado, texto, paginacion);
	}

	// Serializa las operaciones sobre la misma cuenta, como dos solicitudes de recuperación simultáneas. Bloquea solo
	// la fila de usuario: cliente y personal se cargan aparte
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Usuario> findConBloqueoByCorreo(String correo);

	// Dos cambios de contraseña simultáneos: el segundo espera y compara contra el hash que dejó el primero
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Usuario> findConBloqueoByIdUsuario(Long idUsuario);

	// CU-14: las cuentas de un reporte, sin una consulta más por fila para cliente y personal
	@Query("""
			select u from Usuario u left join fetch u.cliente left join fetch u.personal p left join fetch p.rol
			where u.idUsuario in :ids
			""")
	List<Usuario> cuentasPorId(@Param("ids") Collection<Long> ids);

	// correo es la única restricción UNIQUE de la tabla usuario
	static boolean esCorreoDuplicado(DataIntegrityViolationException ex) {
		for (Throwable causa = ex.getCause(); causa != null; causa = causa.getCause()) {
			if (causa instanceof ConstraintViolationException violacion) {
				return violacion.getKind() == ConstraintViolationException.ConstraintKind.UNIQUE;
			}
		}
		return false;
	}

	// CU-14 RF-10: los Clientes por fecha de registro. Un null no filtra; hasta es exclusivo
	@Query("""
			select u from Usuario u join fetch u.cliente left join fetch u.personal
			where (:desde is null or u.fechaRegistro >= :desde)
			  and (:hasta is null or u.fechaRegistro < :hasta)
			order by u.fechaRegistro, u.idUsuario
			""")
	List<Usuario> clientesParaReporte(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);
}
