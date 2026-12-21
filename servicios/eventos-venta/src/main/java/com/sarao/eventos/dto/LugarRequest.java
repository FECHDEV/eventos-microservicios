package com.sarao.eventos.dto;

import com.sarao.eventos.entity.Lugar;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// CU-16 RF-3: crear o editar un lugar. La dirección y la capacidad son opcionales
public record LugarRequest(
		@NotBlank(message = "El nombre es obligatorio") @Size(max = Lugar.LARGO_MAXIMO_NOMBRE, message = "admite hasta 200 caracteres") String nombre,
		@Size(max = Lugar.LARGO_MAXIMO_DIRECCION, message = "admite hasta 200 caracteres") String direccion,
		@Min(value = 1, message = "La capacidad tiene que ser mayor que 0") Integer capacidad) {
}
