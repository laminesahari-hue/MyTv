package com.example.mytv

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var playerView: PlayerView
    private lateinit var osdContainer: ConstraintLayout
    private lateinit var rvChannels: RecyclerView
    private lateinit var adapter: ChannelAdapter

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            clockHandler.postDelayed(this, 1000)
        }
    }

    private val channelList = listOf(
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playerView = findViewById(R.id.playerView)
        osdContainer = findViewById(R.id.osdContainer)
        rvChannels = findViewById(R.id.rvChannels)

        player = ExoPlayer.Builder(this).build()
        playerView.player = player

        adapter = ChannelAdapter(channelList) { index ->
            switchChannel(index)
        }
        rvChannels.layoutManager = LinearLayoutManager(this)
        rvChannels.adapter = adapter

        playerView.setOnClickListener {
            toggleOsd()
        }

        switchChannel(7)
    }

    private fun switchChannel(index: Int) {
        val ch = channelList[index]

        findViewById<TextView>(R.id.tvEpgChannelName).text = ch.name
        findViewById<TextView>(R.id.tvEpgNowTitle).text = ch.nowTitle
        findViewById<TextView>(R.id.tvEpgNowTime).text = ch.nowTime
        findViewById<TextView>(R.id.tvEpgNextTitle).text = ch.nextTitle
        findViewById<TextView>(R.id.tvEpgNextTime).text = ch.nextTime
        findViewById<TextView>(R.id.tvEpgDuration).text = ch.duration
        findViewById<TextView>(R.id.tvEpgTech).text = "${ch.techInfo}   [||||| ]"
        findViewById<TextView>(R.id.tvWatermarkBrand).text = ch.watermarkBrand
        findViewById<TextView>(R.id.tvWatermarkCat).text = ch.watermarkCat

        rvChannels.scrollToPosition(index)

        val mediaItem = MediaItem.fromUri(ch.streamUrl)
        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()
    }

    private fun toggleOsd() {
        osdContainer.visibility = if (osdContainer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }

    private fun updateClock() {
        val now = Date()
        findViewById<TextView>(R.id.tvClockTime).text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        findViewById<TextView>(R.id.tvClockDate).text = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(now)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                osdContainer.visibility = View.VISIBLE
                adapter.selectIndex(adapter.selectedPosition + 1)
                true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                osdContainer.visibility = View.VISIBLE
                adapter.selectIndex(adapter.selectedPosition - 1)
                true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                toggleOsd()
                true
            }
            KeyEvent.KEYCODE_PROG_RED -> {
                player.volume = if (player.volume > 0f) 0f else 1f
                Toast.makeText(this, if (player.volume == 0f) "Son coupé" else "Son activé", Toast.LENGTH_SHORT).show()
                true
            }
            KeyEvent.KEYCODE_PROG_GREEN -> {
                toggleOsd()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onResume() {
        super.onResume()
        clockHandler.post(clockRunnable)
    }

    override fun onPause() {
        super.onPause()
        clockHandler.removeCallbacks(clockRunnable)
        player.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        player.release()
    }
}
