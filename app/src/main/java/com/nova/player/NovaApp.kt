package com.nova.player

import android.app.Application
import coil.ImageLoader
import coil.video.VideoFrameDecoder
import coil.decode.GifDecoder
import coil.decode.ImageDecoders
import coil.decode.ScaledImageDecoder

class NovaApp : Application() {
    override fun onCreate() {
        super.onCreate()

        // Configure Coil with video frame decoder for smooth playback
        val imageLoader = ImageLoader.Builder(this)
            .components {
                add(ImageDecoders.newGifDecoderBuilder().build())
                add(ScaledImageDecoder.Factory())
            }
            .videoCacheQuality(VideoFrameDecoder.Quality.HIGH)
            .memoryCacheCapacity(64 * 1024 * 1024) // 64MB for images
            .diskCachePolicy(ImageLoader.DiskCachePolicy.ENABLED)
            .networkCacheCapacity(48 * 1024 * 1024) // 48MB for network cache
            .build()

        this.imageLoader = imageLoader
    }

    companion object {
        lateinit var instance: NovaApp
            private set

        var imageLoader: ImageLoader? = null
            private set
    }
}
