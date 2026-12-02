package marvis.voice.stt;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class MicRecorder {
    private static final AudioFormat FMT = new AudioFormat(16000f, 16, 1, true, false);
    private TargetDataLine line;
    private Thread thread;
    private final ByteArrayOutputStream buf = new ByteArrayOutputStream();
    private volatile boolean run;

    public static boolean available() {
        try { return AudioSystem.isLineSupported(new DataLine.Info(TargetDataLine.class, FMT)); }
        catch (Throwable t) { return false; }
    }

    public void start() throws LineUnavailableException {
        line = (TargetDataLine) AudioSystem.getLine(new DataLine.Info(TargetDataLine.class, FMT));
        line.open(FMT); line.start(); run = true;
        thread = new Thread(() -> {
            byte[] tmp = new byte[3200];
            while (run && buf.size() < 960_000) {           // max 30 s
                int n = line.read(tmp, 0, tmp.length);
                if (n > 0) buf.write(tmp, 0, n);
            }
        }, "marvis-mic");
        thread.setDaemon(true); thread.start();
    }

    /** Returns WAV bytes (silence trimmed), or null if nothing usable was recorded. */
    public byte[] stop() {
        run = false;
        try { if (thread != null) thread.join(500); } catch (InterruptedException ignored) {}
        if (line != null) { line.stop(); line.close(); }
        byte[] pcm = trim(buf.toByteArray());
        return pcm.length < 6400 ? null : wav(pcm);
    }

    /** Simple noise gate: drop leading/trailing frames whose RMS is below threshold. */
    static byte[] trim(byte[] pcm) {
        int frame = 640, th = 450;                          // 20 ms frames
        int start = 0, end = pcm.length;
        while (start + frame <= end && rms(pcm, start, frame) < th) start += frame;
        while (end - frame > start && rms(pcm, end - frame, frame) < th) end -= frame;
        start = Math.max(0, start - frame * 3); end = Math.min(pcm.length, end + frame * 3);
        if (end <= start) return new byte[0];
        byte[] out = new byte[end - start]; System.arraycopy(pcm, start, out, 0, out.length); return out;
    }
    private static double rms(byte[] b, int off, int len) {
        double sum = 0; int n = 0;
        for (int i = off; i + 1 < off + len; i += 2) { short v = (short) ((b[i + 1] << 8) | (b[i] & 0xFF)); sum += (double) v * v; n++; }
        return n == 0 ? 0 : Math.sqrt(sum / n);
    }

    static byte[] wav(byte[] pcm) {
        ByteBuffer bb = ByteBuffer.allocate(44 + pcm.length).order(ByteOrder.LITTLE_ENDIAN);
        bb.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVE".getBytes()).put("fmt ".getBytes())
          .putInt(16).putShort((short) 1).putShort((short) 1).putInt(16000).putInt(32000).putShort((short) 2).putShort((short) 16)
          .put("data".getBytes()).putInt(pcm.length).put(pcm);
        return bb.array();
    }
}
