package com.example.ui.screens

import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import java.io.File

class LocalPlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Make activity immersive fullscreen
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )
        
        // Force Landscape for cinematic movie playback
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        setContentView(R.layout.activity_local_player)

        val videoPath = intent.getStringExtra("video_path") ?: ""
        val videoTitle = intent.getStringExtra("video_title") ?: "Local Video"

        if (videoPath.isEmpty() || !File(videoPath).exists()) {
            Toast.makeText(this, "Video file not found!", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        playerView = findViewById(R.id.player_view)
        
        // Set video title in custom controller header if available
        findViewById<TextView>(R.id.video_title_text)?.text = videoTitle
        findViewById<ImageButton>(R.id.btn_back)?.setOnClickListener {
            finish()
        }
        findViewById<ImageButton>(R.id.btn_rotate)?.setOnClickListener {
            try {
                if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        initializePlayer(videoPath)

        onBackPressedDispatcher.addCallback(this) {
            finish()
        }
    }

    private fun initializePlayer(videoPath: String) {
        player = ExoPlayer.Builder(this).build().apply {
            val mediaItem = MediaItem.fromUri(Uri.fromFile(File(videoPath)))
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true
        }
        playerView?.player = player
    }

    override fun onStart() {
        super.onStart()
        player?.playWhenReady = true
    }

    override fun onStop() {
        super.onStop()
        player?.playWhenReady = false
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
        player = null
    }
}
