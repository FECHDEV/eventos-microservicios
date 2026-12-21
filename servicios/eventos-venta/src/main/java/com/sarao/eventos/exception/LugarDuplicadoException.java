package com.sarao.eventos.exception;

import org.springframework.http.HttpStatus;

// CU-16 RF-4: dos lugares no comparten nombre, sin distinguir mayúsculas
public class LugarDuplicadoException extends ErrorNegocioException {

	public LugarDuplicadoException() {
		super("LUGAR_DUPLICADO", HttpStatus.CONFLICT, "Ya hay un lugar con ese nombre.");
	}
}
