package com.domik.karaoke.scoring

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import com.domik.karaoke.data.ScoreResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Chấm điểm "cho vui" bằng micro.
 *
 * Video YouTube không có giai điệu gốc để so sánh, nên điểm dựa trên:
 *  1. Tỉ lệ thời gian có giọng hát trong bài (hát đủ bài thì điểm cao).
 *  2. Độ ổn định cao độ: giọng chuyển nốt mượt hay bị chênh, giật.
 *
 * Mỗi khung âm thanh (64 ms) được đo âm lượng (RMS) và cao độ (tự tương quan).
 */
class ScoreEngine(private val context: Context) {

    /** Âm lượng micro hiện tại 0..1 để vẽ thanh mức micro. */
    @Volatile var level: Float = 0f
        private set

    /** Chỉ đếm khi bài đang phát (không đếm lúc tạm dừng). */
    @Volatile var counting: Boolean = false

    private var job: Job? = null
    private val lock = Any()

    // Thống kê của bài hiện tại
    private var totalFrames = 0
    private var voicedFrames = 0
    private var transitions = 0
    private var smoothTransitions = 0
    private var lastSemitone: Float? = null
    private var noiseFloor = 200.0

    val isRunning: Boolean get() = job?.isActive == true

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /** Mở micro. Trả về false nếu chưa có quyền hoặc thiết bị không có micro. */
    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope): Boolean {
        if (isRunning) return true
        if (!hasPermission()) return false
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return false
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, FRAME * 4),
            )
        } catch (e: Exception) {
            Log.w(TAG, "Không mở được micro", e)
            return false
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }
        try {
            record.startRecording()
        } catch (e: Exception) {
            record.release()
            return false
        }

        job = scope.launch(Dispatchers.Default) {
            val buf = ShortArray(FRAME)
            val samples = FloatArray(FRAME)
            try {
                while (isActive) {
                    var read = 0
                    while (read < FRAME && isActive) {
                        val n = record.read(buf, read, FRAME - read)
                        if (n <= 0) break
                        read += n
                    }
                    if (read < FRAME) continue
                    for (i in 0 until FRAME) samples[i] = buf[i].toFloat()
                    processFrame(samples)
                }
            } finally {
                runCatching { record.stop() }
                record.release()
                level = 0f
            }
        }
        return true
    }

    fun stop() {
        job?.cancel()
        job = null
        level = 0f
    }

    /** Bắt đầu bài mới: xóa thống kê cũ. */
    fun reset() = synchronized(lock) {
        totalFrames = 0
        voicedFrames = 0
        transitions = 0
        smoothTransitions = 0
        lastSemitone = null
    }

    /** Kết thúc bài: tính điểm. null nếu bài quá ngắn hoặc micro không chạy. */
    fun finish(songTitle: String, singer: String?): ScoreResult? = synchronized(lock) {
        if (!isRunning || totalFrames < MIN_FRAMES) return null
        val singingRatio = voicedFrames.toFloat() / totalFrames
        val percent = (singingRatio * 100).roundToInt()
        if (singingRatio < 0.05f) {
            return ScoreResult(null, "Chưa nghe thấy giọng hát. Kiểm tra lại micro nhé!", percent, songTitle, singer)
        }
        // Một bài thường có ~55% thời lượng là lời hát (còn lại là nhạc dạo, gian tấu)
        val coverage = (singingRatio / 0.55f).coerceAtMost(1f)
        val stability = if (transitions > 0) smoothTransitions.toFloat() / transitions else 0f
        val score = (55 + 30 * coverage + 15 * stability).roundToInt().coerceIn(0, 100)
        val comment = when {
            score >= 95 -> "Xuất sắc! Ca sĩ đây rồi!"
            score >= 88 -> "Hay quá!"
            score >= 78 -> "Hát tốt lắm!"
            score >= 65 -> "Khá ổn, cố lên!"
            else -> "Luyện thêm chút nữa nhé!"
        }
        ScoreResult(score, comment, percent, songTitle, singer)
    }

    private fun processFrame(x: FloatArray) {
        var sum = 0.0
        for (v in x) sum += v * v
        val rms = sqrt(sum / x.size)

        // Ước lượng tiếng ồn nền: bám nhanh khi nhỏ đi, tăng rất chậm khi to lên
        noiseFloor = if (rms < noiseFloor) rms else noiseFloor + (rms - noiseFloor) * 0.0005
        noiseFloor = noiseFloor.coerceAtLeast(30.0)
        level = (log10(rms / noiseFloor) / 2.0).toFloat().coerceIn(0f, 1f)

        if (!counting) return
        val loud = rms > noiseFloor * 3 && rms > MIN_RMS
        val pitch = if (loud) detectPitch(x) else null

        synchronized(lock) {
            totalFrames++
            if (pitch != null) {
                voicedFrames++
                val semitone = (12 * ln(pitch / 440.0) / ln(2.0)).toFloat()
                lastSemitone?.let { prev ->
                    transitions++
                    if (abs(semitone - prev) < 1.5f) smoothTransitions++
                }
                lastSemitone = semitone
            } else {
                lastSemitone = null
            }
        }
    }

    /** Cao độ (Hz) bằng tự tương quan chuẩn hóa, khoảng 80–1000 Hz. null nếu không rõ cao độ. */
    private fun detectPitch(x: FloatArray): Double? {
        val minLag = SAMPLE_RATE / 1000
        val maxLag = SAMPLE_RATE / 80
        var bestLag = -1
        var best = 0.0
        for (lag in minLag..maxLag) {
            var num = 0.0
            var e1 = 0.0
            var e2 = 0.0
            val n = x.size - lag
            for (i in 0 until n) {
                val a = x[i]
                val b = x[i + lag]
                num += a * b
                e1 += a * a
                e2 += b * b
            }
            val r = if (e1 > 0 && e2 > 0) num / sqrt(e1 * e2) else 0.0
            if (r > best) {
                best = r
                bestLag = lag
            }
        }
        return if (bestLag > 0 && best > 0.6) SAMPLE_RATE.toDouble() / bestLag else null
    }

    companion object {
        private const val TAG = "ScoreEngine"
        private const val SAMPLE_RATE = 16_000
        private const val FRAME = 1024 // 64 ms
        private const val MIN_RMS = 250.0
        private const val MIN_FRAMES = 300 // ~20 giây
    }
}
