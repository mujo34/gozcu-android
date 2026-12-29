package com.gozcu.alarm

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.gozcu.alarm.databinding.ActivityMainBinding
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PrefsManager

    private var isArmed = false
    private var isEntryPending = false
    private var isAlarmSounding = false
    private var pinBuffer = ""

    private var exitTimer: CountDownTimer? = null
    private var entryTimer: CountDownTimer? = null

    private var cameraDevice: CameraDevice? = null
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var prevLuma: IntArray? = null
    private var lastMotionTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = PrefsManager(this)

        requestPermissionsIfNeeded()
        bindButtons()
        refreshSummary()
    }

    override fun onResume() {
        super.onResume()
        prefs = PrefsManager(this)
        refreshSummary()
        if (binding.cameraTextureView.isAvailable) {
            openCamera()
        } else {
            binding.cameraTextureView.surfaceTextureListener = textureListener
        }
    }

    override fun onPause() {
        closeCamera()
        super.onPause()
    }

    private fun requestPermissionsIfNeeded() {
        val needed = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 200)
        }
    }

    private fun bindButtons() {
        binding.btnArm.setOnClickListener {
            if (!isArmed && !isEntryPending) startExitDelay()
        }
        binding.btnSleep.setOnClickListener {
            setBlackScreen(true)
        }
        binding.blackOverlay.setOnClickListener {
            if (!isArmed && !isEntryPending) {
                setBlackScreen(false)
            }
        }
        binding.btnSwitchCamera.setOnClickListener {
            prefs.cameraFacing = if (prefs.cameraFacing == "back") "front" else "back"
            closeCamera()
            openCamera()
            refreshSummary()
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.btnHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
        binding.btnTestSiren.setOnClickListener {
            val intent = Intent(this, AlarmService::class.java).apply {
                action = if (isAlarmSounding) "STOP_SIREN" else "PLAY_SIREN"
                putExtra("sound_option", prefs.soundOption)
            }
            isAlarmSounding = !isAlarmSounding
            startService(intent)
        }

        val digitMap = mapOf(
            binding.btnK0 to "0", binding.btnK1 to "1", binding.btnK2 to "2",
            binding.btnK3 to "3", binding.btnK4 to "4", binding.btnK5 to "5",
            binding.btnK6 to "6", binding.btnK7 to "7", binding.btnK8 to "8", binding.btnK9 to "9"
        )
        digitMap.forEach { (btn, d) ->
            btn.setOnClickListener {
                if (pinBuffer.length < 4) {
                    pinBuffer += d
                    updatePinDots()
                    if (pinBuffer.length == 4) verifyPin()
                }
            }
        }
        binding.btnKClear.setOnClickListener { pinBuffer = ""; updatePinDots() }
        binding.btnKBack.setOnClickListener {
            if (pinBuffer.isNotEmpty()) {
                pinBuffer = pinBuffer.dropLast(1)
                updatePinDots()
            }
        }
    }

    private fun refreshSummary() {
        val tg = if (prefs.telegramEnabled) "Açık" else "Kapalı"
        binding.tvConfigSummary.text =
            "Kamera: ${prefs.cameraFacing.uppercase()} | Çıkış: ${prefs.exitDelaySec} sn | Giriş: ${prefs.entryDelaySec} sn | Telegram: $tg"
    }

    private fun startExitDelay() {
        exitTimer?.cancel()
        val sec = prefs.exitDelaySec.coerceAtLeast(1)
        binding.tvStatusBadge.text = "KURULUYOR"
        binding.btnArm.isEnabled = false
        exitTimer = object : CountDownTimer(sec * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                binding.tvStatusDetail.text = "Evden çıkış süresi: ${millisUntilFinished / 1000} sn"
            }
            override fun onFinish() {
                isArmed = true
                binding.tvStatusBadge.text = "ALARM AKTİF"
                binding.tvStatusDetail.text = "Sistem kuruldu. Ekran karartıldı."
                setBlackScreen(true)
            }
        }.start()
    }

    private fun onMotionDetected() {
        val now = System.currentTimeMillis()
        if (!isArmed || isEntryPending || now - lastMotionTime < 4000L) return
        lastMotionTime = now
        isEntryPending = true

        runOnUiThread {
            setBlackScreen(false)
            binding.pinOverlay.visibility = View.VISIBLE
            pinBuffer = ""
            updatePinDots()
            captureAndSendSnapshot("Hareket algılandı")

            entryTimer?.cancel()
            val sec = prefs.entryDelaySec.coerceAtLeast(5)
            entryTimer = object : CountDownTimer(sec * 1000L, 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    val left = millisUntilFinished / 1000
                    binding.tvCountdown.text = String.format(Locale.US, "00:%02d", left)
                }
                override fun onFinish() {
                    triggerSiren("Süre doldu, şifre girilmedi")
                }
            }.start()
        }
    }

    private fun verifyPin() {
        if (pinBuffer == prefs.pin) {
            disarmAll()
            Toast.makeText(this, "Alarm devre dışı bırakıldı", Toast.LENGTH_SHORT).show()
        } else {
            pinBuffer = ""
            updatePinDots()
            Toast.makeText(this, "Hatalı şifre!", Toast.LENGTH_SHORT).show()
            triggerSiren("Hatalı PIN girişi")
        }
    }

    private fun triggerSiren(reason: String) {
        isAlarmSounding = true
        binding.tvPinTitle.text = "ALARM ÇALIYOR ($reason)"
        captureAndSendSnapshot(reason)
        val intent = Intent(this, AlarmService::class.java).apply {
            action = "PLAY_SIREN"
            putExtra("sound_option", prefs.soundOption)
        }
        startService(intent)
    }

    private fun disarmAll() {
        exitTimer?.cancel()
        entryTimer?.cancel()
        isArmed = false
        isEntryPending = false
        isAlarmSounding = false
        pinBuffer = ""
        binding.pinOverlay.visibility = View.GONE
        binding.btnArm.isEnabled = true
        binding.tvStatusBadge.text = "BEKLEME MODU"
        binding.tvStatusDetail.text = "Sistem hazır. Alarm devre dışı."
        startService(Intent(this, AlarmService::class.java).setAction("STOP_SIREN"))
    }

    private fun updatePinDots() {
        val filled = "* ".repeat(pinBuffer.length)
        val empty = "_ ".repeat((4 - pinBuffer.length).coerceAtLeast(0))
        binding.tvPinDots.text = (filled + empty).trim()
    }

    private fun setBlackScreen(black: Boolean) {
        binding.blackOverlay.visibility = if (black) View.VISIBLE else View.GONE
        val params = window.attributes
        if (black) {
            params.screenBrightness = 0.01f
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = params
    }

    private fun captureAndSendSnapshot(reason: String) {
        val bmp = binding.cameraTextureView.bitmap ?: return
        val dir = File(getExternalFilesDir(null), "gozcu_records").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "event_$stamp.jpg")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        if (prefs.telegramEnabled) {
            Thread {
                TelegramSender.sendPhoto(
                    prefs.telegramToken,
                    prefs.telegramChatId,
                    file,
                    "GÖZCÜ: $reason ($stamp)"
                )
            }.start()
        }
    }

    private val textureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            openCamera()
        }
        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
            if (!isArmed) return
            val bmp = binding.cameraTextureView.getBitmap(64, 48) ?: return
            val pixels = IntArray(64 * 48)
            bmp.getPixels(pixels, 0, 64, 0, 0, 64, 48)
            val luma = IntArray(pixels.size) { i ->
                val c = pixels[i]
                (Color.red(c) + Color.green(c) + Color.blue(c)) / 3
            }
            val prev = prevLuma
            prevLuma = luma
            if (prev == null) return

            var diffSum = 0L
            for (i in luma.indices) diffSum += abs(luma[i] - prev[i])
            val avgDiff = diffSum.toFloat() / luma.size
            val threshold = (105 - prefs.sensitivity).coerceIn(4, 90).toFloat()
            if (avgDiff > threshold) {
                onMotionDetected()
            }
        }
    }

    private fun openCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        if (cameraDevice != null) return

        bgThread = HandlerThread("GozcuCamThread").also { it.start() }
        bgHandler = Handler(bgThread!!.looper)

        val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val targetLens = if (prefs.cameraFacing == "front") {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }
        val camId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == targetLens
        } ?: manager.cameraIdList.firstOrNull() ?: return

        manager.openCamera(camId, object : CameraDevice.StateCallback() {
            override fun onOpened(device: CameraDevice) {
                cameraDevice = device
                val texture = binding.cameraTextureView.surfaceTexture ?: return
                texture.setDefaultBufferSize(640, 480)
                val surface = Surface(texture)
                val req = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                    addTarget(surface)
                    set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                }
                device.createCaptureSession(listOf(surface), object : android.hardware.camera2.CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: android.hardware.camera2.CameraCaptureSession) {
                        session.setRepeatingRequest(req.build(), null, bgHandler)
                    }
                    override fun onConfigureFailed(session: android.hardware.camera2.CameraCaptureSession) {}
                }, bgHandler)
            }
            override fun onDisconnected(device: CameraDevice) { closeCamera() }
            override fun onError(device: CameraDevice, error: Int) { closeCamera() }
        }, bgHandler)
    }

    private fun closeCamera() {
        cameraDevice?.close()
        cameraDevice = null
        bgThread?.quitSafely()
        bgThread = null
        bgHandler = null
    }
}
