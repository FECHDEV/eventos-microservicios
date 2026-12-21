package com.sarao.eventos.exception;

import org.springframework.http.HttpStatus;

public class LugarNoEncontradoException extends ErrorNegocioException {

	public LugarNoEncontradoException() {
		super("LUGAR_NO_ENCONTRADO", HttpStatus.NOT_FOUND, "El lugar no existe.");
	}
}
