package com.sarao.eventos.dto;

import com.sarao.eventos.entity.Lugar;

// Un lugar registrado, para elegirlo en el formulario del evento (CU-10 RF-35)
public record LugarResponse(Long idLugar, String nombre, String direccion, Integer capacidad) {

	public static LugarResponse from(Lugar lugar) {
		return new LugarResponse(lugar.getIdLugar(), lugar.getNombre(), lugar.getDireccion(), lugar.getCapacidad());
	}
}
