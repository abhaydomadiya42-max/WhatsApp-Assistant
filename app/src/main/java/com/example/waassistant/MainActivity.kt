package com.example.waassistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.speech.RecognizerIntent
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val REQ_SPEECH = 100
    private val REQ_PERMS = 200
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(60, 60, 60, 60)
        }

        statusText = TextView(this).apply {
            text = "WA Jarvis ready hai"
            textSize = 20f
            gravity = Gravity.CENTER
        }

        val button = Button(this).apply {
            text = "Bolo"
            setOnClickListener { askPermissionsThenListen() }
        }

        layout.addView(statusText)
        layout.addView(button)
        setContentView(layout)
    }

    private fun askPermissionsThenListen() {
        val needed = arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            .toTypedArray()
        if (needed.isEmpty()) startListening() else requestPermissions(needed, REQ_PERMS)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMS) startListening()
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Bolo...")
        }
        startActivityForResult(intent, REQ_SPEECH)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            val text = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                ?: return
            statusText.text = "Suna: $text"
            handleCommand(text)
        }
    }

    private fun handleCommand(text: String) {
        val cmd = text.lowercase()

        // 1. YouTube search
        if (cmd.contains("youtube") && cmd.contains("search")) {
            val query = cmd.substringAfter("search").trim()
            openUrl("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
            return
        }

        // 2. "send the message" (pehle message compose ho chuka hona chahiye)
        if (cmd.contains("send") && !cmd.contains("whatsapp") && PendingSend.url != null) {
            PendingSend.active = true
            openWhatsAppUrl(PendingSend.url!!)
            return
        }

        // 3. WhatsApp
        if (cmd.contains("whatsapp")) {
            if (cmd.contains("find") && cmd.contains("message")) {
                // "open whatsapp and find rahul and message kal aaunga [and send]"
                val name = cmd.substringAfter("find").substringBefore("message")
                    .trim().removeSuffix("and").trim()
                var msg = cmd.substringAfter("message").trim()
                val autoSend = msg.endsWith("and send") || msg.endsWith("send")
                msg = msg.removeSuffix("and send").removeSuffix("send").trim()
                sendWhatsApp(name, msg, autoSend)
            } else {
                openApp("com.whatsapp")
            }
            return
        }

        toast("Ye command samajh nahi aayi")
    }

    private fun sendWhatsApp(name: String, msg: String, autoSend: Boolean) {
        if (name.isEmpty()) {
            toast("Contact ka naam samajh nahi aaya")
            return
        }
        val number = findContactNumber(name)
        if (number == null) {
            toast("Contact nahi mila: $name")
            return
        }

        var digits = number.filter { it.isDigit() }
        if (digits.length == 10) {
            digits = "91$digits"                       // India ka code
        } else if (digits.length == 11 && digits.startsWith("0")) {
            digits = "91" + digits.drop(1)
        }

        val url = "https://wa.me/$digits?text=${Uri.encode(msg)}"
        PendingSend.url = url
        PendingSend.active = autoSend                  // "and send" bola ho to turant send
        openWhatsAppUrl(url)
    }

    private fun findContactNumber(name: String): String? {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            toast("Contacts ki permission do")
            return null
        }
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "LOWER(${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}) LIKE ?",
            arrayOf("%$name%"),
            null
        )
        cursor?.use {
            if (it.moveToFirst()) return it.getString(0)
        }
        return null
    }

    private fun openWhatsAppUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.whatsapp"))
    }

    private fun openApp(pkg: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) startActivity(launch) else toast("WhatsApp installed nahi hai")
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }
}
