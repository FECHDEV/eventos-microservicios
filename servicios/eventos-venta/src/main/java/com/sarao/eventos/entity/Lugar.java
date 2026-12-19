package com.sarao.eventos.entity;

import java.util.Objects;

import org.hibernate.annotations.BatchSize;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Tabla lugar (decisiones.md → evento se separa en lugar, categoria_evento y postergacion). Se crea al registrar o
// editar un evento con un lugar nuevo (Lugares.resolver); no hay pantalla aparte. La capacidad es informativa: no
// limita la venta ni la suma de los tipos de entrada (CU-10 RF-33)
@Entity
@Table(name = "lugar")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
// Los eventos de una página cargan sus lugares en una sola consulta
@BatchSize(size = 50)
public class Lugar {

	public static final int LARGO_MAXIMO_NOMBRE = 200;
	public static final int LARGO_MAXIMO_DIRECCION = 200;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_lugar")
	private Long idLugar;

	// Único. Con la intercalación de la base (utf8mb4_unicode_ci) tampoco distingue mayúsculas
	@Column(nullable = false, unique = true, length = LARGO_MAXIMO_NOMBRE)
	private String nombre;

	@Column(length = LARGO_MAXIMO_DIRECCION)
	private String direccion;

	// null: sin dato. Si se indica, mayor que 0 (CU-10 RF-32)
	private Integer capacidad;

	public static Lugar nuevo(String nombre, String direccion, Integer capacidad) {
		if (capacidad != null && capacidad < 1) {
			throw new IllegalArgumentException("La capacidad de un lugar es mayor que 0");
		}
		Lugar lugar = new Lugar();
		lugar.nombre = Objects.requireNonNull(nombre).strip();
		lugar.direccion = direccion == null || direccion.isBlank() ? null : direccion.strip();
		lugar.capacidad = capacidad;
		return lugar;
	}
}
