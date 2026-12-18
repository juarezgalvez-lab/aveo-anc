
package com.aveo.anc

import android.Manifest
import android.app.Activity
import android.os.Bundle
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity
import kotlin.math.log10
import kotlin.math.sqrt

class MainActivity : Activity() {
    private lateinit var status: TextView
    private var recorder: AudioRecord? = null
    private var recording = false
    private val sampleRate = 44100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(40, 40, 40, 40)
        }

        val title = TextView(this).apply {
            text = "Aveo ANC"
            textSize = 28f
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "Listo para analizar ruido"
            textSize = 18f
            gravity = Gravity.CENTER
        }

        val button = Button(this).apply {
            text = "Iniciar medición"
            setOnClickListener {
                if (!recording) startMeasurement()
                else stopMeasurement()
                text = if (recording)
                    "Detener medición"
                else "Iniciar medición"
            }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(button)
        setContentView(layout)

        if (checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                100
            )
        }
    }

    private fun startMeasurement() {
        if (checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                100
            )
            return
        }

        val minSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minSize <= 0) {
            status.text = "Micrófono no disponible"
            return
        }

        val audio = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minSize * 2
        )

        if (audio.state != AudioRecord.STATE_INITIALIZED) {
            audio.release()
            status.text = "Error al iniciar micrófono"
            return
        }

        recorder = audio
        recording = true
        audio.startRecording()

        Thread {
            val buffer = ShortArray(minSize)
            while (recording) {
                val count = audio.read(
                    buffer, 0, buffer.size
                )
                if (count > 0) {
                    var sum = 0.0
                    for (i in 0 until count) {
                        val value = buffer[i] / 32768.0
                        sum += value * value
                    }
                    val rms = sqrt(sum / count)
                    val dbfs = 20 * log10(
                        rms.coerceAtLeast(0.000001)
                    )
                    runOnUiThread {
                        status.text =
                            "Nivel digital: %.1f dBFS"
                                .format(dbfs)
                    }
                }
            }
        }.start()
    }

    private fun stopMeasurement() {
        recording = false
        recorder?.stop()
        recorder?.release()
        recorder = null
        status.text = "Medición detenida"
    }

    override fun onDestroy() {
        if (recording) stopMeasurement()
        super.onDestroy()
    }
}
