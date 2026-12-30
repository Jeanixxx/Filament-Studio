package taller

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuroraTest {
    private val hoy = LocalDate.of(2026, 12, 22) // martes

    @Test fun catalogoTieneNombresUnicosYPreguntaParaLoQueEscribe() {
        val nombres = CatalogoAurora.herramientas.map { it.nombre }
        assertEquals(nombres.size, nombres.toSet().size)
        CatalogoAurora.herramientas.filter { it.escribe }.forEach { assertTrue(it.confirmar.isNotBlank(), it.nombre) }
        // cada {dato} de la pregunta es un dato declarado
        CatalogoAurora.herramientas.forEach { h ->
            Regex("\\{(\\w+)\\}").findAll(h.confirmar).forEach { assertTrue(it.groupValues[1] in h.datos, h.nombre) }
        }
        assertEquals("registrar_pago", CatalogoAurora.buscar("registrar_pago")?.nombre)
        assertNull(CatalogoAurora.buscar("borrar_todo"))
    }

    @Test fun montosDichos() {
        assertEquals(35_000L, Monto.centavos("350"))
        assertEquals(35_050L, Monto.centavos("350.50"))
        assertEquals(120_000L, Monto.centavos("$1,200"))
        assertEquals(35_000L, Monto.centavos(350))
        assertEquals(35_050L, Monto.centavos(350.5))
        assertEquals(20_000L, Monto.centavos("200 pesos"))
        assertNull(Monto.centavos("0"))
        assertNull(Monto.centavos("-5"))
        assertNull(Monto.centavos("mucho"))
        // Lo que se puede leer de dos formas no se adivina.
        listOf("1,5", "1.200", "100 o 200", "25/12", "12,00", Double.NaN, 1e12).forEach { assertNull(Monto.centavos(it), "$it") }
        assertEquals(120_050L, Monto.centavos("$ 1,200.50 pesos"))
        assertEquals(0L, Monto.centavos("0", cero = true))
        assertNull(Monto.centavos(null))
    }

    @Test fun diasDichos() {
        assertEquals(hoy, Cuando.dia("hoy", hoy))
        assertEquals(hoy.plusDays(1), Cuando.dia("mañana", hoy))
        assertEquals(hoy.plusDays(1), Cuando.dia("Manana", hoy))
        assertEquals(hoy.plusDays(2), Cuando.dia("pasado mañana", hoy))
        assertEquals(hoy.plusDays(3), Cuando.dia("en 3 días", hoy))
        assertEquals(LocalDate.of(2026, 12, 25), Cuando.dia("el viernes", hoy))
        assertEquals(LocalDate.of(2026, 12, 29), Cuando.dia("martes", hoy)) // hoy es martes: el que sigue
        assertEquals(LocalDate.of(2026, 12, 25), Cuando.dia("25/12", hoy))
        assertEquals(LocalDate.of(2027, 1, 5), Cuando.dia("5/1", hoy)) // ya pasó este año: el próximo
        assertEquals(LocalDate.of(2027, 2, 3), Cuando.dia("2027-02-03", hoy))
        assertEquals(hoy, Cuando.dia("", hoy)) // sin día = hoy
        assertNull(Cuando.dia("cuando pueda", hoy))
        assertEquals(hoy.minusDays(1), Cuando.dia("ayer", hoy))
        assertEquals(hoy.minusDays(2), Cuando.dia("antier", hoy))
        // De algo que ya pasó, «el viernes» y «25/12» son los últimos.
        assertEquals(LocalDate.of(2026, 12, 18), Cuando.dia("el viernes", hoy, atras = true))
        assertEquals(LocalDate.of(2025, 12, 25), Cuando.dia("25/12", hoy, atras = true))
        assertEquals(LocalDate.of(2026, 12, 5), Cuando.dia("5/12", hoy, atras = true))
    }

    @Test fun pesosYDiasParaOirse() {
        assertEquals("$350", Decir.pesos(35_000))
        assertEquals("$1,250.50", Decir.pesos(125_050))
        assertEquals("hoy", Decir.dia(hoy, hoy))
        assertEquals("mañana", Decir.dia(hoy.plusDays(1), hoy))
        assertEquals("ayer", Decir.dia(hoy.minusDays(1), hoy))
        assertEquals("el viernes 25 de diciembre", Decir.dia(LocalDate.of(2026, 12, 25), hoy))
        assertEquals("el sábado 25 de diciembre de 2027", Decir.dia(LocalDate.of(2027, 12, 25), hoy))
        assertEquals(listOf("0", "12", "1,500", "0.05", "2.5"), listOf(0.0, 12.0, 1500.0, 0.05, 2.5).map { Decir.numero(it) })
        assertEquals("a; b", Decir.lista(listOf("a", "b")))
        assertEquals("a; b; y 2 más", Decir.lista(listOf("a", "b", "c", "d"), max = 2))
    }

    private val pedidos = listOf(
        PedidoRef(12, "Ana López", "Llaveros láser"),
        PedidoRef(15, "Ana López", "Taza sublimada"),
        PedidoRef(20, "José Pérez", "Figura de resina"),
    )

    @Test fun elegirPedido() {
        assertEquals(Eleccion.Uno(12), ElegirPedido.de("12", pedidos))
        assertEquals(Eleccion.Uno(15), ElegirPedido.de("#15", pedidos))
        assertEquals(Eleccion.Uno(20), ElegirPedido.de("el 20", pedidos))
        assertEquals(Eleccion.Uno(20), ElegirPedido.de("jose", pedidos))
        assertEquals(Eleccion.Uno(15), ElegirPedido.de("la taza de Ana", pedidos))
        assertEquals(Eleccion.Varios(pedidos.take(2)), ElegirPedido.de("Ana", pedidos))
        assertEquals(Eleccion.Uno(12), ElegirPedido.de("pedido número 12", pedidos))
        assertEquals(Eleccion.Uno(12), ElegirPedido.de("el llavero", pedidos))
        // Otro apellido no es Ana López: se pregunta, no se le anota a ella.
        assertEquals(Eleccion.Parecidos(pedidos.take(2)), ElegirPedido.de("Ana Torres", pedidos))
        assertEquals(Eleccion.Varios(listOf(pedidos[0], pedidos[0].copy(id = 13))), ElegirPedido.de("Ana", listOf(pedidos[0], pedidos[0].copy(id = 13))))
        assertEquals(Eleccion.Ninguno, ElegirPedido.de("99", pedidos))
        assertEquals(Eleccion.Ninguno, ElegirPedido.de("Marta", pedidos))
        assertEquals(Eleccion.Ninguno, ElegirPedido.de("", pedidos))
    }

    @Test fun recibosNoRepitenYSeGuardan() {
        val r = Recibos(maximo = 2)
        r.anotar("a", """{"ok":true,"message":"uno"}""")
        r.anotar("b", "dos\ncon salto")
        assertEquals("""{"ok":true,"message":"uno"}""", r.previo("a"))
        r.anotar("c", "tres")
        assertNull(r.previo("a")) // se fue el más viejo
        val copia = Recibos.cargar(r.codificar(), maximo = 2)
        assertEquals("dos\ncon salto", copia.previo("b"))
        assertEquals("tres", copia.previo("c"))
        assertNull(Recibos.cargar("basura sin formato").previo("x"))
    }

    @Test fun anotacionIdaYVuelta() {
        val a = Anotacion(1_766_400_000_000, "Pago de \$350 al pedido #12 (Ana)", "pago:7")
        assertEquals(a, Anotacion.decodificar(a.codificar()))
        assertNull(Anotacion.decodificar("roto"))
    }

    @Test fun soloAuroraConSuFirma() {
        val h = FirmaAurora.sha256("certificado".toByteArray())
        assertEquals(64, h.length)
        assertTrue(FirmaAurora.permitido("com.aurora", listOf(h), h))
        assertTrue(FirmaAurora.permitido("com.aurora", listOf(h.lowercase()), h)) // sin importar mayúsculas
        assertFalse(FirmaAurora.permitido("com.otra", listOf(h), h))
        assertFalse(FirmaAurora.permitido("com.aurora", listOf("00"), h))
        assertFalse(FirmaAurora.permitido("com.aurora", listOf(h, h), h)) // varios firmantes: no
        assertFalse(FirmaAurora.permitido("com.aurora", listOf(h), "")) // sin huella esperada: no
        assertFalse(FirmaAurora.permitido(null, listOf(h), h))
    }
}
