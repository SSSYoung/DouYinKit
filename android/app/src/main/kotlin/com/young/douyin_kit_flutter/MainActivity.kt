package com.young.douyin_kit_flutter

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Executors

class MainActivity : FlutterActivity() {

    companion object {
        private const val CHANNEL = "com.young.douyinkit/audio_extract"
    }

    private val executor = Executors.newSingleThreadExecutor()

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL).setMethodCallHandler { call, result ->
            if (call.method == "extractAudio") {
                val videoPath = call.argument<String>("videoPath")
                val outputPath = call.argument<String>("outputPath")
                if (videoPath == null || outputPath == null) {
                    result.error("INVALID_ARGS", "videoPath/outputPath 不能为空", null)
                    return@setMethodCallHandler
                }
                // 后台线程执行提取，避免阻塞UI线程
                executor.execute {
                    try {
                        extractAudio(videoPath, outputPath)
                        runOnUiThread { result.success(outputPath) }
                    } catch (e: Exception) {
                        runOnUiThread { result.error("EXTRACT_FAILED", e.message, null) }
                    }
                }
            } else {
                result.notImplemented()
            }
        }
    }

    /**
     * 使用 MediaExtractor + MediaMuxer 从视频中提取音频轨道（与原Android版一致）
     */
    private fun extractAudio(videoPath: String, outputPath: String) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(videoPath)

            // 找到音频轨道
            var audioTrackIndex = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    break
                }
            }
            if (audioTrackIndex == -1) {
                throw Exception("视频文件中没有找到音频轨道")
            }

            extractor.selectTrack(audioTrackIndex)
            val audioFormat = extractor.getTrackFormat(audioTrackIndex)

            // 输出文件为空时先删除（MediaMuxer要求目标不存在或可写）
            val outputFile = File(outputPath)
            if (outputFile.exists()) outputFile.delete()

            muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerTrackIndex = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = ByteArray(64 * 1024) // 64KB buffer
            val byteBuffer = ByteBuffer.wrap(buffer)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                byteBuffer.clear()
                val sampleSize = extractor.readSampleData(byteBuffer, 0)
                if (sampleSize < 0) break

                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime
                bufferInfo.flags = extractor.sampleFlags

                byteBuffer.position(0)
                byteBuffer.limit(sampleSize)
                muxer.writeSampleData(muxerTrackIndex, byteBuffer, bufferInfo)
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null
        } finally {
            extractor.release()
            muxer?.release()
        }
    }
}
