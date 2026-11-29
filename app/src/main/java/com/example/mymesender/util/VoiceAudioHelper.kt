package com.example.mymesender.util
import android.content.Context; import android.content.Intent; import android.media.*; import android.os.*; import android.speech.*; import android.util.Base64; import java.io.File
object VoiceAudioHelper {
    private var recorder: MediaRecorder? = null; private var currentFile: File? = null; private var startTimeMs: Long = 0L; private var player: MediaPlayer? = null
    var currentlyPlayingId: String? = null; private set; private val transcriptCache = mutableMapOf<String, String>()
    fun startRecording(context: Context): Boolean {
        stopRecordingCancel()
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val streams = listOf(AudioManager.STREAM_SYSTEM, AudioManager.STREAM_NOTIFICATION)
        val prev = streams.associateWith { try { am?.getStreamVolume(it) ?: -1 } catch (_: Exception) { -1 } }
        streams.forEach { st -> try { if ((prev[st] ?: 0) > 0) am?.setStreamVolume(st, 0, 0) } catch (_: Exception) {} }
        val started = try {
            val f = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC); r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1); r.setAudioSamplingRate(16000); r.setAudioEncodingBitRate(64000); r.setOutputFile(f.absolutePath)
            r.prepare(); Thread.sleep(160); r.start(); recorder = r; currentFile = f; startTimeMs = System.currentTimeMillis(); true
        } catch (_: Exception) { stopRecordingCancel(); false }
        Handler(Looper.getMainLooper()).postDelayed({ streams.forEach { st -> try { val v = prev[st] ?: -1; if (v > 0) am?.setStreamVolume(st, v, 0) } catch (_: Exception) {} } }, 350)
        return started
    }
    fun stopRecordingAndEncode(): Triple<Int, String, String>? { val f = currentFile ?: return null; val dur = (((System.currentTimeMillis() - startTimeMs) + 500L) / 1000L).toInt().coerceAtLeast(1); try { recorder?.stop() } catch (_: Exception) {}; try { recorder?.release() } catch (_: Exception) {}; recorder = null; currentFile = null; if (!f.exists() || f.length() < 200) { f.delete(); return null }; val b = f.readBytes(); f.delete(); return Triple(dur, "", Base64.encodeToString(b, Base64.NO_WRAP)) }
    fun stopRecordingCancel() { try { recorder?.stop() } catch (_: Exception) {}; try { recorder?.release() } catch (_: Exception) {}; recorder = null; try { currentFile?.delete() } catch (_: Exception) {}; currentFile = null }
    private fun decodeM4aToPcmPipe(m4aFile: File): ParcelFileDescriptor? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return try {
            val pipe = ParcelFileDescriptor.createPipe(); val readEnd = pipe[0]; val writeEnd = pipe[1]
            Thread {
                val out = ParcelFileDescriptor.AutoCloseOutputStream(writeEnd); val ex = MediaExtractor(); var cd: MediaCodec? = null
                try {
                    ex.setDataSource(m4aFile.absolutePath); var ti = -1; var fmt: MediaFormat? = null
                    for (i in 0 until ex.trackCount) { val f = ex.getTrackFormat(i); if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { ti = i; fmt = f; break } }
                    if (ti >= 0 && fmt != null) {
                        ex.selectTrack(ti); cd = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!); cd.configure(fmt, null, null, 0); cd.start()
                        val info = MediaCodec.BufferInfo(); var eos = false
                        while (!eos) {
                            val ii = cd.dequeueInputBuffer(5000); if (ii >= 0) { val b = cd.getInputBuffer(ii)!!; val sz = ex.readSampleData(b, 0); if (sz < 0) cd.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM) else { cd.queueInputBuffer(ii, 0, sz, ex.sampleTime, 0); ex.advance() } }
                            val oi = cd.dequeueOutputBuffer(info, 5000); if (oi >= 0) { val ob = cd.getOutputBuffer(oi)!!; val ch = ByteArray(info.size); ob.get(ch); ob.clear(); if (ch.isNotEmpty()) out.write(ch); cd.releaseOutputBuffer(oi, false); if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) eos = true }
                        }
                    }
                } catch (_: Exception) {} finally { try { cd?.stop(); cd?.release() } catch (_: Exception) {}; try { ex.release() } catch (_: Exception) {}; try { out.flush(); out.close() } catch (_: Exception) {} }
            }.start(); readEnd
        } catch (_: Exception) { null }
    }
    fun transcribeAudio(context: Context, id: String, audioB64: String, onResult: (String) -> Unit) {
        transcriptCache[id]?.let { if (it.isNotBlank()) { onResult(it); return } }
        if (audioB64.isBlank()) { onResult("Аудиосообщение пустое"); return }
        Handler(Looper.getMainLooper()).post {
            try {
                if (!SpeechRecognizer.isRecognitionAvailable(context)) { onResult("Голосовой движок не установлен"); return@post }
                val f = File(context.cacheDir, "tr_${id.hashCode()}.m4a"); if (!f.exists()) f.writeBytes(Base64.decode(audioB64, Base64.DEFAULT))
                val sr = SpeechRecognizer.createSpeechRecognizer(context); var done = false
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(p0: Bundle?) {}; override fun onBeginningOfSpeech() {}; override fun onRmsChanged(p0: Float) {}; override fun onBufferReceived(p0: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onEvent(p0: Int, p1: Bundle?) {}
                    override fun onError(err: Int) { if (!done) { done = true; try { sr.destroy() } catch (_: Exception) {}; onResult("Не удалось распознать речь (код $err)") } }
                    override fun onPartialResults(b: Bundle?) { val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty(); if (t.isNotBlank()) { transcriptCache[id] = t; onResult(t) } }
                    override fun onResults(b: Bundle?) { if (!done) { done = true; val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty(); try { sr.destroy() } catch (_: Exception) {}; if (t.isNotBlank()) { transcriptCache[id] = t; onResult(t) } else onResult("Речь не распознана") } }
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU"); putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true); val pfd = decodeM4aToPcmPipe(f); if (pfd != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pfd); putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1); putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT); putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000) } }
                sr.startListening(intent)
            } catch (_: Exception) { onResult("Не удалось распознать речь") }
        }
    }
    fun togglePlay(context: Context, id: String, audioB64: String, onState: (Boolean, Float) -> Unit) { if (currentlyPlayingId == id && player != null) { stopPlayback(); onState(false, 0f); return }; stopPlayback(); try { val f = File(context.cacheDir, "play_${id.hashCode()}.m4a"); if (!f.exists()) f.writeBytes(Base64.decode(audioB64, Base64.DEFAULT)); val mp = MediaPlayer().apply { setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build()); setDataSource(f.absolutePath); prepare(); start() }; player = mp; currentlyPlayingId = id; onState(true, 0.02f); val h = Handler(Looper.getMainLooper()); val tick = object : Runnable { override fun run() { val p = player; if (p != null && currentlyPlayingId == id && p.isPlaying) { val pr = (p.currentPosition.toFloat() / p.duration.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f); onState(true, pr); h.postDelayed(this, 60) } } }; h.postDelayed(tick, 60); mp.setOnCompletionListener { stopPlayback(); onState(false, 0f) } } catch (_: Exception) { stopPlayback(); onState(false, 0f) } }
    fun stopPlayback() { try { player?.stop() } catch (_: Exception) {}; try { player?.release() } catch (_: Exception) {}; player = null; currentlyPlayingId = null }
}
