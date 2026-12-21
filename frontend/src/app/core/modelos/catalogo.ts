// Espejo de las respuestas públicas de /api/catalogo (CU-05). No traen el estado
// del evento ni cantidades: el cliente ve la fecha original si se postergó y si
// cada tipo está disponible (docs/decisiones.md → Catálogo de eventos)

// Una tarjeta del catálogo (EventoCatalogoResumenResponse)
export interface EventoDelCatalogoResumen {
	idEvento: number;
	nombre: string;
	fecha: string;
	fechaOriginal: string | null;
	horaInicio: string;
	horaFin: string;
	lugar: string;
	idCategoria: number;
	categoria: string;
	ventaAbierta: boolean;
	tieneImagen: boolean;
}

// Una categoría de evento, de la lista fija (CU-05 RF-21, CategoriaResponse)
export interface Categoria {
	idCategoria: number;
	nombre: string;
}

// Un tipo de entrada: si quedan, no cuántas (TipoEntradaCatalogoResponse)
export interface TipoEntradaDelCatalogo {
	idTipoEntrada: number;
	nombre: string;
	precio: number;
	disponible: boolean;
}

// El detalle de un evento (EventoCatalogoResponse), con los datos del lugar
// (CU-05 RF-25)
export interface EventoDelCatalogo extends EventoDelCatalogoResumen {
	idLugar: number;
	direccionLugar: string | null;
	capacidadLugar: number | null;
	lugarTieneImagen: boolean;
	descripcion: string | null;
	restriccionEdad: number | null;
	limiteCompra: number | null;
	tiposEntrada: TipoEntradaDelCatalogo[];
}

// Lo que el cliente busca: texto, fechas ISO (yyyy-MM-dd) y el id de una
// categoría, o null si no filtra
export interface FiltrosDelCatalogo {
	texto: string | null;
	desde: string | null;
	hasta: string | null;
	categoria: number | null;
	pagina: number;
}
