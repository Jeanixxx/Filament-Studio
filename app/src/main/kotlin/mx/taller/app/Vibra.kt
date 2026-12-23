package mx.taller.app

import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.view.HapticFeedbackConstants as H
import android.view.View

/**
 * La vibración de la interfaz: quince gestos con nombre (los pide base.js con hap('…')). Los sencillos usan las constantes
 * del sistema, que cada teléfono afina a su motor; los cuatro especiales se componen si el motor lo permite y, si no,
 * se imitan con pulsos cortos. Respeta el ajuste de vibración al tocar del teléfono.
 */
object Vibra {
    private val nuevo = Build.VERSION.SDK_INT >= 34

    fun tocar(v: View, gesto: String) {
        when (gesto) {
            "tic" -> v.performHapticFeedback(if (nuevo) H.SEGMENT_FREQUENT_TICK else H.CLOCK_TICK)
            "tac" -> v.performHapticFeedback(if (nuevo) H.SEGMENT_TICK else H.CLOCK_TICK)
            "toque" -> v.performHapticFeedback(H.VIRTUAL_KEY)
            "toma" -> v.performHapticFeedback(H.LONG_PRESS)
            "alza" -> v.performHapticFeedback(if (nuevo) H.DRAG_START else H.LONG_PRESS)
            "entra" -> v.performHapticFeedback(if (nuevo) H.GESTURE_THRESHOLD_ACTIVATE else H.VIRTUAL_KEY)
            "sale" -> v.performHapticFeedback(if (nuevo) H.GESTURE_THRESHOLD_DEACTIVATE else H.CLOCK_TICK)
            "listo" -> v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) H.CONFIRM else H.VIRTUAL_KEY)
            "borra" -> v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) H.REJECT else H.LONG_PRESS)
            "si" -> v.performHapticFeedback(if (nuevo) H.TOGGLE_ON else H.VIRTUAL_KEY)
            "no" -> v.performHapticFeedback(if (nuevo) H.TOGGLE_OFF else H.CLOCK_TICK)
            "capa" -> componer(v, listOf(P(TIC_BAJO, .5f), P(TIC_BAJO, .7f, 34), P(TIC_BAJO, 1f, 34)), longArrayOf(0, 6, 30, 8, 30, 12))
            "caja" -> componer(v, listOf(P(CLIC, .5f), P(CLIC, .7f, 60), P(CLIC, 1f, 60)), longArrayOf(0, 12, 45, 12, 45, 26))
            "pide" -> componer(v, listOf(P(TIC, .8f), P(TIC, 1f, 70)), longArrayOf(0, 14, 60, 14))
            "abre" -> componer(v, listOf(P(SUBE, .6f), P(CLIC, .9f)), longArrayOf(0, 5, 26, 8, 22, 12, 18, 24))
        }
    }

    private class P(val id: Int, val fuerza: Float, val espera: Int = 0)

    // Números de las primitivas (Composition.PRIMITIVE_*): se comprueba que el motor las tenga antes de usarlas.
    private const val CLIC = 1
    private const val SUBE = 5
    private const val TIC = 7
    private const val TIC_BAJO = 8

    private fun componer(v: View, partes: List<P>, pulsos: LongArray) {
        val motor = v.context.getSystemService(Vibrator::class.java) ?: return
        if (!motor.hasVibrator() || !v.isHapticFeedbackEnabled) return
        val efecto = if (Build.VERSION.SDK_INT >= 30 && motor.areAllPrimitivesSupported(*partes.map { it.id }.distinct().toIntArray())) {
            val c: Composition = VibrationEffect.startComposition()
            partes.forEach { c.addPrimitive(it.id, it.fuerza, it.espera) }
            c.compose()
        } else VibrationEffect.createWaveform(pulsos, -1)
        if (Build.VERSION.SDK_INT >= 33) motor.vibrate(efecto, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        else @Suppress("DEPRECATION") motor.vibrate(efecto, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
    }
}
