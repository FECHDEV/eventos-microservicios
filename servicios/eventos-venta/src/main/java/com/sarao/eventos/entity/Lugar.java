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

// Tabla lugar (decisiones.md → evento se separa en lugar, categoria_evento y postergacion). Se crea desde el módulo
// Lugares (CU-16) o al registrar o editar un evento con un lugar nuevo (Lugares.resolver). La capacidad es
// informativa: no limita la venta ni la suma de los tipos de entrada (CU-10 RF-33)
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

	// Nombre del archivo, generado por el sistema (AlmacenImagenes). Opcional (CU-16 RF-8)
	@Column(length = 50)
	private String imagen;

	public static Lugar nuevo(String nombre, String direccion, Integer capacidad) {
		Lugar lugar = new Lugar();
		lugar.actualizar(nombre, direccion, capacidad);
		return lugar;
	}

	// CU-16 RF-5: los eventos que usan el lugar ven los datos nuevos, porque guardan solo su id
	public void actualizar(String nombre, String direccion, Integer capacidad) {
		if (capacidad != null && capacidad < 1) {
			throw new IllegalArgumentException("La capacidad de un lugar es mayor que 0");
		}
		this.nombre = Objects.requireNonNull(nombre).strip();
		this.direccion = direccion == null || direccion.isBlank() ? null : direccion.strip();
		this.capacidad = capacidad;
	}

	public boolean tieneImagen() {
		return imagen != null;
	}

	// Devuelve el archivo que deja de usar, para borrarlo cuando se confirme la transacción
	public String cambiarImagen(String nueva) {
		String anterior = imagen;
		imagen = Objects.requireNonNull(nueva);
		return anterior;
	}

	public String quitarImagen() {
		String anterior = imagen;
		imagen = null;
		return anterior;
	}
}
