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
 * For each note c1 to c4 (MIDI 60 to 96) it finds the note in its run, picks a loop in the steady part about half a
 * second long whose last 50 ms are crossfaded into the 50 ms before its start (so the jump back is seamless and a key
 * can be held for as long as the child likes), and keeps the recording from where the note has become itself up to
 * the loop's end: the note's own release is not kept, the app fades a note out itself.
 *
 * Where a note has become itself (its "body", since 2026-11-28): the first moment from which, for 80 ms, its level
 * stays within 1.5 dB of the loop's and its overtones within 2 dB of the loop's, at the latest 45 ms before the loop.
 * The note is cut there and brought in over a 45 ms rise, as a tongued note comes (measured on a flutist's staccatos:
 * from 12 dB under to its level in some 30 ms). The recording's own start is left out: the flutist began every note
 * softly (the first octave was still 3 dB under its level after 100 ms and its overtones 8 dB weaker over the first
 * 60 ms, a1 took half a second), so every key and every note of a tune began as a quiet, dull "hoo", and the user
 * heard the voice as "not crisp". A first cut rose in 20 ms with nothing under it, and a quick tap was a struck
 * note, a piano's.
 *
 * Under its start a note has the flutist's own breath: the air blown before that very note in the run (90 ms of it,
 * from 150 ms before the tone begins), lifted to 22 dB under the note's level, where the noise of a tongued note
 * stands in its first 30 ms, held there for 30 ms and gone by 90. Nothing in a note is from anywhere but its own
 * recording.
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
    static final double MIN_LOOP_S = 0.45, MAX_LOOP_S = 0.65, CROSSFADE_S = 0.05, PREROLL_S = 0.010;
    static final double ONSET_DB = 12;

    /** A note's body: how far under the loop its level and its overtones may be, and how long it rises when it starts. */
    static final double BODY_LEVEL_DB = 1.5, BODY_OVERTONES_DB = 2.0;
    static final int RISE_MS = 45;

    /**
     * The breath under a note's start: where it is taken from (ms before the tone begins), how far under the note's
     * level it stands, and its shape (in, held, gone), in ms.
     */
    static final int BREATH_FROM_MS = 150, BREATH_IN_MS = 3, BREATH_HELD_MS = 30, BREATH_GONE_MS = 90;
    static final double BREATH_DB = 22;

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

        // Where its tone begins: the first millisecond within ONSET_DB of the note's level, searched from 300 ms before
        // the run's threshold (the faint breath before it, 40 to 35 dB down for up to a quarter of a second, is not
        // the note), and 10 ms before that. The loop and the note's body are looked for from here.
        int ms = RATE / 1000, onset = Math.max(0, n.on - 300 * ms);
        while (rms(x, onset, ms) < level * Math.pow(10, -ONSET_DB / 20)) onset += ms;
        int begins = Math.max(0, onset - (int) (PREROLL_S * RATE));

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

        double[] whole = Arrays.copyOfRange(x, begins, le);
        int loopStart = ls - begins, loopEnd = le - begins;
        for (int i = 0; i < xf; i++) {
            double w = (double) i / xf;
            whole[loopEnd - xf + i] = (1 - w) * whole[loopEnd - xf + i] + w * whole[loopStart - xf + i];
        }

        // The note starts at its body, the middle of its rise on the body's first moment: a key must sound when it is
        // pressed, at its level and in its colour, and a quick tap is a sixteenth.
        int body = bodyStart(whole, loopStart, loopEnd, pitch);
        int rise = RISE_MS * ms, cut = Math.max(0, body * ms - rise / 2);
        double[] note = Arrays.copyOfRange(whole, cut, whole.length);
        loopStart -= cut;
        loopEnd -= cut;
        for (int i = 0; i < rise; i++) note[i] *= 0.5 - 0.5 * Math.cos(Math.PI * i / rise);

        // Its breath, from the run: the air before this very note, under the note's start.
        int air = begins - BREATH_FROM_MS * ms;
        if (air < 0) throw new IllegalStateException("no breath before " + n.midi);
        double lift = rms(note, loopStart, loopEnd - loopStart) * Math.pow(10, -BREATH_DB / 20) / rms(x, air, BREATH_HELD_MS * ms);
        for (int i = 0; i < BREATH_GONE_MS * ms; i++) {
            double t = (double) i / ms;
            double shape = t < BREATH_IN_MS ? t / BREATH_IN_MS
                : t < BREATH_HELD_MS ? 1
                : 0.5 + 0.5 * Math.cos(Math.PI * (t - BREATH_HELD_MS) / (BREATH_GONE_MS - BREATH_HELD_MS));
            note[i] += x[air + i] * lift * shape;
        }
        double peak = 0;
        for (double v : note) peak = Math.max(peak, Math.abs(v));
        double scale = 0.99 / peak;
        for (int i = 0; i < note.length; i++) note[i] *= scale;
        double loopRms = rms(note, loopStart, loopEnd - loopStart);
        double gain = Math.sqrt(0.5) / loopRms;

        writeWav(new File(out, n.midi + ".wav"), note);
        double played = 1200 * Math.log(pitch / (440 * Math.pow(2, (n.midi - 69) / 12.0))) / Math.log(2);
        // How soon it speaks: the first 10 ms within 3 dB of the loop's level (keys need it short; the test holds 50 ms).
        int speaks = 0;
        while (rms(note, speaks, hop) < loopRms * Math.sqrt(0.5)) speaks += ms;
        String report = String.format(Locale.ROOT,
            "%d: %.3f Hz (%+.1f c), body %d ms into the note, speaks in %d ms (its own attack took %d ms), breath lifted %.0f dB, loop %d..%d (%d ms), match %.3f (shape %.3f), gain %.2f, peak %.2f of a sine as loud, SNR %.0f dB, %d KB",
            n.midi, pitch, played, body, (speaks + hop) / ms, (attackEnd - onset) / ms, 20 * Math.log10(lift), loopStart, loopEnd, (loopEnd - loopStart) / ms, best,
            shape(x, ls - xf, le - xf, xf), gain, 0.99 * gain, 20 * Math.log10(level / n.noise), note.length * 2 / 1024);
        return String.format(Locale.ROOT, "%d %.4f %.5f %d %d", n.midi, pitch, gain, loopStart, loopEnd) + "|" + report;
    }

    /**
     * Where [note] has become itself, in ms from its start: the first moment, looked for every 5 ms, from which for
     * 80 ms every 10 ms of it is within BODY_LEVEL_DB of the loop's level and every 40 ms of it has its overtones
     * within BODY_OVERTONES_DB of the loop's; 45 ms before the loop when there is no such moment (a note that swells
     * all the way to its loop, a1).
     */
    static int bodyStart(double[] note, int loopStart, int loopEnd, double pitch) {
        int ms = RATE / 1000, last = loopStart / ms - 45;
        double held = rms(note, loopStart, loopEnd - loopStart);
        double heldOvertones = overtones(note, loopStart, loopEnd - loopStart, pitch);
        boolean[] loud = new boolean[last + 80];
        for (int t = 0; t < loud.length; t++) loud[t] = rms(note, t * ms, 10 * ms) >= held * Math.pow(10, -BODY_LEVEL_DB / 20);
        boolean[] bright = new boolean[last / 5 + 9];
        for (int j = 0; j < bright.length; j++) bright[j] = overtones(note, 5 * j * ms, 40 * ms, pitch) >= heldOvertones - BODY_OVERTONES_DB;
        for (int t = 0; t < last; t += 5) {
            boolean there = true;
            for (int u = t; u < t + 80 && there; u++) there = loud[u];
            for (int j = t / 5; j < t / 5 + 9 && there; j++) there = bright[j];
            if (there) return t;
        }
        return last;
    }

    /**
     * The overtones' power against the fundamental's over [n] samples from [from], in dB: the second to the eighth
     * partial of [hz] against the first, each partial the power of the Hann-windowed stretch's spectrum, read every
     * quarter of a bin, within 3 % of the partial (within 2.5 bins where that is more: a short stretch).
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
