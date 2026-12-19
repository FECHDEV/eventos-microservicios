import { Evento } from '../../../core/modelos/evento';
import { aDatos, aFormulario, FORMULARIO_VACIO, mismoLugar } from './formulario-de-evento';

const JAZZ: Evento = {
  idEvento: 5,
  nombre: 'Noche de jazz',
  descripcion: 'Cuarteto',
  fecha: '2026-10-04',
  fechaOriginal: null,
  horaInicio: '22:00:00',
  horaFin: '03:00:00',
  lugar: 'Teatro Municipal',
  idCategoria: 1,
  categoria: 'Concierto',
  postergaciones: [],
  restriccionEdad: 18,
  limiteCompra: 4,
  estado: 'BORRADOR',
  ventaAbierta: false,
  tieneImagen: false,
};

describe('aFormulario', () => {
  // Las horas del backend traen segundos; el <input type="time"> usa HH:mm
  it('lleva el evento al formulario', () => {
    expect(aFormulario(JAZZ)).toEqual({
      nombre: 'Noche de jazz',
      descripcion: 'Cuarteto',
      idCategoria: '1',
      fecha: '2026-10-04',
      horaInicio: '22:00',
      horaFin: '03:00',
      lugar: 'Teatro Municipal',
      direccionLugar: '',
      capacidadLugar: '',
      restriccionEdad: '18',
      limiteCompra: '4',
    });
  });

  // Sin restricción ni límite, los campos quedan vacíos (CU-10 FA-02 y FA-03)
  it('sin restricción ni límite deja los campos vacíos', () => {
    const formulario = aFormulario({ ...JAZZ, descripcion: null, restriccionEdad: null, limiteCompra: null });

    expect(formulario.descripcion).toBe('');
    expect(formulario.restriccionEdad).toBe('');
    expect(formulario.limiteCompra).toBe('');
  });

  it('sin evento es el formulario vacío', () => {
    expect(aFormulario(undefined)).toEqual(FORMULARIO_VACIO);
  });
});

describe('aDatos', () => {
  it('lleva el formulario a lo que espera el backend', () => {
    expect(aDatos(aFormulario(JAZZ))).toEqual({
      nombre: 'Noche de jazz',
      descripcion: 'Cuarteto',
      fecha: '2026-10-04',
      horaInicio: '22:00',
      horaFin: '03:00',
      lugar: 'Teatro Municipal',
      idCategoria: 1,
      direccionLugar: null,
      capacidadLugar: null,
      restriccionEdad: 18,
      limiteCompra: 4,
    });
  });

  // Vacíos significan «sin restricción» y «sin límite»: viajan como null
  it('los campos opcionales vacíos viajan como null', () => {
    const datos = aDatos({ ...aFormulario(JAZZ), descripcion: '   ', restriccionEdad: '', limiteCompra: '' });

    expect(datos.descripcion).toBeNull();
    expect(datos.restriccionEdad).toBeNull();
    expect(datos.limiteCompra).toBeNull();
  });
});

// CU-10 RF-30 a RF-32 (HU-26)
describe('lugar y categoría', () => {
  it('la categoría viaja como número y los datos de un lugar nuevo, recortados', () => {
    const datos = aDatos({
      ...aFormulario(JAZZ),
      idCategoria: '4',
      lugar: 'Estadio Nuevo',
      direccionLugar: '  Av. Grigotá  ',
      capacidadLugar: '40000',
    });

    expect(datos.idCategoria).toBe(4);
    expect(datos.direccionLugar).toBe('Av. Grigotá');
    expect(datos.capacidadLugar).toBe(40000);
  });

  // RF-32: con un lugar ya registrado, la dirección y la capacidad ocultas no
  // viajan, aunque hayan quedado escritas de cuando el lugar era nuevo
  it('no envía dirección ni capacidad si el lugar ya está registrado', () => {
    const formulario = {
      ...aFormulario(JAZZ),
      lugar: 'Teatro Municipal',
      direccionLugar: 'x'.repeat(250),
      capacidadLugar: '0',
    };

    const datos = aDatos(formulario, true);

    expect(datos.direccionLugar).toBeNull();
    expect(datos.capacidadLugar).toBeNull();
    expect(aDatos(formulario, false).capacidadLugar).toBe(0);
  });

  // RF-31: el mismo nombre sin distinguir mayúsculas ni espacios de los extremos
  it('reconoce el mismo lugar con otras mayúsculas', () => {
    expect(mismoLugar('  teatro MUNICIPAL ', 'Teatro Municipal')).toBe(true);
    expect(mismoLugar('Teatro', 'Teatro Municipal')).toBe(false);
  });
});
