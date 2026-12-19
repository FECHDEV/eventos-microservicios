package com.sarao.eventos.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.sarao.eventos.entity.EstadoEvento;
import com.sarao.eventos.entity.Evento;

// Detalle de un evento (RF-6). La imagen se pide aparte, en /api/eventos/{id}/imagen. El lugar va por su nombre; la
// categoría y el historial de postergaciones, desde HU-26 (CU-10 RF-36, CU-12 RF-36)
public record EventoResponse(Long idEvento, String nombre, String descripcion, LocalDate fecha,
		LocalDate fechaOriginal, LocalTime horaInicio, LocalTime horaFin, String lugar, Long idCategoria,
		String categoria, Integer restriccionEdad, Integer limiteCompra, EstadoEvento estado, boolean ventaAbierta,
		boolean tieneImagen, List<PostergacionResponse> postergaciones) {

	public static EventoResponse from(Evento evento) {
		return new EventoResponse(evento.getIdEvento(), evento.getNombre(), evento.getDescripcion(),
				evento.getFecha(), evento.getFechaOriginal(), evento.getHoraInicio(), evento.getHoraFin(),
				evento.getLugar().getNombre(), evento.getCategoria().getIdCategoria(),
				evento.getCategoria().getNombre(), evento.getRestriccionEdad(), evento.getLimiteCompra(),
				evento.getEstado(), evento.isVentaAbierta(), evento.tieneImagen(),
				evento.getPostergaciones().stream().map(PostergacionResponse::from).toList());
	}
}
