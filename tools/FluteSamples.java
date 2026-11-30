// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Builds the app's flute voice (app/src/main/assets/flute) from Ixox Flute by Xavier Hosxe, a real flute sampled to
 * be played as an instrument (http://xhosxe.free.fr/ixoxflute.html; its sfz version, converted by kinwie, at
 * https://github.com/sfzinstruments/Ixox.Flute), licensed CC BY 4.0: credited in NOTICE and in the app's credits,
 * which the licence asks for. Its held notes ("nor") are tongued, as a flutist starts a note, at three loudnesses
 * (f, m, p), one recording every third semitone from c1 to a3: twelve pitches.
 *
 * Usage (JDK 11+), from the repository root. The recordings are FLAC, which the JDK does not read: make them WAV
 * first, in a folder of their own (macOS: for f in Samples/nor_*.flac; do afconvert -f WAVE -d LEI16 "$f"
 * wav/"$(basename "$f" .flac)".wav; done), then
 *   java tools/FluteSamples.java <folder with nor_*.wav> app/src/main/assets/flute
 *
 * For each of the twelve pitches it takes the loudest recording that holds steady: the app's voice is the tuner's
 * note too, and the loud notes are played hard (some wobble, one breaks to its octave), so a held note's pitch may
 * stray no further than STEADY_CENTS in any of the tuner's windows, its loop's level move no more than SWING_DB,
 * and its loop must not have broken. It keeps the recording from LEAD_MS before its tone is ONSET_DB under its
 * level, so a key sounds at once and on the flutist's own breath and tongue (a recording that swells for longer
 * than SPEAKS_MS starts later in its swell), picks the first such loop, about half a second long, whose last 50 ms
 * are crossfaded into the 50 ms before its start (the jump back is seamless and a key can be held for as long as
 * the child likes), and keeps the recording up to the loop's end: the note's own release is not kept, the app fades
 * a note out itself. A tongued note's accent may stand taller than the app has room for at its level; where it
 * passes CEILING times a sine as loud it is brought down to it smoothly, before the loop only.
 *
 * The pitch the flutist played is measured over the held note to a hundredth of a cent and written down, never corrected
 * here: the app plays a recording at the rate that lands it on the pitch asked for, which is also how the notes
 * between two recordings sound, the nearest one played up or down by a semitone (three at the very top, a3 to c4).
 * Each recording is written at full scale (a peak of 0.99) with the gain that brings its loop to the loudness of a
 * sine peaking at 1, so every note is as loud as the next.
 *
 * Writes <midi>.wav (16-bit 44.1 kHz mono) for the twelve recorded notes and notes.txt, one line a recording: midi,
 * measured pitch in Hz, gain, loop start and loop end in samples. Prints what it found for each.
 *
 * Until 2026-11-30 the voice was the University of Iowa's flute, one recording a note, played softly and not
 * tongued: its notes had to be cut and shaped to start like a tongued one (git keeps that tool), and the user, who
 * heard a quick tap of it as a piano's, chose this flute by ear.
 */
public class FluteSamples {
    static final int RATE = 44_100;
    static final int LOWEST = 60, HIGHEST = 96;
    static final double MIN_LOOP_S = 0.45, MAX_LOOP_S = 0.65, CROSSFADE_S = 0.05;
    static final double ONSET_DB = 12;
    static final int LEAD_MS = 15, FADE_IN_MS = 5;

    /** The loudnesses a pitch was recorded at, the loudest first. */
    static final String[] LAYERS = {"f", "m", "p"};

    /**
     * How far the held note's pitch may stray in one of the tuner's windows (85 ms), in cents, from HELD_FROM_MS after
     * its tone begins to its loop's end (what a held key sounds like, and what the tuner's own note is), and how far
     * its loop's level may move, in dB.
     */
    static final double STEADY_CENTS = 7, SWING_DB = 4;
    static final int HELD_FROM_MS = 400;

