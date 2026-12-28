package com.timeseek.app

import android.app.Application
import com.timeseek.app.data.media.MediaStoreVideoRepository
import com.timeseek.app.data.media.VideoThumbnailLoader
import com.timeseek.app.data.preferences.UserPreferencesRepository

class TimeSeekApp : Application() {

    lateinit var videoRepository: MediaStoreVideoRepository
        private set

    lateinit var preferencesRepository: UserPreferencesRepository
        private set

    lateinit var thumbnailLoader: VideoThumbnailLoader
        private set

    override fun onCreate() {
        super.onCreate()
        videoRepository = MediaStoreVideoRepository(contentResolver)
        preferencesRepository = UserPreferencesRepository(applicationContext)
        thumbnailLoader = VideoThumbnailLoader(contentResolver)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            thumbnailLoader.clear()
        }
    }
}
