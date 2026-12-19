package com.sarao.eventos.dto;

import com.sarao.eventos.entity.CategoriaEvento;

// Una categoría de evento (CU-05 RF-21)
public record CategoriaResponse(Long idCategoria, String nombre) {

	public static CategoriaResponse from(CategoriaEvento categoria) {
		return new CategoriaResponse(categoria.getIdCategoria(), categoria.getNombre());
	}
}
