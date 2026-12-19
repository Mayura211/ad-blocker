package com.adshield.mini

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast

class SettingsActivity : Activity() {

    private lateinit var controller: PrivateDnsController
    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        controller = PrivateDnsController(this)
        input = findViewById(R.id.hostnameInput)
        input.setText(controller.configuredHostname)

        findViewById<Button>(R.id.saveButton).setOnClickListener { save(input.text.toString()) }
        findViewById<Button>(R.id.resetButton).setOnClickListener {
            input.setText(HostnameValidator.DEFAULT_HOSTNAME)
            save(HostnameValidator.DEFAULT_HOSTNAME)
        }
    }

    private fun save(raw: String) {
        if (!HostnameValidator.isValid(raw)) {
            input.error = getString(R.string.err_invalid_hostname)
            return
        }
        when (val r = controller.changeHostname(raw)) {
            is ToggleResult.Done -> {
                Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show()
                finish()
            }
            is ToggleResult.Failed ->
                Toast.makeText(this, r.error.messageRes(), Toast.LENGTH_LONG).show()
        }
    }
}
