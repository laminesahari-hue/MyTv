package com.example.mytv

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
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
import androidx.media3.ui.AspectRatioFrameLayout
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
    private lateinit var rvGroups: RecyclerView
    private lateinit var rvChannels: RecyclerView
    private lateinit var groupAdapter: GroupAdapter
    private lateinit var channelAdapter: ChannelAdapter

    private val allItems = mutableListOf<Pair<String, Channel>>()
    private val displayedChannels = mutableListOf<Channel>()
    private var currentSection = "TV"
    private var osdTimeoutMs = 0L

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            clockHandler.postDelayed(this, 1000)
        }
    }
    private val hideOsdRunnable = Runnable { osdContainer.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)
            playerView = findViewById(R.id.playerView)
            osdContainer = findViewById(R.id.osdContainer)
            rvGroups = findViewById(R.id.rvGroups)
            rvChannels = findViewById(R.id.rvChannels)

            val okHttpClient = okhttp3.OkHttpClient.Builder()
    .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
    .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

val dataSourceFactory = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(okHttpClient)
    .setUserAgent("VLC/3.0.18 LibVLC/3.0.18")

val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
    .setBufferDurationsMs(15000, 45000, 2500, 5000)
    .build()

val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(this)
    .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
    .setEnableDecoderFallback(true)

