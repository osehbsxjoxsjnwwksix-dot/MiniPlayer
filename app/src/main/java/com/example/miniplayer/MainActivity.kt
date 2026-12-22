package com.example.miniplayer

import android.app.Activity
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.database.Cursor
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private data class Track(val uri: String, val title: String)
    private val tracks = mutableListOf<Track>()
    private var player: MediaPlayer? = null
    private var current = -1
    private lateinit var list: LinearLayout
    private lateinit var nowPlaying: TextView
    private lateinit var playButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadTracks()
        buildUi()
        refreshList()
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 16)
            setBackgroundColor(0xFFF7F7F7.toInt())
        }
        val heading = TextView(this).apply {
            text = "Мой плеер"
            textSize = 26f
            setTextColor(0xFF171717.toInt())
        }
        page.addView(heading)
        page.addView(TextView(this).apply {
            text = "Твоя музыка. Твой плейлист."
            textSize = 14f
            setTextColor(0xFF666666.toInt())
            setPadding(0, 4, 0, 18)
        })

        val add = Button(this).apply {
            text = "+ Добавить музыку"
            setOnClickListener { chooseAudio() }
        }
        page.addView(add)

        nowPlaying = TextView(this).apply {
            text = "Ничего не играет"
            textSize = 16f
            setTextColor(0xFF222222.toInt())
            setPadding(4, 22, 4, 12)
        }
        page.addView(nowPlaying)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        controls.addView(Button(this).apply {
            text = "⏮"
            contentDescription = "Предыдущий трек"
            setOnClickListener { playIndex(if (current > 0) current - 1 else tracks.lastIndex) }
        })
        playButton = Button(this).apply {
            text = "▶"
            contentDescription = "Воспроизвести или поставить на паузу"
            setOnClickListener { togglePlayback() }
        }
        controls.addView(playButton)
        controls.addView(Button(this).apply {
            text = "⏭"
            contentDescription = "Следующий трек"
            setOnClickListener { playIndex(if (current < tracks.lastIndex) current + 1 else 0) }
        })
        page.addView(controls)

        page.addView(TextView(this).apply {
            text = "ПЛЕЙЛИСТ"
            textSize = 12f
            setTextColor(0xFF777777.toInt())
            setPadding(4, 22, 4, 8)
        })

        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
    }

    private fun chooseAudio() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(intent, 100)
    }

    @Deprecated("Legacy activity result API kept for a dependency-free starter project")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 100 || resultCode != RESULT_OK || data == null) return
        val picked = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) picked.add(clip.getItemAt(i).uri)
        } ?: data.data?.let { picked.add(it) }

        picked.forEach { uri ->
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            if (tracks.none { it.uri == uri.toString() }) {
                tracks.add(Track(uri.toString(), getDisplayName(uri)))
            }
        }
        saveTracks()
        refreshList()
    }

    private fun getDisplayName(uri: Uri): String {
        var name = "Аудиофайл"
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                name = cursor.getString(0) ?: name
            }
        } catch (_: Exception) { } finally { cursor?.close() }
        return name.substringBeforeLast('.', name)
    }

    private fun refreshList() {
        list.removeAllViews()
        if (tracks.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Плейлист пуст.\nНажми «Добавить музыку», чтобы выбрать файлы на телефоне."
                textSize = 15f
                setTextColor(0xFF777777.toInt())
                setPadding(8, 12, 8, 12)
            })
            return
        }
        tracks.forEachIndexed { index, track ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(8, 4, 4, 4)
            }
            val name = TextView(this).apply {
                text = "${index + 1}. ${track.title}"
                textSize = 15f
                setTextColor(if (index == current) 0xFF315FC4.toInt() else 0xFF222222.toInt())
                setPadding(4, 12, 4, 12)
                isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
                setOnClickListener { playIndex(index) }
            }
            row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Button(this).apply {
                text = "×"
                contentDescription = "Удалить ${track.title}"
                setOnClickListener {
                    if (index == current) stopPlayback()
                    tracks.removeAt(index)
                    if (current > index) current--
                    if (current >= tracks.size) current = -1
                    saveTracks()
                    refreshList()
                }
            })
            list.addView(row)
            list.addView(View(this).apply { setBackgroundColor(0xFFE7E7E7.toInt()) },
                LinearLayout.LayoutParams(-1, 1))
        }
    }

    private fun playIndex(index: Int) {
        if (index !in tracks.indices) return
        stopPlayback()
        current = index
        try {
            player = MediaPlayer().apply {
                setDataSource(this@MainActivity, Uri.parse(tracks[index].uri))
                setOnCompletionListener {
                    if (current < tracks.lastIndex) playIndex(current + 1)
                    else {
                        playButton.text = "▶"
                    }
                }
                prepare()
                start()
            }
            nowPlaying.text = "Сейчас играет: ${tracks[index].title}"
            playButton.text = "Ⅱ"
            refreshList()
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось открыть этот аудиофайл", Toast.LENGTH_SHORT).show()
            stopPlayback()
        }
    }

    private fun togglePlayback() {
        val p = player
        if (p == null) {
            if (tracks.isNotEmpty()) playIndex(if (current >= 0) current else 0)
        } else if (p.isPlaying) {
            p.pause()
            playButton.text = "▶"
        } else {
            p.start()
            playButton.text = "Ⅱ"
        }
    }

    private fun stopPlayback() {
        try { player?.stop() } catch (_: Exception) { }
        player?.release()
        player = null
        playButton.text = "▶"
    }

    private fun saveTracks() {
        val array = JSONArray()
        tracks.forEach { array.put(JSONObject().put("uri", it.uri).put("title", it.title)) }
        getSharedPreferences("playlist", MODE_PRIVATE).edit().putString("tracks", array.toString()).apply()
    }

    private fun loadTracks() {
        val raw = getSharedPreferences("playlist", MODE_PRIVATE).getString("tracks", "[]") ?: "[]"
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                tracks.add(Track(item.getString("uri"), item.getString("title")))
            }
        } catch (_: Exception) { }
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}
