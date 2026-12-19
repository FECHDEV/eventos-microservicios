package com.sarao.seguridad.entity;

import java.time.LocalDate;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// La cuenta de quien compra. Comparte el id_usuario con su Usuario, sin @Inheritance
// (decisiones.md → usuario se separa en cliente, personal y rol)
@Entity
@Table(name = "cliente")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cliente {

	@Id
	@Column(name = "id_usuario")
	private Long idUsuario;

	@MapsId
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "id_usuario")
	private Usuario usuario;

	@Column(name = "fecha_nacimiento", nullable = false)
	private LocalDate fechaNacimiento;

	static Cliente de(Usuario usuario, LocalDate fechaNacimiento) {
		Cliente cliente = new Cliente();
		cliente.usuario = Objects.requireNonNull(usuario);
		cliente.fechaNacimiento = Objects.requireNonNull(fechaNacimiento, "fecha_nacimiento es obligatoria para un CLIENTE");
		return cliente;
	}
}
