package com.maicon.jarvis

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.maicon.jarvis.data.AssistantPrefs
import com.maicon.jarvis.data.SecretStore

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        val prefs = AssistantPrefs(this)
        val secrets = SecretStore(this)
        val endpoint = findViewById<EditText>(R.id.inputEndpoint)
        val model = findViewById<EditText>(R.id.inputModel)
        val apiKey = findViewById<EditText>(R.id.inputApiKey)
        val status = findViewById<TextView>(R.id.txtSettingsStatus)
        endpoint.setText(prefs.endpoint)
        model.setText(prefs.model)

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnSave).setOnClickListener {
            val endpointValue = endpoint.text.toString().trim()
            val modelValue = model.text.toString().trim()
            val keyValue = apiKey.text.toString().trim()
            if (!endpointValue.startsWith("https://")) {
                status.text = "Use uma URL HTTPS válida."
                return@setOnClickListener
            }
            if (modelValue.isBlank()) {
                status.text = "Informe o identificador do modelo."
                return@setOnClickListener
            }
            prefs.endpoint = endpointValue
            prefs.model = modelValue
            if (keyValue.isNotBlank()) secrets.save(keyValue)
            apiKey.text.clear()
            status.text = "Configurações salvas neste aparelho."
            Toast.makeText(this, "Configurações salvas.", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnClearKey).setOnClickListener {
            secrets.clear()
            apiKey.text.clear()
            status.text = "Chave de API apagada."
            Toast.makeText(this, "Chave apagada.", Toast.LENGTH_SHORT).show()
        }
    }
}
