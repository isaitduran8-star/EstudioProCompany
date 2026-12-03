// Copyright (c) 2026 Hamidreza Sadeghi
// SPDX-License-Identifier: MIT

package io.github.hsadeghi.demucs;

import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtProvider;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.providers.OrtCUDAProviderOptions;
import ai.onnxruntime.providers.OrtTensorRTProviderOptions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/** Builds ONNX Runtime sessions and picks an execution provider. */
public final class SessionFactory {

    /** Execution providers this library knows how to configure. */
    public enum Device {
        AUTO,
        CPU,
        CUDA,
        TENSORRT,
        DIRECTML,
        COREML,
        ROCM;

        public static Device parse(String text) {
            return switch (text.toLowerCase(Locale.ROOT)) {
                case "auto" -> AUTO;
                case "cpu" -> CPU;
                case "cuda" -> CUDA;
                case "tensorrt", "trt" -> TENSORRT;
                case "directml", "dml" -> DIRECTML;
                case "coreml" -> COREML;
                case "rocm" -> ROCM;
                default -> throw new IllegalArgumentException("unknown device '" + text + "'");
            };
        }

        @Override
        public String toString() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** How to open the model. */
    public static final class Config {
        public Device device = Device.AUTO;
        public int deviceId = 0;
        /** Intra-op threads; 0 leaves it to ONNX Runtime (all cores). */
        public int threads = 0;
        /** Ask TensorRT for half precision. */
        public boolean fp16 = false;
        /** TensorRT engine cache directory. */
        public String cacheDirectory = null;
        public boolean verbose = false;
    }

    /** The provider that ended up in charge, alongside the open session. */
    public record Opened(OrtSession session, Device device) {
    }

    private SessionFactory() {
    }

    /** Devices this runtime build can actually use, best first. CPU is always last. */
    public static List<Device> availableDevices() {
        EnumSet<OrtProvider> present = OrtEnvironment.getAvailableProviders();
        List<Device> devices = new ArrayList<>();
        if (present.contains(OrtProvider.TENSOR_RT)) {
            devices.add(Device.TENSORRT);
        }
        if (present.contains(OrtProvider.CUDA)) {
            devices.add(Device.CUDA);
        }
        if (present.contains(OrtProvider.ROCM)) {
            devices.add(Device.ROCM);
        }
        if (present.contains(OrtProvider.DIRECT_ML)) {
            devices.add(Device.DIRECTML);
        }
        if (present.contains(OrtProvider.CORE_ML)) {
            devices.add(Device.COREML);
        }
        devices.add(Device.CPU);
        return devices;
    }

    /**
     * Opens {@code modelPath} on the requested device. The accelerator is always followed by the
     * CPU provider, so a node it cannot run falls back instead of failing the whole session.
     */
    public static Opened create(Path modelPath, Config config) throws OrtException {
        if (config.device != Device.AUTO) {
            return open(modelPath, config, config.device);
        }

        // getAvailableProviders() lists what this runtime was built with, not what will
        // actually start: a TensorRT-enabled build still needs NVIDIA's own libraries beside
        // it, and a CUDA one needs cuDNN. So AUTO walks the list and only reaches the CPU
        // once every accelerator has refused.
        for (Device candidate : availableDevices()) {
            if (candidate == Device.CPU) {
                break;
            }
            try {
                Opened opened = open(modelPath, config, candidate);
                if (opened.device() == candidate) {
                    return opened;
                }
                opened.session().close();
            } catch (OrtException error) {
                System.err.printf("[warn] %s did not start (%s); trying the next one%n",
                        candidate, error.getMessage());
            }
        }
        return open(modelPath, config, Device.CPU);
    }

    /**
     * Opens the model on exactly one device. Each attempt builds its own options, because a
     * provider that throws part way through registering leaves them in no state to reuse.
     */
    private static Opened open(Path modelPath, Config config, Device device) throws OrtException {
        OrtEnvironment environment = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions options = new OrtSession.SessionOptions();
        options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
        options.setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL);
        options.setInterOpNumThreads(1);
        if (config.threads > 0) {
            options.setIntraOpNumThreads(config.threads);
        }
        if (config.verbose) {
            options.setSessionLogVerbosityLevel(1);
        }

        Device chosen = appendProvider(options, config, device);
        return new Opened(environment.createSession(modelPath.toString(), options), chosen);
    }

    private static Device appendProvider(OrtSession.SessionOptions options, Config config,
                                         Device device) {
        try {
            switch (device) {
                case CUDA -> {
                    // Every chunk has identical shapes, so paying once for an exhaustive
                    // convolution search is repaid from chunk two on.
                    OrtCUDAProviderOptions cuda = new OrtCUDAProviderOptions(config.deviceId);
                    cuda.add("cudnn_conv_algo_search", "EXHAUSTIVE");
                    cuda.add("do_copy_in_default_stream", "1");
                    options.addCUDA(cuda);
                    return Device.CUDA;
                }
                case TENSORRT -> {
                    OrtTensorRTProviderOptions trt =
                            new OrtTensorRTProviderOptions(config.deviceId);
                    trt.add("trt_fp16_enable", config.fp16 ? "1" : "0");
                    if (config.cacheDirectory != null && !config.cacheDirectory.isEmpty()) {
                        Files.createDirectories(Path.of(config.cacheDirectory));
                        trt.add("trt_engine_cache_enable", "1");
                        trt.add("trt_engine_cache_path", config.cacheDirectory);
                    }
                    options.addTensorrt(trt);
                    return Device.TENSORRT;
                }
                case DIRECTML -> {
                    // DirectML manages its own allocations; ONNX Runtime's memory pattern
                    // planner has to be off or the two fight over buffers.
                    options.setMemoryPatternOptimization(false);
                    options.addDirectML(config.deviceId);
                    return Device.DIRECTML;
                }
                case COREML -> {
                    options.addCoreML();
                    return Device.COREML;
                }
                case ROCM -> {
                    options.addROCM(config.deviceId);
                    return Device.ROCM;
                }
                default -> {
                    return Device.CPU;
                }
            }
        } catch (Exception error) {
            // A missing provider library should not stop the tool from running.
            System.err.printf("[warn] %s is unavailable (%s); falling back to CPU%n",
                    device, error.getMessage());
            return Device.CPU;
        }
    }
}
