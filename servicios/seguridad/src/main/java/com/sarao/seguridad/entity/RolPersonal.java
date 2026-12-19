package com.sarao.seguridad.entity;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Tabla rol: los cuatro roles del personal, cargados al arrancar (CatalogoDeRoles). El enum Rol sigue siendo el código
// que usan la lógica y la autorización
@Entity
@Table(name = "rol")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RolPersonal {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_rol")
	private Long idRol;

	// Texto y no @Enumerated: Hibernate lo crearía como enum(...) de MySQL, que ddl-auto=update no amplía
	@Column(nullable = false, unique = true, length = 20)
	private String codigo;

	@Column(nullable = false, length = 60)
	private String nombre;

	public static RolPersonal de(Rol rol) {
		if (!rol.esDelPersonal()) {
			throw new IllegalArgumentException("CLIENTE no es un rol del personal");
		}
		RolPersonal rolPersonal = new RolPersonal();
		rolPersonal.codigo = rol.name();
		rolPersonal.nombre = rol.getNombre();
		return rolPersonal;
	}

	public Rol comoRol() {
		return Rol.valueOf(Objects.requireNonNull(codigo));
	}
}
