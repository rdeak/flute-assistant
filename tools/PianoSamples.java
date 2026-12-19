// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Builds the app's piano voice (app/src/main/assets/piano): the Grand Piano of MuseScore_General.sf3, the soundfont
 * the app's flute is made from (MIT; FluidR3 by Frank Wen, its mono conversion by Michael Cowgill, adapted by S.
 * Christian Collins), as FluidSynth plays it. The app has no FluidSynth: this tool runs it once, here, and the app's
 * own player (audio/flute/PianoSynth) plays the files. Spec: docs/superpowers/specs/2026-12-08-flute-piano-design.md.
 *
 * Usage (JDK 22+, which reads tools/FluidSynthTools.java beside this file; FluidSynth 2.6.3 on the path: brew install
 * fluid-synth), from the repository root:
 *   java tools/PianoSamples.java <MuseScore_General.sf3> app/src/main/assets/piano
 * The soundfont is the one tools/FluteSamples.java names (its SHA-256 is checked); another FluidSynth version is
 * refused (PIANO_VOICE_ANY_FLUIDSYNTH=1 goes on, says so, and notes.txt names the version that played them).
 *
 * A file is made for every fifth key, KEYS, from b0 up to c8, and plays the two keys either side of it at the rate
 * that lands each on its own pitch: eighteen files hold all 88 keys in under 5 MB. Each is the key struck at VELOCITY
 * and held, with no reverb and no chorus (the piano rings by itself, and its room would double the flute's), the two
 * channels averaged: SECONDS long, as a struck piano string dies away (a low string rings longest), its last FADE_MS
 * faded out. It is rendered at 48 kHz and kept at RATE, 24 kHz, past a low-pass at CUT_HZ: half the bytes, and a phone's
 * speaker plays little above it. One gain for every file, so the piano is as loud from note to note as FluidSynth
 * plays it; it brings the loudest file's peak to PEAK. notes.txt gives, a line a file, its key, the lowest and the
 * highest key it plays, and the gain that makes middle C's first half second as loud as a sine peaking at 1 (the same
 * on every line). LICENSE.txt is the soundfont's MIT notice, which goes with every copy. Nothing is written until every
 * file is built: a build that stops leaves the folder as it was.
 */
public class PianoSamples {
    static final int RENDER_RATE = 48_000, RATE = 24_000;
    static final int PROGRAM = 0, VELOCITY = 80;
    static final int LOWEST = 21, HIGHEST = 108, FIRST_KEY = 23, KEY_STEP = 5, REACH = 2;
    static final int FADE_MS = 300, LEAD_MS = 1;
    static final double CUT_HZ = 11_000, PEAK = 0.9, START_DB = 60;
    static final int TAPS = 127;

    /** How long a file of [midi] lasts: a low string rings for many seconds, a high one for a few. */
    static int seconds(int midi) {
        return midi <= 48 ? 8 : midi <= 73 ? 6 : 3;
    }

    record Built(int midi, int lowest, int highest, double[] x) {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("usage: java tools/PianoSamples.java <MuseScore_General.sf3> <assets folder>");
            System.exit(2);
        }
        Path font = Path.of(args[0]);
        File out = new File(args[1]);
        FluidSynthTools.checkFont(font);
        String fluidSynth = FluidSynthTools.checkFluidSynth("PIANO_VOICE_ANY_FLUIDSYNTH", "");
        Path work = Files.createTempDirectory("piano-voice");

        List<Built> built = new ArrayList<>();
        for (int midi = FIRST_KEY; midi <= HIGHEST; midi += KEY_STEP) {
            double[] rendered = render(font, work, midi, seconds(midi) * 1000);
            built.add(new Built(midi, Math.max(LOWEST, midi - REACH), Math.min(HIGHEST, midi + REACH), shape(halve(rendered))));
        }
        built.sort(Comparator.comparingInt(Built::midi));
        if (built.get(0).lowest() != LOWEST || built.get(built.size() - 1).highest() != HIGHEST) throw new IllegalStateException("the keys do not reach a0 to c8");

        double peak = 0;
        for (Built b : built) for (double v : b.x()) peak = Math.max(peak, Math.abs(v));
        double scale = PEAK / peak;
        Built middle = built.stream().filter(b -> 60 >= b.lowest() && 60 <= b.highest()).findFirst().orElseThrow();
        double middleRms = rms(middle.x(), 0, RATE / 2) * scale;
        double gain = Math.sqrt(0.5) / middleRms;

