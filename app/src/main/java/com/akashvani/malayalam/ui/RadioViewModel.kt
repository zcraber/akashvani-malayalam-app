package com.akashvani.malayalam.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.akashvani.malayalam.data.Station
import com.akashvani.malayalam.data.StationRepository
import com.akashvani.malayalam.data.ThemePreference
import com.akashvani.malayalam.player.RadioPlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PlaybackState {
    STOPPED,
    LOADING,
    PLAYING,
    PAUSED,
    ERROR
}

data class RadioUiState(
    val stations: List<Station> = emptyList(),
    val selectedStationId: String = "",
    val playbackState: PlaybackState = PlaybackState.STOPPED,
    val volume: Float = 0.85f,
    val isMuted: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val isRefreshingStreams: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val snackbarMessage: String? = null
) {
    val selectedStation: Station?
        get() = stations.firstOrNull { it.id == selectedStationId } ?: stations.firstOrNull()
}

class RadioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StationRepository(application)

    private val _uiState = MutableStateFlow(
        RadioUiState(
            stations = repository.getStations(),
            selectedStationId = repository.getLastStationId(),
            volume = repository.getVolume(),
            isMuted = repository.isMuted(),
            themePreference = repository.getThemePreference(),
            lastUpdatedMs = repository.getLastUpdatedMs()
        )
    )
    val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            syncPlayerState()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncPlayerState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            if (_uiState.value.stations.any { it.id == id }) {
                repository.setLastStationId(id)
                _uiState.update { it.copy(selectedStationId = id) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    playbackState = PlaybackState.ERROR,
                    snackbarMessage = "Could not play stream. Check connection or refresh URLs."
                )
            }
        }
    }

    init {
        connectController()
    }

    private fun connectController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, RadioPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    applyVolumeToController(controller)
                    syncPlayerState()
                } catch (_: Exception) {
                    _uiState.update {
                        it.copy(snackbarMessage = "Unable to connect to audio service.")
                    }
                }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    private fun syncPlayerState() {
        val controller = mediaController ?: return
        val currentId = controller.currentMediaItem?.mediaId
        val nextPlayback = when {
            controller.playerError != null -> PlaybackState.ERROR
            controller.mediaItemCount == 0 || controller.playbackState == Player.STATE_IDLE ->
                PlaybackState.STOPPED
            controller.playbackState == Player.STATE_BUFFERING -> PlaybackState.LOADING
            controller.isPlaying -> PlaybackState.PLAYING
            controller.playWhenReady && controller.playbackState == Player.STATE_READY ->
                PlaybackState.PLAYING
            else -> PlaybackState.PAUSED
        }

        _uiState.update { state ->
            state.copy(
                selectedStationId = if (currentId != null && state.stations.any { it.id == currentId }) {
                    currentId
                } else {
                    state.selectedStationId
                },
                playbackState = nextPlayback
            )
        }
    }

    fun onStationSelected(station: Station) {
        val currentState = _uiState.value
        if (currentState.selectedStationId == station.id &&
            currentState.playbackState == PlaybackState.PLAYING
        ) {
            mediaController?.pause()
            return
        }
        if (currentState.selectedStationId == station.id &&
            currentState.playbackState == PlaybackState.PAUSED &&
            (mediaController?.mediaItemCount ?: 0) > 0
        ) {
            mediaController?.play()
            return
        }
        playStation(station)
    }

    fun playStation(station: Station) {
        val controller = mediaController
        repository.setLastStationId(station.id)
        _uiState.update {
            it.copy(
                selectedStationId = station.id,
                playbackState = PlaybackState.LOADING
            )
        }
        if (controller == null) return

        val app = getApplication<Application>()
        val artworkUri = Uri.parse("android.resource://${app.packageName}/${station.logoResId}")
        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist("Akashvani Malayalam")
            .setAlbumTitle(station.location)
            .setArtworkUri(artworkUri)
            .build()

        val mediaItem = MediaItem.Builder()
            .setMediaId(station.id)
            .setUri(station.streamUrl)
            .setMediaMetadata(metadata)
            .build()

        applyVolumeToController(controller)
        controller.setMediaItem(mediaItem)
        controller.prepare()
        controller.play()
    }

    fun togglePlayPause() {
        val controller = mediaController
        val state = _uiState.value
        val station = state.selectedStation ?: return

        when (state.playbackState) {
            PlaybackState.PLAYING -> controller?.pause()
            PlaybackState.PAUSED -> {
                if (controller != null && controller.mediaItemCount > 0) {
                    controller.play()
                } else {
                    playStation(station)
                }
            }
            PlaybackState.STOPPED, PlaybackState.ERROR -> playStation(station)
            PlaybackState.LOADING -> controller?.pause()
        }
    }

    fun stop() {
        mediaController?.apply {
            stop()
            clearMediaItems()
        }
        _uiState.update { it.copy(playbackState = PlaybackState.STOPPED) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val muted = clamped == 0f
        repository.setVolume(clamped)
        repository.setMuted(muted)
        _uiState.update { it.copy(volume = clamped, isMuted = muted) }
        mediaController?.let(::applyVolumeToController)
    }

    fun toggleMute() {
        val state = _uiState.value
        val nextMuted = !state.isMuted
        val nextVolume = if (!nextMuted && state.volume == 0f) 0.65f else state.volume
        repository.setMuted(nextMuted)
        repository.setVolume(nextVolume)
        _uiState.update { it.copy(isMuted = nextMuted, volume = nextVolume) }
        mediaController?.let(::applyVolumeToController)
    }

    private fun applyVolumeToController(controller: MediaController) {
        val state = _uiState.value
        controller.volume = if (state.isMuted) 0f else state.volume
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemePreference.LIGHT else ThemePreference.DARK
        repository.setThemePreference(next)
        _uiState.update { it.copy(themePreference = next) }
    }

    fun refreshStreams() {
        if (_uiState.value.isRefreshingStreams) return
        _uiState.update { it.copy(isRefreshingStreams = true) }

        viewModelScope.launch {
            val prevSelected = _uiState.value.selectedStation
            val prevUrl = prevSelected?.streamUrl.orEmpty()
            val wasPlaying = _uiState.value.playbackState == PlaybackState.PLAYING ||
                _uiState.value.playbackState == PlaybackState.LOADING

            try {
                val result = withContext(Dispatchers.IO) {
                    repository.refreshStreamsFromSource()
                }
                val updatedAt = repository.getLastUpdatedMs()
                val msg = if (result.changes.isNotEmpty()) {
                    "Updated ${result.changes.size} stream URL(s) from Akashvani"
                } else {
                    "Checked ${result.matchedCount} stations — all streams up to date"
                }

                _uiState.update {
                    it.copy(
                        stations = result.stations,
                        lastUpdatedMs = updatedAt,
                        isRefreshingStreams = false,
                        snackbarMessage = msg
                    )
                }

                val current = _uiState.value.selectedStation
                if (wasPlaying && current != null && current.streamUrl != prevUrl) {
                    playStation(current)
                }
            } catch (exc: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshingStreams = false,
                        snackbarMessage = "Stream update failed: ${exc.message ?: "network error"}"
                    )
                }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
        controllerFuture = null
        super.onCleared()
    }
}
