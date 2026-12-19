package com.sarao.seguridad.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

import org.hibernate.annotations.DynamicUpdate;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// Lo común a toda cuenta y el inicio de sesión. Cada cuenta es cliente o personal, nunca las dos ni ninguna: solo la
// crean registrarCliente y crearPersonal, que guardan las dos filas juntas por cascada en una transacción
// (decisiones.md → usuario se separa en cliente, personal y rol)
@Entity
@Table(name = "usuario")
// Sin esto, guardar el nombre reescribe el hash leído antes y deshace un cambio de contraseña simultáneo
@DynamicUpdate
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_usuario")
	private Long idUsuario;

	@Column(nullable = false, length = 80)
	private String nombre;

	@Column(nullable = false, length = 80)
	private String apellido;

	// Binaria: con la colación de la base, josé@mail.com y jose@mail.com serían la misma cuenta. El valor ya llega normalizado
	@Column(nullable = false, unique = true, columnDefinition = "varchar(120) character set utf8mb4 collate utf8mb4_bin")
	private String correo;

	@Column(nullable = false, length = 255)
	private String contrasena;

	@Column(length = 20)
	private String telefono;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private EstadoCuenta estado;

	@Column(name = "fecha_registro", nullable = false)
	private LocalDateTime fechaRegistro;

	// Lado inverso: Hibernate lo carga siempre (no puede saber sin consultar si es nulo). Las consultas de listas lo
	// traen con join fetch para no hacer una consulta por fila
	@OneToOne(mappedBy = "usuario", cascade = CascadeType.ALL)
	private Cliente cliente;

	@OneToOne(mappedBy = "usuario", cascade = CascadeType.ALL)
	private Personal personal;

	public static Usuario registrarCliente(String nombre, String apellido, String correo, String contrasenaHash,
			String telefono, LocalDate fechaNacimiento, LocalDateTime fechaRegistro) {
		Usuario usuario = new Usuario();
		usuario.nombre = Objects.requireNonNull(nombre);
		usuario.apellido = Objects.requireNonNull(apellido);
		usuario.correo = normalizarCorreo(Objects.requireNonNull(correo));
		usuario.contrasena = Objects.requireNonNull(contrasenaHash);
		usuario.telefono = telefonoONulo(telefono);
		usuario.fechaRegistro = Objects.requireNonNull(fechaRegistro);
		usuario.estado = EstadoCuenta.ACTIVA;
		usuario.cliente = Cliente.de(usuario, fechaNacimiento);
		return usuario;
	}

	// El Administrador inicial: lo crea el despliegue, así que no tiene quién lo dio de alta
	public static Usuario crearAdministrador(String nombre, String apellido, String correo, String contrasenaHash,
			RolPersonal administrador, LocalDateTime fechaRegistro) {
		if (administrador.comoRol() != Rol.ADMINISTRADOR) {
			throw new IllegalArgumentException("El Administrador inicial tiene el rol ADMINISTRADOR");
		}
		return crearPersonal(nombre, apellido, correo, contrasenaHash, null, administrador, null, fechaRegistro);
	}

	// CU-09 RF-23: sin fecha de nacimiento, que solo pide el Cliente. RolPersonal no admite CLIENTE
	public static Usuario crearPersonal(String nombre, String apellido, String correo, String contrasenaHash,
			String telefono, RolPersonal rol, Usuario usuarioAlta, LocalDateTime fechaRegistro) {
		Usuario usuario = new Usuario();
		usuario.nombre = Objects.requireNonNull(nombre);
		usuario.apellido = Objects.requireNonNull(apellido);
		usuario.correo = normalizarCorreo(Objects.requireNonNull(correo));
		usuario.contrasena = Objects.requireNonNull(contrasenaHash);
		usuario.telefono = telefonoONulo(telefono);
		usuario.fechaRegistro = Objects.requireNonNull(fechaRegistro);
		usuario.estado = EstadoCuenta.ACTIVA;
		usuario.personal = Personal.de(usuario, rol, usuarioAlta, fechaRegistro);
		return usuario;
	}

	// El mismo código que antes guardaba la columna rol: la API, el JWT y las otras bases no cambian
	public Rol getRol() {
		if (personal != null) {
			return personal.getRol().comoRol();
		}
		if (cliente != null) {
			return Rol.CLIENTE;
		}
		throw new IllegalStateException("La cuenta " + idUsuario + " no es cliente ni personal");
	}

	// Solo el Cliente la tiene
	public LocalDate getFechaNacimiento() {
		return cliente == null ? null : cliente.getFechaNacimiento();
	}

	public boolean esDelPersonal() {
		return personal != null;
	}

	public static String normalizarCorreo(String correo) {
		return correo.strip().toLowerCase(Locale.ROOT);
	}

	public boolean estaActiva() {
		return estado == EstadoCuenta.ACTIVA;
	}

	public void cambiarContrasena(String contrasenaHash) {
		contrasena = Objects.requireNonNull(contrasenaHash);
	}

	public void actualizarDatos(String nombre, String apellido, String telefono) {
		this.nombre = Objects.requireNonNull(nombre);
		this.apellido = Objects.requireNonNull(apellido);
		this.telefono = telefonoONulo(telefono);
	}

	// Solo entre roles del personal: un cliente no pasa a ser del personal (CU-09 RF-25)
	public void asignarRol(RolPersonal rol) {
		if (personal == null) {
			throw new IllegalStateException("Un cliente no tiene rol del personal");
		}
		personal.cambiarRol(rol);
	}

	public void desactivar() {
		estado = EstadoCuenta.DESACTIVADA;
	}

	public void activar() {
		estado = EstadoCuenta.ACTIVA;
	}

	private static String telefonoONulo(String telefono) {
		return telefono == null || telefono.isBlank() ? null : telefono;
	}
}
