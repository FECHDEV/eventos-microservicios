package com.sarao.eventos.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Tabla postergacion: una fila por cada postergación, en la misma transacción que cambia la fecha (CU-12 RF-34).
// Reemplaza a evento.fecha_original, que con dos postergaciones perdía la fecha intermedia
@Entity
@Table(name = "postergacion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Postergacion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_postergacion")
	private Long idPostergacion;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "id_evento", nullable = false)
	private Evento evento;

	@Column(name = "fecha_anterior", nullable = false)
	private LocalDate fechaAnterior;

	@Column(name = "fecha_nueva", nullable = false)
	private LocalDate fechaNueva;

	@Column(name = "fecha_hora", nullable = false)
	private LocalDateTime fechaHora;

	// Quien postergó. Es un id: la cuenta vive en Seguridad, sin llave foránea
	@Column(name = "id_usuario", nullable = false)
	private Long idUsuario;

	static Postergacion de(Evento evento, LocalDate fechaAnterior, LocalDate fechaNueva, Long idUsuario,
			LocalDateTime fechaHora) {
		Postergacion postergacion = new Postergacion();
		postergacion.evento = Objects.requireNonNull(evento);
		postergacion.fechaAnterior = Objects.requireNonNull(fechaAnterior);
		postergacion.fechaNueva = Objects.requireNonNull(fechaNueva);
		postergacion.idUsuario = Objects.requireNonNull(idUsuario);
		postergacion.fechaHora = Objects.requireNonNull(fechaHora);
		return postergacion;
	}
}
