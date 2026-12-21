import { HttpErrorResponse } from '@angular/common/http';
import {
	ChangeDetectionStrategy,
	Component,
	computed,
	ElementRef,
	inject,
	linkedSignal,
	signal,
	viewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { form, FormField, submit } from '@angular/forms/signals';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { comoErrorApi } from '../../../core/api/autenticacion.service';
import { EventosService } from '../../../core/api/eventos.service';
import { mensajeDeError, mensajeDelCampo } from '../../../core/api/mensajes-error';
import { ConCambiosSinGuardar } from '../../../core/guards/cambios-sin-guardar.guard';
import { comoError, ErrorApi } from '../../../core/modelos/error-api';
import { Lugar, NOMBRES_DE_ESTADO_DE_EVENTO } from '../../../core/modelos/evento';
import { DialogoConfirmacion } from '../../../shared/dialogo-confirmacion/dialogo-confirmacion';
import { fechaCorta } from '../../../shared/formato/fechas';
import { cantidad } from '../../../shared/formato/precios';
import { iguales } from '../../../shared/formularios/iguales';
import {
	enfocarCampo,
	primerCampoConError,
	primerCampoRechazado,
} from '../../../shared/formularios/primer-campo-con-error';
import { idDeLaUrl } from '../../../shared/navegacion/id-de-la-url';
import { ImagenDeLugar } from '../imagen-de-lugar/imagen-de-lugar';
import { aDatos, aFormulario, CAMPOS_DEL_LUGAR, esquemaDelLugar, FormularioDeLugar } from './formulario-de-lugar';

// decisiones.md → Imagen del evento: las mismas reglas para el lugar. Se revisa
// antes de subir para avisar sin esperar al servidor; quien decide es el backend
const TIPOS_DE_IMAGEN = ['image/jpeg', 'image/png', 'image/webp'];
const BYTES_MAXIMOS_DE_IMAGEN = 2 * 1024 * 1024;

// La ficha de un lugar (CU-16 RF-2 a RF-9) y la pantalla de alta
// (/lugares/nuevo, RF-3). En el alta no hay id en la ruta: después de crear,
// se pasa a la ficha, donde se sube la imagen
@Component({
	selector: 'app-lugar',
	imports: [FormField, RouterLink, ImagenDeLugar, DialogoConfirmacion],
	templateUrl: './lugar.page.html',
	styleUrl: './lugar.page.scss',
	changeDetection: ChangeDetectionStrategy.OnPush,
	host: { '(window:beforeunload)': 'alCerrarLaPestana($event)' },
})
export class LugarPage implements ConCambiosSinGuardar {
	private readonly eventos = inject(EventosService);
	private readonly router = inject(Router);
	private readonly elemento = inject(ElementRef<HTMLElement>);
	private readonly dialogo = viewChild.required(DialogoConfirmacion);
	private readonly parametros = toSignal(inject(ActivatedRoute).paramMap, { requireSync: true });

	protected readonly esNuevo = computed(() => !this.parametros().has('id'));
	// Basura en la URL no llega al backend
	private readonly id = computed(() => idDeLaUrl(this.parametros().get('id')));
	protected readonly recurso = this.eventos.lugar(this.id);
	protected readonly lugar = computed(() => (this.recurso.hasValue() ? this.recurso.value() : undefined));
	// Uno que no existe (o que otra persona borró) responde 404
	protected readonly noEncontrado = computed(() => {
		const error = this.recurso.error();
		return !this.esNuevo() && (this.id() === null || (error instanceof HttpErrorResponse && error.status === 404));
	});
	protected readonly errorDeCarga = computed(() => {
		const error = this.recurso.error();
		return error === undefined || this.noEncontrado() ? '' : mensajeDeError(comoErrorApi(error));
	});

	// Los datos del lugar que muestra el formulario, comparados por valor: si cambia
	// solo la imagen, no se pierde lo que se estaba escribiendo
	private readonly datosDelLugar = computed(() => aFormulario(this.lugar()), {
		equal: (anteriores, nuevos) => iguales(anteriores, nuevos),
	});
	private readonly modelo = linkedSignal<FormularioDeLugar>(() => this.datosDelLugar());
	protected readonly formulario = form(this.modelo, esquemaDelLugar);

	protected readonly guardando = signal(false);
	private readonly error = signal<ErrorApi | null>(null);
	private readonly enviados = signal<FormularioDeLugar | null>(null);
	private readonly guardados = signal<FormularioDeLugar | null>(null);
	// La respuesta del backend describe lo que se envió: al corregir un dato deja de valer
	private readonly errorVigente = computed(() =>
		iguales(this.enviados(), this.formulario().value()) ? this.error() : null,
	);
	protected readonly aviso = computed(() => mensajeDeError(this.errorVigente()));
	protected readonly datosAlDia = computed(() => iguales(this.guardados(), this.formulario().value()));

	// --- Imagen ---
	protected readonly procesandoImagen = signal(false);
	protected readonly avisoDeImagen = signal('');
	protected readonly exitoDeImagen = signal('');
	protected readonly versionDeImagen = signal(0);

	// --- Borrado (RF-6 y RF-7) ---
	protected readonly borrando = signal(false);
	protected readonly avisoDeBorrado = signal('');

	protected readonly fecha = fechaCorta;
	protected readonly cantidad = cantidad;
	protected readonly nombresDeEstado = NOMBRES_DE_ESTADO_DE_EVENTO;

	// --- Cambios sin guardar ---

	private readonly referencia = computed(() => this.guardados() ?? this.datosDelLugar());
	// Borrar o «Cancelar» en el alta ya preguntaron con el diálogo
	private descartado = false;

	tieneCambiosSinGuardar(): boolean {
		return !this.descartado && !iguales(this.referencia(), this.formulario().value());
	}

	protected alCerrarLaPestana(evento: BeforeUnloadEvent): void {
		if (this.tieneCambiosSinGuardar()) {
			evento.preventDefault();
		}
	}

	protected mensaje(campo: keyof FormularioDeLugar): string {
		return mensajeDelCampo(this.formulario[campo](), campo, this.errorVigente());
	}

	protected async guardar(evento: Event): Promise<void> {
		evento.preventDefault();
		if (this.guardando()) {
			return;
		}
		this.error.set(null);
		this.enviados.set(null);
		this.guardados.set(null);
		this.guardando.set(true);

		await submit(this.formulario, {
			action: async (formulario) => {
				const enviados = formulario().value();
				try {
					const guardado = await this.escribir(enviados);
					this.alGuardar(enviados, guardado);
				} catch (error: unknown) {
					this.alFallar(enviados, comoError(error));
				}
				return undefined;
			},
		});

		this.guardando.set(false);

		if (this.formulario().invalid()) {
			const invalidos = Object.fromEntries(
				CAMPOS_DEL_LUGAR.map((campo) => [campo, this.formulario[campo]().invalid()]),
			) as Record<keyof FormularioDeLugar, boolean>;
			enfocarCampo(this.elemento.nativeElement, primerCampoConError(CAMPOS_DEL_LUGAR, invalidos));
		}
	}

	// Solo en el alta: sin nada escrito vuelve directo; con datos, confirma antes
	protected async cancelar(): Promise<void> {
		if (this.tieneCambiosSinGuardar()) {
			const confirmado = await this.dialogo().abrir({
				titulo: 'Descartar el lugar',
				mensaje: 'Lo que escribiste no se va a guardar.',
				confirmar: 'Descartar',
				desistir: 'Seguir editando',
			});
			if (!confirmado) {
				return;
			}
			this.descartado = true;
		}
		void this.router.navigate(['/lugares']);
	}

	// RF-6 y RF-7: el botón solo se ofrece sin eventos; si mientras tanto alguien
	// usó el lugar, el backend responde LUGAR_EN_USO y se recarga la ficha
	protected async borrar(): Promise<void> {
		const lugar = this.lugar();
		if (lugar === undefined || this.borrando()) {
			return;
		}
		const confirmado = await this.dialogo().abrir({
			titulo: 'Borrar lugar',
			mensaje: `${lugar.nombre} se borra para siempre, con su imagen.`,
			confirmar: 'Borrar',
		});
		if (!confirmado) {
			return;
		}
		this.borrando.set(true);
		this.avisoDeBorrado.set('');
		try {
			await this.eventos.borrarLugar(lugar.idLugar);
			this.descartado = true;
			void this.router.navigate(['/lugares']);
		} catch (error: unknown) {
			const problema = comoError(error);
			this.avisoDeBorrado.set(mensajeDeError(problema));
			if (problema.codigo === 'LUGAR_EN_USO') {
				this.recurso.reload();
			}
		} finally {
			this.borrando.set(false);
		}
	}

	protected async alElegirImagen(control: HTMLInputElement): Promise<void> {
		const archivo = control.files?.[0];
		// El mismo archivo se puede volver a elegir después de un error
		control.value = '';
		const lugar = this.lugar();
		if (archivo === undefined || lugar === undefined || this.procesandoImagen()) {
			return;
		}
		this.avisoDeImagen.set('');
		this.exitoDeImagen.set('');
		if (!TIPOS_DE_IMAGEN.includes(archivo.type)) {
			this.avisoDeImagen.set('Elige una imagen JPG, PNG o WebP.');
			return;
		}
		if (archivo.size > BYTES_MAXIMOS_DE_IMAGEN) {
			this.avisoDeImagen.set('La imagen pesa más de 2 MB. Elige una más liviana.');
			return;
		}
		await this.cambiarImagen(() => this.eventos.subirImagenDeLugar(lugar.idLugar, archivo), 'Imagen guardada.');
	}

	protected async quitarImagen(): Promise<void> {
		const lugar = this.lugar();
		if (lugar === undefined || this.procesandoImagen()) {
			return;
		}
		const confirmado = await this.dialogo().abrir({
			titulo: 'Quitar imagen',
			mensaje: `${lugar.nombre} quedará sin imagen; en las pantallas se verá un fondo neutro.`,
			confirmar: 'Quitar',
		});
		if (confirmado) {
			await this.cambiarImagen(() => this.eventos.quitarImagenDeLugar(lugar.idLugar), 'Imagen quitada.');
		}
	}

	private escribir(formulario: FormularioDeLugar): Promise<Lugar> {
		const lugar = this.lugar();
		const datos = aDatos(formulario);
		return lugar === undefined ? this.eventos.crearLugar(datos) : this.eventos.editarLugar(lugar.idLugar, datos);
	}

	private alGuardar(enviados: FormularioDeLugar, guardado: Lugar): void {
		this.guardados.set(enviados);
		if (this.esNuevo()) {
			// A la ficha del lugar nuevo, donde se le puede subir la imagen
			void this.router.navigate(['/lugares', guardado.idLugar]);
			return;
		}
		this.recurso.reload();
	}

	private alFallar(enviados: FormularioDeLugar, problema: ErrorApi): void {
		this.enviados.set(enviados);
		this.error.set(problema);
		// Un nombre repetido se corrige en el campo nombre
		const campo = problema.codigo === 'LUGAR_DUPLICADO' ? 'nombre' : primerCampoRechazado(CAMPOS_DEL_LUGAR, problema.errores);
		enfocarCampo(this.elemento.nativeElement, campo);
	}

	private async cambiarImagen(operacion: () => Promise<Lugar>, exito: string): Promise<void> {
		this.procesandoImagen.set(true);
		this.avisoDeImagen.set('');
		this.exitoDeImagen.set('');
		try {
			await operacion();
			this.versionDeImagen.update((version) => version + 1);
			this.recurso.reload();
			this.exitoDeImagen.set(exito);
		} catch (error: unknown) {
			this.avisoDeImagen.set(mensajeDeError(comoError(error)));
		} finally {
			this.procesandoImagen.set(false);
		}
	}
}