    /**
     * How well a loop's two ends must match (1 is the same wave at the same level); how late a loop may start, in ms
     * after the tone begins (a loud note has faded or broken by then); and how far its overtones may stand over those
     * of the note's first half second, in dB (a loud note that breaks to its octave has them 13 dB over).
     */
    static final double MIN_MATCH = 0.85, BREAK_DB = 6;
    static final int LATEST_LOOP_MS = 1500;

    /** A key must sound at once: a recording that swells for longer starts this long before it is 3 dB under its level, over a longer fade. */
    static final int SPEAKS_MS = 50, LATE_FADE_IN_MS = 30;

    /** The tallest a note may stand over a sine as loud: the app's limiter leaves 1.875 times untouched at its level. */
    static final double CEILING = 1.85;

    /** The furthest a note may be from the recording it is played from, in semitones. */
    static final int REACH = 3;

    record Loop(int start, int end, double match) {}

    record Built(int midi, String file, String line, String report) {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("usage: java tools/FluteSamples.java <folder with nor_*.wav> <output folder>");
            System.exit(2);
        }
        File in = new File(args[0]), out = new File(args[1]);
        // nor_<loudness>_<octave>_<step>.wav: the recordings of one pitch share <octave>_<step>.
        Map<String, Map<String, File>> pitches = new TreeMap<>();
        File[] files = in.listFiles((dir, name) -> name.matches("nor_[fmp]_\\d_\\d\\.wav"));
        if (files == null || files.length == 0) throw new IllegalStateException("no nor_*.wav in " + in);
        for (File f : files) {
            String[] part = f.getName().replace(".wav", "").split("_");
            pitches.computeIfAbsent(part[2] + "_" + part[3], k -> new TreeMap<>()).put(part[1], f);
        }
        out.mkdirs();
        // The pitches are independent and the loop search is the slow part: build them side by side.
        List<Built> built = pitches.values().parallelStream().map(layers -> {
            try {
                for (String layer : LAYERS) {
                    File f = layers.get(layer);
                    if (f == null) continue;
                    Built b = build(f, layer, out);
                    if (b != null) return b;
                }
                throw new IllegalStateException("no steady loop in any of " + layers.values());
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }).sorted(Comparator.comparingInt(Built::midi)).toList();
        for (int m = LOWEST; m <= HIGHEST; m++) {
            int note = m;
            if (built.stream().noneMatch(b -> Math.abs(b.midi() - note) <= REACH)) throw new IllegalStateException("no recording near " + m);
        }
        try (PrintWriter list = new PrintWriter(new File(out, "notes.txt"), "UTF-8")) {
            list.println("# The flute voice: one recording per line, built by tools/FluteSamples.java from Ixox Flute by Xavier Hosxe");
            list.println("# (CC BY 4.0, https://github.com/sfzinstruments/Ixox.Flute; cut, looped and levelled). midi, pitch played in");
            list.println("# Hz, gain to the loudness of a sine peaking at 1, loop start and loop end in samples of <midi>.wav (44.1 kHz).");
            list.println("# A note with no line plays from the nearest recording, at the rate that lands it on its own pitch.");
            for (Built b : built) {
                list.println(b.line());
                System.out.println(b.report());
            }
        }
        // The folder is the voice, whole: a recording of an earlier build that this one did not write would be shipped too.
        File[] there = out.listFiles((dir, name) -> name.matches("\\d+\\.wav"));
        if (there != null) {
            for (File f : there) {
                int m = Integer.parseInt(f.getName().replace(".wav", ""));
                if (built.stream().noneMatch(b -> b.midi() == m)) {
                    Files.delete(f.toPath());
                    System.out.println("removed " + f.getName() + ": not of this build");
                }
            }
        }
    }

