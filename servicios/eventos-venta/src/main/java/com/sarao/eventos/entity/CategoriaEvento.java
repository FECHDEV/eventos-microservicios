package com.sarao.eventos.entity;

import java.util.List;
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

// Tabla categoria_evento (decisiones.md → evento se separa en lugar, categoria_evento y postergacion). Lista fija,
// cargada al arrancar (CargaDeCategorias); no hay pantalla para administrarla
@Entity
@Table(name = "categoria_evento")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@BatchSize(size = 50)
public class CategoriaEvento {

	public static final List<String> FIJAS = List.of("Concierto", "Teatro", "Deporte", "Conferencia", "Feria", "Otro");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_categoria")
	private Long idCategoria;

	@Column(nullable = false, unique = true, length = 50)
	private String nombre;

	public static CategoriaEvento de(String nombre) {
		CategoriaEvento categoria = new CategoriaEvento();
		categoria.nombre = Objects.requireNonNull(nombre);
		return categoria;
	}
}
