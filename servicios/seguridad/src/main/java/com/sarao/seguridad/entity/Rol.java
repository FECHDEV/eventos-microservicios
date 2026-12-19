package com.sarao.seguridad.entity;

// El código que viaja en la API y en el JWT. Los del personal son las filas de la tabla rol (RolPersonal); CLIENTE no
// es una fila: es la cuenta que está en la tabla cliente (decisiones.md → usuario se separa en cliente, personal y rol).
// PERSONAL es Control de acceso: el código se conserva para no migrar datos (decisiones.md → Roles del personal)
public enum Rol {
	CLIENTE("Cliente"),
	ADMINISTRADOR("Administrador"),
	PERSONAL("Control de acceso"),
	ORGANIZADOR("Organizador de eventos"),
	CONTADOR("Contador");

	private final String nombre;

	Rol(String nombre) {
		this.nombre = nombre;
	}

	public String getNombre() {
		return nombre;
	}

	// El Cliente es la cuenta de quien compra; los demás son roles del personal
	public boolean esDelPersonal() {
		return this != CLIENTE;
	}
}
