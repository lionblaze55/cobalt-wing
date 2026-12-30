import io.github.lionblaze55.cobaltwing.sound.Synth;
import java.io.*;

/**
 * Renders every piece of music to a WAV file, so the soundtrack can be heard (or measured) without a phone.
 *   sh tools/run.sh MusicDemo <folder>
 * Battle pieces are played the way a fight goes: quiet, then heating up, then an ace arriving.
 */
public class MusicDemo {
    public static void main(String[] a) throws Exception {
        File dir = new File(a.length > 0 ? a[0] : "music");
        dir.mkdirs();
        for (int t = 0; t < Synth.M_COUNT; t++) {
            Synth s = new Synth();
            s.track = t;
            boolean battle = t >= Synth.M_INTERCEPT && t <= Synth.M_SIEGE;
            int seconds = battle ? 96 : t == Synth.M_TITLE ? 100 : 44;
            short[] buf = new short[Synth.RATE * 2];
            ByteArrayOutputStream pcm = new ByteArrayOutputStream();
            for (int sec = 0; sec < seconds; sec++) {
                if (battle) {
                    s.intensity = sec < 16 ? 0 : sec < 32 ? .3f : sec < 48 ? .6f : 1;
                    s.tension = sec >= 72 ? 1 : 0;
                }
                s.fill(buf, Synth.RATE);
                for (short v : buf) {
                    pcm.write(v & 255);
                    pcm.write(v >> 8 & 255);
                }
            }
            String name = String.format(
                    "%d-%s.wav", t + 1, Synth.trackName(t).toLowerCase().replace(' ', '-'));
            try (DataOutputStream o = new DataOutputStream(new FileOutputStream(new File(dir, name)))) {
                byte[] d = pcm.toByteArray();
                o.writeBytes("RIFF");
                o.writeInt(Integer.reverseBytes(36 + d.length));
                o.writeBytes("WAVEfmt ");
                o.writeInt(Integer.reverseBytes(16));
                o.writeShort(Short.reverseBytes((short) 1));
                o.writeShort(Short.reverseBytes((short) 2));
                o.writeInt(Integer.reverseBytes(Synth.RATE));
                o.writeInt(Integer.reverseBytes(Synth.RATE * 4));
                o.writeShort(Short.reverseBytes((short) 4));
                o.writeShort(Short.reverseBytes((short) 16));
                o.writeBytes("data");
                o.writeInt(Integer.reverseBytes(d.length));
                o.write(d);
            }
            System.out.println(name + "  " + seconds + " s");
        }
    }
}
