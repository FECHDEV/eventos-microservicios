package com.sarao.eventos.exception;

import java.util.Map;

import org.springframework.http.HttpStatus;

// CU-16 RF-7: un lugar que usa algún evento no se borra
public class LugarEnUsoException extends ErrorNegocioException {

	private final long cantidadEventos;

	public LugarEnUsoException(long cantidadEventos) {
		super("LUGAR_EN_USO", HttpStatus.CONFLICT, "El lugar no se puede borrar: lo usa al menos un evento.");
		this.cantidadEventos = cantidadEventos;
	}

	@Override
	public Map<String, Object> propiedades() {
		return Map.of("cantidadEventos", cantidadEventos);
	}
}
