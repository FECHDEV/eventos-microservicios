package com.sarao.eventos.controller;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sarao.eventos.dto.CategoriaResponse;
import com.sarao.eventos.dto.EventoCatalogoResponse;
import com.sarao.eventos.dto.EventoCatalogoResumenResponse;
import com.sarao.eventos.dto.PaginaResponse;
import com.sarao.eventos.service.CatalogoService;
import com.sarao.eventos.service.GestionLugaresService;
import com.sarao.eventos.service.ImagenEvento;
import lombok.RequiredArgsConstructor;

// CU-05. Público y solo de lectura (SecurityConfig): no hace falta sesión para consultar eventos
@RestController
@RequestMapping("/api/catalogo")
@RequiredArgsConstructor
public class CatalogoController {

	private static final Duration CACHE_DE_IMAGEN = Duration.ofMinutes(5);

	private final CatalogoService catalogoService;
	private final GestionLugaresService gestionLugares;

	@GetMapping
	public PaginaResponse<EventoCatalogoResumenResponse> buscar(@RequestParam(required = false) String texto,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
			@RequestParam(required = false) Long categoria,
			@RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "12") int tamano) {
		return PaginaResponse.from(catalogoService.buscar(texto, desde, hasta, categoria, pagina, tamano),
				EventoCatalogoResumenResponse::from);
	}

	// CU-05 RF-21. Va antes que /{idEvento} por ser una ruta literal: Spring la prefiere
	@GetMapping("/categorias")
	public List<CategoriaResponse> categorias() {
		return catalogoService.categorias().stream().map(CategoriaResponse::from).toList();
	}

	// CU-05 RF-25: la imagen del lugar, en el detalle del evento. Pública como la del evento
	@GetMapping("/lugares/{idLugar}/imagen")
	public ResponseEntity<byte[]> imagenDelLugar(@PathVariable Long idLugar) {
		ImagenEvento imagen = gestionLugares.leerImagen(idLugar);
		return ResponseEntity.ok().cacheControl(CacheControl.maxAge(CACHE_DE_IMAGEN).cachePublic())
				.contentType(MediaType.parseMediaType(imagen.formato().tipoDeContenido())).body(imagen.contenido());
	}

	@GetMapping("/{idEvento}")
	public EventoCatalogoResponse obtener(@PathVariable Long idEvento) {
		return EventoCatalogoResponse.from(catalogoService.obtener(idEvento));
	}

	@GetMapping("/{idEvento}/imagen")
	public ResponseEntity<byte[]> imagen(@PathVariable Long idEvento) {
		ImagenEvento imagen = catalogoService.leerImagen(idEvento);
		// Corto: un evento que deja de mostrarse tiene que dar 404 pronto (CU-05 RF-17)
		return ResponseEntity.ok().cacheControl(CacheControl.maxAge(CACHE_DE_IMAGEN).cachePublic())
				.contentType(MediaType.parseMediaType(imagen.formato().tipoDeContenido())).body(imagen.contenido());
	}
}
