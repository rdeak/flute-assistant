// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the two voice tools share (tools/FluteSamples.java, the flute, and tools/PianoSamples.java, the piano): the one
 * soundfont and the one FluidSynth both voices are made with, FluidSynth's playing of a MIDI file, the WAV writer and the
 * soundfont's notice. It is not run by itself: `java tools/FluteSamples.java` reads it from beside the tool, which the
 * launcher does from JDK 22.
 */
final class FluidSynthTools {
    /** MuseScore_General.sf3, version 0.2 of 13 May 2020: the soundfont both voices are made from. */
    static final String FONT_SHA256 = "5b85b6c2c61d10b2b91cddd41efcce7b25cd31c8271d511c73afafbef20b6fa3";

    /** The FluidSynth whose playing the voices are. */
    static final String FLUIDSYNTH = "2.6.3";

    /** Throws unless [font] is the soundfont the voices are made from (FONT_SHA256). */
    static void checkFont(Path font) throws Exception {
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(font)));
        if (!sha.equals(FONT_SHA256)) throw new IllegalStateException(font + " is not the soundfont the voices are made from: SHA-256 " + sha);
    }

    /**
     * The version of the FluidSynth on the path, which the files written then name: FLUIDSYNTH, or with the environment's
     * [anyVersion] set whatever it says it is, told as not FLUIDSYNTH ([why]: more to say of that, or nothing).
     */
    static String checkFluidSynth(String anyVersion, String why) throws IOException, InterruptedException {
        Process process = new ProcessBuilder("fluidsynth", "--version").redirectErrorStream(true).start();
        String said = new String(process.getInputStream().readAllBytes());
        process.waitFor();
        if (said.contains("runtime version " + FLUIDSYNTH)) return FLUIDSYNTH;
        String first = said.lines().findFirst().orElse("no answer");
        if (System.getenv(anyVersion) == null) {
            throw new IllegalStateException("the voice is FluidSynth " + FLUIDSYNTH + "'s playing; this one says: " + first
                + " (" + anyVersion + "=1 goes on with it: listen to what it makes)");
        }
        System.out.println("NOT FluidSynth " + FLUIDSYNTH + " (" + first + "): the files may sound different");
        Matcher version = Pattern.compile("runtime version (\\S+)").matcher(said);
        return version.find() ? version.group(1) + " (not " + FLUIDSYNTH + why + ")" : "of an unknown version";
    }

    /**
     * FluidSynth's playing of the MIDI file [midi] with [font] at [rate], its chorus off and its reverb on or off, the two
     * channels averaged: as long as FluidSynth played. [settings] are more of FluidSynth's own, each "-o" and "name=value";
     * [name] names its files in [work], and the error when FluidSynth says anything.
     */
    static double[] render(Path font, Path work, String name, byte[] midi, int rate, boolean reverb, List<String> settings) throws IOException {
        Path mid = work.resolve(name + ".mid"), raw = work.resolve(name + ".f32");
        Files.write(mid, midi);
        List<String> command = new ArrayList<>(List.of(
            "fluidsynth", "-ni", "-q", "-r", String.valueOf(rate), "-O", "float", "-T", "raw", "-E", "little",
            "-o", "synth.gain=0.2", "-o", "synth.chorus.active=0", "-o", "synth.reverb.active=" + (reverb ? 1 : 0)));
        command.addAll(settings);
        command.addAll(List.of("-F", raw.toString(), font.toString(), mid.toString()));
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            String said = new String(process.getInputStream().readAllBytes());
            if (process.waitFor() != 0 || !said.isBlank() || !Files.exists(raw)) throw new IOException("fluidsynth, " + name + ": " + said);
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
        ByteBuffer floats = ByteBuffer.wrap(Files.readAllBytes(raw)).order(ByteOrder.LITTLE_ENDIAN);
        double[] x = new double[floats.remaining() / 8];
        for (int i = 0; i < x.length; i++) x[i] = (floats.getFloat() + floats.getFloat()) / 2.0;
        return x;
    }

    /**
     * A MIDI file, format 0 at 120 a minute (480 ticks a beat, 0.96 a ms): the soundfont's [program] on channel 0, [notes]
     * (each midi, on and off in ms) struck at [velocity], ending at [endMs].
     */
    static byte[] midi(int[][] notes, int endMs, int program, int velocity) {
        record Event(long tick, int order, byte[] data) {}
        List<Event> events = new ArrayList<>();
        events.add(new Event(0, 0, new byte[] {(byte) 0xFF, 0x51, 3, 0x07, (byte) 0xA1, 0x20}));
        events.add(new Event(0, 1, new byte[] {(byte) 0xC0, (byte) program}));
        for (int[] n : notes) {
            events.add(new Event(Math.round(n[1] * 0.96), 3, new byte[] {(byte) 0x90, (byte) n[0], (byte) velocity}));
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

    /** [x] as a 16-bit mono WAV file at [rate], clipped at full scale. */
    static void writeWav(File f, double[] x, int rate) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(44 + 2 * x.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + 2 * x.length).put("WAVE".getBytes());
        b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2)
            .putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(2 * x.length);
        for (double v : x) b.putShort((short) Math.round(Math.max(-1, Math.min(1, v)) * 32767));
        Files.write(f.toPath(), b.array());
    }

    /**
     * The soundfont's acknowledgements and its MIT license, which go after each voice's own words into the LICENSE.txt beside
     * its files: MIT asks for its notice in every copy, and the soundfont for its acknowledgements in any derivative work.
     */
    static final String NOTICE = """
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
