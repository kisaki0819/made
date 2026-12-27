package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.MediaRepository
import com.example.data.scanner.LocalMediaScanner
import com.example.lyrics.LyricsRecognitionService
import com.example.lyrics.LyricsTranslationService
import com.example.player.AudioEffectsController
import com.example.player.PlaybackCoordinator

class AppContainer(application: Application) {
    val database: AppDatabase = AppDatabase.getInstance(application)
    val scanner: LocalMediaScanner = LocalMediaScanner(application)
    val preferences: UserPreferencesRepository = UserPreferencesRepository(application)
    val repository: MediaRepository = MediaRepository(application, database, scanner)
    val audioEffectsController: AudioEffectsController = AudioEffectsController()
    val lyricsRecognitionService: LyricsRecognitionService = LyricsRecognitionService(application)
    val lyricsTranslationService: LyricsTranslationService = LyricsTranslationService(
        recognitionService = lyricsRecognitionService
    )
    val playbackCoordinator: PlaybackCoordinator = PlaybackCoordinator(
        context = application,
        repository = repository,
        preferences = preferences,
        audioEffectsController = audioEffectsController
    )
}

class LingYingApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
