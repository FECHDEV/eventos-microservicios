package com.sarao.eventos.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.sarao.eventos.entity.Postergacion;

// Una fila del historial de postergaciones de la ficha del evento (CU-12 RF-36)
public record PostergacionResponse(LocalDate fechaAnterior, LocalDate fechaNueva, LocalDateTime fechaHora,
		Long idUsuario) {

	public static PostergacionResponse from(Postergacion postergacion) {
		return new PostergacionResponse(postergacion.getFechaAnterior(), postergacion.getFechaNueva(),
				postergacion.getFechaHora(), postergacion.getIdUsuario());
	}
}
