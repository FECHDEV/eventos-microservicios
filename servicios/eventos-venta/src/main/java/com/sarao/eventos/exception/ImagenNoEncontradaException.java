package com.sarao.eventos.exception;

import org.springframework.http.HttpStatus;

public class ImagenNoEncontradaException extends ErrorNegocioException {

	public ImagenNoEncontradaException() {
		this("El evento no tiene imagen.");
	}

	public ImagenNoEncontradaException(String mensaje) {
		super("IMAGEN_NO_ENCONTRADA", HttpStatus.NOT_FOUND, mensaje);
	}
}