    /** One recording made into a note of the voice, or null when it has no loop steady enough. */
    static Built build(File file, String layer, File out) throws IOException {
        double[] x = read(file);
        int hop = RATE / 100, ms = RATE / 1000, xf = (int) (CROSSFADE_S * RATE);
        int[] span = sounding(x);
        int on = span[0], off = span[1];
        double level = median(x, on + RATE * 4 / 10, off - RATE * 4 / 10, hop);
        int midi = (int) Math.round(69 + 12 * Math.log(yinMedian(x, on + RATE * 3 / 10, off - RATE * 3 / 10) / 440) / Math.log(2));

        // Where its tone begins: the first millisecond within ONSET_DB of the note's level. The note is kept from
        // LEAD_MS before that: the last of the flutist's breath, then the tongued rise as it was played.
        int onset = Math.max(0, on - 300 * ms);
        while (rms(x, onset, ms) < level * Math.pow(10, -ONSET_DB / 20)) onset += ms;
        int begins = Math.max(0, onset - LEAD_MS * ms);

        // The attack is over when 10 ms reach 80 % of the level; the crossfade's source must lie after it.
        int attackEnd = onset;
        while (rms(x, attackEnd, hop) < level * 0.8) attackEnd += hop;
        int earliest = Math.max(onset + RATE / 4, attackEnd + xf);

        // The loop, 0.45 to 0.65 s long, whose last 50 ms match the 50 ms before its start, in shape and in level:
        // for each start, every 20 ms through the note's first second and a half, the best length (every length is
        // tried: a note's pitch wanders by a few cents, so over half a second a whole number of mean periods can be
        // a period away from where the wave lines up). Of those whose ends match, the first that is steady and has
        // not broken to the octave: the earliest is nearest the note as it was begun, in level and in colour.
        int last = off - RATE * 3 / 10;
        double firstOvertones = overtones(x, onset + 100 * ms, 500 * ms, yinMedian(x, onset + 100 * ms, onset + 600 * ms));
        List<Loop> loops = new ArrayList<>();
        for (int a = earliest; a + (int) (MIN_LOOP_S * RATE) <= last && a <= onset + LATEST_LOOP_MS * ms; a += RATE / 50) {
            double best = -2;
            int end = -1;
            for (int b = a + (int) (MIN_LOOP_S * RATE); b <= Math.min(last, a + (int) (MAX_LOOP_S * RATE)); b++) {
                double score = match(x, a - xf, b - xf, xf);
                if (score > best) { best = score; end = b; }
            }
            if (end > 0 && best >= MIN_MATCH) loops.add(new Loop(a, end, best));
        }
        Loop loop = null;
        double pitch = 0, wander = 0;
        for (Loop l : loops) {
            // The pitch is the held note's, from where it has settled to its loop's end: the loop alone may sit a
            // cent or two off what is heard before it.
            int from = Math.min(onset + HELD_FROM_MS * ms, l.start());
            pitch = pitchOver(x, from, l.end(), yinMedian(x, from, l.end()));
            wander = wander(x, from, l.end(), pitch);
            boolean steady = wander <= STEADY_CENTS && swing(x, l.start(), l.end()) <= SWING_DB
                && overtones(x, l.start(), l.end() - l.start(), pitch) <= firstOvertones + BREAK_DB;
            if (steady) { loop = l; break; }
        }
        if (loop == null) {
            System.out.println(file.getName() + ": no steady loop among " + loops.size() + " in its first second and a half: the loudness below is tried");
            return null;
        }
        int ls = loop.start(), le = loop.end();
        double swing = swing(x, ls, le);

        // A recording that swells for long (the lowest note, the highest) starts later in its swell, so the key speaks.
        int within = onset;
        while (rms(x, within, hop) < rms(x, ls, le - ls) * Math.sqrt(0.5)) within += ms;
        boolean late = within - SPEAKS_MS * ms > begins;
        if (late) begins = within - SPEAKS_MS * ms;

        double[] note = Arrays.copyOfRange(x, begins, le);
        int loopStart = ls - begins, loopEnd = le - begins;
        for (int i = 0; i < xf; i++) {
            double w = (double) i / xf;
            note[loopEnd - xf + i] = (1 - w) * note[loopEnd - xf + i] + w * note[loopStart - xf + i];
        }
        int fade = (late ? LATE_FADE_IN_MS : FADE_IN_MS) * ms;
        for (int i = 0; i < fade; i++) note[i] *= 0.5 - 0.5 * Math.cos(Math.PI * i / fade);

        // A held note whose own wave stands taller than the ceiling (a low note rich in overtones) is given the
        // loudness at which its tallest point is at the ceiling: a little under the others by its level, not by ear.
        double loopRms = rms(note, loopStart, loopEnd - loopStart), loopPeak = 0;
        for (int i = loopStart - xf; i < loopEnd; i++) loopPeak = Math.max(loopPeak, Math.abs(note[i]));
        double loud = Math.max(loopRms, loopPeak / (CEILING * Math.sqrt(2)));

        // A tongued accent taller than the app has room for is brought down to the ceiling, smoothly and before the
        // loop only: the gain that keeps every 10 ms under it, held 10 ms either side and then averaged over 20 ms.
        double ceiling = CEILING * Math.sqrt(2) * loud, tallest = 0, tamed = 1;
        for (double v : note) tallest = Math.max(tallest, Math.abs(v));
        if (tallest > ceiling) {
            int near = 5 * ms, hold = 10 * ms, n = loopStart - xf;
            double[] need = new double[n], held = new double[n];
            for (int i = 0; i < n; i++) {
                double peak = 0;
                for (int j = Math.max(0, i - near); j <= Math.min(note.length - 1, i + near); j++) peak = Math.max(peak, Math.abs(note[j]));
                need[i] = Math.min(1, ceiling / peak);
            }
            for (int i = 0; i < n; i++) {
                double least = 1;
                for (int j = Math.max(0, i - 2 * hold); j <= Math.min(n - 1, i + 2 * hold); j++) least = Math.min(least, need[j]);
                held[i] = least;
            }
            for (int i = 0; i < n; i++) {
                double sum = 0;
                int count = 0;
                for (int j = Math.max(0, i - hold); j <= Math.min(n - 1, i + hold); j++) { sum += held[j]; count++; }
                double gain = sum / count;
                note[i] *= gain;
                tamed = Math.min(tamed, gain);
            }
        }

        double peak = 0;
        for (double v : note) peak = Math.max(peak, Math.abs(v));
        double scale = 0.99 / peak;
        for (int i = 0; i < note.length; i++) note[i] *= scale;
        double gain = Math.sqrt(0.5) / (loud * scale);

        writeWav(new File(out, midi + ".wav"), note);
        double played = 1200 * Math.log(pitch / (440 * Math.pow(2, (midi - 69) / 12.0))) / Math.log(2);
        // How soon it speaks: the first 10 ms within 3 dB of the loop's level.
        int speaks = 0;
        while (rms(note, speaks, hop) < loopRms * scale * Math.sqrt(0.5)) speaks += ms;
        String report = String.format(Locale.ROOT,
            "%d from %s: %.3f Hz (%+.1f c), speaks in %d ms%s, loop %d..%d (%d ms, %d ms into the note), match %.3f, strays %.1f c, level moves %.1f dB, "
                + "overtones %+.1f dB, gain %.2f%s, accent %.2f of a sine as loud%s, %d KB",
            midi, file.getName(), pitch, played, (speaks + hop) / ms, late ? " (starts in its swell)" : "", loopStart, loopEnd, (loopEnd - loopStart) / ms, loopStart / ms, loop.match(), wander, swing,
            overtones(x, ls, le - ls, pitch), gain, loud > loopRms ? String.format(Locale.ROOT, " (held %.1f dB under the others)", 20 * Math.log10(loud / loopRms)) : "",
            tallest / (Math.sqrt(2) * loud),
            tamed < 1 ? String.format(Locale.ROOT, " (brought down %.1f dB)", -20 * Math.log10(tamed)) : "", note.length * 2 / 1024);
        return new Built(midi, file.getName(), String.format(Locale.ROOT, "%d %.4f %.5f %d %d", midi, pitch, gain, loopStart, loopEnd), report);
    }

