import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { vi } from 'vitest';

import { EventosService } from '../../../core/api/eventos.service';
import { ErrorApi } from '../../../core/modelos/error-api';
import { DatosDeLugar, EventoResumen, Lugar, LugarDetalle } from '../../../core/modelos/evento';
import { LugarPage } from './lugar.page';

const JAZZ: EventoResumen = {
  idEvento: 5,
  nombre: 'Noche de jazz',
  fecha: '2026-10-04',
  horaInicio: '22:00:00',
  horaFin: '03:00:00',
  lugar: 'Teatro Municipal',
  idCategoria: 1,
  categoria: 'Concierto',
  estado: 'ACTIVO',
  ventaAbierta: true,
  tieneImagen: false,
};

// Como responde GET /api/eventos/lugares/3 (LugaresControllerTest)
const TEATRO: LugarDetalle = {
  idLugar: 3,
  nombre: 'Teatro Municipal',
  direccion: 'Calle Sucre 10',
  capacidad: 800,
  tieneImagen: false,
  eventos: [],
};

const RESPUESTA: Lugar = {
  idLugar: 3,
  nombre: 'Teatro Municipal',
  direccion: 'Calle Sucre 10',
  capacidad: 800,
  tieneImagen: false,
  cantidadEventos: 0,
};

class RecursoFalso<T> {
  readonly value = signal<T | undefined>(undefined);
  readonly error = signal<unknown>(undefined);
  readonly reload = vi.fn(() => true);
  hasValue(): boolean {
    return this.value() !== undefined;
  }
}

class EventosFalso {
  readonly recurso = new RecursoFalso<LugarDetalle>();
  creados: DatosDeLugar[] = [];
  editados: DatosDeLugar[] = [];
  borrados: number[] = [];
  subidas: File[] = [];
  respuesta: () => Promise<Lugar> = () => Promise.resolve(RESPUESTA);
  respuestaDeBorrado: () => Promise<void> = () => Promise.resolve();

  lugar() {
    return this.recurso;
  }
  imagenDeLugar() {
    return new RecursoFalso<Blob>();
  }
  crearLugar(datos: DatosDeLugar): Promise<Lugar> {
    this.creados.push(datos);
    return this.respuesta();
  }
  editarLugar(_id: number, datos: DatosDeLugar): Promise<Lugar> {
    this.editados.push(datos);
    return this.respuesta();
  }
  borrarLugar(id: number): Promise<void> {
    this.borrados.push(id);
    return this.respuestaDeBorrado();
  }
  subirImagenDeLugar(_id: number, archivo: File): Promise<Lugar> {
    this.subidas.push(archivo);
    return this.respuesta();
  }
  quitarImagenDeLugar(): Promise<Lugar> {
    return this.respuesta();
  }
}

function rechazo(codigo: string): ErrorApi {
  return { status: 409, detail: 'detalle', codigo };
}