        out.mkdirs();
        for (Built b : built) {
            double[] x = b.x().clone();
            for (int i = 0; i < x.length; i++) x[i] *= scale;
            FluidSynthTools.writeWav(new File(out, b.midi() + ".wav"), x, RATE);
            System.out.printf(Locale.ROOT, "%d.wav: keys %d to %d, %.1f s%n", b.midi(), b.lowest(), b.highest(), x.length / (double) RATE);
        }
        try (PrintWriter list = new PrintWriter(new File(out, "notes.txt"), "UTF-8")) {
            list.println("# The piano voice, built by tools/PianoSamples.java: the Grand Piano of MuseScore_General.sf3 (MIT, LICENSE.txt)");
            list.println("# as FluidSynth " + fluidSynth + " plays it, struck at velocity " + VELOCITY + ", no reverb, no chorus. One file per line: its");
            list.println("# key, the lowest and the highest key it plays, and the gain (the same on every line) that makes middle C's first");
            list.println("# half second as loud as a sine peaking at 1. <key>.wav: 16-bit mono at " + RATE + " Hz.");
            for (Built b : built) list.printf(Locale.ROOT, "%d %d %d %.5f%n", b.midi(), b.lowest(), b.highest(), gain);
        }
        // The folder is the voice, whole: a file of an earlier build that this one did not write would be shipped too.
        File[] there = out.listFiles((dir, name) -> name.matches("\\d+\\.wav"));
        if (there != null) {
            for (File f : there) {
                int m = Integer.parseInt(f.getName().replaceAll("\\D", ""));
                if (built.stream().noneMatch(b -> b.midi() == m)) {
                    Files.delete(f.toPath());
                    System.out.println("removed " + f.getName() + ": not of this build");
                }
            }
        }
        Files.writeString(new File(out, "LICENSE.txt").toPath(), LICENSE.formatted(fluidSynth));
        System.out.printf(Locale.ROOT, "gain %.5f, the loudest file's peak at %.2f%n", gain, PEAK);
        try (var files = Files.list(work)) {
            for (Path p : files.toList()) Files.delete(p);
        }
        Files.delete(work);
    }

    /** [x] at 48 kHz made 24 kHz: a windowed-sinc low-pass at CUT_HZ, then every second sample. */
    static double[] halve(double[] x) {
        double[] h = new double[TAPS];
        int mid = TAPS / 2;
        double fc = CUT_HZ / RENDER_RATE, sum = 0;
        for (int i = 0; i < TAPS; i++) {
            int n = i - mid;
            double sinc = n == 0 ? 2 * fc : Math.sin(2 * Math.PI * fc * n) / (Math.PI * n);
            double blackman = 0.42 - 0.5 * Math.cos(2 * Math.PI * i / (TAPS - 1)) + 0.08 * Math.cos(4 * Math.PI * i / (TAPS - 1));
            h[i] = sinc * blackman;
            sum += h[i];
        }
        double[] y = new double[x.length / 2];
        for (int j = 0; j < y.length; j++) {
            double acc = 0;
            int at = 2 * j;
            for (int i = 0; i < TAPS; i++) {
                int k = at + i - mid;
                if (k >= 0 && k < x.length) acc += h[i] * x[k];
            }
            y[j] = acc / sum;
        }
        return y;
    }

    /** From LEAD_MS before the strike is START_DB under the file's peak, and its last FADE_MS faded out. */
    static double[] shape(double[] x) {
        double peak = 0;
        for (double v : x) peak = Math.max(peak, Math.abs(v));
        double floor = peak * Math.pow(10, -START_DB / 20);
        int strike = 0;
        while (strike < x.length && Math.abs(x[strike]) < floor) strike++;
        int from = Math.max(0, strike - RATE * LEAD_MS / 1000);
        int length = x.length - from;
        double[] y = new double[length];
        int fade = RATE * FADE_MS / 1000;
        for (int i = 0; i < length; i++) {
            double v = x[from + i];
            int left = length - 1 - i;
            if (left < fade) v *= 0.5 - 0.5 * Math.cos(Math.PI * left / fade);
            y[i] = v;
        }
        return y;
    }

    /** FluidSynth's playing of the piano's [midi], struck at 0 and held for [ms], at 48 kHz, with no reverb: [ms] long. */
    static double[] render(Path font, Path work, int midi, int ms) throws IOException {
        byte[] file = FluidSynthTools.midi(new int[][] {{midi, 0, ms}}, ms, PROGRAM, VELOCITY);
        double[] played = FluidSynthTools.render(font, work, String.valueOf(midi), file, RENDER_RATE, false, List.of());
        return Arrays.copyOf(played, ms * (RENDER_RATE / 1000));
    }

    static double rms(double[] x, int from, int n) {
        double sum = 0;
        for (int i = from; i < from + n && i < x.length; i++) sum += x[i] * x[i];
        return Math.sqrt(sum / n);
    }

    /** Goes into the app beside the files: MIT asks for its notice in every copy, and the soundfont for its acknowledgements in any derivative work. */
    static final String LICENSE = """
        The piano sound in this folder (the .wav files) was made for Flute Assistant by tools/PianoSamples.java
        from the Grand Piano of MuseScore_General.sf3 (version 0.2, 13th May 2020), as played by FluidSynth %s:
        rendered key by key, cut and levelled. MuseScore_General.sf3 is shared under the MIT license. Its
        acknowledgements and its license follow, as the soundfont asks of any work made from it (the piano is of
        FluidR3's recordings; the temple blocks and the cymbals are named because the soundfont names them).

        """ + FluidSynthTools.NOTICE;
}
