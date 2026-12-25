package audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.util.Random;

import static java.lang.Math.*;

/** One-shots preloaded at startup. The slow-motion recordings can be replaced independently. */
public enum Cue {
    DASH(.125), LAND(.095), HIT(.11), KILL(.19), SHOT(.135), PARRY(.23), REFLECT(.19), COMBO(.23),
    SLOW_IN(.32, "/audio/Killframe_in.wav"), SLOW_OUT(.24, "/audio/Killframe_out.wav"),
    READY(.13), DEATH(.54), CLEAR(.35), PERFECT(.47),
    HOVER(.043), SELECT(.095), TRIPLE(.31), MULTI(.32), SENDER(.24), VOLLEY(.30),
    PLOP(.107), ROAR(.46);

    static final int RATE = 44100;
    final float[] samples;
    final boolean recorded;

    Cue(double duration) {
        this(duration, null);
    }

    Cue(double fallbackDuration, String resource) {
        float[] pcm = resource == null ? null : load(resource);
        recorded = pcm != null;
        samples = recorded ? pcm : new float[(int) (fallbackDuration * RATE)];
    }

    static {
        for (Cue cue : values()) if (!cue.recorded) cue.synthesize();
    }

    private static float[] load(String resource) {
        try (var stream = Cue.class.getResourceAsStream(resource)) {
            if (stream == null) throw new IOException("Missing resource");
            try (var wav = AudioSystem.getAudioInputStream(new BufferedInputStream(stream))) {
                var format = wav.getFormat();
                if (!AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding()) || format.isBigEndian()
                        || format.getSampleRate() != RATE || format.getSampleSizeInBits() != 16
                        || format.getChannels() != 1 || format.getFrameSize() != 2)
                    throw new IOException("Expected mono PCM16 LE at 44100 Hz");
                byte[] data = wav.readAllBytes();
                if (data.length < 4 || data.length / 2 != wav.getFrameLength())
                    throw new IOException("Empty or incomplete recording");
                float[] pcm = new float[data.length / 2];
                for (int i = 0; i < pcm.length; i++) {
                    pcm[i] = ((data[2*i] & 255) | data[2*i+1] << 8) / 32768f;
                }
                return pcm;
            }
        } catch (IOException | UnsupportedAudioFileException | IllegalArgumentException e) {
            System.err.println(resource + " unavailable, using synthesis: " + e.getMessage());
            return null;
        }
    }

    private static double sweep(double start, double end, double time, double portion) {
        return sin(2 * PI * time * (start + (end - start) * portion * .5));
    }

    private void synthesize() {
        Random random = new Random(710 + ordinal());
        double low = 0, band = 0;
        for (int i = 0; i < samples.length; i++) {
            double t = (double) i / RATE;
            double u = (double) i / samples.length;
            double n = random.nextDouble(-1, 1);
            low += .061 * (n - low);
            band += (.19 + .18 * sin(PI * u)) * (n - band);
            double air = band - low;
            double snap = n * exp(-365 * t);
            double drop = sin(2 * PI * (65 * t + 6 * (1 - exp(-44 * t))));
            double y = switch (this) {
                case DASH -> (.72 * air + .65 * low) * sin(PI * pow(u, .52))
                        + .32 * sweep(310, 52, t, u) * exp(-4.3 * u);
                case LAND -> (.39 * drop + .36 * low) * exp(-4.7 * u);
                case HIT -> (.78 * snap + .53 * drop + .61 * band + .3 * air) * exp(-5 * u);
                case KILL -> (.5 * drop + .76 * low + .41 * air * cos(122 * t)) * exp(-4.6 * u);
                case SHOT -> (.28 * sweep(610, 98, t, u) + .38 * band + .23 * snap) * exp(-5.4 * u);
                case PARRY -> .57 * snap + .31 * drop * exp(-47 * t)
                        + (.36 * sin(6416 * t) + .18 * sin(10127 * t) + .11 * sin(15464 * t)) * exp(-4.4 * u);
                case REFLECT -> (.43 * sweep(470, 1450, t, u) + .18 * sin(9700 * t) + .26 * snap + .4 * drop)
                        * exp(-5.3 * u);
                case COMBO -> (.39 * sin(4430 * t) + .17 * sin(8821 * t) + .52 * band + .57 * drop)
                        * exp(-4.8 * u) + .48 * snap;
                case TRIPLE, MULTI -> {
                    double tail = max(0, t - (this == TRIPLE ? .057 : .043));
                    yield (.62 * air + .27 * sweep(1950, 170, t, u) + .68 * snap) * exp(-42 * t)
                            + (.82 * sin(2 * PI * (57 * tail + 4 * (1 - exp(-52 * tail))))
                            + (tail > 0 ? .89 * band : 0)) * exp(-16 * tail);
                }
                case SLOW_IN, SLOW_OUT -> (.23 * sweep(this == SLOW_IN ? 510 : 85,
                        this == SLOW_IN ? 54 : 620, t, u) + .61 * low + .22 * air) * sin(PI * u) * (1 - .63 * u);
                case READY -> .22 * sweep(850, 1400, t, u) * exp(-6 * u);
                case DEATH -> (.74 * drop + .82 * band + .45 * sweep(276, 27, t, u)) * exp(-10 * u);
                case CLEAR -> (.29 * sweep(350, 720, t, u) + .11 * sin(6710 * t)) * exp(-5 * u);
                case PERFECT -> (.32 * sin(4978 * t) + .17 * sin(7510 * t) + .12 * sin(9999 * t))
                        * sin(PI * pow(u, .54)) * exp(-2.2 * u)
                        + (.94 * drop + .93 * band + .62 * snap) * exp(-11 * t);
                case SENDER -> (.46 * sweep(690, 105, t, pow(u,.33)) + .61 * drop + .70 * air) * exp(-5 * u);
                case VOLLEY -> .8 * drop * exp(-12 * t) + .36 * snap
                        + (.31 * sin(5683*t) + .25 * sin(8093*t) + .18 * sin(11635*t)) * exp(-21*t);
                case PLOP -> .18 * sweep(219, 695, t, u) * exp(-5 * u) + .11 * snap;
                case ROAR -> (.38 * tanh(4 * sweep(112, 42, t, u)) + .51 * band + .44 * low)
                        * (1 - u * u);
                case HOVER -> (.18 * snap + .17 * sweep(610, 370, t, u)) * exp(-5 * u);
                case SELECT -> (.32 * sweep(480, 900, t, u) + .25 * snap) * exp(-5 * u);
            };
            samples[i] = (float) (y * min(1, t * 1200) * min(1, (1 - u) * 18));
        }
    }
}