describe('LugarPage (CU-16)', () => {
  let harness: RouterTestingHarness;
  let eventos: EventosFalso;

  async function abrir(url: string, lugar: LugarDetalle | null = TEATRO) {
    TestBed.resetTestingModule();
    eventos = new EventosFalso();
    if (lugar !== null) {
      eventos.recurso.value.set(lugar);
    }
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'lugares', children: [] },
          { path: 'lugares/nuevo', component: LugarPage },
          { path: 'lugares/:id', component: LugarPage },
          { path: 'eventos/:id', children: [] },
        ]),
        { provide: EventosService, useValue: eventos },
      ],
    });
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url, LugarPage);
    harness.fixture.autoDetectChanges();
    await harness.fixture.whenStable();
  }

  function pantalla(): HTMLElement {
    return harness.routeNativeElement as HTMLElement;
  }

  function texto(): string {
    return pantalla().textContent ?? '';
  }

  function campo(id: string): HTMLInputElement {
    return pantalla().querySelector<HTMLInputElement>('#' + id)!;
  }

  async function escribir(id: string, valor: string) {
    const control = campo(id);
    control.value = valor;
    control.dispatchEvent(new Event('input'));
    control.dispatchEvent(new Event('blur'));
    await harness.fixture.whenStable();
  }

  async function asentar() {
    await new Promise((seguir) => setTimeout(seguir, 0));
    await harness.fixture.whenStable();
  }

  async function enviar() {
    pantalla().querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await asentar();
  }

  function dialogo(): HTMLDialogElement {
    return pantalla().querySelector('dialog')!;
  }

  describe('alta (RF-3)', () => {
    it('crea el lugar y pasa a su ficha para subir la imagen', async () => {
      await abrir('/lugares/nuevo', null);
      const router = TestBed.inject(Router);

      expect(texto()).toContain('Nuevo lugar');
      await escribir('nombre', '  Teatro Municipal ');
      await escribir('direccion', 'Calle Sucre 10');
      await escribir('capacidad', '800');
      await enviar();

      expect(eventos.creados).toEqual([{ nombre: 'Teatro Municipal', direccion: 'Calle Sucre 10', capacidad: 800 }]);
      expect(router.url).toBe('/lugares/3');
    });

    it('no envía un nombre vacío ni una capacidad de 0', async () => {
      await abrir('/lugares/nuevo', null);

      await escribir('capacidad', '0');
      await enviar();

      expect(eventos.creados).toEqual([]);
      expect(texto()).toContain('Escribe el nombre del lugar.');
      expect(texto()).toContain('La capacidad es de 1 persona o más.');
      expect(document.activeElement).toBe(campo('nombre'));
    });

    it('un nombre repetido se avisa y el foco va al nombre (RF-4)', async () => {
      await abrir('/lugares/nuevo', null);
      eventos.respuesta = () => Promise.reject(rechazo('LUGAR_DUPLICADO'));

      await escribir('nombre', 'teatro municipal');
      await enviar();

      expect(texto()).toContain('Ya hay un lugar con ese nombre.');
      expect(document.activeElement).toBe(campo('nombre'));
    });

    it('en el alta no se muestran la imagen, los eventos ni el borrado', async () => {
      await abrir('/lugares/nuevo', null);

      expect(pantalla().querySelector('#imagen')).toBeNull();
      expect(texto()).not.toContain('Borrar lugar');
    });
  });

  describe('ficha (RF-2 y RF-5)', () => {
    it('carga los datos y guarda los cambios', async () => {
      await abrir('/lugares/3');

      expect(campo('nombre').value).toBe('Teatro Municipal');
      expect(campo('direccion').value).toBe('Calle Sucre 10');
      expect(campo('capacidad').value).toBe('800');

      await escribir('capacidad', '');
      await enviar();

      expect(eventos.editados).toEqual([{ nombre: 'Teatro Municipal', direccion: 'Calle Sucre 10', capacidad: null }]);
      expect(eventos.recurso.reload).toHaveBeenCalled();
      expect(texto()).toContain('Datos guardados.');
    });

    it('muestra los eventos que usan el lugar, con enlace a cada uno', async () => {
      await abrir('/lugares/3', { ...TEATRO, eventos: [JAZZ] });

      expect(texto()).toContain('Eventos en este lugar');
      expect(texto()).toContain('Noche de jazz');
      expect(texto()).toContain('Activo');
      expect(pantalla().querySelector('a[href="/eventos/5"]')).not.toBeNull();
    });

    it('un lugar que no existe lo dice', async () => {
      await abrir('/lugares/9', null);
      eventos.recurso.error.set(new HttpErrorResponse({ status: 404 }));
      await harness.fixture.whenStable();

      expect(texto()).toContain('Lugar no encontrado');
    });
  });

  describe('borrado (RF-6 y RF-7)', () => {
    it('con eventos no ofrece borrar y explica por qué', async () => {
      await abrir('/lugares/3', { ...TEATRO, eventos: [JAZZ] });

      expect(pantalla().querySelector('button.peligro')).toBeNull();
      expect(texto()).toContain('No se puede borrar mientras lo use algún evento.');
    });

    it('sin eventos borra después de confirmar y vuelve a la lista', async () => {
      await abrir('/lugares/3');
      const router = TestBed.inject(Router);

      pantalla().querySelector<HTMLButtonElement>('button.peligro')!.click();
      await harness.fixture.whenStable();
      expect(dialogo().hasAttribute('open')).toBe(true);
      dialogo().querySelector<HTMLButtonElement>('button.principal')!.click();
      await asentar();

      expect(eventos.borrados).toEqual([3]);
      expect(router.url).toBe('/lugares');
    });

    it('si mientras tanto un evento empezó a usarlo, avisa y recarga la ficha', async () => {
      await abrir('/lugares/3');
      eventos.respuestaDeBorrado = () => Promise.reject(rechazo('LUGAR_EN_USO'));

      pantalla().querySelector<HTMLButtonElement>('button.peligro')!.click();
      await harness.fixture.whenStable();
      dialogo().querySelector<HTMLButtonElement>('button.principal')!.click();
      await asentar();

      expect(texto()).toContain('Este lugar no se puede borrar: lo usa al menos un evento.');
      expect(eventos.recurso.reload).toHaveBeenCalled();
    });
  });

  describe('imagen (RF-8)', () => {
    async function elegirArchivo(archivo: File) {
      const control = campo('imagen');
      Object.defineProperty(control, 'files', { value: [archivo], configurable: true });
      control.dispatchEvent(new Event('change'));
      await asentar();
    }

    it('sube una imagen válida y recarga la ficha', async () => {
      await abrir('/lugares/3');
      const archivo = new File(['png'], 'foto.png', { type: 'image/png' });

      await elegirArchivo(archivo);

      expect(eventos.subidas).toEqual([archivo]);
      expect(texto()).toContain('Imagen guardada.');
      expect(eventos.recurso.reload).toHaveBeenCalled();
    });

    it('rechaza otro tipo de archivo sin subirlo', async () => {
      await abrir('/lugares/3');

      await elegirArchivo(new File(['gif'], 'foto.gif', { type: 'image/gif' }));

      expect(eventos.subidas).toEqual([]);
      expect(texto()).toContain('Elige una imagen JPG, PNG o WebP.');
    });
  });
});
