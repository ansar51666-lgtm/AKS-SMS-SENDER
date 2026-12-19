package com.aks.smssender

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.InputType
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var numbers: EditText
    private lateinit var message: EditText
    private lateinit var delay: EditText
    private lateinit var batchLimit: EditText
    private lateinit var simChoice: Spinner
    private lateinit var status: TextView
    private lateinit var report: TextView
    private lateinit var progress: ProgressBar
    private var running = false
    private var sent = 0
    private var failed = 0
    private var worker: Thread? = null
    private val logs = StringBuilder()
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE), 7)
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 18); setBackgroundColor(Color.rgb(9, 14, 30)) }
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val head = TextView(this).apply { text = "✉  AKS SMS SENDER"; textSize = 25f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(0, 12, 0, 8) }
        body.addView(head)
        val mascot = TextView(this).apply { text = "🐭  AKS MOUSE  •  READY"; textSize = 17f; gravity = Gravity.CENTER; setTextColor(Color.rgb(95, 220, 255)); setPadding(0, 4, 0, 14) }
        body.addView(mascot)
        body.addView(label("PHONE NUMBERS (one per line or comma separated)"))
        numbers = edit("03001234567\n923001234567", 5); body.addView(numbers)
        val add = button("ADD NUMBERS") { numbers.append("\n") }; body.addView(add)
        body.addView(label("MESSAGE"))
        message = edit("Write your SMS here...", 4); body.addView(message)
        body.addView(label("DELAY BETWEEN SMS (seconds; minimum 30)"))
        delay = edit("30", 1).apply { inputType = InputType.TYPE_CLASS_NUMBER }; body.addView(delay)
        body.addView(label("SENDING LIMIT (unique recipients per run; maximum 85)"))
        batchLimit = edit("85", 1).apply { inputType = InputType.TYPE_CLASS_NUMBER }; body.addView(batchLimit)
        body.addView(label("CHOOSE SIM MANUALLY FOR THIS RUN"))
        simChoice = Spinner(this)
        val sims = getSims()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, sims.map { it.second })
        simChoice.adapter = adapter
        body.addView(simChoice)
        body.addView(label("Sending is only for recipients who explicitly agreed to receive your messages. Android/carrier limits apply."))
        val consent = CheckBox(this).apply { text = "I confirm every recipient opted in and this message is lawful."; setTextColor(Color.WHITE) }; body.addView(consent)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 12, 0, 8) }
        actions.addView(button("START") {
            if (!consent.isChecked) { toast("Please confirm recipient consent first."); return@button }
            startSending(sims)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(button("STOP") { running = false; status.text = "Stopped by user" }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(button("CLEAR") { numbers.text.clear(); message.text.clear(); logs.clear(); report.text = "No reports yet"; sent = 0; failed = 0 }, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(actions)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = 0 }; body.addView(progress)
        status = label("STATUS: Idle"); body.addView(status)
        body.addView(label("TOTAL REPORTS"))
        report = TextView(this).apply { text = "No reports yet"; textSize = 13f; setTextColor(Color.LTGRAY); setPadding(8, 8, 8, 8) }; body.addView(report)
        body.addView(label("AKS-CALLER  •  OTHER APPS  •  DIGITAL MARKETING"))
        body.addView(TextView(this).apply { text = "WhatsApp: 03333997576"; gravity = Gravity.CENTER; setTextColor(Color.rgb(70, 220, 180)); textSize = 16f })
        scroll.addView(body); root.addView(scroll); setContentView(root)
    }

    private fun getSims(): List<Pair<Int, String>> {
        return try {
            val list = getSystemService(TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            val active = list.activeSubscriptionInfoList ?: emptyList()
            if (active.isEmpty()) listOf(-1 to "Default SIM (system selected)") else active.map { it.subscriptionId to "SIM ${it.simSlotIndex + 1} • ${it.carrierName}" }
        } catch (_: Exception) { listOf(-1 to "Default SIM (system selected)") }
    }

    private fun startSending(sims: List<Pair<Int, String>>) {
        if (running) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) { toast("SMS permission is required"); return }
        val recipients = numbers.text.toString().split(Regex("[,;\\s]+" )).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val msg = message.text.toString().trim()
        val wait = (delay.text.toString().toLongOrNull() ?: 30L).coerceAtLeast(30L)
        val limit = (batchLimit.text.toString().toIntOrNull() ?: 85).coerceIn(1, 85)
        if (recipients.isEmpty() || msg.isBlank()) { toast("Add numbers and write a message first"); return }
        if (recipients.size > limit) { toast("You entered ${recipients.size} unique numbers. Your selected limit is $limit. Reduce the list or raise the limit (maximum 85)."); return }
        val firstId = simChoice.selectedItemPosition.coerceIn(0, sims.lastIndex).let { sims[it].first }
        running = true; sent = 0; failed = 0; logs.clear(); progress.max = recipients.size; progress.progress = 0
        status.text = "STATUS: Sending on selected SIM…"
        worker = Thread {
            recipients.forEachIndexed { index, number ->
                if (!running) return@Thread
                try {
                    val manager = if (firstId >= 0) SmsManager.getSmsManagerForSubscriptionId(firstId) else SmsManager.getDefault()
                    val parts = manager.divideMessage(msg)
                    manager.sendMultipartTextMessage(number, null, parts, null, null)
                    sent++
                    appendLog("SENT", number)
                } catch (e: Exception) { failed++; appendLog("FAILED", "$number (${e.javaClass.simpleName})") }
                ui.post { progress.progress = index + 1; status.text = "STATUS: ${index + 1}/${recipients.size} processed • Sent $sent • Failed $failed"; report.text = logs.toString() }
                if (index < recipients.lastIndex) try { Thread.sleep(wait * 1000L) } catch (_: InterruptedException) { return@Thread }
            }
            running = false
            ui.post { status.text = "STATUS: Run finished. Accepted $sent • Failed $failed. Select the other SIM manually before the next run."; report.text = logs.toString() }
        }.also { it.start() }
    }

    private fun appendLog(kind: String, value: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        logs.append("[$time] $kind: $value\n")
    }
    private fun label(s: String) = TextView(this).apply { text = s; setTextColor(Color.rgb(165, 190, 225)); textSize = 13f; setPadding(2, 12, 2, 5) }
    private fun edit(hintText: String, lines: Int) = EditText(this).apply { hint = hintText; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setBackgroundColor(Color.rgb(25, 35, 58)); setPadding(12, 8, 12, 8); minLines = lines; gravity = Gravity.TOP; textSize = 15f }
    private fun button(t: String, action: () -> Unit, params: LinearLayout.LayoutParams? = null): Button = Button(this).apply { text = t; setOnClickListener { action() }; if (params != null) layoutParams = params }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    override fun onDestroy() { running = false; worker?.interrupt(); super.onDestroy() }
}
