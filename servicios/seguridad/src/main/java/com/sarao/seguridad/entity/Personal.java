package com.sarao.seguridad.entity;

import java.time.LocalDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Un empleado: su rol, cuándo y quién lo dio de alta. Cambiar el rol (CU-09) es actualizar id_rol; el id_usuario no
// cambia nunca (decisiones.md → usuario se separa en cliente, personal y rol)
@Entity
// Sin el índice, el bloqueo de administradores activos de CU-09 recorre y bloquea toda la tabla personal
@Table(name = "personal", indexes = @Index(name = "idx_personal_rol", columnList = "id_rol"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Personal {

	@Id
	@Column(name = "id_usuario")
	private Long idUsuario;

	@MapsId
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "id_usuario")
	private Usuario usuario;

	@ManyToOne(optional = false)
	@JoinColumn(name = "id_rol", nullable = false)
	private RolPersonal rol;

	@Column(name = "fecha_alta", nullable = false)
	private LocalDateTime fechaAlta;

	// Nulo solo para el Administrador inicial, que crea el despliegue y no un Administrador
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "id_usuario_alta")
	private Usuario usuarioAlta;

	static Personal de(Usuario usuario, RolPersonal rol, Usuario usuarioAlta, LocalDateTime fechaAlta) {
		Personal personal = new Personal();
		personal.usuario = Objects.requireNonNull(usuario);
		personal.rol = Objects.requireNonNull(rol);
		personal.usuarioAlta = usuarioAlta;
		personal.fechaAlta = Objects.requireNonNull(fechaAlta);
		return personal;
	}

	void cambiarRol(RolPersonal rol) {
		this.rol = Objects.requireNonNull(rol);
	}
}
