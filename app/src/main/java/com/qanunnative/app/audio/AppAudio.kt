package com.qanunnative.app.audio

import android.content.Context

/** Shared audio owner so the top-bar stop button can silence every player. */
class AppAudio(context: Context) {
    val tones = TonePlayer()
    val metronome = MetronomeEngine(context)

    fun stopAll() {
        tones.stop()
        metronome.stop()
    }

    fun release() {
        tones.release()
        metronome.release()
    }
}