    /** Where the one note of a recording sounds: from the first to the last 10 ms within 35 dB of its loudest. */
    static int[] sounding(double[] x) {
        int hop = RATE / 100, frames = x.length / hop;
        double[] rms = new double[frames];
        double max = 0;
        for (int f = 0; f < frames; f++) {
            rms[f] = rms(x, f * hop, hop);
            max = Math.max(max, rms[f]);
        }
        double threshold = max * Math.pow(10, -35 / 20.0);
        int first = 0, lastFrame = frames - 1;
        while (rms[first] < threshold) first++;
        while (rms[lastFrame] < threshold) lastFrame--;
        if (lastFrame - first < 150) throw new IllegalStateException("a note shorter than a second and a half");
        return new int[] {first * hop, (lastFrame + 1) * hop};
    }

    /** How alike two stretches are: their correlation, times the ratio of their levels. */
    static double match(double[] x, int a, int b, int n) {
        double ab = 0, aa = 0, bb = 0;
        for (int i = 0; i < n; i++) { ab += x[a + i] * x[b + i]; aa += x[a + i] * x[a + i]; bb += x[b + i] * x[b + i]; }
        return ab / Math.sqrt(aa * bb) * Math.sqrt(Math.min(aa, bb) / Math.max(aa, bb));
    }

