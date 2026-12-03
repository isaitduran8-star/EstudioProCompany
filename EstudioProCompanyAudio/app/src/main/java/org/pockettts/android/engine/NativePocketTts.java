package org.pockettts.android.engine;

/** JNI bridge to the Pocket TTS native streaming runtime. */
public final class NativePocketTts implements AutoCloseable {
    private long handle;

    static {
        System.loadLibrary("pockettts_jni");
    }

    public NativePocketTts(String modelsDir, String voicesDir, String precision,
                           float temperature, int lsdSteps, int threads,
                           int sentencePauseMs, int maxTextTokens) {
        handle = nativeCreate(modelsDir, voicesDir, precision, temperature,
                lsdSteps, threads, sentencePauseMs, maxTextTokens);
        if (handle == 0L) throw new IllegalStateException("Pocket TTS no pudo cargar los modelos.");
    }

    public boolean synthesize(String text, String voiceFile, AudioSink sink) {
        if (handle == 0L) throw new IllegalStateException("El motor Pocket TTS está cerrado.");
        return nativeSynthesize(handle, text, voiceFile, sink);
    }

    public void stop() { if (handle != 0L) nativeStop(handle); }

    @Override public void close() {
        if (handle != 0L) {
            long old = handle;
            handle = 0L;
            nativeDestroy(old);
        }
    }

    public interface AudioSink { boolean onAudio(float[] samples); }

    private native long nativeCreate(String modelsDir, String voicesDir, String precision,
                                     float temperature, int lsdSteps, int threads,
                                     int sentencePauseMs, int maxTextTokens);
    private native boolean nativeSynthesize(long handle, String text, String voiceFile, AudioSink sink);
    private native void nativeStop(long handle);
    private native void nativeDestroy(long handle);
}
