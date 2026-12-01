// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Builds the app's flute voice (app/src/main/assets/flute): the Flute of MuseScore_General.sf3 (MIT; FluidR3 by Frank
 * Wen, its mono conversion by Michael Cowgill, adapted by S. Christian Collins) as FluidSynth plays it, with
 * FluidSynth's own reverb. The child chose this sound by ear on 2026-11-30, against 2.0.2's tone and after two recorded
 * flutes (the University of Iowa's and Ixox Flute, whose tools git keeps); what it measures and why is in
 * docs/superpowers/specs/2026-11-30-flute-soundfont-voice-design.md. The app has no FluidSynth: this tool runs it
 * once, here, and the app's own player plays the files.
 *
 * Usage (JDK 17+, FluidSynth 2.6.3 on the path: brew install fluid-synth), from the repository root:
 *   java tools/FluteSamples.java <MuseScore_General.sf3> app/src/main/assets/flute app/src/test/resources/flute-golden
 * The soundfont (40 MB, not in the repository) is version 0.2 of 13 May 2020 from
 * https://ftp.osuosl.org/pub/musescore/soundfont/MuseScore_General/MuseScore_General.sf3; its SHA-256 is checked.
 * Every FluidSynth setting that shapes the sound is passed, at the values the child's listening files had, and
 * FluidSynth stops on a setting it does not know; another FluidSynth version is refused (FLUTE_VOICE_ANY_FLUIDSYNTH=1
 * goes on, says so, and the files it writes name the version that played them). The chorus is off: the flute sends it
 * nothing. The soundfont's recordings are Ogg Vorbis, which FluidSynth decodes with Homebrew's libsndfile, libvorbis
 * and libogg: notes.txt's head names their versions, so that a rebuild whose files differ can be traced to them.
 *
 * The soundfont's flute is nine recordings, each serving a range of notes. A file is made for thirteen notes, FILES,
 * so that every note of the flute is at most a semitone from a file made from the recording FluidSynth plays it from;
 * notes.txt names the notes each file plays, and the app never takes the nearest file in their place. Each note is
 * rendered twice, with the reverb and without, held three seconds and let go:
 * - the start, from LEAD_MS before the tone is ONSET_DB under its level; a note that is not within 3 dB of its level
 *   SPEAKS_MS later starts that long before it is, so a quick tap sounds;
 * - the held loop: of the loops that start once the room has filled, 0.4 to 1.5 s long, whose own pitch is the
 *   note's, the earliest whose two ends match as well as any, its last 50 ms crossfaded into the 50 ms before its start;
 * - the room's tail: the render with the reverb less the one without, from the moment the note was let go until it
 *   is TAIL_FLOOR_DB under the note. It holds none of the note itself: the app ends the note down the soundfont's own
 *   release, whose rate is measured on the render without the reverb, and adds the room.
 * The pitch FluidSynth played is measured (the mean of what the tuner's windows hear: the soundfont's flute wavers)
 * and written down: the app plays a file at the rate that lands it on the pitch asked for. One thing about the pitch
 * is changed here, the slow drift within a note (steadied): a note is the same note tapped or held, and the tuner's
 * own note does not sag. The waver stays. Each file is as loud as the next: the gain brings its loop to the loudness
 * of a sine peaking at 1, and a note whose own wave stands taller than CEILING is held under the others by that much.
 *
 * The waver is the flute's own and stays in the voice: the child chose it so. Where a note is listened to for its
 * pitch (the tuner's note, the notes game's) it will not do: for each file a second, steady note is made (steady: the
 * file's start, then every overtone at its exact pitch, its level coming and going as in the flute's note but
 * gently, the whole note by 1 dB, with the breath levelled).
 *
 * Writes <midi>.wav (16-bit 48 kHz mono: the start and the loop, then the room's tail), <midi>-steady.wav (the
 * steady note: its start and its loop; it rings the same room), notes.txt (a line a file: midi, the lowest and the
 * highest note it plays, the pitch in Hz, the gain, the loop's start and end in samples, the tail's gain, the release
 * in dB a second, the steady note's loop, and how loud each of its notes' rooms is against its own: a room answers
 * each note differently, and a neighbour's room is the file's, a semitone off) and LICENSE.txt, the soundfont's MIT
 * notice, which the licence asks to go with every copy. Nothing is written until every note is built and has passed
 * the tool's own checks: a build that stops leaves the folders as they were. Into the golden folder it writes what FluidSynth itself played, as figures, for every note
 * (notes.txt) and for a phrase (phrase.txt): the app's player is held to them (FluidSynthGoldenTest).
 */
public class FluteSamples {
    static final int RATE = 48_000;
    static final int LOWEST = 60, HIGHEST = 96;
    static final String FONT_SHA256 = "5b85b6c2c61d10b2b91cddd41efcce7b25cd31c8271d511c73afafbef20b6fa3";
    static final String FLUIDSYNTH = "2.6.3";
    static final int PROGRAM = 73, VELOCITY = 100;

    /** A file's note and the notes it plays: the soundfont's own ranges, 60-62, 63-65, 66-68, 69-71, 72-75, 76-78, 79-81, 82-84, 85 on. */
    static final int[][] FILES = {
        {61, 60, 62}, {64, 63, 65}, {67, 66, 68}, {70, 69, 71}, {72, 72, 73}, {74, 74, 75}, {77, 76, 78},
        {80, 79, 81}, {83, 82, 84}, {86, 85, 87}, {89, 88, 90}, {92, 91, 93}, {95, 94, 96},
    };

    /** A file's render: the note goes down at ON_MS, is let go HOLD_MS later, and the room rings for AFTER_MS. */
    static final int ON_MS = 500, HOLD_MS = 3000, AFTER_MS = 3000;

    /** The golden renders: a note held a second; and the stretches after it is let go whose levels are written down, in ms. */
    static final int GOLDEN_HOLD_MS = 1000, GOLDEN_AFTER_MS = 2000;
    static final int[][] GOLDEN_ENDS = {{0, 100}, {100, 300}, {300, 600}, {600, 1000}};

    /** A quarter note at 120 a minute as Play sounds it: 500 ms less its gap. */
    static final int GOLDEN_QUARTER_MS = 420;

    static final double MIN_LOOP_S = 0.4, MAX_LOOP_S = 1.5, CROSSFADE_S = 0.05;

    /** A loop starts once the room has filled (0.3 s after the note begins it is within 3 dB): from this long after the onset, to that. */
    static final int LOOP_FROM_MS = 500, LOOP_UNTIL_MS = 1400;

    /** How well a loop's two ends must match (1 is the same wave at the same level), and how near the best match a loop is as good. */
    static final double MIN_MATCH = 0.8, LOOP_NEAR_BEST = 0.003;

    /** How far a loop's own mean pitch may be from the note's, in cents. */
    static final double LOOP_PITCH_CENTS = 0.7;

    static final double ONSET_DB = 12;
    static final int LEAD_MS = 15, FADE_IN_MS = 5;

    /** A key must sound at once: a note that swells for longer starts this long before it is 3 dB under its level, over a longer fade. */
    static final int SPEAKS_MS = 60, LATE_FADE_IN_MS = 30;

    /** The tallest a note may stand over a sine as loud: the app's limiter leaves 1.875 times untouched at its level. */
    static final double CEILING = 1.85;

    /** The room's tail is kept until it is this far under the held note. */
    static final double TAIL_FLOOR_DB = 50;

    /** A note's room is never made louder or quieter against its file's than this, in dB. */
    static final double ROOM_MOST_DB = 9;

    record Loop(int start, int end, double match) {}

    /** A note's two renders with the slow drift of its pitch taken out, and where its key goes down and is let go in them. */
    record Steadied(double[] wet, double[] dry, int on, int off, double most) {}

    /** A file as built: its line of the list, what there is to say of it, and the samples of `<midi>.wav` and `<midi>-steady.wav`. */
    record Built(int midi, int lowest, int highest, String line, String report, double[] file, double[] steady) {}

    /** A file's note made steady ([steady]): its samples at the file's own scale, its start and then its loop. */
    record Steady(double[] pcm, int loopStart, int loopEnd, double peak, String report) {}

    /** The steady note keeps the file's own start until this long after its tone begins, and crosses into its steady part over the next so long. */
    static final int STEADY_FROM_MS = 160, STEADY_IN_MS = 60;

    /** The start's pitch is brought to the note's from this long after its tone begins; by STEADY_FROM_MS it is there. */
    static final int STEADY_PITCH_FROM_MS = 80;

    /**
     * How far the steady note's level moves while it is held, in dB: each overtone comes and goes as in the flute's
     * own note, by as much of that as moves the whole note by this (c1 keeps 0.28 of it, e1 0.10). With every overtone
     * held at its average the note stood quite still, and a low one was "a boat siren" on the phone (the user,
     * 2026-12-01, who then picked this by ear on the phone's speaker): held all at once at their averages its
     * overtones are as rich as a horn's, where the flute's come and go.
     */
    static final double STEADY_MOVES_DB = 1.0;

    /** How near that the level's movement must come out, measured on what was made, in dB. */
    static final double STEADY_MOVES_WITHIN_DB = 0.3;

    /** The end of the breath's loop is crossfaded into what stands before its start over this long. */
    static final int STEADY_BREATH_FADE_MS = 20;

    /** Overtones are built anew up to here; what a note has above it stays in its breath. */
    static final double STEADY_TOP_HZ = 16_000;


    /** How far from the note's the steady note's pitch may be anywhere from its crossing on, measured over 30 ms, in cents. */
    static final double STEADY_PITCH_CENTS = 1.5;

    /** The largest step through the crossing into the steady part, against the largest the note makes anywhere else. */
    static final double STEADY_CROSSING_STEP = 1.5;

    /** How loud a note's room is against the note is measured after notes held this long, and averaged: one render's room flickers. */
    static final int[] ROOM_HOLDS_MS = {2000, 3000};

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.err.println("usage: java tools/FluteSamples.java <MuseScore_General.sf3> <assets folder> <golden folder>");
            System.exit(2);
        }
        Path font = Path.of(args[0]);
        File out = new File(args[1]), golden = new File(args[2]);
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(font)));
        if (!sha.equals(FONT_SHA256)) throw new IllegalStateException(font + " is not the soundfont this voice is made from: SHA-256 " + sha);
        String fluidSynth = checkFluidSynth();
        String decoders = decoders();
        Path work = Files.createTempDirectory("flute-voice");

        // Everything is built and checked before anything is written: a file, its steady note, its line of the list
        // and the golden figures are of one run, and a build that stops on a note leaves the folders as they were.
        // The notes are independent, and FluidSynth and the loop search are the slow parts: side by side.
        List<Built> built = Arrays.stream(FILES).parallel().map(f -> {
            try {
                return build(font, work, f[0], f[1], f[2]);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).sorted(Comparator.comparingInt(Built::midi)).toList();
        // A room answers each note differently (FluidSynth's rings 8 dB louder after e2 than after f2, whose file e2
        // plays from): how loud each note's own room is against the room of its file's note.
        double[] roomDb = IntStream.rangeClosed(LOWEST, HIGHEST).parallel().mapToDouble(midi -> {
            try {
                return roomDb(font, work, midi);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).toArray();
        List<String> figures = IntStream.rangeClosed(LOWEST, HIGHEST).parallel().mapToObj(midi -> {
            try {
                return goldenLine(font, work, midi);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).toList();
        String phrase = phraseLine(font, work);

        out.mkdirs();
        golden.mkdirs();
        for (Built b : built) {
            writeWav(new File(out, b.midi() + ".wav"), b.file());
            writeWav(new File(out, b.midi() + "-steady.wav"), b.steady());
        }
        try (PrintWriter list = new PrintWriter(new File(out, "notes.txt"), "UTF-8")) {
            list.println("# The flute voice, built by tools/FluteSamples.java: the Flute of MuseScore_General.sf3 (MIT, LICENSE.txt) as");
            list.println("# FluidSynth " + fluidSynth + " plays it, with its reverb. One file per line: midi, the lowest and the highest note it");
            list.println("# plays, the pitch in Hz, the gain to the loudness of a sine peaking at 1, the loop's start and end in samples");
            list.println("# of <midi>.wav (48 kHz; the room's tail follows the loop), the tail's gain, the release in dB a second, the loop's");
            list.println("# start and end in <midi>-steady.wav (the note made steady, for the tuner: the file's start, then every overtone");
            list.println("# at its exact pitch, its level coming and going as in the flute's note but gently, the whole by 1 dB; it ends");
            list.println("# with its loop), and for each note it plays, the lowest first, how loud that note's room is against the file's own.");
            list.println("# The soundfont's recordings were decoded by " + decoders + ".");
            for (Built b : built) {
                StringBuilder rooms = new StringBuilder();
                for (int midi = b.lowest(); midi <= b.highest(); midi++) {
                    double db = Math.max(-ROOM_MOST_DB, Math.min(ROOM_MOST_DB, roomDb[midi - LOWEST] - roomDb[b.midi() - LOWEST]));
                    rooms.append(String.format(Locale.ROOT, " %.3f", Math.pow(10, db / 20)));
                }
                list.println(b.line() + rooms);
                System.out.println(b.report() + ", rooms" + rooms);
            }
        }
        // The folder is the voice, whole: a file of an earlier build that this one did not write would be shipped too.
        File[] there = out.listFiles((dir, name) -> name.matches("\\d+(-steady)?\\.wav"));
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

        try (PrintWriter list = new PrintWriter(new File(golden, "notes.txt"), "UTF-8")) {
            list.println("# What FluidSynth " + fluidSynth + " itself played for each note of the flute, held a second and let go (written by");
            list.println("# tools/FluteSamples.java; FluidSynthGoldenTest holds the app's player to it). midi; its rise, the ms from 12 dB");
            list.println("# under its held level to within 3 dB of it; how far its level moves while held, in dB; its second to sixth partial against its");
            list.println("# first, in dB; its level over the first 100 ms after it was let go, then 100 to 300, 300 to 600 and 600 to 1000 ms,");
            list.println("# in dB against its held level; and the last three of those after the note held 420 ms, a quarter as Play plays it.");
            figures.forEach(list::println);
        }
        Files.writeString(new File(golden, "phrase.txt").toPath(),
            "# G4, C5 and D5, a note every 500 ms, each let go after 420 ms: the level of every 100 ms over 2.5 s, in dB against the loudest.\n"
                + phrase + "\n");
        try (var files = Files.list(work)) {
            for (Path p : files.toList()) Files.delete(p);
        }
        Files.delete(work);
    }

    /** One note of the soundfont made into a file of the voice and its steady note; it writes neither. */
    static Built build(Path font, Path work, int midi, int lowest, int highest) throws IOException {
        int[][] held = {{midi, ON_MS, ON_MS + HOLD_MS}};
        double[] x = render(font, work, "wet" + midi, held, ON_MS + HOLD_MS + AFTER_MS, true);
        double[] dry = render(font, work, "dry" + midi, held, ON_MS + HOLD_MS + AFTER_MS, false);
        int ms = RATE / 1000, hop = RATE / 100, xf = (int) (CROSSFADE_S * RATE);
        double exact = 440 * Math.pow(2, (midi - 69) / 12.0);
        Steadied steadied = steadied(x, dry, ON_MS * ms, (ON_MS + HOLD_MS) * ms, exact);
        x = steadied.wet();
        dry = steadied.dry();
        int on = steadied.on(), off = steadied.off();
        double level = median(x, on + 400 * ms, off - 100 * ms, hop);

        // Where its tone begins: the first millisecond within ONSET_DB of the note's level. The note is kept from
        // LEAD_MS before that, never from before the key went down.
        int onset = on;
        while (rms(x, onset, ms) < level * Math.pow(10, -ONSET_DB / 20)) onset += ms;
        int begins = Math.max(on, onset - LEAD_MS * ms);

        // The loop: for each start, every 20 ms once the room has filled, the length whose last 50 ms match the 50 ms
        // before the start best, in shape and in level (every third length, then every length round the best: the
        // soundfont's own loop and its slow tremolo repeat with periods of their own, and only some lengths line up
        // with both). Of them all, the earliest whose match is within LOOP_NEAR_BEST of the best: a file is no longer
        // than it has to be.
        int last = off - 50 * ms;
        List<Loop> loops = new ArrayList<>();
        for (int a = onset + LOOP_FROM_MS * ms; a <= onset + LOOP_UNTIL_MS * ms; a += 20 * ms) {
            int from = a + (int) (MIN_LOOP_S * RATE), to = Math.min(last, a + (int) (MAX_LOOP_S * RATE));
            double best = -2;
            int end = -1;
            for (int b = from; b <= to; b += 3) {
                double score = match(x, a - xf, b - xf, xf);
                if (score > best) { best = score; end = b; }
            }
            for (int b = Math.max(from, end - 3); b <= Math.min(to, end + 3); b++) {
                double score = match(x, a - xf, b - xf, xf);
                if (score > best) { best = score; end = b; }
            }
            loops.add(new Loop(a, end, best));
        }
        // The soundfont's flute wavers by 10 to 20 cents, so a note's pitch is the mean of what the tuner's windows
        // (85 ms) hear, and it must be the same whether the key is held for a second or a minute: a loop is taken
        // where its own mean is within LOOP_PITCH_CENTS of the mean from where the note has settled to the loop's
        // end (none is: the one nearest it).
        int settled = onset + 400 * ms, grid = 10 * ms, tunerWindow = TUNER_WINDOW;
        double[] cents = new double[(last - tunerWindow - settled) / grid + 1];
        for (int i = 0; i < cents.length; i++) {
            cents[i] = 1200 * Math.log(tunerHears(x, settled + i * grid, exact) / exact) / Math.log(2);
        }
        List<Loop> matching = loops.stream().filter(l -> l.match() >= MIN_MATCH).toList();
        if (matching.isEmpty()) throw new IllegalStateException(midi + ": no loop whose ends match");
        java.util.function.ToDoubleFunction<Loop> offPitch = l -> Math.abs(
            mean(cents, (l.start() - settled) / grid, (l.end() - tunerWindow - settled) / grid) - mean(cents, 0, (l.end() - tunerWindow - settled) / grid));
        List<Loop> inTune = matching.stream().filter(l -> offPitch.applyAsDouble(l) <= LOOP_PITCH_CENTS).toList();
        if (inTune.isEmpty()) inTune = List.of(matching.stream().min(Comparator.comparingDouble(offPitch)).orElseThrow());
        double bestMatch = inTune.stream().mapToDouble(Loop::match).max().orElseThrow();
        Loop loop = inTune.stream().filter(l -> l.match() >= bestMatch - LOOP_NEAR_BEST).findFirst().orElseThrow();
        int ls = loop.start(), le = loop.end();
        double pitch = exact * Math.pow(2, mean(cents, 0, (le - tunerWindow - settled) / grid) / 1200);
        double loopOff = mean(cents, (ls - settled) / grid, (le - tunerWindow - settled) / grid) - mean(cents, 0, (le - tunerWindow - settled) / grid);
        double wander = wander(x, settled, le, pitch), swing = swing(x, ls, le);

        // A note that swells for long (the two lowest recordings, and the top one where it is played low) starts later
        // in its swell, so the key speaks.
        int within = onset;
        while (rms(x, within, hop) < rms(x, ls, le - ls) * Math.sqrt(0.5)) within += ms;
        int speaksAsPlayed = (within - on) / ms + 10;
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

        // An accent before the loop taller than the app has room for is brought down to the ceiling, smoothly: the
        // gain that keeps every 10 ms under it, held 10 ms either side and then averaged over 20 ms.
        double ceiling = CEILING * Math.sqrt(2) * loud, tallest = 0, tamed = 1;
        for (double v : note) tallest = Math.max(tallest, Math.abs(v));
        if (tallest > ceiling) {
            int near = 5 * ms, hold = 10 * ms, n = loopStart - xf;
            double[] need = new double[n], heldGain = new double[n];
            for (int i = 0; i < n; i++) {
                double peak = 0;
                for (int j = Math.max(0, i - near); j <= Math.min(note.length - 1, i + near); j++) peak = Math.max(peak, Math.abs(note[j]));
                need[i] = Math.min(1, ceiling / peak);
            }
            for (int i = 0; i < n; i++) {
                double least = 1;
                for (int j = Math.max(0, i - 2 * hold); j <= Math.min(n - 1, i + 2 * hold); j++) least = Math.min(least, need[j]);
                heldGain[i] = least;
            }
            for (int i = 0; i < n; i++) {
                double sum = 0;
                int count = 0;
                for (int j = Math.max(0, i - hold); j <= Math.min(n - 1, i + hold); j++) { sum += heldGain[j]; count++; }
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

        // The room alone, after the note was let go: the render with the reverb less the one without, until it is
        // TAIL_FLOOR_DB under the held note, its last 50 ms faded to nothing. Written at its own full scale.
        // (To the last 30 ms that are over the floor, not the first that are under it: a room's level flickers as it dies.)
        int window = 30 * ms, tailLength = 200 * ms;
        double floor = rms(x, ls, le - ls) * Math.pow(10, -TAIL_FLOOR_DB / 20);
        for (int at = tailLength; off + at + window < x.length; at += 10 * ms) {
            if (rmsOfDifference(x, dry, off + at, window) > floor) tailLength = at + window + xf;
        }
        tailLength = Math.min(tailLength, x.length - off);
        double[] tail = new double[tailLength];
        double tailPeak = 0;
        for (int i = 0; i < tailLength; i++) {
            tail[i] = x[off + i] - dry[off + i];
            if (i >= tailLength - xf) tail[i] *= (double) (tailLength - i) / xf;
            tailPeak = Math.max(tailPeak, Math.abs(tail[i]));
        }
        double tailScale = 0.99 / tailPeak;
        for (int i = 0; i < tailLength; i++) tail[i] *= tailScale;
        double tailGain = Math.sqrt(0.5) / (loud * tailScale);

        // The soundfont's own release, on the render without the reverb: its slope between 10 and 50 dB under the note.
        double dryLevel = rms(dry, off - 500 * ms, 500 * ms);
        double release = 40 / (secondsUntilUnder(dry, off, dryLevel, 50) - secondsUntilUnder(dry, off, dryLevel, 10));

        double[] file = Arrays.copyOf(note, note.length + tailLength);
        System.arraycopy(tail, 0, file, note.length, tailLength);
        Steady steady = steady(note, loopStart, loopEnd, pitch);
        // The steady note is played at the file's gain: its own wave, whose overtones stand as they stood at one
        // moment of the start, must stand no taller than the ceiling the file's own note is kept under (or than the
        // file's start, which it begins with), so that it too stays clear of the app's limiter at any pitch it plays.
        double fileStands = 0;
        for (double v : note) fileStands = Math.max(fileStands, Math.abs(v) * gain);
        if (steady.peak() * gain > Math.max(CEILING, fileStands)) {
            throw new IllegalStateException(String.format(Locale.ROOT, "%d: the steady note stands %.3f over a sine as loud as the files, over the ceiling", midi, steady.peak() * gain));
        }

        int speaks = 0;
        while (rms(note, speaks, hop) < loopRms * scale * Math.sqrt(0.5)) speaks += ms;
        String report = String.format(Locale.ROOT,
            "%d (plays %d..%d): %.3f Hz (%+.1f c; drift of up to %.1f c taken out), speaks in %d ms%s, loop %d..%d (%d ms, from %d ms into the note), match %.3f, its pitch %+.1f c of the note's, strays %.1f c, "
                + "level moves %.1f dB, gain %.2f%s%s, room %d ms at %.1f dB under the note, release %.0f dB/s, %d KB; %s",
            midi, lowest, highest, pitch, 1200 * Math.log(pitch / exact) / Math.log(2), steadied.most(), (speaks + hop) / ms,
            late ? String.format(Locale.ROOT, " (FluidSynth's: %d ms; starts in its swell)", speaksAsPlayed) : "",
            loopStart, loopEnd, (loopEnd - loopStart) / ms, loopStart / ms, loop.match(), loopOff, wander, swing, gain,
            loud > loopRms ? String.format(Locale.ROOT, " (held %.1f dB under the others)", 20 * Math.log10(loud / loopRms)) : "",
            tamed < 1 ? String.format(Locale.ROOT, " (accent brought down %.1f dB)", -20 * Math.log10(tamed)) : "",
            tailLength / ms, 20 * Math.log10(rms(x, ls, le - ls) / rmsOfDifference(x, dry, off, 100 * ms)), release, file.length * 2 / 1024, steady.report());
        return new Built(midi, lowest, highest, String.format(Locale.ROOT, "%d %d %d %.4f %.5f %d %d %.5f %.1f %d %d",
            midi, lowest, highest, pitch, gain, loopStart, loopEnd, tailGain, release, steady.loopStart(), steady.loopEnd()), report, file, steady.pcm());
    }

    /**
     * A file's note made steady, for where a note is listened to for its pitch (the tuner's note, the notes game's).
     * The soundfont's flutist plays with vibrato and the soundfont repeats a quarter second of it, so a held note's
     * loudness moves by 3 to 11 dB and its pitch by some 20 cents four times a second, and each overtone by more, in
     * its own time: levelling the whole note's loudness and pitch leaves the overtones moving by 7 to 13 dB (measured,
     * 2026-12-01), which is still heard as a note that will not stand still. So the held part is built anew. The
     * steady note is the file's own start (sample for sample for just under STEADY_PITCH_FROM_MS after its tone
     * begins), its pitch brought to the note's from there on, and from STEADY_FROM_MS every overtone at exactly its
     * own pitch, from the phase it has in the start at that moment (so the two cross over with no dip), with the
     * flute's breath, which is what is left of the loop once its overtones are taken out, at one level. An overtone's
     * level is its mean over the loop and, on that, a part of its own coming and going round the loop: the part that
     * moves the whole note by STEADY_MOVES_DB. The pitch does not move at all. The loop is as long as the file's (a
     * whole number of periods, so it goes round with no seam). As loud as the file's loop: one gain serves both.
     *
     * By ear, twice (2026-12-01): first, on the Mac, every overtone at its mean and nothing moving, against 2.0.2's
     * tone; on the phone that was "a boat siren", and of two more on the phone's own speaker (softer in colour and
     * still; the flute's colour, alive) the user picked the second, which this is.
     *
     * [note] is the file's note as it is written, its start and its loop; [pitch] what it sounds at.
     */
    static Steady steady(double[] note, int loopStart, int loopEnd, double pitch) {
        int ms = RATE / 1000, loop = loopEnd - loopStart;
        // The note as it sounds while it is held: its start, then round its loop.
        double[] held = new double[loopEnd + loop + RATE / 2];
        for (int i = 0; i < held.length; i++) held[i] = note[i < loopEnd ? i : loopStart + (i - loopEnd) % loop];
        double tallest = 0;
        for (int i = 0; i < loopEnd; i++) tallest = Math.max(tallest, Math.abs(note[i]));
        int onset = 0;
        while (Math.abs(note[onset]) <= 0.02 * tallest) onset++;
        int from = onset + STEADY_FROM_MS * ms, in = STEADY_IN_MS * ms;
        double[] flat = flattened(held, pitch, onset);
        // What the flattening left, where the steady note is made from: through the crossing, and over the turn of
        // the loop its overtones are measured on.
        double offPitch = 0;
        for (int at = from; at <= from + in; at += 5 * ms) offPitch = Math.max(offPitch, Math.abs(1200 * Math.log(pitchRound(flat, at, pitch) / pitch) / Math.log(2)));
        for (int at = loopStart + 50 * ms; at < loopStart + 50 * ms + loop; at += 5 * ms) {
            offPitch = Math.max(offPitch, Math.abs(1200 * Math.log(pitchRound(flat, at, pitch) / pitch) / Math.log(2)));
        }
        if (offPitch > STEADY_PITCH_CENTS) throw new IllegalStateException(String.format(Locale.ROOT, "%.1f Hz: %.2f c off the pitch after flattening", pitch, offPitch));

        // The loop's length: the file's own loop, which is one round of the overtones' coming and going, to within a
        // hundredth, where it comes nearest a whole number of periods; and the pitch that makes that exact (a few
        // thousandths of a cent from the note's).
        int length = 0;
        double nearest = 1;
        for (int n = loop - loop / 100; n <= loop + loop / 100; n++) {
            double off = Math.abs(n * pitch / RATE - Math.rint(n * pitch / RATE));
            if (off < nearest) { nearest = off; length = n; }
        }
        long periods = Math.round(length * pitch / RATE);
        double turning = 2 * Math.PI * periods / length;

        // Its overtones, each one's level and phase as they go: the note times a turning of the overtone's own
        // pitch, averaged under a Hann window of four periods, which lets none of its neighbours through. Over one
        // turn of the loop as it sounds, a little more either side for the breath's level, and at least as much as
        // the steady part takes of the breath.
        int count = (int) (STEADY_TOP_HZ / pitch), width = (int) Math.round(4 * RATE / pitch), every = Math.max(1, width / 80);
        double omega = 2 * Math.PI * pitch / RATE, sum = 0;
        double[] window = new double[width];
        for (int i = 0; i < width; i++) sum += window[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * (i + 1) / (width + 1));
        for (int i = 0; i < width; i++) window[i] /= sum;
        int margin = 25 * ms, turn = loopStart + 50 * ms, first = turn - margin, breathFrom = margin + 30 * ms, smooth = 40 * ms;
        int span = Math.max(loop + 2 * margin, breathFrom + in + length + smooth), steps = span / every + 2;
        double[] level = new double[count], phase = new double[count], breath = Arrays.copyOfRange(flat, first, first + span);
        double[] re = new double[steps], im = new double[steps], one = new double[2];
        // Each overtone's level as it goes round the loop, read over the steady loop's own length, and made to end
        // exactly where it began.
        double[][] going = new double[count][length];
        for (int k = 1; k <= count; k++) {
            double power = 0;
            int counted = 0;
            for (int g = 0; g < steps; g++) {
                overtone(flat, window, k * omega, first + g * every, one);
                re[g] = one[0];
                im[g] = one[1];
                if (g * every >= margin && g * every < margin + loop) {
                    power += re[g] * re[g] + im[g] * im[g];
                    counted++;
                }
            }
            level[k - 1] = Math.sqrt(power / counted);
            double[] goes = going[k - 1];
            for (int j = 0; j <= length; j++) {
                double at = (margin + (double) j * loop / length) / every;
                int g = (int) at;
                double here = Math.hypot(re[g] + (re[g + 1] - re[g]) * (at - g), im[g] + (im[g + 1] - im[g]) * (at - g));
                if (j < length) goes[j] = here;
                else for (int i = 0; i < length; i++) goes[i] -= (here - goes[0]) * i / length;
            }
            // What is left when the overtone, as it goes, is taken out: the breath.
            for (int i = 0; i < span; i++) {
                int g = i / every;
                double w = (i - g * every) / (double) every, r = re[g] + (re[g + 1] - re[g]) * w, m = im[g] + (im[g + 1] - im[g]) * w;
                double angle = k * omega * (first + i);
                breath[i] -= 2 * (r * Math.cos(angle) - m * Math.sin(angle));
            }
            overtone(flat, window, k * omega, from, one);
            phase[k - 1] = Math.atan2(one[1], one[0]) + k * omega * from;
        }

        // The breath at one level: divided by its own level over 40 ms (a Hann's weights), times its level over the turn.
        double breathPower = 0;
        for (int i = margin; i < margin + loop; i++) breathPower += breath[i] * breath[i] / loop;
        double[] weights = new double[smooth], air = new double[in + length];
        sum = 0;
        for (int i = 0; i < smooth; i++) sum += weights[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * (i + 1) / (smooth + 1));
        for (int i = 0; i < air.length; i++) {
            double power = 0;
            for (int j = 0; j < smooth; j++) power += weights[j] / sum * breath[breathFrom + i - smooth / 2 + j] * breath[breathFrom + i - smooth / 2 + j];
            air[i] = breath[breathFrom + i] * Math.sqrt(breathPower / Math.max(power, 1e-18));
        }

        // How much of each overtone's coming and going is kept: as much as moves the whole note by STEADY_MOVES_DB.
        // The note's power every 5 ms round the loop is the sum of its overtones' and its breath's; over 30 ms, as a
        // level is heard.
        int grid = 5 * ms, points = length / grid;
        double[] powers = new double[points];
        double keeps = 0, most = 1;
        for (int pass = 0; pass < 24; pass++) {
            double part = (keeps + most) / 2, loud = 0, quiet = Double.MAX_VALUE;
            for (int j = 0; j < points; j++) {
                powers[j] = breathPower;
                for (int k = 0; k < count; k++) {
                    double here = (1 - part) * level[k] + part * going[k][j * grid];
                    powers[j] += 2 * here * here;
                }
            }
            for (int j = 0; j < points; j++) {
                double over = 0;
                for (int d = -3; d <= 3; d++) over += (0.5 + 0.5 * Math.cos(Math.PI * d / 4)) / 4 * powers[Math.floorMod(j + d, points)];
                loud = Math.max(loud, over);
                quiet = Math.min(quiet, over);
            }
            if (10 * Math.log10(loud / quiet) > STEADY_MOVES_DB) most = part;
            else keeps = part;
        }

        // The start as the file has it; then the crossing into the steady part; then the steady loop.
        double[] pcm = new double[from + in + length];
        System.arraycopy(flat, 0, pcm, 0, from);
        int fade = STEADY_BREATH_FADE_MS * ms;
        for (int i = 0; i < in + length; i++) {
            double v = 0;
            int round = Math.floorMod(i - in, length);
            for (int k = 1; k <= count; k++) {
                v += 2 * ((1 - keeps) * level[k - 1] + keeps * going[k - 1][round]) * Math.cos(k * turning * i + phase[k - 1]);
            }
            int left = in + length - i;
            if (left <= fade) {
                // The breath's last moments become those before the loop's start, so it too goes round with no seam.
                double angle = Math.PI / 2 * (fade - left) / fade;
                v += air[i] * Math.cos(angle) + air[in - left] * Math.sin(angle);
            } else {
                v += air[i];
            }
            pcm[from + i] = i < in ? flat[from + i] * (1 - (double) i / in) + v * i / in : v;
        }
        double peak = 0;
        for (double v : pcm) peak = Math.max(peak, Math.abs(v));
        if (peak > 1) throw new IllegalStateException(String.format(Locale.ROOT, "%.1f Hz: the steady note stands %.3f tall, over the file's scale", pitch, peak));

        // What was made, measured as it sounds held, twice round its loop: its level (over 30 ms, a Hann's weights,
        // every 5 ms) must move by what was asked; how far the overtone that moves most does (of those within 20 dB of
        // the strongest) is told.
        int loopFrom = from + in;
        double[] sounding = new double[loopFrom + 2 * length + RATE / 10];
        for (int i = 0; i < sounding.length; i++) sounding[i] = pcm[i < pcm.length ? i : loopFrom + (i - pcm.length) % length];
        int heard = 30 * ms;
        double loudest = 0, quietest = Double.MAX_VALUE, overtonesMove = 0, strongest = 0;
        for (int s = loopFrom; s + heard <= sounding.length; s += grid) {
            double over = 0;
            for (int i = 0; i < heard; i++) over += (0.5 - 0.5 * Math.cos(2 * Math.PI * (i + 1) / (heard + 1))) * sounding[s + i] * sounding[s + i];
            loudest = Math.max(loudest, over);
            quietest = Math.min(quietest, over);
        }
        double moves = 10 * Math.log10(loudest / quietest);
        for (double v : level) strongest = Math.max(strongest, v);
        int slice = 40 * ms;
        for (int k = 1; k <= count; k++) {
            if (level[k - 1] < strongest * Math.pow(10, -20 / 20.0)) continue;
            double high = 0, low = Double.MAX_VALUE;
            for (int s = loopFrom; s + slice <= sounding.length; s += slice / 2) {
                double[] w = new double[slice];
                for (int i = 0; i < slice; i++) w[i] = sounding[s + i] * (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (slice - 1)));
                double p = power(w, k * turning);
                high = Math.max(high, p);
                low = Math.min(low, p);
            }
            overtonesMove = Math.max(overtonesMove, 10 * Math.log10(high / low));
        }
        if (Math.abs(moves - STEADY_MOVES_DB) > STEADY_MOVES_WITHIN_DB) {
            throw new IllegalStateException(String.format(Locale.ROOT, "%.1f Hz: the steady note moves %.2f dB, not %.1f", pitch, moves, STEADY_MOVES_DB));
        }
        // And no step of its own where it is joined: through the crossing none much larger than the note makes
        // elsewhere, and round the loop's seam none larger than inside the loop (a level over 30 ms sees neither).
        double inLoop = 0, atSeam = 0, crossing = 0, elsewhere = 0;
        for (int i = loopFrom + 1; i < pcm.length; i++) inLoop = Math.max(inLoop, Math.abs(pcm[i] - pcm[i - 1]));
        for (int i = pcm.length - 2; i <= pcm.length + 2; i++) atSeam = Math.max(atSeam, Math.abs(sounding[i] - sounding[i - 1]));
        for (int i = 1; i < pcm.length; i++) {
            double step = Math.abs(pcm[i] - pcm[i - 1]);
            if (i >= from && i <= loopFrom) crossing = Math.max(crossing, step);
            else elsewhere = Math.max(elsewhere, step);
        }
        if (atSeam > inLoop || crossing > STEADY_CROSSING_STEP * elsewhere) {
            throw new IllegalStateException(String.format(Locale.ROOT,
                "%.1f Hz: the steady note steps by %.4f at its loop's seam (%.4f inside the loop) and by %.4f through its crossing (%.4f elsewhere)",
                pitch, atSeam, inLoop, crossing, elsewhere));
        }
        double steadyRms = rms(pcm, loopFrom, length);
        String report = String.format(Locale.ROOT,
            "steady from %d ms, loop %d..%d (%d periods), %d overtones, breath %.1f dB under the note, pitch flat within %.2f c, keeps %.2f of its overtones' movement: "
                + "level moves %.2f dB, an overtone %.2f dB at the most, %+.2f dB of the loop's level, stands %.2f over a sine as loud, %d KB",
            from / ms, loopFrom, pcm.length, periods, count, 10 * Math.log10(breathPower) - 20 * Math.log10(steadyRms), offPitch, keeps, moves, overtonesMove,
            20 * Math.log10(steadyRms / rms(note, loopStart, loop)), peak / (steadyRms * Math.sqrt(2)), pcm.length * 2 / 1024);
        return new Steady(pcm, loopFrom, pcm.length, peak, report);
    }

    /**
     * [held] read a little faster or slower so that its pitch is [pitch] from STEADY_FROM_MS after [onset] on (the
     * vibrato's pitch taken out; it comes in from STEADY_PITCH_FROM_MS, less the 5 ms of a grid point at the most, so
     * the first moments are the file's own, sample for sample). The pitch is measured every 5 ms ([pitchRound]) and
     * the reading corrected, four times over; what is left after the last, [steady] measures.
     */
    static double[] flattened(double[] held, double pitch, int onset) {
        int ms = RATE / 1000, grid = 5 * ms, points = held.length / grid + 2;
        double[] rate = new double[points], blend = new double[points], when = new double[points];
        Arrays.fill(rate, 1);
        for (int j = 0; j < points; j++) {
            double t = Math.max(0, Math.min(1, (j * grid - onset - STEADY_PITCH_FROM_MS * ms) / (double) ((STEADY_FROM_MS - STEADY_PITCH_FROM_MS) * ms)));
            blend[j] = t * t * (3 - 2 * t);
            when[j] = j * grid;
        }
        double[] out = held;
        int length = held.length;
        for (int pass = 0; pass < 4; pass++) {
            // How far off the pitch is where each point of the file now sounds; a point too near an end takes its neighbour's.
            double[] off = new double[points];
            for (int j = 0; j < points; j++) {
                int centre = (int) Math.max(when[j], 30 * ms);
                off[j] = when[j] >= 0 && centre + 40 * ms < length ? pitch / pitchRound(out, centre, pitch) : j > 0 ? off[j - 1] : 1;
            }
            for (int j = 0; j < points; j++) {
                double smoothed = 0.25 * off[Math.max(0, j - 1)] + 0.5 * off[j] + 0.25 * off[Math.min(points - 1, j + 1)];
                rate[j] *= 1 + blend[j] * (smoothed - 1);
            }
            double[] read = new double[held.length + held.length / 50];
            Arrays.fill(when, -1);
            int n = 0, next = 0;
            for (double at = 0; at < held.length - 3 && n < read.length; n++) {
                while (next < points && next * grid <= at) when[next++] = n;
                int i = (int) at;
                read[n] = hermite(held[Math.max(0, i - 1)], held[i], held[i + 1], held[i + 2], at - i);
                double place = at / grid;
                int j = (int) place;
                at += rate[j] + (rate[j + 1] - rate[j]) * (place - j);
            }
            out = read;
            length = n;
        }
        return Arrays.copyOf(out, length);
    }

    /**
     * The pitch of [x] round [centre], near [guess], over some 30 ms: short enough to follow a vibrato. The lag, near
     * 12 ms' worth of whole periods, at which 20 ms of it match what follows best, to a fraction of a sample.
     */
    static double pitchRound(double[] x, int centre, double guess) {
        double period = RATE / guess;
        int periods = Math.max(1, (int) Math.round(0.012 * RATE / period)), window = RATE / 50;
        int lo = (int) (periods * period * 0.98), hi = (int) (periods * period * 1.02) + 1;
        int s = Math.max(0, (int) Math.round(centre - (window + periods * period) / 2));
        double[] c = new double[hi - lo + 1];
        int best = 0;
        for (int lag = lo; lag <= hi; lag++) {
            double ab = 0, bb = 0;
            for (int i = 0; i < window; i++) {
                ab += x[s + i] * x[s + i + lag];
                bb += x[s + i + lag] * x[s + i + lag];
            }
            c[lag - lo] = ab / Math.sqrt(bb + 1e-12);
            if (c[lag - lo] > c[best]) best = lag - lo;
        }
        double lag = lo + best;
        if (best > 0 && best < c.length - 1) lag += 0.5 * (c[best - 1] - c[best + 1]) / (c[best - 1] - 2 * c[best] + c[best + 1]);
        return RATE * periods / lag;
    }

    /** Into [out], the real and the imaginary part of what [x] holds at [omega] radians a sample round [at], under [window]: half an overtone's level, and its phase against sample 0. */
    static void overtone(double[] x, double[] window, double omega, int at, double[] out) {
        int start = at - window.length / 2;
        double re = 0, im = 0, c = Math.cos(omega * start), s = -Math.sin(omega * start), stepC = Math.cos(omega), stepS = -Math.sin(omega);
        for (int i = 0; i < window.length; i++) {
            double v = window[i] * x[start + i];
            re += v * c;
            im += v * s;
            double next = c * stepC - s * stepS;
            s = c * stepS + s * stepC;
            c = next;
        }
        out[0] = re;
        out[1] = im;
    }

    /** How loud the room of [midi] is, 0.3 to 1 s after the note is let go (its own release is over by then), in dB against the note: the mean over ROOM_HOLDS_MS. */
    static double roomDb(Path font, Path work, int midi) throws IOException {
        int ms = RATE / 1000;
        double sum = 0;
        for (int hold : ROOM_HOLDS_MS) {
            double[] x = render(font, work, "room" + midi + "-" + hold, new int[][] {{midi, ON_MS, ON_MS + hold}}, ON_MS + hold + 1200, true);
            int off = (ON_MS + hold) * ms;
            sum += 20 * Math.log10(rms(x, off + 300 * ms, 700 * ms) / rms(x, off - 500 * ms, 500 * ms));
        }
        return sum / ROOM_HOLDS_MS.length;
    }

    /**
     * [wet] and [dry] (one note, down at [on], let go at [off]) with the slow drift of the pitch taken out. A
     * recording's held part may sit some cents off its first second (the soundfont's D5, which plays C5 to E flat5,
     * sags by 9 cents a second in), so a tapped note and a long one, and the two halves of the tuner's own note,
     * would not be the same note. The pitch the tuner's windows hear, every 10 ms from 0.1 s after the tone begins,
     * is averaged over 0.4 s (so the flute's own waver, some five times a second, stays), and the render is read
     * faster or slower by what that is off its mean, from 0.3 s on (the start takes what 0.3 s has). Both renders
     * are read alike, so their difference is still the room alone. Nothing but the pitch's drift changes: at most
     * half a percent of speed.
     */
    static Steadied steadied(double[] wet, double[] dry, int on, int off, double exact) {
        int ms = RATE / 1000, grid = 10 * ms, tunerWindow = TUNER_WINDOW, hop = RATE / 100;
        double level = median(wet, on + 400 * ms, off - 100 * ms, hop);
        int onset = on;
        while (rms(wet, onset, ms) < level * Math.pow(10, -ONSET_DB / 20)) onset += ms;
        int first = onset + 100 * ms, count = (off - tunerWindow - first) / grid + 1, from = 20;
        double[] cents = new double[count], smooth = new double[count], rate = new double[count];
        for (int i = 0; i < count; i++) cents[i] = 1200 * Math.log(tunerHears(wet, first + i * grid, exact) / exact) / Math.log(2);
        for (int i = 0; i < count; i++) smooth[i] = mean(cents, Math.max(0, i - 20), Math.min(count - 1, i + 20));
        double target = mean(smooth, from, count - 1), most = 0;
        for (int i = 0; i < count; i++) {
            double offTarget = target - smooth[Math.max(i, from)];
            rate[i] = Math.pow(2, offTarget / 1200);
            most = Math.max(most, Math.abs(offTarget));
        }
        double[] outWet = new double[wet.length + wet.length / 100], outDry = new double[outWet.length];
        int n = 0, newOn = -1, newOff = -1;
        for (double at = 1; at < wet.length - 3 && n < outWet.length; n++) {
            int i = (int) at;
            double t = at - i;
            outWet[n] = hermite(wet[i - 1], wet[i], wet[i + 1], wet[i + 2], t);
            outDry[n] = hermite(dry[i - 1], dry[i], dry[i + 1], dry[i + 2], t);
            if (newOn < 0 && at >= on) newOn = n;
            if (newOff < 0 && at >= off) newOff = n;
            double place = (at - first) / grid;
            int k = (int) Math.max(0, Math.min(count - 2, Math.floor(place)));
            double w = Math.max(0, Math.min(1, place - k));
            at += (1 - w) * rate[k] + w * rate[k + 1];
        }
        return new Steadied(Arrays.copyOf(outWet, n), Arrays.copyOf(outDry, n), newOn, newOff, most);
    }

    static double hermite(double y0, double y1, double y2, double y3, double t) {
        double c1 = 0.5 * (y2 - y0), c2 = y0 - 2.5 * y1 + 2 * y2 - 0.5 * y3, c3 = 0.5 * (y3 - y0) + 1.5 * (y1 - y2);
        return ((c3 * t + c2) * t + c1) * t + y1;
    }

    /** What FluidSynth played for [midi], held a second and let go, as the figures FluidSynthGoldenTest computes for the app's player. */
    static String goldenLine(Path font, Path work, int midi) throws IOException {
        int end = ON_MS + GOLDEN_HOLD_MS + GOLDEN_AFTER_MS;
        double[] x = render(font, work, "golden" + midi, new int[][] {{midi, ON_MS, ON_MS + GOLDEN_HOLD_MS}}, end, true);
        int ms = RATE / 1000, on = ON_MS * ms, off = (ON_MS + GOLDEN_HOLD_MS) * ms;
        double held = rms(x, on + 500 * ms, 500 * ms);
        // The rise, not the time from the key: a file starts LEAD_MS before its tone, where FluidSynth plays what the
        // recording has before it too.
        int begins = 0, speaks = 0;
        while (rms(x, on + begins * ms, ms) < held * Math.pow(10, -ONSET_DB / 20)) begins++;
        while (rms(x, on + speaks * ms, 10 * ms) < held * Math.sqrt(0.5)) speaks++;
        StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "%d %d %.1f", midi, speaks + 10 - begins, swing(x, on + 400 * ms, on + 1000 * ms)));
        double exact = 440 * Math.pow(2, (midi - 69) / 12.0);
        double[] partial = partials(x, on + 500 * ms, 500 * ms, exact, 6);
        for (int k = 2; k <= 6; k++) line.append(String.format(Locale.ROOT, " %.1f", Math.max(-99, 10 * Math.log10(partial[k - 1] / partial[0]))));
        // Over stretches, not moments: a room's level flickers by 10 dB from one 30 ms to the next.
        for (int[] span : GOLDEN_ENDS) {
            line.append(String.format(Locale.ROOT, " %.1f", Math.max(-99, 20 * Math.log10(rms(x, off + span[0] * ms, (span[1] - span[0]) * ms) / held))));
        }
        // And after a quarter note as Play plays it: a room holds what its note gave it, and a short note gives it less time.
        double[] quarter = render(font, work, "quarter" + midi, new int[][] {{midi, ON_MS, ON_MS + GOLDEN_QUARTER_MS}}, ON_MS + GOLDEN_QUARTER_MS + 1200, true);
        int quarterOff = (ON_MS + GOLDEN_QUARTER_MS) * ms;
        for (int i = 1; i < GOLDEN_ENDS.length; i++) {
            int[] span = GOLDEN_ENDS[i];
            line.append(String.format(Locale.ROOT, " %.1f", Math.max(-99, 20 * Math.log10(rms(quarter, quarterOff + span[0] * ms, (span[1] - span[0]) * ms) / held))));
        }
        return line.toString();
    }

    /** What FluidSynth played for three notes in a row: the level of every 100 ms. */
    static String phraseLine(Path font, Path work) throws IOException {
        int[][] notes = {{67, ON_MS, ON_MS + 420}, {72, ON_MS + 500, ON_MS + 920}, {74, ON_MS + 1000, ON_MS + 1420}};
        double[] x = render(font, work, "phrase", notes, ON_MS + 2500, true);
        int ms = RATE / 1000;
        double[] level = new double[25];
        double loudest = 0;
        for (int i = 0; i < level.length; i++) {
            level[i] = rms(x, (ON_MS + 100 * i) * ms, 100 * ms);
            loudest = Math.max(loudest, level[i]);
        }
        StringBuilder line = new StringBuilder();
        for (double v : level) line.append(String.format(Locale.ROOT, "%s%.1f", line.isEmpty() ? "" : " ", Math.max(-99, 20 * Math.log10(v / loudest))));
        return line.toString();
    }

    /**
     * The power of the first [count] partials of [hz] over [n] samples from [from]: each the largest power of the
     * Hann-windowed stretch within 1.5 % of the partial, read every quarter of a bin (FluidSynth plays a note some
     * cents off its pitch, the app exactly on it: both are within that).
     */
    static double[] partials(double[] x, int from, int n, double hz, int count) {
        double[] w = new double[n];
        for (int i = 0; i < n; i++) w[i] = x[from + i] * (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (n - 1)));
        double step = RATE / (4.0 * n);
        double[] out = new double[count];
        for (int k = 1; k <= count; k++) {
            for (double f = k * hz * 0.985; f <= k * hz * 1.015; f += step) out[k - 1] = Math.max(out[k - 1], power(w, 2 * Math.PI * f / RATE));
        }
        return out;
    }

    /** FluidSynth's playing of [notes] (each midi, on and off in ms) until [endMs], with its reverb or without: mono, at RATE. */
    static double[] render(Path font, Path work, String name, int[][] notes, int endMs, boolean reverb) throws IOException {
        Path mid = work.resolve(name + ".mid"), raw = work.resolve(name + ".f32");
        Files.write(mid, midi(notes, endMs));
        List<String> command = List.of(
            "fluidsynth", "-ni", "-q", "-r", String.valueOf(RATE), "-O", "float", "-T", "raw", "-E", "little",
            "-o", "synth.gain=0.2", "-o", "synth.chorus.active=0", "-o", "synth.reverb.active=" + (reverb ? 1 : 0),
            "-o", "synth.reverb.engine=dat", "-o", "synth.reverb.room-size=0.5", "-o", "synth.reverb.damp=0.2",
            "-o", "synth.reverb.width=0.8", "-o", "synth.reverb.level=0.7",
            "-F", raw.toString(), font.toString(), mid.toString());
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            String said = new String(process.getInputStream().readAllBytes());
            if (process.waitFor() != 0 || !said.isBlank() || !Files.exists(raw)) throw new IOException("fluidsynth, " + name + ": " + said);
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
        ByteBuffer floats = ByteBuffer.wrap(Files.readAllBytes(raw)).order(ByteOrder.LITTLE_ENDIAN);
        int frames = floats.remaining() / 8;
        double[] x = new double[Math.max(frames, endMs * (RATE / 1000))];
        for (int i = 0; i < frames; i++) x[i] = (floats.getFloat() + floats.getFloat()) / 2.0;
        return x;
    }

    /** A MIDI file, format 0 at 120 a minute: the flute on channel 0, [notes] (midi, on and off in ms), ending at [endMs]. */
    static byte[] midi(int[][] notes, int endMs) {
        record Event(long tick, int order, byte[] data) {}
        List<Event> events = new ArrayList<>();
        events.add(new Event(0, 0, new byte[] {(byte) 0xFF, 0x51, 3, 0x07, (byte) 0xA1, 0x20}));
        events.add(new Event(0, 1, new byte[] {(byte) 0xC0, PROGRAM}));
        for (int[] n : notes) {
            events.add(new Event(Math.round(n[1] * 0.96), 3, new byte[] {(byte) 0x90, (byte) n[0], VELOCITY}));
            events.add(new Event(Math.round(n[2] * 0.96), 2, new byte[] {(byte) 0x80, (byte) n[0], 0}));
        }
        events.add(new Event(Math.round(endMs * 0.96), 4, new byte[] {(byte) 0xFF, 0x2F, 0}));
        events.sort(Comparator.comparingLong(Event::tick).thenComparingInt(Event::order));
        ByteBuffer track = ByteBuffer.allocate(64 + 16 * events.size());
        long at = 0;
        for (Event e : events) {
            long delta = e.tick() - at;
            at = e.tick();
            for (int shift = 21; shift > 0; shift -= 7) if (delta >= (1L << shift)) track.put((byte) (((delta >> shift) & 0x7F) | 0x80));
            track.put((byte) (delta & 0x7F)).put(e.data());
        }
        ByteBuffer file = ByteBuffer.allocate(22 + track.position());
        file.put("MThd".getBytes()).putInt(6).putShort((short) 0).putShort((short) 1).putShort((short) 480);
        file.put("MTrk".getBytes()).putInt(track.position()).put(track.array(), 0, track.position());
        return file.array();
    }

    /**
     * The version of the FluidSynth on the path, which the files written then name: FLUIDSYNTH, or with
     * FLUTE_VOICE_ANY_FLUIDSYNTH set whatever it says it is.
     */
    static String checkFluidSynth() throws IOException, InterruptedException {
        Process process = new ProcessBuilder("fluidsynth", "--version").redirectErrorStream(true).start();
        String said = new String(process.getInputStream().readAllBytes());
        process.waitFor();
        if (said.contains("runtime version " + FLUIDSYNTH)) return FLUIDSYNTH;
        String first = said.lines().findFirst().orElse("no answer");
        if (System.getenv("FLUTE_VOICE_ANY_FLUIDSYNTH") == null) {
            throw new IllegalStateException("the voice is FluidSynth " + FLUIDSYNTH + "'s playing; this one says: " + first
                + " (FLUTE_VOICE_ANY_FLUIDSYNTH=1 goes on with it: listen to what it makes)");
        }
        System.out.println("NOT FluidSynth " + FLUIDSYNTH + " (" + first + "): the files may sound different");
        Matcher version = Pattern.compile("runtime version (\\S+)").matcher(said);
        return version.find() ? version.group(1) + " (not " + FLUIDSYNTH + ", which the voice was chosen in)" : "of an unknown version";
    }

    /** The libraries FluidSynth decodes the soundfont's Ogg Vorbis recordings with, as Homebrew names them; they are not pinned, only told. */
    static String decoders() throws InterruptedException {
        try {
            Process process = new ProcessBuilder("brew", "list", "--versions", "libsndfile", "libvorbis", "libogg").redirectErrorStream(true).start();
            String said = new String(process.getInputStream().readAllBytes()).strip();
            if (process.waitFor() == 0 && !said.isEmpty()) return String.join(", ", said.lines().sorted().toList());
        } catch (IOException e) {
            // No Homebrew here: the versions are not known.
        }
        return "libraries of unknown versions (no Homebrew to ask)";
    }

    /** How many seconds after [from] the 10 ms level of [x] is first [db] under [level], to a fraction of a window. */
    static double secondsUntilUnder(double[] x, int from, double level, double db) {
        int hop = RATE / 100;
        double before = 0;
        for (int k = 0; from + (k + 1) * hop <= x.length; k++) {
            double under = -20 * Math.log10(Math.max(1e-12, rms(x, from + k * hop, hop)) / level);
            if (under >= db) return (k == 0 ? 0 : k - 1 + (db - before) / (under - before)) * hop / (double) RATE + hop / 2.0 / RATE;
            before = under;
        }
        throw new IllegalStateException("never " + db + " dB under");
    }

    /** The mean of [from, to] of [v]. */
    static double mean(double[] v, int from, int to) {
        double s = 0;
        for (int i = from; i <= to; i++) s += v[i];
        return s / (to - from + 1);
    }

    static double rmsOfDifference(double[] a, double[] b, int from, int n) {
        double s = 0;
        for (int i = from; i < from + n; i++) s += (a[i] - b[i]) * (a[i] - b[i]);
        return Math.sqrt(s / n);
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

    /** How far the level moves over [from, to), in dB: the loudest 30 ms against the quietest, 15 ms apart. */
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

    /** The app's tuner listens in windows of this many samples at RATE (YinPitchDetector.DEFAULT_BUFFER_SIZE). */
    static final int TUNER_WINDOW = 4096;

    /**
     * The pitch the app's own tuner hears in the TUNER_WINDOW samples from [s]: audio/tuner/YinPitchDetector as
     * forFlute(RATE) builds it, step for step (the difference over the window's later half, the first dip under 0.2,
     * the period refined at 2, 4, 8 periods). The voice is tuned in the tuner's own terms, so what a child hears and
     * what the tuner shows agree: on a note that wavers, another measure of pitch reads a cent or two apart. Where
     * the tuner hears no pitch (a note's first moments), [fallback]'s neighbourhood by pitchOver.
     */
    static double tunerHears(double[] x, int s, double fallback) {
        int half = TUNER_WINDOW / 2, refine = 3;
        double lowest = 440 * Math.pow(2, (LOWEST - 1 - 69) / 12.0), highest = 440 * Math.pow(2, (HIGHEST + 1 - 69) / 12.0);
        int tauMin = Math.max(2, (int) Math.floor(RATE / highest)), tauMax = Math.min(half - 2, (int) Math.ceil(RATE / lowest));
        double[] cmnd = new double[tauMax + 2];
        cmnd[0] = 1;
        double run = 0;
        for (int tau = 1; tau <= tauMax + 1; tau++) {
            double d = tunerDifference(x, s, tau);
            run += d;
            cmnd[tau] = run == 0 ? 1 : d * tau / run;
        }
        int found = -1;
        for (int tau = tauMin; tau <= tauMax && found < 0; tau++) {
            if (cmnd[tau] < 0.2) {
                while (tau + 1 <= tauMax && cmnd[tau + 1] < cmnd[tau]) tau++;
                found = tau;
            }
        }
        if (found < 0 || (found == tauMax && cmnd[tauMax + 1] < cmnd[tauMax])) return pitchOver(x, s, s + TUNER_WINDOW, fallback);
        double period = found <= 1 || found >= tauMax ? found : found + parabolicOffset(cmnd[found - 1], cmnd[found], cmnd[found + 1]);
        double[] local = new double[2 * refine + 3];
        for (int k = 2; k * period + refine + 1 <= half - 1; k *= 2) {
            int lo = (int) Math.round(k * period) - refine - 1, best = 1;
            for (int i = 0; i < local.length; i++) local[i] = tunerDifference(x, s, lo + i);
            for (int i = 2; i < local.length - 1; i++) if (local[i] < local[best]) best = i;
            if (best == 1 || best == local.length - 2) break;
            period = (lo + best + parabolicOffset(local[best - 1], local[best], local[best + 1])) / k;
        }
        return RATE / period;
    }

    static double tunerDifference(double[] x, int s, int tau) {
        int end = TUNER_WINDOW - tau;
        double sum = 0;
        for (int i = end - TUNER_WINDOW / 2; i < end; i++) {
            double delta = x[s + i] - x[s + i + tau];
            sum += delta * delta;
        }
        return sum;
    }

    static double parabolicOffset(double s0, double s1, double s2) {
        double denominator = 2 * (2 * s1 - s2 - s0);
        return denominator == 0 ? 0 : Math.max(-0.5, Math.min(0.5, (s2 - s0) / denominator));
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

    static void writeWav(File f, double[] x) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(44 + 2 * x.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + 2 * x.length).put("WAVE".getBytes());
        b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2)
            .putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(2 * x.length);
        for (double v : x) b.putShort((short) Math.round(Math.max(-1, Math.min(1, v)) * 32767));
        Files.write(f.toPath(), b.array());
    }

    /** Goes into the app beside the files: MIT asks for its notice in every copy, and the soundfont for its acknowledgements in any derivative work. */
    static final String LICENSE = """
        The flute sound in this folder (the .wav files) was made for Flute Assistant by tools/FluteSamples.java
        from the Flute of MuseScore_General.sf3 (version 0.2, 13th May 2020), as played by FluidSynth %s with its
        reverb: rendered note by note, cut, looped and levelled. MuseScore_General.sf3 is shared under the MIT
        license. Its acknowledgements and its license follow, as the soundfont asks of any work made from it (the
        flute is of FluidR3's recordings; the temple blocks and the cymbals are named because the soundfont names them).

        FluidR3 (original version) by Frank Wen Copyright (c) 2000-02

        Mono conversion (FluidR3Mono) by Michael Cowgill Copyright (c) 2014-17

        Adaptation for MuseScore_General.sf2 by S. Christian Collins Copyright (c) 2018-19

        Temple Blocks instrument provided by Ethan Winer Copyright (c) 2002

        Drumline Cymbals provided by Michael Schorsch Copyright (c) 2016

        MuseScore_General.sf2 is shared under the MIT license as described in COPYING, as was FluidR3Mono and
        FluidR3 before it.

        COPYING
        ---

        Mono version:  Copyright (c) 2014-16 Michael Cowgill
        Copyright (c) 2000-2002, 2008 Frank Wen <getfrank@gmail.com>

        Permission is hereby granted, free of charge, to any person
        obtaining a copy of this software and associated documentation
        files (the "Software"), to deal in the Software without
        restriction, including without limitation the rights to use,
        copy, modify, merge, publish, distribute, sublicense, and/or sell
        copies of the Software, and to permit persons to whom the
        Software is furnished to do so, subject to the following
        conditions:

        The above copyright notice and this permission notice shall be
        included in all copies or substantial portions of the Software.

        THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
        EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
        OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
        NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
        HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
        WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
        FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
        OTHER DEALINGS IN THE SOFTWARE.
        """;
}