    /** The furthest the pitch strays from [pitch] over [from, to), in cents: the tuner's window (85 ms), half a window apart. */
    static double wander(double[] x, int from, int to, double pitch) {
        int window = RATE * 85 / 1000;
        double worst = 0;
        for (int s = from; s + window <= to; s += window / 2) {
            worst = Math.max(worst, Math.abs(1200 * Math.log(pitchOver(x, s, s + window, pitch) / pitch) / Math.log(2)));
        }
        return worst;
    }

    /** How far the level moves over [from, to), in dB: the loudest 30 ms against the quietest. */
    static double swing(double[] x, int from, int to) {
        int window = RATE * 30 / 1000;
        double loud = 0, quiet = Double.MAX_VALUE;
        for (int s = from; s + window <= to; s += window / 2) {
            double v = rms(x, s, window);
            loud = Math.max(loud, v);
            quiet = Math.min(quiet, v);
        }
        return 20 * Math.log10(loud / quiet);
    }

    /**
     * The mean pitch over [from, to), to a hundredth of a cent: the lag at which the stretch matches itself best,
     * found to a fraction of a sample, one period on from [guess], then 4, 16 and 64 periods on, each step searched
     * half a period either side of where the last one puts it, divided by the number of periods.
     */
    static double pitchOver(double[] x, int from, int to, double guess) {
        double period = RATE / guess;
        for (int periods = 1; periods * period < (to - from) / 3.0; periods *= 4) {
            double around = periods * period;
            int lo = (int) Math.floor(around - period / 2), hi = (int) Math.ceil(around + period / 2);
            int n = to - from - hi - 2;
            double[] c = new double[hi - lo + 3];
            for (int lag = lo - 1; lag <= hi + 1; lag++) {
                double s = 0;
                for (int i = 0; i < n; i++) s += x[from + i] * x[from + i + lag];
                c[lag - lo + 1] = s;
            }
            int bestLag = lo;
            for (int lag = lo; lag <= hi; lag++) if (c[lag - lo + 1] > c[bestLag - lo + 1]) bestLag = lag;
            double a = c[bestLag - lo], b = c[bestLag - lo + 1], d = c[bestLag - lo + 2];
            period = (bestLag + 0.5 * (a - d) / (a - 2 * b + d)) / periods;
        }
        return RATE / period;
    }

    static double yinMedian(double[] x, int from, int to) {
        List<Double> found = new ArrayList<>();
        for (int s = from; s + 4096 < to; s += 1024) {
            double p = yin(x, s, 2048);
            if (p > 0) found.add(p);
        }
        found.sort(null);
        return found.get(found.size() / 2);
    }

