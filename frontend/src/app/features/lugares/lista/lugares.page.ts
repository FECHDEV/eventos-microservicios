import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { comoErrorApi } from '../../../core/api/autenticacion.service';
import { EventosService } from '../../../core/api/eventos.service';
import { mensajeDeError } from '../../../core/api/mensajes-error';
import { cantidad } from '../../../shared/formato/precios';
import { ImagenDeLugar } from '../imagen-de-lugar/imagen-de-lugar';

// La lista de CU-16 (RF-1): todos los lugares, con cuántos eventos usan cada
// uno. Son pocos, así que llegan juntos y el buscador filtra en la pantalla
// (RF-10), sin distinguir mayúsculas ni tildes
@Component({
	selector: 'app-lugares',
	imports: [RouterLink, ImagenDeLugar],
	templateUrl: './lugares.page.html',
	styleUrl: './lugares.page.scss',
	changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LugaresPage {
	protected readonly recurso = inject(EventosService).lugares();
	protected readonly lugares = computed(() => (this.recurso.hasValue() ? (this.recurso.value() ?? []) : undefined));
	protected readonly errorDeCarga = computed(() => {
		const error = this.recurso.error();
		return error === undefined ? '' : mensajeDeError(comoErrorApi(error));
	});

	protected readonly busqueda = signal('');
	protected readonly visibles = computed(() => {
		const texto = normalizar(this.busqueda());
		const lugares = this.lugares() ?? [];
		return texto === ''
			? lugares
			: lugares.filter((lugar) => normalizar(`${lugar.nombre} ${lugar.direccion ?? ''}`).includes(texto));
	});

	protected readonly cantidad = cantidad;
}

function normalizar(texto: string): string {
	return texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLocaleLowerCase('es').trim();
}
