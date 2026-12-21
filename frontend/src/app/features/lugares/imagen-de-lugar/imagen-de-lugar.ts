import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';

import { EventosService } from '../../../core/api/eventos.service';

// La imagen de un lugar (CU-16 RF-8), como la del evento. El <img> no puede
// mandar el token, así que se trae como Blob y se muestra con una URL de
// objeto, que se libera al cambiar de lugar o al salir. Sin imagen, o si no llega
// (otra persona la quitó), queda el fondo neutro del contenedor.
@Component({
	selector: 'app-imagen-de-lugar',
	template: `
		@if (url(); as url) {
			<img [src]="url" [alt]="descripcion()" width="1600" height="900" />
		}
	`,
	styleUrl: './imagen-de-lugar.scss',
	changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ImagenDeLugar {
	readonly idLugar = input.required<number>();
	readonly tieneImagen = input.required<boolean>();
	// Vacía, la imagen es decorativa: en la lista el nombre ya está en la fila
	readonly descripcion = input('');
	// Sube cuando la imagen se reemplazó: el id es el mismo, pero hay que volver a
	// pedirla
	readonly version = input(0);

	private readonly recurso = inject(EventosService).imagenDeLugar(
		computed(() => (this.tieneImagen() ? this.idLugar() : null)),
	);
	protected readonly url = signal<string | null>(null);

	constructor() {
		effect(() => {
			if (this.version() > 0) {
				untracked(() => this.recurso.reload());
			}
		});

		// La URL de objeto es un recurso del navegador: se crea con el Blob y se
		// revoca cuando llega otro, cuando deja de haber uno o al destruirse
		effect((alLimpiar) => {
			const blob = this.recurso.hasValue() ? this.recurso.value() : undefined;
			if (blob === undefined) {
				this.url.set(null);
				return;
			}
			const url = URL.createObjectURL(blob);
			this.url.set(url);
			alLimpiar(() => URL.revokeObjectURL(url));
		});
	}
}
