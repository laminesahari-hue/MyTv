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

    private val defaultChannels = listOf(
        Channel(38, "SkySp Fball", "SKY\nFBALL", "#0055A5", "SKY", "FOOTBALL HD",
            "Premier League : Arsenal vs Man City", "17:30 - 19:30",
            "Post-Match Analysis", "19:30 - 20:30", "120 Min", "FHD 1080p | H.265 | IPTV",
            "https://mux.dev"),
        Channel(39, "SkySp News", "SKY\nNEWS", "#C0392B", "SKY", "SPORTS NEWS",
            "Transfer Centre & Breaking News", "18:00 - 19:00",
            "Good Evening Sports Report", "19:00 - 20:00", "60 Min", "FHD 1080p | H.264 | IPTV",
            "https://googleapis.com"),
        Channel(40, "SkySp Golf", "SKY\nGOLF", "#1E8449", "SKY", "GOLF HD",
            "DP World Tour Championship", "16:00 - 19:00",
            "Golfing World Weekly", "19:00 - 19:30", "180 Min", "FHD 1080p | H.265 | IPTV",
            "https://googleapis.com"),
        Channel(41, "SkySp Golf HD", "SKY\nGOLF", "#1E8449", "SKY", "GOLF UHD",
            "PGA Tour Highlights", "18:00 - 19:00",
            "Inside the PGA Tour", "19:00 - 19:30", "60 Min", "4K UHD | HEVC | IPTV",
            "https://googleapis.com"),
        Channel(42, "Sky Sports F1", "SKY\nF1", "#D32F2F", "SKY", "SPORTS F1",
            "Grand Prix - Qualifications", "17:00 - 18:30",
            "Ted's Qualifying Notebook", "18:30 - 19:00", "90 Min", "FHD 1080p | H.265 | IPTV",
            "https://googleapis.com"),
        Channel(43, "Sky Crime 1", "SKY\nCRIME", "#D68910", "SKY", "CRIME",
            "Dossiers Criminels : L'enquête", "18:00 - 19:00",
            "Cold Case Files - S04E08", "19:00 - 20:00", "60 Min", "HD 720p | H.264 | IPTV",
            "https://googleapis.com"),
        Channel(44, "Sky Witness", "SKY\nWITNESS", "#2980B9", "SKY", "WITNESS",
            "The Rookie - Saison 6 Ep 4", "18:00 - 18:55",
            "Law & Order: SVU", "18:55 - 19:50", "55 Min", "FHD 1080p | H.265 | IPTV",
            "https://googleapis.com"),
        Channel(45, "SkyNewsArabia", "SKY\nNEWS", "#B71C1C", "beIN", "SPORTS HD",
            "Salle de presse - partie 1 22h00 : ep 500", "18:00 - 18:59",
            "Salle de presse - partie 2 23h00 : ep 500", "18:59 - 20:00", "59 Min", "FHD 1080p | H.265 | IPTV",
            "https://mux.dev"),
        Channel(46, "SkySp Mix", "SKY\nMIX", "#2C3E50", "SKY", "SPORTS MIX",
            "Champions Cup Rugby", "18:00 - 19:00",
            "World Darts Championship", "19:00 - 21:00", "60 Min", "FHD 1080p | H.265 | IPTV",
            "https://googleapis.com"),
        Channel(47, "Star Gold HD", "★\nSTAR", "#8E44AD", "STAR", "GOLD HD",
            "Cinéma Bollywood : Soirée Spéciale", "17:30 - 20:30",
            "Bollywood Box Office", "20:30 - 21:00", "180 Min", "FHD 1080p | H.265 | IPTV",
            "https://googleapis.com")
    )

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

            currentChannels.addAll(defaultChannels)
            adapter = ChannelAdapter(currentChannels) { index ->
                switchChannel(index)
            }
            rvChannels.layoutManager = LinearLayoutManager(this)
            rvChannels.adapter = adapter

            // Clic court sur la vidéo : affiche/masque l'interface OSD
            playerView.setOnClickListener { toggleOsd() }

            // Appui long sur la vidéo OU clic sur la barre du bas : ouvre Réglages GOGO
            playerView.setOnLongClickListener {
                showSettingsDialog()
                true
            }
            findViewById<TextView>(R.id.tvRemoteHints)?.apply {
                text = "AUDIO   |   RECHERCHER   |   REGLAGES GOGO (APPUYER ICI)"
                setOnClickListener { showSettingsDialog() }
            }

            // Charger l'abonnement sauvegardé s'il existe
            val prefs = getSharedPreferences("MyTvPrefs", Context.MODE_PRIVATE)
            val savedM3u = prefs.getString("m3u_url", null)
            if (!savedM3u.isNullOrBlank()) {
                loadM3uPlaylist(savedM3u)
            } else {
                adapter.selectIndex(7)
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
