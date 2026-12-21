package com.sarao.eventos.dto;

import java.util.List;

import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.service.LugarConSusEventos;

// La ficha de un lugar (CU-16 RF-2): sus datos y los eventos que lo usan, del más reciente al más antiguo
public record LugarDetalleResponse(Long idLugar, String nombre, String direccion, Integer capacidad,
		boolean tieneImagen, List<EventoResumenResponse> eventos) {

	public static LugarDetalleResponse from(LugarConSusEventos detalle) {
		Lugar lugar = detalle.lugar();
		return new LugarDetalleResponse(lugar.getIdLugar(), lugar.getNombre(), lugar.getDireccion(),
				lugar.getCapacidad(), lugar.tieneImagen(),
				detalle.eventos().stream().map(EventoResumenResponse::from).toList());
	}
}
