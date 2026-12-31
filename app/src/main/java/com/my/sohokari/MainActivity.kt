package com.my.sohokari

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.speech.RecognizerIntent
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var info: TextView
    private var unlocked = false
    private var waiting = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        info = TextView(this).apply { textSize = 18f; gravity = Gravity.CENTER; text = "বাটন চেপে কমান্ড বলো" }
        val mic = Button(this).apply { text = "🎤 বলো"; textSize = 24f; setOnClickListener { if (unlocked) listen() else unlock() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(48, 48, 48, 48)
            addView(info); addView(mic)
        })
    }

    override fun onStart() { super.onStart(); if (!unlocked && !waiting) unlock() }
    override fun onStop() { super.onStop(); if (!waiting) unlocked = false }

    private fun unlock() {
        val km = getSystemService(KeyguardManager::class.java)
        val i = km.createConfirmDeviceCredentialIntent("সহকারী", "নিজের পরিচয় দাও")
        if (i == null) { info.text = "আগে ফোনে স্ক্রিন লক চালু করো"; return }
        waiting = true
        startActivityForResult(i, 1)
    }

    private fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
        try { waiting = true; startActivityForResult(i, 2) }
        catch (e: Exception) { waiting = false; info.text = "Google ভয়েস সার্ভিস পাওয়া যায়নি" }
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        waiting = false
        if (res != RESULT_OK) return
        if (req == 1) { unlocked = true; return }
        val said = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return
        info.text = said
        try { run(said.lowercase()) } catch (e: Exception) { info.text = "করতে পারিনি: $said" }
    }

    private fun run(raw: String) {
        val cmd = raw.map { if (it in '০'..'৯') '0' + (it - '০') else it }.joinToString("")
        val nums = Regex("\\d+").findAll(cmd).map { it.value }.toList()
        fun has(vararg w: String) = w.any { cmd.contains(it) }
        when {
            has("টর্চ", "torch") -> torch(!has("বন্ধ", "নিভা", "off"))
            has("অ্যালার্ম", "এলার্ম", "alarm") && nums.isNotEmpty() ->
                startActivity(Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, nums[0].toInt())
                    .putExtra(AlarmClock.EXTRA_MINUTES, nums.getOrNull(1)?.toInt() ?: 0))
            has("কল", "call") && nums.isNotEmpty() ->
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + nums.joinToString(""))))
            has("মেসেজ", "message") -> startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))
            has("খোল", "ওপেন", "open") -> open(cmd)
            else -> info.text = "বুঝিনি: $raw"
        }
    }

    private fun torch(on: Boolean) {
        val cm = getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        cm.setTorchMode(id, on)
    }

    private fun open(cmd: String) {
        val names = mapOf("ইউটিউব" to "youtube", "ফেসবুক" to "facebook", "হোয়াটসঅ্যাপ" to "whatsapp",
            "ক্যামেরা" to "camera", "ক্রোম" to "chrome", "ম্যাপ" to "maps", "সেটিং" to "settings", "মেসেঞ্জার" to "messenger")
        var q = cmd
        names.forEach { (bn, en) -> q = q.replace(bn, en) }
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val app = packageManager.queryIntentActivities(main, 0)
            .filter { q.contains(it.loadLabel(packageManager).toString().lowercase()) }
            .maxByOrNull { it.loadLabel(packageManager).length }
        val launch = app?.let { packageManager.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (launch != null) startActivity(launch) else info.text = "অ্যাপ পাইনি"
    }
}
