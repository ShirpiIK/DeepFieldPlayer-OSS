package com.shirpi.deepfield

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.*

@UnstableApi
internal class VideoRequests : DataSource.Factory {
    private val http=DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(false)
    @Volatile var usedAlternate=false
        private set

    override fun createDataSource():DataSource {
        val upstream=http.createDataSource()
        return object:DataSource by upstream {
            override fun open(dataSpec:DataSpec):Long {
                if(dataSpec.httpMethod!=DataSpec.HTTP_METHOD_GET ||
                    !StreamPolicy.compatible(dataSpec.uri.toString())) return upstream.open(dataSpec)
                if(!usedAlternate) {
                    try {
                        return upstream.open(dataSpec)
                    } catch(e:HttpDataSource.InvalidResponseCodeException) {
                        if(!StreamPolicy.retryable(e.responseCode)) throw e
                        upstream.close()
                    }
                }
                // Same media request shape as NewPipe's YoutubeHttpDataSource.
                // Preserve the original URI, byte position and request length.
                val alternate=dataSpec.buildUpon().setHttpMethod(DataSpec.HTTP_METHOD_POST)
                    .setHttpBody(byteArrayOf(0x78,0)).build()
                usedAlternate=true
                return upstream.open(alternate)
            }
        }
    }
}
