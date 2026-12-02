package com.maicon.jarvis.assistant

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.os.BatteryManager
import android.content.IntentFilter
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class CommandRouter(private val activity: Activity) {
    fun handle(raw: String): String? {
        val command = normalize(raw).trim()
        if (command.isBlank()) return null
        return when {
            command.contains("que horas") || command == "hora" || command.contains("hora atual") ->
                "Agora são " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + "."
            command.contains("que dia") || command.contains("data de hoje") || command == "data" ->
                "Hoje é " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, dd 'de' MMMM 'de' yyyy", Locale("pt", "BR"))) + "."
            command.contains("nivel da bateria") || command.contains("porcentagem da bateria") || command == "bateria" ->
                batteryStatus()
            command.startsWith("pesquisar ") || command.startsWith("pesquise ") ||
                command.startsWith("buscar ") || command.startsWith("procure ") ->
                searchWeb(raw.substringAfter(' ').trim())
            command.startsWith("ligar para ") || command.startsWith("telefonar para ") ->
                dial(raw.substringAfter(" para ", "").trim())
            command.startsWith("criar alarme ") || command.startsWith("definir alarme ") ||
                command.startsWith("colocar alarme ") -> setAlarm(raw)
            command.startsWith("timer ") || command.startsWith("temporizador ") ||
                command.startsWith("cronometro ") -> setTimer(command)
            command.startsWith("abrir ") || command.startsWith("abre ") ||
                command.startsWith("iniciar ") || command.startsWith("acessar ") ->
                openTarget(command.substringAfter(' ').trim())
            command == "ajuda" || command.contains("quais comandos") || command.contains("o que voce faz") ->
                helpText()
            command.startsWith("ola") || command.startsWith("bom dia") ||
                command.startsWith("boa tarde") || command.startsWith("boa noite") ->
                "Olá. Estou ativo e pronto para receber comandos."
            else -> null
        }
    }

    private fun openTarget(target: String): String = when {
        target.contains("wifi") || target.contains("wi-fi") || target.contains("internet") ->
            openIntent(Intent(Settings.ACTION_WIFI_SETTINGS), "Abrindo as configurações de Wi-Fi.")
        target.contains("bluetooth") ->
            openIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Abrindo as configurações de Bluetooth.")
        target.contains("configur") || target == "ajustes" || target == "sistema" ->
            openIntent(Intent(Settings.ACTION_SETTINGS), "Abrindo as configurações do Android.")
        target.contains("som") || target.contains("volume") || target.contains("audio") ->
            openIntent(Intent(Settings.ACTION_SOUND_SETTINGS), "Abrindo as configurações de som.")
        target.contains("bateria") ->
            openIntent(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), "Abrindo as configurações de bateria.")
        target.contains("alarme") || target.contains("relogio") ->
            openIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS), "Abrindo os alarmes.")
        target.contains("camera") || target.contains("foto") ->
            openIntent(Intent(MediaStore.ACTION_IMAGE_CAPTURE), "Abrindo a câmera.")
        target.contains("galeria") || target.contains("fotos") ->
            openIntent(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), "Abrindo a seleção de imagens.")
        target.contains("arquivos") || target.contains("gerenciador de arquivos") ->
            openIntent(Intent(Intent.ACTION_GET_CONTENT).setType("*/*"), "Abrindo o seletor de arquivos.")
        target.contains("whatsapp") -> launchApp("com.whatsapp", "WhatsApp", "https://www.whatsapp.com/")
        target.contains("youtube") -> launchApp("com.google.android.youtube", "YouTube", "https://m.youtube.com/")
        target.contains("chrome") || target.contains("navegador") || target.contains("google") ->
            launchApp("com.android.chrome", "Chrome", "https://www.google.com/")
        target.contains("instagram") -> launchApp("com.instagram.android", "Instagram", "https://www.instagram.com/")
        target.contains("spotify") -> launchApp("com.spotify.music", "Spotify", "https://open.spotify.com/")
        target.contains("telegram") -> launchApp("org.telegram.messenger", "Telegram", "https://web.telegram.org/")
        target.contains("maps") || target.contains("mapas") -> launchApp("com.google.android.apps.maps", "Google Maps", "https://maps.google.com/")
        target.contains("gmail") || target.contains("email") -> launchApp("com.google.android.gm", "Gmail", "https://mail.google.com/")
        target.startsWith("site ") || target.startsWith("o site ") ->
            openWebsite(target.substringAfter("site ").trim())
        else -> openWebsite(target)
    }

    private fun launchApp(packageName: String, label: String, fallbackUrl: String): String {
        val launch = activity.packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            return try {
                activity.startActivity(launch)
                "Abrindo " + label + "."
            } catch (_: Exception) {
                openUrl(fallbackUrl, "Não consegui iniciar o aplicativo. Abrindo a versão web.")
            }
        }
        return openUrl(fallbackUrl, label + " não está instalado. Abrindo a versão web.")
    }

    private fun openWebsite(value: String): String {
        var url = value.trim()
        if (url.isBlank()) return "Diga o endereço do site que devo abrir."
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            if (!url.contains('.') || url.contains(' ')) return searchWeb(url)
            url = "https://" + url
        }
        return openUrl(url, "Abrindo " + url + ".")
    }

    private fun searchWeb(query: String): String {
        val clean = query.trim()
        if (clean.isBlank()) return "Diga o que deseja pesquisar."
        return openUrl("https://www.google.com/search?q=" + Uri.encode(clean), "Pesquisando na web por: " + clean)
    }

    private fun dial(value: String): String {
        val number = value.filter { it.isDigit() || it == '+' }
        if (number.length < 3) return "Não consegui identificar o número. Diga: ligar para seguido do número."
        return openIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)), "Abrindo o discador para revisar o número. Nenhuma chamada será feita automaticamente.")
    }

    private fun setAlarm(raw: String): String {
        val match = Regex("""(?i)(?:as|às|para)?\s*(\d{1,2})(?::(\d{2}))?""").find(raw)
            ?: return "Informe o horário, por exemplo: criar alarme às 07:30."
        val hour = match.groupValues[1].toIntOrNull() ?: return "Horário inválido."
        val minute = match.groupValues[2].ifBlank { "0" }.toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59) return "Horário inválido. Use o formato 07:30."
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Alarme JARVIS")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        return openIntent(intent, "Solicitando ao relógio um alarme para %02d:%02d.".format(hour, minute))
    }

    private fun setTimer(command: String): String {
        val match = Regex("""(\d+)\s*(segundos?|minutos?|horas?)""").find(command)
            ?: return "Informe a duração, por exemplo: timer 5 minutos."
        val amount = match.groupValues[1].toIntOrNull() ?: return "Duração inválida."
        val unit = match.groupValues[2]
        val seconds = when {
            unit.startsWith("hora") -> amount * 3600
            unit.startsWith("minuto") -> amount * 60
            else -> amount
        }
        if (seconds !in 1..86400) return "O temporizador deve ter duração entre 1 segundo e 24 horas."
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Temporizador JARVIS")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        return openIntent(intent, "Solicitando um temporizador de " + amount + " " + unit + ".")
    }

    private fun batteryStatus(): String {
        val battery = activity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return "Não consegui consultar a bateria."
        val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return "Nível da bateria indisponível."
        return "A bateria está em " + (level * 100 / scale) + "%."
    }

    private fun openIntent(intent: Intent, success: String): String = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
        success
    } catch (_: Exception) {
        "O Android não encontrou um aplicativo compatível para essa ação."
    }

    private fun openUrl(url: String, success: String): String =
        openIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url)), success)

    private fun helpText(): String =
        "Posso abrir configurações, Wi-Fi, Bluetooth, câmera, galeria, arquivos, WhatsApp, YouTube, Chrome, Instagram, Spotify, Telegram, Maps e Gmail. Também posso pesquisar na web, consultar hora, data e bateria, abrir o discador, criar alarmes e temporizadores. Perguntas gerais precisam de uma API de IA configurada."

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(Locale("pt", "BR")), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
}
