package com.hackerz.securitas

import android.content.Context
import android.telephony.SmsManager
import android.util.Log

class AlertManager(private val context: Context) {

    fun sendEmergencyAlert(targetType: String, message: String, latitude: Double?, longitude: Double?) {
        val locationStr = if (latitude != null && longitude != null) "$latitude,$longitude" else "Unknown"
        val fullMessage = "$message Location: https://www.google.com/maps/search/?api=1&query=$locationStr"
        
        Log.d("AlertManager", "Target: $targetType | Msg: $message")
        
        when (targetType) {
            "Family" -> fetchAndSend(listOf("Family"), fullMessage)
            "FamilyAndFriends" -> fetchAndSend(listOf("Family", "Friends"), fullMessage)
            "FamilyFriendsAndCommunity" -> fetchAndSend(listOf("Family", "Friends", "Community"), fullMessage)
            "Everyone" -> fetchAndSend(listOf("Family", "Friends", "Community", "Police"), fullMessage)
            else -> fetchAndSend(listOf(targetType), fullMessage)
        }
    }

    private fun fetchAndSend(types: List<String>, message: String) {
        val prefs = context.getSharedPreferences("SecuritasPrefs", Context.MODE_PRIVATE)
        types.forEach { type ->
            val phone = when(type) {
                "Family" -> prefs.getString("familyPhone", null)
                "Friends" -> prefs.getString("friendPhone", null)
                "Community" -> prefs.getString("communityPhone", null)
                "Police" -> prefs.getString("policePhone", null)
                else -> null
            }
            if (!phone.isNullOrEmpty()) {
                sendFinalSms(phone, "[$type ALERT] $message")
            }
        }
    }

    private fun sendFinalSms(phone: String, message: String) {
        try {
            val smsManager: SmsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            smsManager.sendTextMessage(phone, null, message, null, null)
            Log.d("AlertManager", "Silent SMS sent to $phone")
        } catch (e: Exception) {
            Log.e("AlertManager", "SMS Failed: ${e.message}")
        }
    }
}
