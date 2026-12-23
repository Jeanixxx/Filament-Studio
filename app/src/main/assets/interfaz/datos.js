// Lo fijo del taller: máquinas, pasos, etapas y nombres. Los datos de verdad llegan de la base por puente.js.
const p2 = n => String(n).padStart(2, '0');
/** Los días viajan como 2026-12-23, siempre en la hora del teléfono; la base guarda milisegundos. */
const localDay = ms => { const d = new Date(ms); return `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())}`; };
const dayMs = (day, h = 0) => { const [y, m, d] = day.split('-').map(Number); return new Date(y, m - 1, d, h).getTime(); };
const HOY = localDay(Date.now());

const P4 = {
  L: { n: 'Láser', c: '--las', hex: '#FF6488', u: 'cm²', steps: ['Diseño aprobado', 'Corte y grabado', 'Acabado', 'Empaque'] },
  R: { n: 'Resina', c: '--res', hex: '#4CC4F2', u: 'ml', steps: ['Archivo y soportes', 'Impresión', 'Lavado', 'Curado', 'Quitar soportes', 'Empaque'] },
  F: { n: 'Filamento', c: '--fil', hex: '#FF9F40', u: 'g', steps: ['Archivo', 'Impresión', 'Quitar soportes', 'Acabado', 'Empaque'] },
  P: { n: 'Plotter', c: '--plo', hex: '#9BD453', u: 'cm²', steps: ['Diseño aprobado', 'Corte', 'Depilado', 'Transfer', 'Empaque'] },
};
const PK = ['L', 'R', 'F', 'P'];
// Cómo se llama cada etapa en la pantalla (corto) y en la base (igual que antes, para no tocar lo guardado).
const ST = ['Nuevo', 'Haciendo', 'Listo', 'Entregado'], STB = ['Nuevo', 'En producción', 'Listo', 'Entregado'];
const LST = ['Nuevo', 'Interesado', 'Cotizado', 'Seguimiento', 'Ganado', 'Perdido'], LSTB = ['Nuevo', 'Interesado', 'Cotización enviada', 'Seguimiento', 'Ganado', 'Perdido'];
const HOT = ['Frío', 'Tibio', 'Caliente'], PST = ['Idea', 'Grabar', 'Editar', 'Listo', 'Publicado'], PSTB = ['Idea', 'Grabar', 'Editar', 'Programado', 'Publicado'], IST = ['Idea', 'Prueba', 'A la venta'];
const SPENDK = ['Material', 'Luz', 'Renta', 'Refacciones', 'Otros'], ORGS = ['Instagram', 'Facebook', 'WhatsApp', 'Feria', 'Otro'], NETS = ['Instagram', 'Facebook', 'TikTok', 'WhatsApp'], LICS = ['Comercial', 'Personal', 'Sin revisar'];
const RATE0 = { margen: 40, meta: 10000, trabajo_min: 1.5, laser_min: 2, laser_material_cm2: .05, laser_merma: 15, resina_ml: 1.2, resina_fallas: 10, resina_hora: 15, resina_consumibles: 5, filamento_gr: .5, filamento_fallas: 8, filamento_hora: 8, vinilo_cm2: .03, transfer_cm2: .01, plotter_merma: 10 };
