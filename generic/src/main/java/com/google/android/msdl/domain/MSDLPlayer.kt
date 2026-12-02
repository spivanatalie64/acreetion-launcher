/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * No-op stub of the MSDL player (audit items #5/#7). MSDL is Google's
 * haptic-feedback composition library from frameworks/libs/systemui; it
 * does not exist on generic devices. The launcher's MSDLPlayerWrapper
 * compiles and runs against this stub, and its feedback calls simply do
 * nothing. Generic build only.
 */

package com.google.android.msdl.domain

import android.os.Vibrator
import com.google.android.msdl.data.model.MSDLToken
import com.google.android.msdl.logging.MSDLEvent
import java.util.concurrent.Executor
import kotlinx.coroutines.CoroutineScope

/** MSDL haptic player (generic build: no-op implementation). */
interface MSDLPlayer {

    fun playToken(token: MSDLToken, properties: InteractionProperties?)

    fun getHistory(): List<MSDLEvent>

    companion object {
        @JvmStatic
        fun createPlayer(
            vibrator: Vibrator?,
            executor: Executor,
            scope: CoroutineScope?,
        ): MSDLPlayer = NoOpMSDLPlayer
    }
}

/** MSDLPlayer that performs no feedback and keeps no history. */
object NoOpMSDLPlayer : MSDLPlayer {
    override fun playToken(token: MSDLToken, properties: InteractionProperties?) = Unit

    override fun getHistory(): List<MSDLEvent> = emptyList()

    override fun toString(): String = "NoOpMSDLPlayer (generic build stub)"
}