player = ExoPlayer.Builder(this, renderersFactory)
    .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory))
    .setLoadControl(loadControl)
    .build()

            playerView.player = player

            groupAdapter = GroupAdapter(mutableListOf()) { groupName ->
                filterByGroup(groupName)
            }
            rvGroups.layoutManager = LinearLayoutManager(this)
            rvGroups.adapter = groupAdapter

            channelAdapter = ChannelAdapter(displayedChannels) { index ->
                switchChannel(index)
            }
            rvChannels.layoutManager = LinearLayoutManager(this)
            rvChannels.adapter = channelAdapter

            setupMenuTabs()

            findViewById<TextView>(R.id.tvRemoteHints)?.visibility = View.GONE


            val prefs = getSharedPreferences("MyTvPrefs", Context.MODE_PRIVATE)
            osdTimeoutMs = prefs.getLong("osd_timeout", 0L)
            applyTheme(prefs.getString("app_theme", "BLUE") ?: "BLUE")
            
            if (prefs.getBoolean("aspect_fit", false)) {
                playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            }

            val savedM3u = prefs.getString("m3u_url", null)
            val cacheFile = File(filesDir, "cached_playlist.m3u")

            if (!savedM3u.isNullOrBlank()) {
                if (cacheFile.exists()) {
                    applyPlaylist(cacheFile.readLines(), prefs.getInt("last_channel_index", 0))
                }
                loadM3uPlaylist(savedM3u, keepCurrentIndex = cacheFile.exists())
            } else {
                findViewById<TextView>(R.id.tvEpgChannelName)?.text = "Aucun abonnement"
                findViewById<TextView>(R.id.tvEpgNowTitle)?.text = "Entrez votre code d'activation ou lien M3U"
                
                showSettingsDialog()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Erreur: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

        private fun setupMenuTabs() {
        val tabs = listOf(
            R.id.tabLiveTv to "TV",
            R.id.tabMovies to "FILMS",
            R.id.tabSeries to "SERIES",
            R.id.tabEpg to "EPG"
        )
        for ((id, sec) in tabs) {
            val tv = findViewById<TextView>(id) ?: continue
            tv.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) tv.setBackgroundColor(Color.parseColor("#1E62D0"))
                else if (currentSection != sec) tv.setBackgroundColor(Color.TRANSPARENT)
            }
            tv.setOnClickListener {
                currentSection = sec
                for ((otherId, _) in tabs) {
                    findViewById<TextView>(otherId)?.setBackgroundColor(Color.TRANSPARENT)
                    findViewById<TextView>(otherId)?.setTextColor(Color.parseColor("#A0B4CC"))
                }
                tv.setBackgroundColor(Color.parseColor("#0059B3"))
                tv.setTextColor(Color.WHITE)
                refreshGroupsForSection()
            }
        }
        findViewById<TextView>(R.id.tabSettings)?.apply {
            setOnFocusChangeListener { _, hasFocus ->
                setBackgroundColor(if (hasFocus) Color.parseColor("#1E62D0") else Color.TRANSPARENT)
            }
            setOnClickListener { showSettingsDialog() }
        }
        rvChannels.post { rvChannels.requestFocus() }
    }

    
            private fun applyTheme(themeKey: String) {
        val (accent, focus, bgMain, bgSub) = when (themeKey) {
            "DARK" -> listOf("#3F3F46", "#52525B", "#EE09090B", "#E618181B")
            "RED" -> listOf("#B91C1C", "#DC2626", "#EE1F0707", "#E62D0C0C")
            "GREEN" -> listOf("#15803D", "#16A34A", "#EE061E11", "#E60B2E1B")
            "PURPLE" -> listOf("#6D28D9", "#7C3AED", "#EE150826", "#E6220E3D")
            else -> listOf("#0059B3", "#1E62D0", "#EE071222", "#E60B192C")
        }
        channelAdapter.accentColor = accent
        channelAdapter.focusColor = focus
        groupAdapter.accentColor = accent
        groupAdapter.focusColor = focus
        channelAdapter.notifyDataSetChanged()
        groupAdapter.notifyDataSetChanged()
        findViewById<View>(R.id.menuSidebar)?.setBackgroundColor(Color.parseColor(bgMain))
        findViewById<View>(R.id.rvGroups)?.setBackgroundColor(Color.parseColor(bgSub))
        findViewById<View>(R.id.rvChannels)?.setBackgroundColor(Color.parseColor(bgSub))
        findViewById<View>(R.id.epgBackground)?.setBackgroundColor(Color.parseColor(bgSub))
            }
           private fun showSettingsDialog() { 
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null)
                val setTabs = listOf(
            R.id.tabSetSub to R.id.panelSub,
            R.id.tabSetTheme to R.id.panelTheme,
            R.id.tabSetPlayer to R.id.panelPlayer,
            R.id.tabSetOsd to R.id.panelOsd,
            R.id.tabSetInfo to R.id.panelInfo
        )
        for ((tabId, panelId) in setTabs) {
            dialogView.findViewById<TextView>(tabId)?.setOnClickListener {
                for ((tId, pId) in setTabs) {
                    dialogView.findViewById<TextView>(tId)?.setBackgroundColor(Color.TRANSPARENT)
                    dialogView.findViewById<TextView>(tId)?.setTextColor(Color.parseColor("#A0B4CC"))
                    dialogView.findViewById<View>(pId)?.visibility = View.GONE
                }
                dialogView.findViewById<TextView>(tabId)?.setBackgroundColor(Color.parseColor("#0059B3"))
                dialogView.findViewById<TextView>(tabId)?.setTextColor(Color.WHITE)
                dialogView.findViewById<View>(panelId)?.visibility = View.VISIBLE
            }
        }
        dialogView.findViewById<TextView>(R.id.tvPlaylistStats)?.text = "Flux chargés : ${allItems.size} chaînes"
        dialogView.findViewById<Button>(R.id.btnToggleMute)?.setOnClickListener {
            val p = player ?: return@setOnClickListener
            p.volume = if (p.volume > 0f) 0f else 1f
            Toast.makeText(this, if (p.volume == 0f) "Son coupé" else "Son activé", Toast.LENGTH_SHORT).show()
        }
        dialogView.findViewById<Button>(R.id.btnClearCache)?.setOnClickListener {
            File(filesDir, "cached_playlist.m3u").delete()
            Toast.makeText(this, "Cache vidé !", Toast.LENGTH_SHORT).show()
        }
        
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
                val themes = listOf(
            R.id.btnThemeBlue to "BLUE",
            R.id.btnThemeDark to "DARK",
            R.id.btnThemeRed to "RED",
            R.id.btnThemeGreen to "GREEN",
            R.id.btnThemePurple to "PURPLE"
        )
        for ((btnId, key) in themes) {
            dialogView.findViewById<Button>(btnId)?.setOnClickListener {
                prefs.edit().putString("app_theme", key).apply()
                applyTheme(key)
                Toast.makeText(this, "Thème appliqué !", Toast.LENGTH_SHORT).show()
            }
        }
        
        etFullM3u.setText(prefs.getString("m3u_url", ""))

        val btnAspect = dialogView.findViewById<Button>(R.id.btnToggleAspect)
        var isFit = prefs.getBoolean("aspect_fit", false)
        btnAspect.text = if (isFit) "Ecran : Original" else "Ecran : Plein"
        btnAspect.setOnClickListener {
            isFit = !isFit
            prefs.edit().putBoolean("aspect_fit", isFit).apply()
            playerView.resizeMode = if (isFit) AspectRatioFrameLayout.RESIZE_MODE_FIT else AspectRatioFrameLayout.RESIZE_MODE_FILL
            btnAspect.text = if (isFit) "Ecran : Original" else "Ecran : Plein"
        }

        val btnOsd = dialogView.findViewById<Button>(R.id.btnToggleOsdTimer)
        fun osdLabel(ms: Long) = when (ms) { 5000L -> "OSD : 5s"; 10000L -> "OSD : 10s"; else -> "OSD : Toujours" }
        btnOsd.text = osdLabel(osdTimeoutMs)
        btnOsd.setOnClickListener {
            osdTimeoutMs = when (osdTimeoutMs) { 0L -> 5000L; 5000L -> 10000L; else -> 0L }
            prefs.edit().putLong("osd_timeout", osdTimeoutMs).apply()
            btnOsd.text = osdLabel(osdTimeoutMs)
            scheduleOsdHide()
        }

        dialogView.findViewById<Button>(R.id.btnRefreshPlaylist).setOnClickListener {
            val url = prefs.getString("m3u_url", "") ?: ""
            if (url.isNotEmpty()) loadM3uPlaylist(url, keepCurrentIndex = false)
        }

        rgMode.setOnCheckedChangeListener { _, checkedId ->
            etServer.visibility = if (checkedId == R.id.rbM3u) View.GONE else View.VISIBLE
            etUser.visibility = if (checkedId == R.id.rbM3u) View.GONE else View.VISIBLE
            etPass.visibility = if (checkedId == R.id.rbXtream) View.VISIBLE else View.GONE
            etFullM3u.visibility = if (checkedId == R.id.rbM3u) View.VISIBLE else View.GONE
        }

                val focusHighlight = View.OnFocusChangeListener { v, hasFocus ->
            v.alpha = if (hasFocus) 1.0f else 0.80f
            v.scaleX = if (hasFocus) 1.05f else 1.0f
            v.scaleY = if (hasFocus) 1.05f else 1.0f
        }
        listOf(
            R.id.btnCancelSettings, R.id.btnSaveSettings, R.id.btnTestConnection,
            R.id.btnThemeBlue, R.id.btnThemeDark, R.id.btnThemeRed, R.id.btnThemeGreen, R.id.btnThemePurple,
            R.id.btnToggleAspect, R.id.btnToggleMute, R.id.btnToggleOsdTimer,
            R.id.btnRefreshPlaylist, R.id.btnClearCache
        ).forEach { id -> dialogView.findViewById<View>(id)?.onFocusChangeListener = focusHighlight }

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
            .setView(dialogView)
            .create()

        dialogView.findViewById<Button>(R.id.btnCancelSettings).setOnClickListener { dialog.dismiss() }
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
                Toast.makeText(this, "Remplissez les champs", Toast.LENGTH_SHORT).show()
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
        dialog.window?.apply {
            setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            clearFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        }
        dialogView.findViewById<View>(R.id.tabSetSub)?.requestFocus()

    }
    private fun parseM3uWithGroups(lines: List<String>): List<Pair<String, Channel>> {
        val result = mutableListOf<Pair<String, Channel>>()
        var currentName = "Chaîne IPTV"
        var currentGroup = "AUTRES"
        var counter = 1

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXTINF:")) {
                val grpMatch = Regex("""group-title="([^"]*)"""").find(trimmed)
                currentGroup = grpMatch?.groupValues?.get(1)?.trim()?.ifEmpty { "AUTRES" } ?: "AUTRES"
                val commaIdx = trimmed.lastIndexOf(',')
                if (commaIdx != -1 && commaIdx + 1 < trimmed.length) {
                    currentName = trimmed.substring(commaIdx + 1).trim()
                }
            } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                val badge = currentName.take(4).uppercase(Locale.getDefault())
                result.add(
                    currentGroup to Channel(
                        number = counter++,
                        name = currentName,
                        badgeText = badge,
                        badgeColor = "#0055A5",
                        watermarkBrand = "MYTV",
                        
                        watermarkCat = currentGroup,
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
        return result
    }

    private fun applyPlaylist(lines: List<String>, startIndex: Int) {
        allItems.clear()
        allItems.addAll(parseM3uWithGroups(lines))
        refreshGroupsForSection()
        if (displayedChannels.isNotEmpty()) {
            val safeIdx = startIndex.coerceIn(0, displayedChannels.size - 1)
            channelAdapter.selectIndex(safeIdx)
        }
    }

    private fun refreshGroupsForSection() {
        val filteredBySec = allItems.filter { (grp, ch) ->
            val g = grp.uppercase(Locale.getDefault())
            val u = ch.streamUrl.lowercase(Locale.getDefault())
            when (currentSection) {
                "FILMS" -> g.contains("VOD") || g.contains("FILM") || g.contains("MOVIE") || u.contains("/movie/")
                "SERIES" -> g.contains("SERIE") || u.contains("/series/")
                else -> !g.contains("VOD") && !g.contains("FILM") && !g.contains("MOVIE") && !g.contains("SERIE") && !u.contains("/movie/") && !u.contains("/series/")
            }
        }.ifEmpty { allItems }

        val groupCounts = linkedMapOf<String, Int>()
        groupCounts["TOUTES"] = filteredBySec.size
        for ((grp, _) in filteredBySec) {
            groupCounts[grp] = (groupCounts[grp] ?: 0) + 1
        }
        groupAdapter.updateGroups(groupCounts.map { ChannelGroup(it.key, it.value) })
        filterByGroup("TOUTES")
    }

    private fun filterByGroup(groupName: String) {
        val list = if (groupName == "TOUTES") {
            allItems.map { it.second }
        } else {
            allItems.filter { it.first == groupName }.map { it.second }
        }
        channelAdapter.updateChannels(list, 0)
        if (list.isNotEmpty()) switchChannel(0)
    }

        private fun loadM3uPlaylist(m3uUrl: String, keepCurrentIndex: Boolean) {
        if (!keepCurrentIndex) {
            Toast.makeText(this, "Connexion au serveur...", Toast.LENGTH_SHORT).show()
        }
        Thread {
            try {
                val conn = (URL(m3uUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 25000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "VLC/3.0.18 LibVLC/3.0.18")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    runOnUiThread {
                        Toast.makeText(this, "Serveur refusé (Erreur HTTP $code)", Toast.LENGTH_LONG).show()
                    }
                    return@Thread
                }
                val rawText = conn.inputStream.bufferedReader().readText()
                val lines = rawText.lines()
                val parsed = parseM3uWithGroups(lines)

                if (parsed.isEmpty()) {
                    runOnUiThread {
                        Toast.makeText(this, "Aucune chaîne trouvée (vérifiez le code ou l'URL)", Toast.LENGTH_LONG).show()
                    }
                    return@Thread
                }

                try {
                    File(filesDir, "cached_playlist.m3u").writeText(rawText)
                } catch (_: Exception) { }

                runOnUiThread {
                    try {
                        val prefs = getSharedPreferences("MyTvPrefs", Context.MODE_PRIVATE)
                        val targetIdx = if (keepCurrentIndex) prefs.getInt("last_channel_index", 0) else 0
                        allItems.clear()
                        allItems.addAll(parsed)
                        refreshGroupsForSection()
                        if (displayedChannels.isNotEmpty()) {
                            val safeIdx = targetIdx.coerceIn(0, displayedChannels.size - 1)
                            channelAdapter.selectIndex(safeIdx)
                        }
                        if (!keepCurrentIndex) {
                            Toast.makeText(this, "${allItems.size} flux chargés !", Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(this, "Erreur affichage : ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Erreur connexion : ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

        private fun switchChannel(index: Int) {
        if (index < 0 || index >= displayedChannels.size) return
        try {
            val ch = displayedChannels[index]
            getSharedPreferences("MyTvPrefs", Context.MODE_PRIVATE).edit().putInt("last_channel_index", index).apply()
            findViewById<TextView>(R.id.tvEpgChannelName)?.text = ch.name
            findViewById<TextView>(R.id.tvEpgNowTitle)?.text = "Chargement du programme EPG..."
            findViewById<TextView>(R.id.tvEpgNowTime)?.text = "--:--"
            findViewById<TextView>(R.id.tvEpgNextTitle)?.text = ""
            findViewById<TextView>(R.id.tvEpgNextTime)?.text = "--:--"
            findViewById<TextView>(R.id.tvEpgTech)?.text = "Détection flux...   [||||| ]"
            rvChannels.scrollToPosition(index)

            player?.setMediaItem(MediaItem.fromUri(ch.streamUrl))
            player?.prepare()
            player?.play()
            scheduleOsdHide()

            player?.addListener(object : androidx.media3.common.Player.Listener {
                                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    clockHandler.postDelayed({
                        player?.prepare()
                        player?.play()
                    }, 2500)
                }

                    
                override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                    if (videoSize.height > 0) {
                        val quality = when {
                            videoSize.height >= 2160 -> "4K UHD 2160p"
                            videoSize.height >= 1080 -> "FHD 1080p"
                            videoSize.height >= 720 -> "HD 720p"
                            else -> "SD ${videoSize.height}p"
                        }
                        findViewById<TextView>(R.id.tvEpgTech)?.text = "$quality (${videoSize.width}x${videoSize.height}) | IPTV   [||||| ]"
                    }
                }
            })

            fetchRealEpg(ch.streamUrl, ch.name)
        } catch (_: Exception) {
            Toast.makeText(this, "Flux indisponible", Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchRealEpg(streamUrl: String, fallbackName: String) {
        Thread {
            try {
                val uri = android.net.Uri.parse(streamUrl)
                val segments = uri.pathSegments
                if (segments.size >= 3) {
                    val user = segments[segments.size - 3]
                    val pass = segments[segments.size - 2]
                    val streamId = segments[segments.size - 1].substringBefore(".")
                    val base = "${uri.scheme}://${uri.authority}"
                    val epgUrl = "$base/player_api.php?username=$user&password=$pass&action=get_short_epg&stream_id=$streamId&limit=2"

                    val jsonText = (URL(epgUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 5000
                    }.inputStream.bufferedReader().readText()

                    val root = org.json.JSONObject(jsonText)
                    val listings = root.optJSONArray("epg_listings")
                    if (listings != null && listings.length() > 0) {
                        val nowObj = listings.getJSONObject(0)
                        val nowTitle = String(android.util.Base64.decode(nowObj.optString("title"), android.util.Base64.DEFAULT))
                        val nowStart = nowObj.optString("start").substringAfter(" ").take(5)
                        val nowEnd = nowObj.optString("end").substringAfter(" ").take(5)

                        var nextTitle = "Programme suivant"
                        var nextTime = "À suivre"
                        if (listings.length() > 1) {
                            val nextObj = listings.getJSONObject(1)
                            nextTitle = String(android.util.Base64.decode(nextObj.optString("title"), android.util.Base64.DEFAULT))
                            val nStart = nextObj.optString("start").substringAfter(" ").take(5)
                            val nEnd = nextObj.optString("end").substringAfter(" ").take(5)
                            nextTime = "$nStart - $nEnd"
                        }

                        runOnUiThread {
                            findViewById<TextView>(R.id.tvEpgNowTitle)?.text = nowTitle
                            findViewById<TextView>(R.id.tvEpgNowTime)?.text = "$nowStart - $nowEnd"
                            findViewById<TextView>(R.id.tvEpgNextTitle)?.text = nextTitle
                            findViewById<TextView>(R.id.tvEpgNextTime)?.text = nextTime
                        }
                        return@Thread
                    }
                }
            } catch (_: Exception) { }

            runOnUiThread {
                findViewById<TextView>(R.id.tvEpgNowTitle)?.text = "Direct : $fallbackName"
                findViewById<TextView>(R.id.tvEpgNowTime)?.text = "En cours"
                findViewById<TextView>(R.id.tvEpgNextTitle)?.text = "Aucune info EPG disponible"
                findViewById<TextView>(R.id.tvEpgNextTime)?.text = "--:--"
            }
        }.start()
    }


    private fun scheduleOsdHide() {
        clockHandler.removeCallbacks(hideOsdRunnable)
        if (osdTimeoutMs > 0L && osdContainer.visibility == View.VISIBLE) {
            clockHandler.postDelayed(hideOsdRunnable, osdTimeoutMs)
        }
    }

    private fun toggleOsd() {
        osdContainer.visibility = if (osdContainer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        scheduleOsdHide()
    }

    private fun updateClock() {
        val now = Date()
        findViewById<TextView>(R.id.tvClockTime)?.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        findViewById<TextView>(R.id.tvClockDate)?.text = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(now)
    }

                    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (osdContainer.visibility != View.VISIBLE) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                    channelAdapter.selectIndex(channelAdapter.selectedPosition - 1)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    channelAdapter.selectIndex(channelAdapter.selectedPosition + 1)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    osdContainer.visibility = View.VISIBLE
                    scheduleOsdHide()
                    rvChannels.requestFocus()
                    return true
                }
            }
        }
        scheduleOsdHide()
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val sidebar = findViewById<View>(R.id.menuSidebar)
                when {
                    sidebar?.hasFocus() == true -> rvGroups.requestFocus()
                    rvGroups.hasFocus() -> rvChannels.requestFocus()
                }
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                when {
                    rvChannels.hasFocus() -> rvGroups.requestFocus()
                    rvGroups.hasFocus() -> findViewById<View>(R.id.tabLiveTv)?.requestFocus()
                }
                true
            }
            KeyEvent.KEYCODE_CHANNEL_UP -> {
                channelAdapter.selectIndex(channelAdapter.selectedPosition - 1)
                true
            }
            KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                channelAdapter.selectIndex(channelAdapter.selectedPosition + 1)
                true
            }
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_PROG_BLUE -> {
                showSettingsDialog()
                true
            }
            KeyEvent.KEYCODE_PROG_RED -> {
                val p = player ?: return true
                p.volume = if (p.volume > 0f) 0f else 1f
                Toast.makeText(this, if (p.volume == 0f) "Son coupé" else "Son activé", Toast.LENGTH_SHORT).show()
                true
            }
            KeyEvent.KEYCODE_BACK -> {
                if (osdContainer.visibility == View.VISIBLE) {
                    osdContainer.visibility = View.GONE
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }
                                     }
                                     
