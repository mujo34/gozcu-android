package com.gozcu.alarm

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.gozcu.alarm.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: PrefsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = PrefsManager(this)

        val cameras = listOf("back", "front")
        binding.spCamera.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, cameras)
        binding.spCamera.setSelection(cameras.indexOf(prefs.cameraFacing).coerceAtLeast(0))

        val sounds = listOf("Klasik Siren", "Zil Sesi", "Bildirim Sesi")
        binding.spSound.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, sounds)
        binding.spSound.setSelection(prefs.soundOption.coerceIn(0, sounds.lastIndex))

        val modes = listOf("camera", "slideshow", "video")
        binding.spDisplayMode.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, modes)
        binding.spDisplayMode.setSelection(modes.indexOf(prefs.displayMode).coerceAtLeast(0))

        binding.etExitDelay.setText(prefs.exitDelaySec.toString())
        binding.etEntryDelay.setText(prefs.entryDelaySec.toString())
        binding.etPin.setText(prefs.pin)
        binding.etSensitivity.setText(prefs.sensitivity.toString())
        binding.cbTelegramEnabled.isChecked = prefs.telegramEnabled
        binding.etTelegramToken.setText(prefs.telegramToken)
        binding.etTelegramChatId.setText(prefs.telegramChatId)

        binding.btnSaveSettings.setOnClickListener {
            prefs.cameraFacing = cameras[binding.spCamera.selectedItemPosition]
            prefs.soundOption = binding.spSound.selectedItemPosition
            prefs.displayMode = modes[binding.spDisplayMode.selectedItemPosition]
            prefs.exitDelaySec = binding.etExitDelay.text.toString().toIntOrNull() ?: 45
            prefs.entryDelaySec = binding.etEntryDelay.text.toString().toIntOrNull() ?: 30
            val pinVal = binding.etPin.text.toString()
            if (pinVal.length == 4) prefs.pin = pinVal
            prefs.sensitivity = binding.etSensitivity.text.toString().toIntOrNull() ?: 65
            prefs.telegramEnabled = binding.cbTelegramEnabled.isChecked
            prefs.telegramToken = binding.etTelegramToken.text.toString()
            prefs.telegramChatId = binding.etTelegramChatId.text.toString()

            Toast.makeText(this, "Ayarlar kaydedildi", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
