package com.example.mytv

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var osdContainer: View
    private lateinit var rvChannels: RecyclerView
    private lateinit var adapter: ChannelAdapter

    private val currentChannels = mutableListOf<Channel>()

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            clockHandler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)

            playerView = findViewById(R.id.playerView)
            osdContainer = findViewById(R.id.osdContainer)
            rvChannels = findViewById(R.id.rvChannels)

            player = ExoPlayer.Builder(this).build()
            playerView.player = player

            adapter = ChannelAdapter(currentChannels) { index ->
                switchChannel(index)
            }
            rvChannels.layoutManager = LinearLayoutManager(this)
            rvChannels.adapter = adapter

            playerView.setOnClickListener { toggleOsd() }
            playerView.setOnLongClickListener {
                showSettingsDialog()
                true
            }
            findViewById<TextView>(R.id.tvRemoteHints)?.apply {
                text = "AUDIO   |   RECHERCHER   |   REGLAGES GOGO (APPUYER ICI)"
                setOnClickListener { showSettingsDialog() }
            }

            val prefs = getSharedPreferences("MyTvPrefs", Context.MODE_PRIVATE)
            val savedM3u = prefs.getString("m3u_url", null)
            val lastIndex = prefs.getInt("last_channel_index", 0)
            val cacheFile = File(filesDir, "cached_playlist.m3u")

            if (!savedM3u.isNullOrBlank()) {
                if (cacheFile.exists()) {
                    val cachedChannels = parseM3uLines(cacheFile.readLines())
                    if (cachedChannels.isNotEmpty()) {
                        val safeIdx = lastIndex.coerceIn(0, cachedChannels.size - 1)
                        adapter.updateChannels(cachedChannels, safeIdx)
                        switchChannel(safeIdx)
                    }
                }
                loadM3uPlaylist(savedM3u, keepCurrentIndex = cacheFile.exists())
            } else {
                findViewById<TextView>(R.id.tvEpgChannelName)?.text = "Aucun abonnement"
                findViewById<TextView>(R.id.tvEpgNowTitle)?.text = "Entrez votre code GOGO ou lien M3U"
                showSettingsDialog()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Erreur: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun showSettingsDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null)
        val rgMode = dialogView.findViewById<RadioGroup>(R.id.rgMode)
        val rbGogo = dialogView.findViewById<RadioButton>(R.id.rbGogo)
        val rbXtream = dialogView.findViewById<RadioButton>(R.id.rbXtream)
        val rbM3u = dialogView.findViewById<RadioButton>(R.id.rbM3u)

        val etServer = dialogView.findViewById<EditText>(R.id.etServerUrl)
        val etUser = dialogView.findViewById<EditText>(R.id.etUsername)
        val etPass = dialogView.findViewById<EditText>(R.id.etPassword)
        val etFullM3u = dialogView.findViewById<EditText>(R.id.etM3uFullUrl)

        val prefs = getSharedPreferences("MyTvPrefs", Context.MODE_PRIVATE)
        etServer.setText(prefs.getString("server", ""))
        etUser.setText(prefs.getString("user", ""))
        etPass.setText(prefs.getString("pass", ""))
        etFullM3u.setText(prefs.getString("m3u_url", ""))

        rgMode.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.rbM3u -> {
                    etServer.visibility = View.GONE
                    etUser.visibility = View.GONE
                    etPass.visibility = View.GONE
                    etFullM3u.visibility = View.VISIBLE
                }
                R.id.rbGogo -> {
                    etServer.visibility = View.VISIBLE
                    etUser.visibility = View.VISIBLE
                    etPass.visibility = View.GONE
                    etFullM3u.visibility = View.GONE
                }
                else -> {
                    etServer.visibility = View.VISIBLE
                    etUser.visibility = View.VISIBLE
                    etPass.visibility = View.VISIBLE
                    etFullM3u.visibility = View.GONE
                }
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialogView.findViewById<Button>(R.id.btnCancelSettings).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<Button>(R.id.btnSaveSettings).setOnClickListener {
            val finalUrl = when {
                rbM3u.isChecked -> etFullM3u.text.toString().trim()
                rbGogo.isChecked -> {
                    val srv = etServer.text.toString().trim().trimEnd('/')
                    val code = etUser.text.toString().trim()
                    if (srv.isNotEmpty() && code.isNotEmpty()) "$srv/get.php?username=$code&password=$code&type=m3u_plus&output=ts" else ""
                }
                else -> {
                    val srv = etServer.text.toString().trim().trimEnd('/')
                    val usr = etUser.text.toString().trim()
                    val pwd = etPass.text.toString().trim()
                    if (srv.isNotEmpty() && usr.isNotEmpty()) "$srv/get.php?username=$usr&password=$pwd&type=m3u_plus&output=ts" else ""
                }
            }

            if (finalUrl.isEmpty()) {
                Toast.makeText(this, "Veuillez remplir les champs requis", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.edit()
                .putString("server", etServer.text.toString().trim())
                .putString("user", etUser.text.toString().trim())
                .putString("pass", etPass.text.toString().trim())
                .putString("m3u_url", finalUrl)
                .putInt("last_channel_index", 0)
                .apply()

            dialog.dismiss()
            loadM3uPlaylist(finalUrl, keepCurrentIndex = false)
        }

        dialog.show()
    }

    private fun parseM3uLines(lines: List<String>): List<Channel> {
        val parsed = mutableListOf<Channel>()
        var currentName = "Chaîne IPTV"
        var counter = 1

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXTINF:")) {
                val commaIdx = trimmed.lastIndexOf(',')
                if (commaIdx != -1 && commaIdx + 1 < trimmed.length) {
                    currentName = trimmed.substring(commaIdx + 1).trim()
                }
            } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                val badge = currentName.take(4).uppercase(Locale.getDefault())
                parsed.add(
                    Channel(
                        number = counter++,
                        name = currentName,
                        badgeText = badge,
                        badgeColor = "#0055A5",
                        watermarkBrand = "GOGO",
                        watermarkCat = "IPTV HD",
                        nowTitle = "Diffusion en direct - $currentName",
                        nowTime = "En cours",
                        nextTitle = "Programme suivant",
                        nextTime = "À suivre",
                        duration = "LIVE",
                        techInfo = "FHD 1080p | H.265 | IPTV",
                        streamUrl = trimmed
                    )
                )
            }
        }
        return parsed
    }

    private fun loadM3uPlaylist(m3uUrl: String, keepCurrentIndex: Boolean) {
        if (!keepCurrentIndex) {
            Toast.makeText(this, "Connexion au serveur GOGO / IPTV...", Toast.LENGTH_SHORT).show()
        }
        Thread {
            try {
                val conn = URL(m3uUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 15000
                val rawText = conn.inputStream.bufferedReader().readText()
                val lines = rawText.lines()
                val parsed = parseM3uLines(lines)

                if (parsed.isNotEmpty()) {
                    File(filesDir, "cached_playlist.m3u").writeText(rawText)
                }

                runOnUiThread {
                    if (parsed.isNotEmpty()) {
                        val prefs = getSharedPreferences("MyTvPrefs", Context.MODE_PRIVATE)
                        val targetIndex = if (keepCurrentIndex) {
