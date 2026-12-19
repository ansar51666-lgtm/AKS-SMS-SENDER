package com.aks.smssender

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.widget.*
import android.graphics.Color

class MainActivity : Activity() {
    private lateinit var numbers: EditText
    private lateinit var message: EditText
    private lateinit var delay: EditText
    private lateinit var limit: EditText
    private lateinit var sim: Spinner
    private lateinit var status: TextView
    private lateinit var report: TextView
    private lateinit var start: Button
    private lateinit var stop: Button
    private val handler = Handler(Looper.getMainLooper())
    private var queue = mutableListOf<String>()
    private var index = 0
    private var sent = 0
    private var failed = 0
    private var running = false
    private var selectedSubId: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        refreshSims()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 24)
            setBackgroundColor(Color.rgb(13, 18, 30))
        }
        fun field(h: String, lines: Int = 1) = EditText(this).apply {
            hint = h; setHintTextColor(Color.LTGRAY); setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(31, 41, 58)); setPadding(14, 10, 14, 10)
            if (lines > 1) { minLines = lines; gravity = android.view.Gravity.TOP }
            layoutParams = LinearLayout.LayoutParams(-1, if (lines > 1) 112 else 52).apply { bottomMargin = 10 }
        }
        fun button(label: String, color: Int) = Button(this).apply {
            text = label; setTextColor(Color.WHITE); setBackgroundColor(color)
            layoutParams = LinearLayout.LayoutParams(-1, 50).apply { bottomMargin = 8 }
        }
        root.addView(TextView(this).apply { text = "AKS  SMS SENDER"; textSize = 25f; setTextColor(Color.WHITE); setPadding(0, 4, 0, 18) })
        root.addView(TextView(this).apply { text = "Numbers (one per line, comma, or semicolon)"; setTextColor(Color.LTGRAY) })
        numbers = field("03xxxxxxxxx", 4); root.addView(numbers)
        root.addView(TextView(this).apply { text = "Message"; setTextColor(Color.LTGRAY) })
        message = field("Write your message", 3); root.addView(message)
        root.addView(TextView(this).apply { text = "Choose SIM manually"; setTextColor(Color.LTGRAY) })
        sim = Spinner(this).apply { setBackgroundColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(-1, 50).apply { bottomMargin = 10 } }
        root.addView(sim)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        delay = field("Delay seconds").apply { setText("10"); layoutParams = LinearLayout.LayoutParams(0, 52, 1f).apply { rightMargin = 5 } }
        limit = field("Max recipients").apply { setText("20"); layoutParams = LinearLayout.LayoutParams(0, 52, 1f).apply { leftMargin = 5 } }
        row.addView(delay); row.addView(limit); root.addView(row)
        root.addView(TextView(this).apply { text = "Only send to people who opted in. Maximum 50 recipients per run. No automatic SIM switching."; setTextColor(Color.rgb(255, 205, 110)); textSize = 12f; setPadding(0, 4, 0, 12) })
        start = button("START SENDING", Color.rgb(20, 130, 95)); root.addView(start)
        stop = button("STOP", Color.rgb(160, 55, 65)); stop.isEnabled = false; root.addView(stop)
        status = TextView(this).apply { text = "Ready"; setTextColor(Color.WHITE); textSize = 16f; setPadding(0, 12, 0, 8) }; root.addView(status)
        report = TextView(this).apply { text = "Total: 0 | Sent: 0 | Failed: 0"; setTextColor(Color.LTGRAY) }; root.addView(report)
        root.addView(TextView(this).apply { text = "AKS-CALLER • OTHER APPS • DIGITAL MARKETING\nWhatsApp: 03333997576"; setTextColor(Color.GRAY); textSize = 12f; setPadding(0, 24, 0, 0) })
        setContentView(ScrollView(this).apply { addView(root) })
        start.setOnClickListener { beginSending() }
        stop.setOnClickListener { running = false; status.text = "Stopped by user"; start.isEnabled = true; stop.isEnabled = false }
    }

    private fun refreshSims() {
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.SEND_SMS), 101); return
        }
        try {
            val manager = getSystemService(TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            val subs = manager.activeSubscriptionInfoList ?: emptyList()
            val labels = if (subs.isEmpty()) listOf("No active SIM found") else subs.map { "SIM ${it.simSlotIndex + 1} • ${it.carrierName}" }
            sim.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
            selectedSubId = subs.firstOrNull()?.subscriptionId
            sim.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) { selectedSubId = null }
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) { selectedSubId = subs.getOrNull(position)?.subscriptionId }
            }
        } catch (_: Exception) {
            sim.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("SIM information unavailable"))
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101 && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) refreshSims()
        else status.text = "SMS and phone permissions are required."
    }

    private fun beginSending() {
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) { refreshSims(); return }
        val body = message.text.toString().trim()
        val recipients = numbers.text.toString().split(Regex("[,;\\s]+")).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val max = limit.text.toString().toIntOrNull()?.coerceIn(1, 50) ?: 20
        val wait = delay.text.toString().toLongOrNull()?.coerceIn(5, 3600) ?: 10
        if (body.isBlank() || recipients.isEmpty()) { status.text = "Enter numbers and a message."; return }
        if (selectedSubId == null) { status.text = "Select an available SIM."; return }
        queue = recipients.take(max).toMutableList(); index = 0; sent = 0; failed = 0; running = true
        start.isEnabled = false; stop.isEnabled = true
        status.text = "Sending to opted-in recipients…"; report.text = "Total: ${queue.size} | Sent: 0 | Failed: 0"
        sendNext(body, wait)
    }

    private fun sendNext(body: String, wait: Long) {
        if (!running || index >= queue.size) {
            running = false; start.isEnabled = true; stop.isEnabled = false
            status.text = if (index >= queue.size) "Completed" else "Stopped"
            report.text = "Total: ${queue.size} | Sent: $sent | Failed: $failed"; return
        }
        val number = queue[index++]
        try {
            val sms = SmsManager.getSmsManagerForSubscriptionId(selectedSubId!!)
            sms.sendMultipartTextMessage(number, null, sms.divideMessage(body), null, null)
            sent++
        } catch (_: Exception) { failed++ }
        report.text = "Total: ${queue.size} | Sent: $sent | Failed: $failed"
        status.text = "Processed ${index}/${queue.size}"
        handler.postDelayed({ sendNext(body, wait) }, wait * 1000)
    }

    override fun onDestroy() { running = false; handler.removeCallbacksAndMessages(null); super.onDestroy() }
}
