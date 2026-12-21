package com.sarao.eventos.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sarao.eventos.dto.LugarRequest;
import com.sarao.eventos.entity.Lugar;
import com.sarao.eventos.exception.ImagenNoEncontradaException;
import com.sarao.eventos.exception.LugarDuplicadoException;
import com.sarao.eventos.exception.LugarEnUsoException;
import com.sarao.eventos.exception.LugarNoEncontradoException;
import com.sarao.eventos.repository.EventoRepository;
import com.sarao.eventos.repository.LugarRepository;
import lombok.RequiredArgsConstructor;

// CU-16 Gestionar lugares: lista, ficha con sus eventos, alta, edición, borrado e imagen. El formulario del evento
// también crea lugares (Lugares.resolver, CU-10 RF-31 a RF-35)
@Service
@RequiredArgsConstructor
public class GestionLugaresService {

	private static final String SIN_IMAGEN = "El lugar no tiene imagen.";

	private final LugarRepository lugarRepository;
	private final EventoRepository eventoRepository;
	private final AlmacenImagenes almacenImagenes;
	private final ImagenesSubidas imagenesSubidas;

	// RF-1: ordenados por nombre, con cuántos eventos usan cada uno
	@Transactional(readOnly = true)
	public List<LugarConEventos> listar() {
		Map<Long, Long> cantidades = eventoRepository.contarPorLugar().stream()
				.collect(Collectors.toMap(fila -> (Long) fila[0], fila -> (Long) fila[1]));
		return lugarRepository.findAllByOrderByNombreAsc().stream()
				.map(lugar -> new LugarConEventos(lugar, cantidades.getOrDefault(lugar.getIdLugar(), 0L))).toList();
	}

	// RF-2
	@Transactional(readOnly = true)
	public LugarConSusEventos obtener(Long idLugar) {
		Lugar lugar = lugarRepository.findById(idLugar).orElseThrow(LugarNoEncontradoException::new);
		return new LugarConSusEventos(lugar, eventoRepository.findByLugarIdLugarOrderByFechaDescHoraInicioDesc(idLugar));
	}

	// RF-3 y RF-4. El nombre llega validado (LugarRequest); el índice único resuelve dos altas iguales a la vez
	@Transactional
	public Lugar crear(LugarRequest solicitud) {
		Lugar lugar = Lugar.nuevo(solicitud.nombre(), solicitud.direccion(), solicitud.capacidad());
		if (lugarRepository.buscarPorNombre(lugar.getNombre()).isPresent()) {
			throw new LugarDuplicadoException();
		}
		try {
			return lugarRepository.saveAndFlush(lugar);
		} catch (DataIntegrityViolationException e) {
			throw new LugarDuplicadoException();
		}
	}

	// RF-5: los eventos que lo usan muestran los datos nuevos
	@Transactional
	public Lugar editar(Long idLugar, LugarRequest solicitud) {
		Lugar lugar = buscarConBloqueo(idLugar);
		if (lugarRepository.existeOtroConNombre(solicitud.nombre().strip(), idLugar)) {
			throw new LugarDuplicadoException();
		}
		lugar.actualizar(solicitud.nombre(), solicitud.direccion(), solicitud.capacidad());
		try {
			lugarRepository.flush();
		} catch (DataIntegrityViolationException e) {
			throw new LugarDuplicadoException();
		}
		return lugar;
	}

	// RF-6 y RF-7: solo si ningún evento lo usa. La llave foránea de evento cubre a uno que se guarde a la vez
	@Transactional
	public void borrar(Long idLugar) {
		Lugar lugar = buscarConBloqueo(idLugar);
		long cantidadEventos = eventoRepository.countByLugarIdLugar(idLugar);
		if (cantidadEventos > 0) {
			throw new LugarEnUsoException(cantidadEventos);
		}
		try {
			lugarRepository.delete(lugar);
			lugarRepository.flush();
		} catch (DataIntegrityViolationException e) {
			throw new LugarEnUsoException(eventoRepository.countByLugarIdLugar(idLugar));
		}
		if (lugar.tieneImagen()) {
			imagenesSubidas.borrarAlTerminar(lugar.getImagen(), null);
		}
	}

	// RF-8: las mismas reglas que la imagen del evento (ImagenesSubidas)
	@Transactional
	public Lugar cambiarImagen(Long idLugar, byte[] contenido) {
		Lugar lugar = buscarConBloqueo(idLugar);
		String nueva = imagenesSubidas.guardar(contenido);
		String anterior = lugar.cambiarImagen(nueva);
		imagenesSubidas.borrarAlTerminar(anterior, nueva);
		return lugar;
	}

	@Transactional
	public Lugar quitarImagen(Long idLugar) {
		Lugar lugar = buscarConBloqueo(idLugar);
		String anterior = lugar.quitarImagen();
		imagenesSubidas.borrarAlTerminar(anterior, null);
		return lugar;
	}

	// RF-9: la imagen es pública, también para el detalle del evento en el catálogo (CU-05 RF-25)
	@Transactional(readOnly = true)
	public ImagenEvento leerImagen(Long idLugar) {
		Lugar lugar = lugarRepository.findById(idLugar).orElseThrow(LugarNoEncontradoException::new);
		String nombre = lugar.getImagen();
		if (nombre == null) {
			throw new ImagenNoEncontradaException(SIN_IMAGEN);
		}
		byte[] contenido = almacenImagenes.leer(nombre).orElseThrow(() -> new ImagenNoEncontradaException(SIN_IMAGEN));
		return new ImagenEvento(contenido, FormatoImagen.deArchivo(nombre));
	}

	// La cantidad de eventos de un lugar recién creado o editado, para la respuesta
	@Transactional(readOnly = true)
	public long cantidadEventos(Long idLugar) {
		return eventoRepository.countByLugarIdLugar(idLugar);
	}

	private Lugar buscarConBloqueo(Long idLugar) {
		return lugarRepository.findConBloqueoByIdLugar(idLugar).orElseThrow(LugarNoEncontradoException::new);
	}
}
