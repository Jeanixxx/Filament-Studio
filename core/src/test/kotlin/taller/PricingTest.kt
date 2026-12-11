package taller

import kotlin.test.Test
import kotlin.test.assertEquals

class PricingTest {
    @Test fun margenSobreElPrecio() = assertEquals(10_000, Pricing.precioConMargen(6_000, 40.0))
    @Test fun margenCeroNoCambiaElCosto() = assertEquals(6_000, Pricing.precioConMargen(6_000, 0.0))
    @Test fun margenAbsurdoSeLimita() = assertEquals(600_000, Pricing.precioConMargen(6_000, 150.0))

    @Test fun laser() {
        // 10x10 cm * 5c * 1.15 = 575 ; 10 min * 200 = 2000 ; 5 min * 150 = 750
        val c = Pricing.laser(LaserInput(10.0, 10.0, 5.0, 15.0, 10.0, 200.0, 5.0, 150.0))
        assertEquals(3_325, c)
    }

    @Test fun resina() {
        // 50ml*120c*1.10 = 6600 ; 2h*1500 = 3000 ; 500 ; 20min*150 = 3000
        val c = Pricing.resina(ResinaInput(50.0, 120.0, 10.0, 2.0, 1_500.0, 500.0, 20.0, 150.0))
        assertEquals(13_100, c)
    }

    @Test fun filamento() {
        // 100g*50c*1.08 = 5400 ; 3h*800 = 2400 ; 10min*150 = 1500
        val c = Pricing.filamento(FilamentoInput(100.0, 50.0, 8.0, 3.0, 800.0, 10.0, 150.0))
        assertEquals(9_300, c)
    }

    @Test fun plotter() {
        // area 200 ; 200*1.10*3 = 660 ; 200*1 = 200 ; 8min*150 = 1200
        val c = Pricing.plotter(PlotterInput(20.0, 10.0, 10.0, 3.0, 1.0, 8.0, 150.0))
        assertEquals(2_060, c)
    }

    @Test fun cotizacionTotales() {
        val q = Pricing.cotizar(6_000, 3, 40.0)
        assertEquals(10_000, q.precioPieza)
        assertEquals(30_000, q.total)
        assertEquals(12_000, q.ganancia)
    }

    @Test fun cotizacionConPiezasInvalidasUsaUna() = assertEquals(1, Pricing.cotizar(100, 0, 10.0).piezas)
    @Test fun todoEnCeroDaCero() =
        assertEquals(0, Pricing.laser(LaserInput(0.0, 0.0, 5.0, 15.0, 0.0, 200.0, 0.0, 150.0)))
}
