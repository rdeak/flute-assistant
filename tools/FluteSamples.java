// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Builds the app's flute voice (app/src/main/assets/flute) from real flute recordings: the University of Iowa
 * Musical Instrument Samples, a flute without vibrato at mezzo forte ("freely available ... and may be downloaded
 * and used for any projects, without restrictions", https://theremin.music.uiowa.edu/MIS.html). Four chromatic
 * runs, 16-bit 44.1 kHz mono AIFF, from https://theremin.music.uiowa.edu/sound%20files/MIS/Woodwinds/flute/:
 * Flute.nonvib.mf.B3B4.aiff, Flute.nonvib.mf.C5B5.aiff, Flute.nonvib.mf.C6B6.aiff and Flute.nonvib.mf.C7.aiff.
 *
 * Usage (JDK 11+), from the repository root, with the four files in a folder of their own:
 *   java tools/FluteSamples.java <folder with the AIFFs> app/src/main/assets/flute
 *
 * For each note c1 to c4 (MIDI 60 to 96) it cuts the note from its run (from 10 ms before it speaks, faded in over
 * 5 ms; the faint breath before a note is left out), picks a loop in the steady part about half a second long whose last 50 ms are crossfaded into the
 * 50 ms before its start (so the jump back is seamless and a key can be held for as long as the child likes), and
 * keeps the recording up to the loop's end: the note's own release is not kept, the app fades a note out itself.
 * The pitch the flutist played (14 cents flat to 36 sharp) is measured over the loop to a hundredth of a cent and
 * written down, never corrected here: the app plays each note at the rate that lands it on its exact pitch, so the
 * recording is resampled once only. Each note is written at full scale (a peak of 0.99) with the gain that brings
 * its loop to the loudness of a sine peaking at 1, so every note is as loud as the next.
 *
 * Writes <midi>.wav (16-bit 44.1 kHz mono) and notes.txt, one line a note: midi, measured pitch in Hz, gain, loop
 * start and loop end in samples. Prints what it found for each note.
 */
public class FluteSamples {
    static final int RATE = 44_100;
    static final int LOWEST = 60, HIGHEST = 96;
    static final double MIN_LOOP_S = 0.45, MAX_LOOP_S = 0.65, CROSSFADE_S = 0.05, PREROLL_S = 0.010, FADE_IN_S = 0.005;
    static final double ONSET_DB = 12;

    record Note(int midi, double[] x, int on, int off, double noise) {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("usage: java tools/FluteSamples.java <folder with the four AIFFs> <output folder>");
            System.exit(2);
        }
        File in = new File(args[0]), out = new File(args[1]);
        Map<Integer, Note> notes = new TreeMap<>();
        for (String name : new String[] {"B3B4", "C5B5", "C6B6", "C7"}) {
            double[] x = read(new File(in, "Flute.nonvib.mf." + name + ".aiff"));
            for (Note n : findNotes(x)) if (n.midi >= LOWEST && n.midi <= HIGHEST) notes.put(n.midi, n);
        }
        for (int m = LOWEST; m <= HIGHEST; m++) if (!notes.containsKey(m)) throw new IllegalStateException("no note " + m);
        out.mkdirs();
        // The notes are independent and the loop search is the slow part: build them side by side, list them in order.
        List<String> lines = notes.values().parallelStream().map(n -> {
            try {
                return build(n, out);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).toList();
        try (PrintWriter list = new PrintWriter(new File(out, "notes.txt"), "UTF-8")) {
            list.println("# The flute voice: one recorded note per line, built by tools/FluteSamples.java from the University of Iowa");
            list.println("# Musical Instrument Samples (flute, no vibrato, mf). midi, pitch played in Hz, gain to the loudness of a");
            list.println("# sine peaking at 1, loop start and loop end in samples of <midi>.wav (44.1 kHz).");
            for (String line : lines) {
                list.println(line.substring(0, line.indexOf('|')));
                System.out.println(line.substring(line.indexOf('|') + 1));
            }
        }
    }

    /** The notes in one chromatic run: where each sounds above the run's noise, and which note it is. */
    static List<Note> findNotes(double[] x) {
        int hop = RATE / 100;
        int frames = x.length / hop;
        double[] rms = new double[frames];
        double max = 0;
        for (int f = 0; f < frames; f++) {
            rms[f] = rms(x, f * hop, hop);
            max = Math.max(max, rms[f]);
        }
        double threshold = max * Math.pow(10, -35 / 20.0);
        List<int[]> spans = new ArrayList<>();
        int f = 0;
        while (f < frames) {
            if (rms[f] < threshold) { f++; continue; }
            int start = f, quiet = 0;
            while (f < frames && quiet < 10) { quiet = rms[f] < threshold ? quiet + 1 : 0; f++; }
            int end = f - quiet;
            if (end - start >= 100) spans.add(new int[] {start * hop, end * hop});
        }
        // The quietest 10 ms between the notes: the room and the microphone.
        double noise = Double.MAX_VALUE;
        for (int g = 0; g < frames; g++) if (rms[g] > 0) noise = Math.min(noise, rms[g]);
        List<Note> found = new ArrayList<>();
        for (int[] s : spans) {
            double f0 = yinMedian(x, s[0] + RATE * 3 / 10, s[1] - RATE * 3 / 10);
            int midi = (int) Math.round(69 + 12 * Math.log(f0 / 440) / Math.log(2));
            found.add(new Note(midi, x, s[0], s[1], noise));
        }
        return found;
    }

    static String build(Note n, File out) throws IOException {
        double[] x = n.x;
        int hop = RATE / 100, xf = (int) (CROSSFADE_S * RATE);
        double level = median(x, n.on + RATE * 4 / 10, n.off - RATE * 4 / 10, hop);

        // Where it speaks: the first millisecond within ONSET_DB of the note's level, searched from 300 ms before the
        // run's threshold. The faint breath before it (40 to 35 dB down, up to a quarter of a second) is left out, and
        // so is the start of a slow swell (the low notes took up to 130 ms from 20 dB down to 6 dB down): a key must
        // sound when it is pressed, and a quick tap is a sixteenth. The cut is 10 ms earlier, faded in over 5 ms.
        int ms = RATE / 1000, onset = Math.max(0, n.on - 300 * ms);
        while (rms(x, onset, ms) < level * Math.pow(10, -ONSET_DB / 20)) onset += ms;
        int start = Math.max(0, onset - (int) (PREROLL_S * RATE));

        // The attack is over when 10 ms reach 80 % of the level; the crossfade's source must lie after it.
        int attackEnd = onset;
        while (rms(x, attackEnd, hop) < level * 0.8) attackEnd += hop;
        int earliest = Math.max(onset + RATE / 4, attackEnd + xf);

        // The loop, 0.45 to 0.65 s long, whose last 50 ms match the 50 ms before its start best, in shape and in level,
        // starting in the first 350 ms after the attack. Every length is tried: a note's pitch wanders by a few cents,
        // so over half a second a whole number of mean periods can be a period away from where the wave lines up.
        int last = n.off - RATE * 3 / 10;
        double best = -2;
        int ls = -1, le = -1;
        for (int a = earliest; a <= earliest + RATE * 35 / 100; a += RATE / 100) {
            for (int b = a + (int) (MIN_LOOP_S * RATE); b <= Math.min(last, a + (int) (MAX_LOOP_S * RATE)); b++) {
                double score = match(x, a - xf, b - xf, xf);
                if (score > best) { best = score; ls = a; le = b; }
            }
        }
        if (ls < 0) throw new IllegalStateException("no loop for " + n.midi);
        double pitch = pitchOver(x, ls, le, yinMedian(x, ls, le));

        double[] note = Arrays.copyOfRange(x, start, le);
        int loopStart = ls - start, loopEnd = le - start;
        for (int i = 0; i < xf; i++) {
            double w = (double) i / xf;
            note[loopEnd - xf + i] = (1 - w) * note[loopEnd - xf + i] + w * note[loopStart - xf + i];
        }
        int fade = (int) (FADE_IN_S * RATE);
        for (int i = 0; i < fade; i++) note[i] *= 0.5 - 0.5 * Math.cos(Math.PI * i / fade);
        double peak = 0;
        for (double v : note) peak = Math.max(peak, Math.abs(v));
        double scale = 0.99 / peak;
        for (int i = 0; i < note.length; i++) note[i] *= scale;
        double loopRms = rms(note, loopStart, loopEnd - loopStart);
        double gain = Math.sqrt(0.5) / loopRms;

        writeWav(new File(out, n.midi + ".wav"), note);
        double played = 1200 * Math.log(pitch / (440 * Math.pow(2, (n.midi - 69) / 12.0))) / Math.log(2);
        // How soon it speaks: the first 10 ms within 6 dB of the loop's level (keys need it short; the test holds 80 ms).
        int speaks = 0;
        while (rms(note, speaks, hop) < loopRms / 2) speaks += ms;
        String report = String.format(Locale.ROOT,
            "%d: %.3f Hz (%+.1f c), speaks in %d ms, attack %d ms, loop %d..%d (%d ms), match %.3f (shape %.3f), gain %.2f, SNR %.0f dB, %d KB",
            n.midi, pitch, played, (speaks + hop) / ms, (attackEnd - onset) / ms, loopStart, loopEnd, (loopEnd - loopStart) / ms, best,
            shape(x, ls - xf, le - xf, xf), gain, 20 * Math.log10(level / n.noise), note.length * 2 / 1024);
        return String.format(Locale.ROOT, "%d %.4f %.5f %d %d", n.midi, pitch, gain, loopStart, loopEnd) + "|" + report;
    }

    static double shape(double[] x, int a, int b, int n) {
        double ab = 0, aa = 0, bb = 0;
        for (int i = 0; i < n; i++) { ab += x[a + i] * x[b + i]; aa += x[a + i] * x[a + i]; bb += x[b + i] * x[b + i]; }
        return ab / Math.sqrt(aa * bb);
    }

    /** How alike two stretches are: their correlation, times the ratio of their levels. */
    static double match(double[] x, int a, int b, int n) {
        double ab = 0, aa = 0, bb = 0;
        for (int i = 0; i < n; i++) { ab += x[a + i] * x[b + i]; aa += x[a + i] * x[a + i]; bb += x[b + i] * x[b + i]; }
        return ab / Math.sqrt(aa * bb) * Math.sqrt(Math.min(aa, bb) / Math.max(aa, bb));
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

    static double[] read(File f) throws Exception {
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
