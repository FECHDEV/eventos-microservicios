package com.sarao.seguridad.service;

import java.util.Arrays;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sarao.seguridad.entity.Rol;
import com.sarao.seguridad.entity.RolPersonal;
import com.sarao.seguridad.repository.RolPersonalRepository;
import lombok.RequiredArgsConstructor;

// Carga al arrancar las cuatro filas fijas de la tabla rol, antes que el Administrador inicial. Es idempotente: solo
// inserta las que faltan (decisiones.md → usuario se separa en cliente, personal y rol)
@Service
@Order(1)
@RequiredArgsConstructor
public class CatalogoDeRoles implements ApplicationRunner {

	private final RolPersonalRepository rolPersonalRepository;

	@Override
	@Transactional
	public void run(ApplicationArguments argumentos) {
		Arrays.stream(Rol.values()).filter(Rol::esDelPersonal)
				.filter(rol -> rolPersonalRepository.findByCodigo(rol.name()).isEmpty())
				.forEach(rol -> rolPersonalRepository.save(RolPersonal.de(rol)));
	}
}
