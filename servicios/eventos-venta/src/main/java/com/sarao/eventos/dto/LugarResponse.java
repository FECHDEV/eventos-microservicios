package com.sarao.eventos.dto;

import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.service.LugarConEventos;

// Un lugar registrado: para el autocompletado del formulario del evento (CU-10 RF-35) y la lista del módulo Lugares,
// con cuántos eventos lo usan (CU-16 RF-1)
public record LugarResponse(Long idLugar, String nombre, String direccion, Integer capacidad, boolean tieneImagen,
		long cantidadEventos) {

	public static LugarResponse from(LugarConEventos fila) {
		return from(fila.lugar(), fila.cantidadEventos());
	}

	public static LugarResponse from(Lugar lugar, long cantidadEventos) {
		return new LugarResponse(lugar.getIdLugar(), lugar.getNombre(), lugar.getDireccion(), lugar.getCapacidad(),
				lugar.tieneImagen(), cantidadEventos);
	}
}