    static double yin(double[] x, int s, int w) {
        int maxLag = RATE / 200, minLag = RATE / 2500;
        double[] d = new double[maxLag + 2];
        double run = 0;
        for (int tau = 1; tau <= maxLag + 1; tau++) {
            double sum = 0;
            for (int i = 0; i < w; i++) { double diff = x[s + i] - x[s + i + tau]; sum += diff * diff; }
            run += sum;
            d[tau] = sum * tau / run;
        }
        for (int tau = minLag; tau <= maxLag; tau++) {
            if (d[tau] < 0.1) {
                while (tau + 1 <= maxLag && d[tau + 1] < d[tau]) tau++;
                double a = d[tau - 1], b = d[tau], c = d[tau + 1];
                return RATE / (tau + (a - c) / (2 * (a - 2 * b + c)));
            }
        }
        return 0;
    }

    /**
     * The overtones' power against the fundamental's over [n] samples from [from], in dB (for the report: the notes
     * of one voice should not differ wildly): the second to the eighth partial of [hz] against the first, each the
     * power of the Hann-windowed stretch's spectrum, read every quarter of a bin, within 3 % of the partial.
     */
    static double overtones(double[] x, int from, int n, double hz) {
        double[] w = new double[n];
        for (int i = 0; i < n; i++) w[i] = x[from + i] * (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (n - 1)));
        double step = RATE / (4.0 * n), around = Math.max(0.03 * hz, 2.5 * RATE / n);
        double fundamental = 0, over = 0;
        for (int k = 1; k <= 8 && k * hz < RATE / 2.0 - 500; k++) {
            double partial = 0;
            for (int bin = (int) Math.floor((k * hz - around) / step) + 1; bin * step < k * hz + around; bin++) {
                partial += power(w, 2 * Math.PI * bin / (4.0 * n));
            }
            if (k == 1) fundamental = partial; else over += partial;
        }
        return 10 * Math.log10(over / fundamental);
    }

    /** The power of [w] at [omega] radians a sample (Goertzel). */
    static double power(double[] w, double omega) {
        double c = 2 * Math.cos(omega), s1 = 0, s2 = 0;
        for (double v : w) {
            double s = v + c * s1 - s2;
            s2 = s1;
            s1 = s;
        }
        return s1 * s1 + s2 * s2 - c * s1 * s2;
    }

    static double median(double[] x, int from, int to, int hop) {
        List<Double> v = new ArrayList<>();
        for (int s = from; s + hop <= to; s += hop) v.add(rms(x, s, hop));
        v.sort(null);
        return v.get(v.size() / 2);
    }

    static double rms(double[] x, int from, int n) {
        double s = 0;
        for (int i = from; i < from + n; i++) s += x[i] * x[i];
        return Math.sqrt(s / n);
    }

    static double[] read(File f) throws IOException {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(f)) {
            AudioFormat fmt = in.getFormat();
            if (fmt.getChannels() != 1 || fmt.getSampleSizeInBits() != 16 || fmt.getSampleRate() != RATE) {
                throw new IllegalStateException(f + ": " + fmt);
            }
            byte[] b = in.readAllBytes();
            ByteBuffer buf = ByteBuffer.wrap(b).order(fmt.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
            double[] x = new double[b.length / 2];
            for (int i = 0; i < x.length; i++) x[i] = buf.getShort() / 32768.0;
            return x;
        } catch (javax.sound.sampled.UnsupportedAudioFileException e) {
            throw new IOException(f + " is not a WAV file the JDK reads", e);
        }
    }

    static void writeWav(File f, double[] x) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(44 + 2 * x.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + 2 * x.length).put("WAVE".getBytes());
        b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2)
            .putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(2 * x.length);
        for (double v : x) b.putShort((short) Math.round(Math.max(-1, Math.min(1, v)) * 32767));
        Files.write(f.toPath(), b.array());
    }
}
