package com.adshield.mini

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var controller: PrivateDnsController
    private lateinit var observer: DnsSettingsObserver

    private lateinit var stateText: TextView
    private lateinit var stateDetail: TextView
    private lateinit var toggleButton: Button
    private lateinit var hostnameText: TextView
    private lateinit var currentDnsText: TextView
    private lateinit var permissionText: TextView
    private lateinit var vpnWarning: TextView
    private lateinit var onboarding: View
    private lateinit var adbCommand: TextView

    private val adbCommandText: String
        get() = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        controller = PrivateDnsController(this)
        observer = DnsSettingsObserver(this) { render() }

        stateText = findViewById(R.id.stateText)
        stateDetail = findViewById(R.id.stateDetail)
        toggleButton = findViewById(R.id.toggleButton)
        hostnameText = findViewById(R.id.hostnameText)
        currentDnsText = findViewById(R.id.currentDnsText)
        permissionText = findViewById(R.id.permissionText)
        vpnWarning = findViewById(R.id.vpnWarning)
        onboarding = findViewById(R.id.onboarding)
        adbCommand = findViewById(R.id.adbCommand)
        adbCommand.text = adbCommandText

        toggleButton.setOnClickListener {
            val result = controller.toggle()
            if (result is ToggleResult.Failed) {
                Toast.makeText(this, result.error.messageRes(), Toast.LENGTH_LONG).show()
            }
            render()
        }
        findViewById<Button>(R.id.copyButton).setOnClickListener {
            val cm = getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText("adb", adbCommandText))
            Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.verifyButton).setOnClickListener {
            val granted = controller.hasWritePermission()
            Toast.makeText(
                this,
                if (granted) R.string.verify_ok else R.string.verify_missing,
                Toast.LENGTH_LONG,
            ).show()
            render()
        }
        findViewById<Button>(R.id.settingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        observer.start()
        render()
    }

    override fun onPause() {
        observer.stop()
        super.onPause()
    }

    private fun render() {
        val s = controller.status()
        val hasPermission = controller.hasWritePermission()

        stateText.text = getString(if (s.enabled) R.string.state_on else R.string.state_off)
        stateText.setTextColor(if (s.enabled) Color.parseColor("#2E7D32") else Color.parseColor("#757575"))
        stateDetail.text = when {
            s.readiness == Readiness.UNSUPPORTED -> getString(R.string.err_unsupported)
            s.readiness == Readiness.NO_PERMISSION && !s.enabled -> getString(R.string.detail_need_permission)
            s.readiness == Readiness.INVALID_HOSTNAME -> getString(R.string.err_invalid_hostname)
            s.enabled -> getString(R.string.detail_on)
            else -> getString(R.string.detail_off)
        }

        toggleButton.isEnabled = s.readiness == Readiness.READY
        toggleButton.setText(if (s.enabled) R.string.btn_turn_off else R.string.btn_turn_on)

        hostnameText.text = getString(R.string.label_hostname, s.configuredHostname)
        currentDnsText.text = getString(R.string.label_current_dns, describe(s.current))
        permissionText.text = getString(
            R.string.label_permission,
            getString(if (hasPermission) R.string.perm_granted else R.string.perm_missing),
        )
        onboarding.visibility = if (hasPermission) View.GONE else View.VISIBLE
        vpnWarning.visibility = if (s.vpnActive) View.VISIBLE else View.GONE
    }

    private fun describe(c: DnsConfig): String = when (c.kind) {
        DnsKind.OFF -> getString(R.string.dns_off)
        DnsKind.AUTOMATIC -> getString(R.string.dns_auto)
        DnsKind.HOSTNAME -> getString(R.string.dns_hostname, c.specifier.orEmpty())
        DnsKind.UNKNOWN -> getString(R.string.dns_unknown, c.mode.orEmpty())
    }
}
