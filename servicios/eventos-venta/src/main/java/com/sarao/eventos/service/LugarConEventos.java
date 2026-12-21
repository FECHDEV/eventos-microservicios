package com.sarao.eventos.service;

import com.sarao.eventos.entity.Lugar;

// Una fila de la lista de lugares: el lugar y cuántos eventos lo usan (CU-16 RF-1)
public record LugarConEventos(Lugar lugar, long cantidadEventos) {
}
