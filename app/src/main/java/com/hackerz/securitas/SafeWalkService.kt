package com.hackerz.securitas

import android.annotation.SuppressLint
import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.location.Location
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.*
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import java.io.File
import java.io.FileOutputStream
import java.util.*
import kotlin.math.log10
import kotlin.math.sqrt

class SafeWalkService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private lateinit var alertManager: AlertManager
    
    private val CHANNEL_ID = "Securitas_Final_Stable_V1"
    private var heartbeatHandler = Handler(Looper.getMainLooper())
    private var heartbeatRunnable: Runnable? = null
    
    private var missedSwipes = 0
    private var lastLocation: Location? = null
    
    // State Tracking
    private var isPromptVisible = false
    private var lastInteractionTime = 0L
    private var isEmergencyStateActive = false

    private var lastVolume = -1
    private var volumeUpTime = 0L

    // Audio variables
    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private var audioThread: Thread? = null
    private var audioFile: File? = null
    private var distressAlertSent = false
    private val sampleRate = 16000 
    private val bufferSize = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)

    private val coreReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                "com.hackerz.securitas.HEARTBEAT_RESULT" -> {
                    val result = intent.getStringExtra("value") ?: "MISSED"
                    handleSignal(result)
                }
                "com.hackerz.securitas.PROMPT_VISIBILITY" -> {
                    isPromptVisible = true
                }
                Intent.ACTION_SCREEN_OFF -> {
                    // Logic: Only alert if prompt was visible AND we aren't in the 3s safe interaction window
                    if (isPromptVisible && (System.currentTimeMillis() - lastInteractionTime > 3000)) {
                        triggerPanic("App was force closed", true)
                    }
                }
                Intent.ACTION_SHUTDOWN -> triggerPanic("App was force closed", true)
                "android.media.VOLUME_CHANGED_ACTION" -> monitorVolume()
            }
        }
    }

    private fun handleSignal(result: String) {
        isPromptVisible = false
        lastInteractionTime = System.currentTimeMillis()
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(2)

        when (result) {
            "SAFE" -> {
                missedSwipes = 0
                stopGuardian(true) // Delete recording
                startHeartbeatCycle()
            }
            "UNSAFE" -> {
                missedSwipes = 0
                alertManager.sendEmergencyAlert("FamilyAndFriends", "User marked UNSAFE!", lastLocation?.latitude, lastLocation?.longitude)
                startGuardian()
                startHeartbeatCycle()
            }
            "PANIC" -> triggerPanic("Panic triggered", true)
            "MISSED" -> {
                escalateMisses()
                startHeartbeatCycle()
            }
        }
    }

    private fun escalateMisses() {
        missedSwipes++
        val lat = lastLocation?.latitude
        val lng = lastLocation?.longitude
        when (missedSwipes) {
            1 -> alertManager.sendEmergencyAlert("Family", "User missed 1 swipe.", lat, lng)
            2 -> alertManager.sendEmergencyAlert("FamilyAndFriends", "User missed 2 swipes.", lat, lng)
            3 -> alertManager.sendEmergencyAlert("FamilyFriendsAndCommunity", "User missed 3 swipes.", lat, lng)
            else -> if (missedSwipes >= 4) triggerPanic("User missed 4+ swipes. Emergency!", false)
        }
    }

    private fun triggerPanic(reason: String, stopPrompts: Boolean) {
        if (stopPrompts) isEmergencyStateActive = true
        alertManager.sendEmergencyAlert("Everyone", reason, lastLocation?.latitude, lastLocation?.longitude)
        startGuardian()
    }

    private fun monitorVolume() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (lastVolume != -1 && !isPromptVisible && !isEmergencyStateActive) {
            if (current > lastVolume) {
                volumeUpTime = System.currentTimeMillis()
            } else if (current < lastVolume && (System.currentTimeMillis() - volumeUpTime < 3000)) {
                triggerPanic("Panic triggered", true)
            }
        }
        lastVolume = current
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Securitas Active")
            .setContentText("Monitoring your safety...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true).build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, notification)
        }

        startLocationUpdates()
        startHeartbeatCycle()
        return START_STICKY
    }

    private fun startHeartbeatCycle() {
        heartbeatRunnable?.let { heartbeatHandler.removeCallbacks(it) }
        heartbeatRunnable = Runnable {
            if (!isEmergencyStateActive) {
                isPromptVisible = true
                showPrompt()
            }
        }
        heartbeatHandler.postDelayed(heartbeatRunnable!!, 20000)
    }

    private fun showPrompt() {
        val intent = Intent(this, HeartbeatActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        val pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val hbNotif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Safety Check!")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(longArrayOf(0, 500, 250, 500))
            .setFullScreenIntent(pi, true).build()

        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(2, hbNotif)
    }

    @SuppressLint("MissingPermission")
    private fun startGuardian() {
        if (isRecording) return
        isRecording = true
        distressAlertSent = false
        audioFile = File(cacheDir, "distress.pcm")
        try {
            audioRecord = AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize)
            audioRecord?.startRecording()
        } catch (e: Exception) { isRecording = false; return }

        audioThread = Thread {
            val buffer = ShortArray(bufferSize)
            val fos = FileOutputStream(audioFile)
            val startTime = System.currentTimeMillis()
            var loudFrames = 0
            try {
                while (isRecording && (System.currentTimeMillis() - startTime < 15000)) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read > 0) {
                        val bytes = java.nio.ByteBuffer.allocate(read * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until read) bytes.putShort(buffer[i])
                        fos.write(bytes.array())

                        var sum = 0.0
                        for (i in 0 until read) sum += buffer[i] * buffer[i]
                        val amplitude = sqrt(sum / read)
                        val db = if (amplitude > 0) 20 * log10(amplitude) else 0.0
                        
                        if (db > 35) {
                            loudFrames++
                            if (loudFrames > 3) {
                                distressAlertSent = true
                                alertManager.sendEmergencyAlert("Everyone", "CRITICAL: DISTRESS AUDIO DETECTED!", lastLocation?.latitude, lastLocation?.longitude)
                                break
                            }
                        } else loudFrames = 0
                    }
                }
            } finally {
                fos.close()
                Handler(Looper.getMainLooper()).post { stopGuardian(!distressAlertSent) }
            }
        }
        audioThread?.start()
    }

    private fun stopGuardian(deleteFile: Boolean) {
        isRecording = false
        try { audioRecord?.stop(); audioRecord?.release() } catch (e: Exception) {}
        audioRecord = null
        if (deleteFile) audioFile?.delete()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val chan = NotificationChannel(CHANNEL_ID, "Securitas Safety", NotificationManager.IMPORTANCE_HIGH)
            chan.enableVibration(true)
            getSystemService(NotificationManager::class.java).createNotificationChannel(chan)
        }
    }

    private fun startLocationUpdates() {
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000).build()
        try { fusedLocationClient.requestLocationUpdates(req, locationCallback, Looper.getMainLooper()) } catch (e: Exception) {}
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        alertManager = AlertManager(this)
        createNotificationChannel()
        val filter = IntentFilter().apply {
            addAction("com.hackerz.securitas.HEARTBEAT_RESULT")
            addAction("com.hackerz.securitas.PROMPT_VISIBILITY")
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SHUTDOWN)
            addAction("android.media.VOLUME_CHANGED_ACTION")
        }
        registerReceiver(coreReceiver, filter, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RECEIVER_EXPORTED else 0)
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(res: LocationResult) { lastLocation = res.lastLocation }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!isEmergencyStateActive) triggerPanic("App was force closed", true)
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(i: Intent?) = null
    override fun onDestroy() {
        heartbeatHandler.removeCallbacksAndMessages(null)
        unregisterReceiver(coreReceiver)
        stopGuardian(true)
        super.onDestroy()
    }
}
