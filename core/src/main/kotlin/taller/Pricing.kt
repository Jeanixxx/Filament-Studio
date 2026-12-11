package taller

import kotlin.math.roundToLong

/** Los cuatro procesos del taller. */
enum class Proceso(val etiqueta: String) {
    LASER("Láser"), RESINA("Resina"), FILAMENTO("Filamento"), PLOTTER("Plotter")
}

// Todo el dinero va en CENTAVOS. Las tarifas "por unidad" son Double porque
// pueden ser fracciones de centavo (ej. $0.05 por cm² = 5 centavos).

data class LaserInput(
    val largoCm: Double, val anchoCm: Double,
    val materialCentsPorCm2: Double, val mermaPct: Double,
    val minLaser: Double, val laserCentsPorMin: Double,
    val minTrabajo: Double, val trabajoCentsPorMin: Double,
)

data class ResinaInput(
    val ml: Double, val centsPorMl: Double, val fallasPct: Double,
    val horasImpresora: Double, val centsPorHora: Double,
    val consumiblesCents: Double,
    val minTrabajo: Double, val trabajoCentsPorMin: Double,
)

data class FilamentoInput(
    val gramos: Double, val centsPorGramo: Double, val fallasPct: Double,
    val horasImpresora: Double, val centsPorHora: Double,
    val minTrabajo: Double, val trabajoCentsPorMin: Double,
)

data class PlotterInput(
    val largoCm: Double, val anchoCm: Double, val mermaPct: Double,
    val vinilCentsPorCm2: Double, val transferCentsPorCm2: Double,
    val minutos: Double, val trabajoCentsPorMin: Double,
)

data class Cotizacion(val costoPieza: Long, val precioPieza: Long, val piezas: Int) {
    val total: Long get() = precioPieza * piezas
    val costoTotal: Long get() = costoPieza * piezas
    val ganancia: Long get() = total - costoTotal
}

object Pricing {
    private fun redondear(x: Double): Long = x.roundToLong()

    fun laser(i: LaserInput): Long = redondear(
        i.largoCm * i.anchoCm * i.materialCentsPorCm2 * (1 + i.mermaPct / 100) +
            i.minLaser * i.laserCentsPorMin +
            i.minTrabajo * i.trabajoCentsPorMin
    )

    fun resina(i: ResinaInput): Long = redondear(
        i.ml * i.centsPorMl * (1 + i.fallasPct / 100) +
            i.horasImpresora * i.centsPorHora +
            i.consumiblesCents +
            i.minTrabajo * i.trabajoCentsPorMin
    )

    fun filamento(i: FilamentoInput): Long = redondear(
        i.gramos * i.centsPorGramo * (1 + i.fallasPct / 100) +
            i.horasImpresora * i.centsPorHora +
            i.minTrabajo * i.trabajoCentsPorMin
    )

    fun plotter(i: PlotterInput): Long {
        val area = i.largoCm * i.anchoCm
        return redondear(
            area * (1 + i.mermaPct / 100) * i.vinilCentsPorCm2 +
                area * i.transferCentsPorCm2 +
                i.minutos * i.trabajoCentsPorMin
        )
    }

    /** precio = costo / (1 - margen/100). El margen es sobre el precio de venta. */
    fun precioConMargen(costoCents: Long, margenPct: Double): Long {
        val m = margenPct.coerceIn(0.0, 99.0)
        return redondear(costoCents / (1 - m / 100))
    }

    fun cotizar(costoPieza: Long, piezas: Int, margenPct: Double): Cotizacion =
        Cotizacion(costoPieza, precioConMargen(costoPieza, margenPct), piezas.coerceAtLeast(1))
}
