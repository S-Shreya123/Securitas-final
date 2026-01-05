package com.hackerz.securitas

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.hackerz.securitas.databinding.ActivityProfileBinding

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private var db: FirebaseFirestore? = null
    private var auth: FirebaseAuth? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            FirebaseApp.initializeApp(this)
            db = FirebaseFirestore.getInstance()
            auth = FirebaseAuth.getInstance()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadExistingProfile()

        binding.btnSaveProfile.setOnClickListener {
            saveAndStartSession()
        }
    }

    private fun loadExistingProfile() {
        val prefs = getSharedPreferences("SecuritasPrefs", Context.MODE_PRIVATE)
        binding.etName.setText(prefs.getString("userName", ""))
        binding.etFamilyPhone.setText(prefs.getString("familyPhone", ""))
        binding.etFriendPhone.setText(prefs.getString("friendPhone", ""))
        binding.etCommunityPhone.setText(prefs.getString("communityPhone", ""))
        binding.etPolicePhone.setText(prefs.getString("policePhone", ""))
        binding.etResponseTime.setText(prefs.getInt("responseTime", 30).toString())
    }

    private fun saveAndStartSession() {
        val name = binding.etName.text.toString()
        val familyPhone = binding.etFamilyPhone.text.toString()
        val friendPhone = binding.etFriendPhone.text.toString()
        val communityPhone = binding.etCommunityPhone.text.toString()
        val policePhone = binding.etPolicePhone.text.toString()
        val responseTime = binding.etResponseTime.text.toString().toIntOrNull() ?: 30

        if (name.isEmpty() || familyPhone.isEmpty() || friendPhone.isEmpty() || 
            communityPhone.isEmpty() || policePhone.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
            return
        }

        val prefs = getSharedPreferences("SecuritasPrefs", Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("userName", name)
            putString("familyPhone", familyPhone)
            putString("friendPhone", friendPhone)
            putString("communityPhone", communityPhone)
            putString("policePhone", policePhone)
            putInt("responseTime", responseTime)
            apply()
        }

        // Sync to Firebase
        auth?.currentUser?.let { user ->
            val userData = hashMapOf(
                "name" to name,
                "familyPhone" to familyPhone,
                "friendPhone" to friendPhone,
                "communityPhone" to communityPhone,
                "policePhone" to policePhone,
                "responseTime" to responseTime
            )
            db?.collection("users")?.document(user.uid)?.set(userData)
        }

        // START THE SERVICE
        val serviceIntent = Intent(this, SafeWalkService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        Toast.makeText(this, "SafeWalk Session Started!", Toast.LENGTH_LONG).show()
        
        // Go back to main screen
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
        })
        finish()
    }
}
