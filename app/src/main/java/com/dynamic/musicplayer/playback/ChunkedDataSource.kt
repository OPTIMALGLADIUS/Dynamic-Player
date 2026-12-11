package com.dynamic.musicplayer.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Fetches a progressive stream as a run of bounded ranges instead of one open-ended read.
 *
 * googlevideo refuses an unbounded request outright for some clients (HTTP 403) and paces it to
 * roughly playback speed for others. Asking for the same bytes as bounded `Range` requests gets
 * full-speed responses, so playback can actually build a buffer. This mirrors the approach used
 * by Echo Music.
 *
 * Only URLs that expose their total length as a `clen` query parameter are handled this way;
 * everything else (local files, other servers) is forwarded unchanged.
 */
@UnstableApi
class ChunkedDataSource(
    private val upstream: DataSource,
    private val chunkBytes: Long,
) : DataSource {

    private var baseSpec: DataSpec? = null
    private var position = 0L
    private var bytesRemaining = 0L
    private var chunkRemaining = 0L
    private var chunkOpen = false
    private var passthrough = false

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        baseSpec = dataSpec
        position = dataSpec.position

        val total = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
        if (total == null || total <= 0L) {
            passthrough = true
            chunkOpen = true
            return upstream.open(dataSpec)
        }

        passthrough = false
        val end =
            if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
                total
            } else {
                minOf(total, position + dataSpec.length)
            }
        bytesRemaining = (end - position).coerceAtLeast(0L)
        if (bytesRemaining > 0L) openChunk()
        return bytesRemaining
    }

    private fun openChunk() {
        val length = minOf(chunkBytes, bytesRemaining)
        val spec = requireNotNull(baseSpec)
            .buildUpon()
            .setPosition(position)
            .setLength(length)
            .build()
        upstream.open(spec)
        chunkRemaining = length
        chunkOpen = true
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (passthrough) return upstream.read(buffer, offset, length)
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        // A range that ends early is re-opened for the part that did not arrive, which is also how
        // the step to the next range happens. The attempt limit stops a server that sends nothing
        // from spinning here forever.
        repeat(MAX_EMPTY_RANGES) {
            if (chunkRemaining == 0L) {
                closeChunk()
                if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
                openChunk()
            }
            val read = upstream.read(
                buffer,
                offset,
                minOf(length.toLong(), chunkRemaining).toInt(),
            )
            if (read != C.RESULT_END_OF_INPUT) {
                position += read
                chunkRemaining -= read
                bytesRemaining -= read
                return read
            }
            chunkRemaining = 0L
        }

        // Ranges kept coming back empty with bytes still owed: a truncated stream, not its end.
        throw StreamTruncatedException(
            "Stream ended early: $bytesRemaining bytes missing after $MAX_EMPTY_RANGES empty ranges",
        )
    }

    override fun getUri(): Uri? = upstream.uri ?: baseSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        closeChunk()
        baseSpec = null
        bytesRemaining = 0L
        chunkRemaining = 0L
        passthrough = false
    }

    private fun closeChunk() {
        if (chunkOpen) {
            try {
                upstream.close()
            } catch (e: InterruptedIOException) {
                // Closing a cancelled read is expected to fail; nothing to do.
            } finally {
                chunkOpen = false
            }
        }
    }

    class StreamTruncatedException(message: String) : IOException(message)

    class Factory(
        private val upstream: DataSource.Factory,
        private val chunkBytes: Long,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            ChunkedDataSource(upstream.createDataSource(), chunkBytes)
    }

    private companion object {
        const val MAX_EMPTY_RANGES = 3
    }
}
