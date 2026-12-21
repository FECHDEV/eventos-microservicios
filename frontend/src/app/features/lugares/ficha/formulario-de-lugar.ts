import { maxLength, required, schema, validate } from '@angular/forms/signals';

import { DatosDeLugar, LugarDetalle } from '../../../core/modelos/evento';
import { sinEspaciosSolos } from '../../../shared/formularios/reglas-de-campo';

// El formulario de un lugar (CU-16 RF-3). Todos los campos son texto, como los
// dan los controles: la dirección y la capacidad vacías son «sin dato»
export interface FormularioDeLugar {
	nombre: string;
	direccion: string;
	capacidad: string;
}

// El orden en que aparecen en pantalla: el foco va al primero que falle
export const CAMPOS_DEL_LUGAR: readonly (keyof FormularioDeLugar)[] = ['nombre', 'direccion', 'capacidad'];

export function aFormulario(lugar: LugarDetalle | undefined): FormularioDeLugar {
	return {
		nombre: lugar?.nombre ?? '',
		direccion: lugar?.direccion ?? '',
		capacidad: lugar?.capacidad == null ? '' : String(lugar.capacidad),
	};
}

export function aDatos(formulario: FormularioDeLugar): DatosDeLugar {
	return {
		nombre: formulario.nombre.trim(),
		direccion: formulario.direccion.trim() === '' ? null : formulario.direccion.trim(),
		capacidad: formulario.capacidad === '' ? null : Number(formulario.capacidad),
	};
}

// Las reglas de LugarRequest, para avisar antes de enviar. Quien decide sigue
// siendo el backend, que además no repite nombres (RF-4)
export const esquemaDelLugar = schema<FormularioDeLugar>((ruta) => {
	required(ruta.nombre, { message: 'Escribe el nombre del lugar.' });
	sinEspaciosSolos(ruta.nombre, 'Escribe el nombre del lugar.');
	maxLength(ruta.nombre, 200, { message: 'El nombre admite hasta 200 caracteres.' });
	maxLength(ruta.direccion, 200, { message: 'La dirección admite hasta 200 caracteres.' });
	// Vacía es «sin dato»; con valor, 1 o más. Es informativa: no limita la venta
	validate(ruta.capacidad, ({ value }) =>
		value() === '' || (/^\d{1,9}$/.test(value()) && Number(value()) >= 1)
			? null
			: { kind: 'capacidad', message: 'La capacidad es de 1 persona o más.' },
	);
});
