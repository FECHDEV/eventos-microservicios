import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { Postergacion } from '../../../core/modelos/evento';
import { fechaCorta, horaCorta } from '../../../shared/formato/fechas';

// El historial de postergaciones de un evento (CU-12 RF-36), de la más antigua a
// la más reciente, como lo manda el backend. Sin postergaciones no muestra nada
@Component({
	selector: 'app-historial-de-postergaciones',
	templateUrl: './historial-de-postergaciones.html',
	styleUrl: './historial-de-postergaciones.scss',
	changeDetection: ChangeDetectionStrategy.OnPush,
})
export class HistorialDePostergaciones {
	readonly postergaciones = input.required<Postergacion[]>();

	protected readonly fecha = fechaCorta;

	// AAAA-MM-DDTHH:mm:ss → la fecha y la hora cortas
	protected momento(fechaHora: string): string {
		return `${fechaCorta(fechaHora.slice(0, 10))}, ${horaCorta(fechaHora.slice(11, 19))}`;
	}
}
