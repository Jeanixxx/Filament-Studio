package taller

import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeguimientoTest {
    private val z = ZoneId.of("America/Mexico_City")
    private fun t(y: Int, m: Int, d: Int, h: Int = 12) = LocalDate.of(y, m, d).atTime(h, 0).atZone(z).toInstant().toEpochMilli()

    @Test fun primerToqueInteresadoEsAlDiaSiguienteALas10() {
        val ahora = t(2026, 12, 14)
        assertEquals(t(2026, 12, 15, 10), Cadencia.proximo(Etapas.INTERESADO, ahora, 0, 0, ahora, z))
    }

    @Test fun segundoToqueEsDiaTresDelCiclo() {
        val inicio = t(2026, 12, 14)
        // se hizo el toque 1 el día 15; el siguiente toca el día 14+3 = 17
        assertEquals(t(2026, 12, 17, 10), Cadencia.proximo(Etapas.INTERESADO, inicio, 1, 1, t(2026, 12, 15), z))
    }

    @Test fun siVasTardeNoSeJuntanToques() {
        val inicio = t(2026, 12, 1)
        val ahora = t(2026, 12, 20) // el día 3 ya pasó hace mucho
        assertEquals(t(2026, 12, 21, 10), Cadencia.proximo(Etapas.INTERESADO, inicio, 1, 1, ahora, z))
    }

    @Test fun cotizacionTieneCuatroToquesYCierra() {
        val inicio = t(2026, 12, 1)
        assertEquals(t(2026, 12, 15, 10), Cadencia.proximo(Etapas.COTIZADO, inicio, 3, 3, t(2026, 12, 8), z))
        assertNull(Cadencia.proximo(Etapas.COTIZADO, inicio, 4, 3, t(2026, 12, 15), z))
    }

    @Test fun cuatroToquesSinRespuestaPausan() =
        assertNull(Cadencia.proximo(Etapas.COTIZADO, t(2026, 12, 1), 3, 4, t(2026, 12, 8), z))

    @Test fun postVentaNoSePausaPorSinRespuesta() =
        assertEquals(t(2026, 12, 8, 10), Cadencia.proximo(Etapas.GANADO, t(2026, 12, 1), 0, 9, t(2026, 12, 1), z))

    @Test fun perdidoNoTieneToques() = assertNull(Cadencia.proximo(Etapas.PERDIDO, 0, 0, 0, 0, z))

    @Test fun horarioDeNueveAVeinte() {
        assertTrue(Cadencia.dentroDeHorario(t(2026, 12, 14, 9), z))
        assertTrue(Cadencia.dentroDeHorario(t(2026, 12, 14, 19), z))
        assertTrue(!Cadencia.dentroDeHorario(t(2026, 12, 14, 8), z))
        assertTrue(!Cadencia.dentroDeHorario(t(2026, 12, 14, 20), z))
    }

    @Test fun posponer() {
        val ahora = t(2026, 12, 14, 12)
        assertEquals(ahora + 3_600_000L, Cadencia.posponer("1 hora", ahora, z))
        assertEquals(t(2026, 12, 14, 17), Cadencia.posponer("Esta tarde", ahora, z))
        assertEquals(t(2026, 12, 15, 9), Cadencia.posponer("Esta tarde", t(2026, 12, 14, 18), z))
        assertEquals(t(2026, 12, 15, 9), Cadencia.posponer("Mañana", ahora, z))
        assertEquals(t(2026, 12, 21, 9), Cadencia.posponer("Próxima semana", ahora, z))
    }

    @Test fun plantillaSugeridaSigueLaCadencia() {
        assertEquals("int1", Plantillas.sugerida(Etapas.INTERESADO, 0).id)
        assertEquals("dia3", Plantillas.sugerida(Etapas.INTERESADO, 1).id)
        assertEquals("cierre", Plantillas.sugerida(Etapas.COTIZADO, 3).id)
        assertEquals("pienso", Plantillas.sugerida(Etapas.SEGUIMIENTO, 0).id)
        assertEquals("pv7", Plantillas.sugerida(Etapas.GANADO, 0).id)
    }

    @Test fun llenarVariables() {
        val m = Plantillas.llenar(Plantillas.porId("int1").texto, "Marisol Rodríguez", "letreros de boda", "")
        assertTrue(m.startsWith("Hola Marisol 👋") && "letreros de boda" in m && "{" !in m)
        assertTrue("[escribe la novedad]" in Plantillas.llenar(Plantillas.porId("dia3").texto, "Ana", "x", ""))
        assertTrue("entrega esta semana" in Plantillas.llenar(Plantillas.porId("dia3").texto, "Ana", "x", "tengo entrega esta semana"))
    }

    @Test fun numeroYUrlDeWhatsApp() {
        assertEquals("525512345678", numeroWhatsApp("55 1234 5678"))
        assertEquals("525512345678", numeroWhatsApp("525512345678"))
        assertEquals("https://wa.me/525512345678?text=Hola%20%C3%A1", urlChat("5512345678", "Hola á"))
    }
}
