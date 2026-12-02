package com.arvix.app

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*
import android.speech.*

/** Opt-in wake word. Runs as a visible foreground service (notification always shown) and listens for "ARVIX".
 *  Android 10+ blocks background apps from opening screens, so on a hit we post a "tap to talk" notification. */
class WakeService : Service() {
    companion object { @Volatile var paused = false; val WAKE = listOf("arvix", "arvik", "arvics", "আরভিক্স", "आरविक्स") }
    private var sr: SpeechRecognizer? = null
    private val h = Handler(Looper.getMainLooper())
    override fun onBind(i: Intent?) = null
    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("wake", "Wake word", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("heard", "ARVIX heard you", NotificationManager.IMPORTANCE_HIGH))
        val n = Notification.Builder(this, "wake").setContentTitle("ARVIX is listening for \"ARVIX\"")
            .setContentText("Turn off in ARVIX Settings").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        loop(); return START_STICKY
    }
    private fun loop() {
        sr?.destroy(); sr = null
        if (paused) { h.postDelayed({ loop() }, 1500); return }
        val r = SpeechRecognizer.createSpeechRecognizer(this); sr = r
        r.setRecognitionListener(object : RecognitionListener {
            fun hit(b: Bundle?): Boolean {
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.joinToString(" ")?.lowercase() ?: return false
                return WAKE.any { t.contains(it) }
            }
            fun woke() {
                val pi = PendingIntent.getActivity(this@WakeService, 0, Intent(this@WakeService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("wake", true), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                getSystemService(NotificationManager::class.java).notify(2, Notification.Builder(this@WakeService, "heard")
                    .setContentTitle("ARVIX heard you").setContentText("Tap to speak your command").setSmallIcon(android.R.drawable.ic_btn_speak_now)
                    .setContentIntent(pi).setAutoCancel(true).build())
            }
            override fun onResults(b: Bundle?) { if (hit(b)) woke(); h.postDelayed({ loop() }, 400) }
            override fun onPartialResults(b: Bundle?) { if (hit(b)) { woke(); sr?.cancel(); h.postDelayed({ loop() }, 3000) } }
            override fun onError(e: Int) { h.postDelayed({ loop() }, 800) }
            override fun onReadyForSpeech(p: Bundle?) {}; override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}; override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}; override fun onEvent(t: Int, b: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US"); putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        })
    }
    override fun onDestroy() { h.removeCallbacksAndMessages(null); sr?.destroy(); super.onDestroy() }
}
