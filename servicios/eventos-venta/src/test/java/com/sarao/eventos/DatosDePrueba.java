package com.sarao.eventos;

import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import com.sarao.eventos.entity.CategoriaEvento;
import com.sarao.eventos.entity.Evento;
import com.sarao.eventos.entity.Lugar;

// Lugar y categoría para armar eventos en las pruebas (HU-26)
public final class DatosDePrueba {

	private DatosDePrueba() {
	}

	public static Lugar lugar(String nombre) {
		return Lugar.nuevo(nombre, null, null);
	}

	public static CategoriaEvento concierto() {
		return CategoriaEvento.de("Concierto");
	}

	// Guarda el evento con su lugar y su categoría. Un lugar o una categoría con el mismo nombre que otra ya guardada
	// se reemplaza por la guardada, como hace Lugares.resolver
	public static Evento persistir(TestEntityManager em, Evento evento) {
		org.springframework.test.util.ReflectionTestUtils.setField(evento, "lugar", guardado(em, evento.getLugar()));
		org.springframework.test.util.ReflectionTestUtils.setField(evento, "categoria",
				guardada(em, evento.getCategoria()));
		return em.persist(evento);
	}

	private static Lugar guardado(TestEntityManager em, Lugar lugar) {
		if (lugar.getIdLugar() != null) {
			return lugar;
		}
		return em.getEntityManager()
				.createQuery("select l from Lugar l where lower(l.nombre) = lower(:nombre)", Lugar.class)
				.setParameter("nombre", lugar.getNombre()).getResultStream().findFirst()
				.orElseGet(() -> em.persist(lugar));
	}

	private static CategoriaEvento guardada(TestEntityManager em, CategoriaEvento categoria) {
		if (categoria.getIdCategoria() != null) {
			return categoria;
		}
		return em.getEntityManager()
				.createQuery("select c from CategoriaEvento c where c.nombre = :nombre", CategoriaEvento.class)
				.setParameter("nombre", categoria.getNombre()).getResultStream().findFirst()
				.orElseGet(() -> em.persist(categoria));
	}
}
