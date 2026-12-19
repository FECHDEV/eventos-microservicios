package com.sarao.eventos.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sarao.eventos.dto.LugarResponse;
import com.sarao.eventos.service.Lugares;
import lombok.RequiredArgsConstructor;

// CU-10 RF-35: los lugares registrados, para el autocompletado del formulario del evento. Bajo /api/eventos/**:
// Administrador y Organizador (SecurityConfig). Spring prefiere esta ruta literal a /api/eventos/{idEvento}
@RestController
@RequestMapping("/api/eventos/lugares")
@RequiredArgsConstructor
public class LugaresController {

	private final Lugares lugares;

	@GetMapping
	public List<LugarResponse> listar() {
		return lugares.listar().stream().map(LugarResponse::from).toList();
	}
}
