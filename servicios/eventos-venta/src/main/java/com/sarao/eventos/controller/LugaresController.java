package com.sarao.eventos.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.sarao.eventos.dto.LugarDetalleResponse;
import com.sarao.eventos.dto.LugarRequest;
import com.sarao.eventos.dto.LugarResponse;
import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.service.GestionLugaresService;
import com.sarao.eventos.service.ImagenEvento;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// CU-16 Gestionar lugares, y la lista para el autocompletado del formulario del evento (CU-10 RF-35). Bajo
// /api/eventos/**: Administrador y Organizador (SecurityConfig). Spring prefiere la ruta literal «lugares» a
// /api/eventos/{idEvento}
@RestController
@RequestMapping("/api/eventos/lugares")
@RequiredArgsConstructor
public class LugaresController {

	private final GestionLugaresService gestionLugares;

	@GetMapping
	public List<LugarResponse> listar() {
		return gestionLugares.listar().stream().map(LugarResponse::from).toList();
	}

	@GetMapping("/{idLugar}")
	public LugarDetalleResponse obtener(@PathVariable Long idLugar) {
		return LugarDetalleResponse.from(gestionLugares.obtener(idLugar));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public LugarResponse crear(@Valid @RequestBody LugarRequest solicitud) {
		return LugarResponse.from(gestionLugares.crear(solicitud), 0);
	}

	@PutMapping("/{idLugar}")
	public LugarResponse editar(@PathVariable Long idLugar, @Valid @RequestBody LugarRequest solicitud) {
		return conCantidad(gestionLugares.editar(idLugar, solicitud));
	}

	@DeleteMapping("/{idLugar}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void borrar(@PathVariable Long idLugar) {
		gestionLugares.borrar(idLugar);
	}

	// El nombre y el tipo que declara el archivo se descartan: el formato sale de su contenido
	@PostMapping(path = "/{idLugar}/imagen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public LugarResponse cambiarImagen(@PathVariable Long idLugar, @RequestPart("imagen") MultipartFile imagen)
			throws IOException {
		return conCantidad(gestionLugares.cambiarImagen(idLugar, imagen.getBytes()));
	}

	@DeleteMapping("/{idLugar}/imagen")
	public LugarResponse quitarImagen(@PathVariable Long idLugar) {
		return conCantidad(gestionLugares.quitarImagen(idLugar));
	}

	@GetMapping("/{idLugar}/imagen")
	public ResponseEntity<byte[]> imagen(@PathVariable Long idLugar) {
		ImagenEvento imagen = gestionLugares.leerImagen(idLugar);
		return ResponseEntity.ok().contentType(MediaType.parseMediaType(imagen.formato().tipoDeContenido()))
				.body(imagen.contenido());
	}

	private LugarResponse conCantidad(Lugar lugar) {
		return LugarResponse.from(lugar, gestionLugares.cantidadEventos(lugar.getIdLugar()));
	}
}
