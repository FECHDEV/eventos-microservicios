import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { form } from '@angular/forms/signals';

import { aDatos, aFormulario, esquemaDelLugar, FormularioDeLugar } from './formulario-de-lugar';

describe('formulario de lugar (CU-16 RF-3)', () => {
  function validar(valores: Partial<FormularioDeLugar>) {
    return TestBed.runInInjectionContext(() =>
      form(signal<FormularioDeLugar>({ nombre: 'Teatro', direccion: '', capacidad: '', ...valores }), esquemaDelLugar),
    );
  }

  it('carga un lugar con sus datos opcionales vacíos como texto', () => {
    expect(aFormulario(undefined)).toEqual({ nombre: '', direccion: '', capacidad: '' });
    expect(
      aFormulario({ idLugar: 3, nombre: 'Teatro', direccion: null, capacidad: 800, tieneImagen: false, eventos: [] }),
    ).toEqual({ nombre: 'Teatro', direccion: '', capacidad: '800' });
  });

  it('envía los vacíos como null y quita los espacios de los extremos', () => {
    expect(aDatos({ nombre: '  Teatro ', direccion: '  ', capacidad: '' })).toEqual({
      nombre: 'Teatro',
      direccion: null,
      capacidad: null,
    });
    expect(aDatos({ nombre: 'Teatro', direccion: ' Calle Sucre 10 ', capacidad: '800' })).toEqual({
      nombre: 'Teatro',
      direccion: 'Calle Sucre 10',
      capacidad: 800,
    });
  });

  it('pide el nombre y lo acepta hasta 200 caracteres', () => {
    expect(validar({ nombre: '' }).nombre().invalid()).toBe(true);
    expect(validar({ nombre: '   ' }).nombre().invalid()).toBe(true);
    expect(validar({ nombre: 'a'.repeat(201) }).nombre().invalid()).toBe(true);
    expect(validar({ nombre: 'a'.repeat(200) }).nombre().invalid()).toBe(false);
  });

  it('la capacidad es opcional y, si se escribe, de 1 o más', () => {
    expect(validar({ capacidad: '' }).capacidad().invalid()).toBe(false);
    expect(validar({ capacidad: '1' }).capacidad().invalid()).toBe(false);
    expect(validar({ capacidad: '0' }).capacidad().invalid()).toBe(true);
    expect(validar({ capacidad: '-5' }).capacidad().invalid()).toBe(true);
    expect(validar({ capacidad: '12a' }).capacidad().invalid()).toBe(true);
  });

  it('la dirección admite hasta 200 caracteres', () => {
    expect(validar({ direccion: 'a'.repeat(201) }).direccion().invalid()).toBe(true);
    expect(validar({ direccion: 'a'.repeat(200) }).direccion().invalid()).toBe(false);
  });
});
