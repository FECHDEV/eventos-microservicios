package com.sarao.eventos.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.sarao.eventos.exception.ImagenDemasiadoGrandeException;
import com.sarao.eventos.exception.ImagenInvalidaException;
import lombok.RequiredArgsConstructor;

// Las reglas de una imagen subida, iguales para el evento y para el lugar (decisiones.md → Imagen del evento): hasta 2
// MB, jpg, png o webp por su contenido, y el archivo sobrante se borra según cómo termine la transacción
@Component
@RequiredArgsConstructor
public class ImagenesSubidas {

	// El límite de multipart (application.properties) es el mismo: esta comprobación cubre al servicio aunque alguien
	// cambie esa propiedad
	public static final int BYTES_MAXIMOS = 2 * 1024 * 1024;

	private final AlmacenImagenes almacenImagenes;

	// Valida y guarda el archivo; devuelve el nombre generado
	public String guardar(byte[] contenido) {
		if (contenido.length > BYTES_MAXIMOS) {
			throw new ImagenDemasiadoGrandeException();
		}
		FormatoImagen formato = FormatoImagen.detectar(contenido).orElseThrow(ImagenInvalidaException::new);
		return almacenImagenes.guardar(contenido, formato);
	}

	// El archivo sobrante depende de cómo termina la transacción: si se confirma, sobra el que se dejó de usar; si se
	// revierte, sigue el anterior y sobra el recién guardado. Borrar antes de saberlo, o con un final desconocido,
	// podría dejar una fila apuntando a un archivo que ya no existe
	public void borrarAlTerminar(String siSeConfirma, String siSeRevierte) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int estado) {
				String sobrante = switch (estado) {
					case STATUS_COMMITTED -> siSeConfirma;
					case STATUS_ROLLED_BACK -> siSeRevierte;
					default -> null;
				};
				if (sobrante != null) {
					almacenImagenes.borrar(sobrante);
				}
			}
		});
	}
}
