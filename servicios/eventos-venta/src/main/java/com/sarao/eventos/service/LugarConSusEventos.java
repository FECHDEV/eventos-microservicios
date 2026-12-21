package com.sarao.eventos.service;

import java.util.List;

import com.sarao.eventos.entity.Evento;
import com.sarao.eventos.entity.Lugar;

// La ficha de un lugar con los eventos que lo usan (CU-16 RF-2)
public record LugarConSusEventos(Lugar lugar, List<Evento> eventos) {

	public LugarConSusEventos {
		eventos = List.copyOf(eventos);
	}
}
