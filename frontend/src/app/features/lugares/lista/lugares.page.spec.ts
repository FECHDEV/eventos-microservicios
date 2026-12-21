import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { vi } from 'vitest';

import { EventosService } from '../../../core/api/eventos.service';
import { Lugar } from '../../../core/modelos/evento';
import { cantidad } from '../../../shared/formato/precios';
import { LugaresPage } from './lugares.page';

// Como responde GET /api/eventos/lugares (LugaresControllerTest)
const LUGARES: Lugar[] = [
  { idLugar: 4, nombre: 'Coliseo R1', direccion: 'Av. Busch', capacidad: 5000, tieneImagen: false, cantidadEventos: 0 },
  {
    idLugar: 3,
    nombre: 'Teatro Municipal',
    direccion: 'Calle Sucre 10',
    capacidad: null,
    tieneImagen: false,
    cantidadEventos: 2,
  },
];

class RecursoFalso<T> {
  readonly value = signal<T | undefined>(undefined);
  readonly error = signal<unknown>(undefined);
  readonly reload = vi.fn(() => true);
  hasValue(): boolean {
    return this.value() !== undefined;
  }
}

class EventosFalso {
  readonly recurso = new RecursoFalso<Lugar[]>();
  lugares() {
    return this.recurso;
  }
  imagenDeLugar() {
    return new RecursoFalso<Blob>();
  }
}

describe('LugaresPage (CU-16 RF-1 y RF-10)', () => {
  let harness: RouterTestingHarness;
  let eventos: EventosFalso;

  async function abrir(lugares: Lugar[] | null = LUGARES) {
    eventos = new EventosFalso();
    if (lugares !== null) {
      eventos.recurso.value.set(lugares);
    }
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'lugares', component: LugaresPage },
          { path: 'lugares/:id', children: [] },
        ]),
        { provide: EventosService, useValue: eventos },
      ],
    });
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/lugares', LugaresPage);
    harness.fixture.autoDetectChanges();
    await harness.fixture.whenStable();
  }

  function pantalla(): HTMLElement {
    return harness.routeNativeElement as HTMLElement;
  }

  function filas(): string[] {
    return [...pantalla().querySelectorAll('tbody tr')].map((fila) => fila.textContent ?? '');
  }

  async function buscar(texto: string) {
    const control = pantalla().querySelector<HTMLInputElement>('#buscar-lugar')!;
    control.value = texto;
    control.dispatchEvent(new Event('input'));
    await harness.fixture.whenStable();
  }

  it('lista los lugares con su dirección, capacidad y cuántos eventos los usan', async () => {
    await abrir();

    expect(filas()).toHaveLength(2);
    expect(filas()[0]).toContain('Coliseo R1');
    expect(filas()[0]).toContain('Av. Busch');
    expect(filas()[0]).toContain(cantidad(5000));
    expect(filas()[1]).toContain('Teatro Municipal');
    expect(filas()[1]).toContain('—');
    expect(filas()[1]).toContain('2');
    expect(pantalla().querySelector('a[href="/lugares/3"]')).not.toBeNull();
    expect(pantalla().querySelector('a[href="/lugares/nuevo"]')).not.toBeNull();
  });

  it('el buscador filtra por nombre o dirección, sin distinguir mayúsculas ni tildes', async () => {
    await abrir();

    await buscar('TEATRO');
    expect(filas()).toHaveLength(1);
    expect(filas()[0]).toContain('Teatro Municipal');

    await buscar('busch');
    expect(filas()).toHaveLength(1);
    expect(filas()[0]).toContain('Coliseo R1');

    await buscar('colíseo');
    expect(filas()).toHaveLength(1);

    await buscar('estadio');
    expect(filas()).toHaveLength(0);
    expect(pantalla().textContent).toContain('Ningún lugar coincide con «estadio»');
  });

  it('sin lugares lo dice y explica cómo se crean', async () => {
    await abrir([]);

    expect(pantalla().textContent).toContain('Todavía no hay lugares');
    expect(pantalla().querySelector('table')).toBeNull();
  });

  it('si la carga falla se puede reintentar', async () => {
    await abrir(null);
    eventos.recurso.error.set(new Error('red'));
    await harness.fixture.whenStable();

    pantalla().querySelector<HTMLButtonElement>('.tarjeta-error button')!.click();

    expect(eventos.recurso.reload).toHaveBeenCalled();
  });
});
