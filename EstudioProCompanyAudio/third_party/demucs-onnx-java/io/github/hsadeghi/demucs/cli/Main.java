// Copyright (c) 2026 Hamidreza Sadeghi
// SPDX-License-Identifier: MIT

package io.github.hsadeghi.demucs.cli;

import io.github.hsadeghi.demucs.ModelConfig;
import io.github.hsadeghi.demucs.Separator;
import io.github.hsadeghi.demucs.SessionFactory;
import io.github.hsadeghi.demucs.audio.AudioBuffer;
import io.github.hsadeghi.demucs.audio.SincResampler;
import io.github.hsadeghi.demucs.audio.WavFile;
import io.github.hsadeghi.demucs.audio.WavWriter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Command line front end for the Demucs ONNX runtime. */
public final class Main {

    private static final String MODEL_ENV = "DEMUCS_ONNX_MODEL";

    private Main() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            usage();
            System.exit(1);
        }
        try {
            Arguments parsed = Arguments.parse(args);
            System.exit(parsed == null ? 0 : run(parsed));
        } catch (Exception error) {
            System.err.println("error: " + error.getMessage());
            System.exit(1);
        }
    }

    private static int run(Arguments args) throws Exception {
        if (args.listDevices) {
            SessionFactory.availableDevices().forEach(System.out::println);
            return 0;
        }

        try (Separator separator = new Separator(findModel(args.model), args.options)) {
            ModelConfig config = separator.config();
            if (!args.quiet) {
                System.out.println("[i] " + config);
                System.out.printf("[i] device %s, batch %d%s%n",
                        separator.device(), separator.batch(),
                        separator.models() > 1 ? ", " + separator.models() + " models blended"
                                               : "");
            }

            if (args.benchmarkSeconds > 0) {
                Separator.Benchmark result = separator.benchmark(args.benchmarkSeconds);
                System.out.printf("device            %s%n", result.device());
                System.out.printf("batch             %d%n", result.batch());
                System.out.printf("models            %d%n", result.models());
                System.out.printf("audio             %.1f s%n", result.audioSeconds());
                System.out.printf("elapsed           %.2f s%n", result.elapsed());
                System.out.printf("realtime factor   %.2fx%n", result.realtimeFactor());
                return 0;
            }

            if (args.inputs.isEmpty()) {
                System.err.println("no input files (try --help)");
                return 1;
            }

            List<String> sources = config.sources();
            int keep = -1;
            List<String> names = new ArrayList<>(sources);
            if (args.twoStems != null) {
                keep = sources.indexOf(args.twoStems);
                if (keep < 0) {
                    System.err.println("unknown stem '" + args.twoStems + "'; model has "
                            + String.join(", ", sources));
                    return 1;
                }
                names = List.of(args.twoStems, "no_" + args.twoStems);
            }

            for (Path input : args.inputs) {
                separateOne(separator, input, names, keep, args);
            }
        }
        return 0;
    }

    private static void separateOne(Separator separator, Path input, List<String> names, int keep,
                                    Arguments args) throws Exception {
        ModelConfig config = separator.config();
        AudioBuffer audio = SincResampler.resample(WavFile.read(input), config.sampleRate())
                .remix(config.channels());
        if (args.limitSeconds > 0) {
            audio.truncate((int) (args.limitSeconds * audio.sampleRate()));
        }

        String stem = input.getFileName().toString().replaceFirst("\\.[^.]*$", "");
        Path directory = args.outputDirectory.resolve(stem);
        if (!args.quiet) {
            System.out.printf("[i] %s: %.1fs, %d ch -> %s%n",
                    input, audio.duration(), audio.channels(), directory);
        }

        Files.createDirectories(directory);
        List<WavWriter> writers = new ArrayList<>(names.size());
        for (String name : names) {
            writers.add(new WavWriter(directory.resolve(name + ".wav"),
                    audio.sampleRate(), audio.channels(), args.format));
        }

        long started = System.nanoTime();
        int channels = audio.channels();
        int sourceCount = config.sourceCount();
        // Reused between spans; two-stem mode sums the stems we are not keeping.
        float[][] folded = {new float[0]};

        try {
            separator.separate(audio.samples(), audio.frames(), (offset, count, block) -> {
                if (keep < 0) {
                    for (int index = 0; index < writers.size(); index++) {
                        writers.get(index).write(block, index * channels * count, count, count);
                    }
                    return;
                }
                // Two-stem mode: the chosen stem, plus everything else summed.
                int stride = channels * count;
                if (folded[0].length < stride) {
                    folded[0] = new float[stride];
                }
                float[] rest = folded[0];
                Arrays.fill(rest, 0, stride, 0.0f);
                for (int source = 0; source < sourceCount; source++) {
                    if (source == keep) {
                        continue;
                    }
                    for (int i = 0; i < stride; i++) {
                        rest[i] += block[source * stride + i];
                    }
                }
                writers.get(0).write(block, keep * stride, count, count);
                writers.get(1).write(rest, 0, count, count);
            }, args.quiet ? null : (done, total) -> report(started, done, total));
        } finally {
            for (WavWriter writer : writers) {
                writer.close();
            }
        }

        if (!args.quiet) {
            double elapsed = (System.nanoTime() - started) / 1e9;
            System.out.printf("%n[i] done in %.1fs (%.1fx realtime)%n",
                    elapsed, audio.duration() / elapsed);
            for (WavWriter writer : writers) {
                System.out.println("     " + writer.path());
            }
        }
    }

    private static void report(long started, int done, int total) {
        double elapsed = (System.nanoTime() - started) / 1e9;
        double left = elapsed / done * (total - done);
        System.out.printf("\r    chunk %d/%d  %5.1fs elapsed, %5.1fs left   ",
                done, total, elapsed, left);
    }

    /**
     * Turns {@code -m} into a path. It may be a file, or just a model name: a name with no
     * directory in it is looked for as {@code <name>.onnx} -- a single graph -- and then as
     * {@code <name>.json}, which is how bags such as {@code htdemucs_ft} arrive.
     */
    private static Path findModel(String spec) {
        if (spec == null || spec.isEmpty()) {
            String fromEnvironment = System.getenv(MODEL_ENV);
            spec = fromEnvironment == null || fromEnvironment.isEmpty() ? "htdemucs"
                                                                       : fromEnvironment;
        }

        Path given = Path.of(spec);
        List<String> names = given.getFileName().toString().contains(".")
                ? List.of(spec)
                : List.of(spec + ".onnx", spec + ".json");
        List<String> roots = given.getParent() == null
                ? List.of("", "models", "../models")
                : List.of("");

        List<String> tried = new ArrayList<>();
        for (String root : roots) {
            for (String name : names) {
                Path candidate = root.isEmpty() ? Path.of(name) : Path.of(root, name);
                if (Files.exists(candidate)) {
                    return candidate;
                }
                tried.add(candidate.toString());
            }
        }
        throw new IllegalArgumentException("model not found: " + spec + "\ntried:\n  "
                + String.join("\n  ", tried)
                + "\nexport one with: python tools/export_onnx.py --name " + spec);
    }

    private static void usage() {
        System.out.println("""
            demucs-onnx - Demucs v4 stem separation on ONNX Runtime

              demucs-onnx [options] <audio.wav> [more.wav ...]

              -m, --model NAME     model name (htdemucs, htdemucs_ft, htdemucs_6s,
                                   hdemucs_mmi, mdx, mdx_extra, ...) or a path to
                                   a graph or a bag manifest. Default: htdemucs,
                                   or $DEMUCS_ONNX_MODEL
              -o, --out DIR        output directory (default: separated)
              -d, --device NAME    auto | cpu | cuda | tensorrt | directml | coreml | rocm
                  --device-id N    GPU index (default 0)
              -b, --batch N        chunks per inference call (0 = 1 on CPU, 4 on GPU)
              -t, --threads N      intra-op threads (0 = all cores)
                  --overlap F      chunk overlap, 0.25 matches upstream demucs
                  --format F       float | int16 | int24 (default float)
                  --two-stems NAME write only NAME and its complement
                  --limit SEC      process only the first SEC seconds
                  --fp16           allow half precision (TensorRT)
                  --cache-dir DIR  TensorRT engine cache
                  --no-pipeline    do not overlap spectrogram work with inference
                  --bench SEC      time the pipeline on SEC seconds of synthetic audio
                  --devices        list usable execution providers
              -q, --quiet          only report errors
              -h, --help           this text
            """);
    }

    /** Parsed command line. */
    private static final class Arguments {
        final List<Path> inputs = new ArrayList<>();
        final Separator.Options options = new Separator.Options();
        String model;
        Path outputDirectory = Path.of("separated");
        String twoStems;
        WavWriter.Format format = WavWriter.Format.FLOAT32;
        double limitSeconds;
        double benchmarkSeconds;
        boolean listDevices;
        boolean quiet;

        /** Returns null when the caller only asked for help. */
        static Arguments parse(String[] argv) {
            Arguments args = new Arguments();
            for (int i = 0; i < argv.length; i++) {
                String argument = argv[i];
                switch (argument) {
                    case "-h", "--help" -> {
                        usage();
                        return null;
                    }
                    case "-m", "--model" -> args.model = value(argv, ++i, argument);
                    case "-o", "--out" ->
                            args.outputDirectory = Path.of(value(argv, ++i, argument));
                    case "-d", "--device" -> args.options.session.device =
                            SessionFactory.Device.parse(value(argv, ++i, argument));
                    case "--device-id" -> args.options.session.deviceId =
                            Integer.parseInt(value(argv, ++i, argument));
                    case "-b", "--batch" ->
                            args.options.batch = Integer.parseInt(value(argv, ++i, argument));
                    case "-t", "--threads" -> args.options.session.threads =
                            Integer.parseInt(value(argv, ++i, argument));
                    case "--overlap" ->
                            args.options.overlap = Float.parseFloat(value(argv, ++i, argument));
                    case "--two-stems" -> args.twoStems = value(argv, ++i, argument);
                    case "--limit" ->
                            args.limitSeconds = Double.parseDouble(value(argv, ++i, argument));
                    case "--bench" ->
                            args.benchmarkSeconds = Double.parseDouble(value(argv, ++i, argument));
                    case "--fp16" -> args.options.session.fp16 = true;
                    case "--cache-dir" ->
                            args.options.session.cacheDirectory = value(argv, ++i, argument);
                    case "--no-pipeline" -> args.options.pipeline = false;
                    case "--devices" -> args.listDevices = true;
                    case "-q", "--quiet" -> args.quiet = true;
                    case "--format" ->
                            args.format = WavWriter.Format.parse(value(argv, ++i, argument));
                    default -> {
                        if (argument.startsWith("-")) {
                            throw new IllegalArgumentException("unknown option " + argument);
                        }
                        args.inputs.add(Path.of(argument));
                    }
                }
            }
            return args;
        }

        private static String value(String[] argv, int index, String name) {
            if (index >= argv.length) {
                throw new IllegalArgumentException("missing value for " + name);
            }
            return argv[index];
        }
    }
}
