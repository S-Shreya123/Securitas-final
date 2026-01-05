package com.hackerz.securitas

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.*
import android.util.Log
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class HeartbeatActivity : AppCompatActivity() {

    private var responseTimer: CountDownTimer? = null
    private var isActionTaken = false

    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Show over lockscreen but keep phone locked
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        registerReceiver(closeReceiver, IntentFilter("com.hackerz.securitas.CLOSE_HEARTBEAT"), Context.RECEIVER_NOT_EXPORTED)

        setContentView(R.layout.overlay_heartbeat)

        val tvTimer = findViewById<TextView>(R.id.tvTimer)
        val patternView = findViewById<PatternView>(R.id.patternView)
        val btnClose = findViewById<Button>(R.id.btnClose)

        val prefs = getSharedPreferences("SecuritasPrefs", Context.MODE_PRIVATE)
        val customTimeSeconds = prefs.getInt("responseTime", 30)
        tvTimer.text = "${customTimeSeconds}s"

        patternView.onPatternDetected = { pattern ->
            if (!isActionTaken) {
                sendResult("HEARTBEAT_RESULT", if (pattern == "O") "SAFE" else "UNSAFE")
                isActionTaken = true
                finish()
            }
        }

        btnClose.setOnClickListener {
            if (!isActionTaken) {
                sendResult("HEARTBEAT_RESULT", "PANIC")
                isActionTaken = true
                finish()
            }
        }

        startTimer(tvTimer, customTimeSeconds)
    }

    override fun onResume() {
        super.onResume()
        // Tell service the prompt is now visible to the user
        sendResult("PROMPT_VISIBILITY", "VISIBLE")
    }

    private fun sendResult(action: String, value: String) {
        val intent = Intent("com.hackerz.securitas.$action")
        intent.putExtra("value", value)
        intent.setPackage(packageName)
        sendBroadcast(intent)
    }

    private fun startTimer(tvTimer: TextView, seconds: Int) {
        responseTimer = object : CountDownTimer(seconds.toLong() * 1000, 1000) {
            override fun onTick(m: Long) { tvTimer.text = "${m/1000}s" }
            override fun onFinish() {
                if (!isActionTaken) {
                    sendResult("HEARTBEAT_RESULT", "MISSED")
                    isActionTaken = true
                    finish()
                }
            }
        }.start()
    }

    override fun onDestroy() {
        responseTimer?.cancel()
        unregisterReceiver(closeReceiver)
        super.onDestroy()
    }
}
