# demucs-onnx (Java)

Demucs v4 stem separation as a Java 17 library plus a command line tool. The
ONNX Runtime Java bindings are the only dependency; the FFT, the spectrogram,
the overlap-add, the WAV codec and the resampler are all here.

## Build

```bash
cd java
mvn package
```

That produces `target/demucs-onnx-1.0.0.jar` (the library) and
`target/demucs-onnx-1.0.0-cli.jar` (a runnable fat jar with the runtime inside).

The native runtime is picked at build time, because the CPU and GPU artefacts
ship different copies of the native library:

```bash
mvn package                                    # CPU (and CoreML on macOS)
mvn -Donnxruntime.artifact=onnxruntime_gpu package   # CUDA / TensorRT
```

`-Donnxruntime.version=1.20.1` pins a different runtime release.

Check what you actually got:

```bash
java -jar target/demucs-onnx-1.0.0-cli.jar --devices
```

## Get the model

The graph is exported once with the Python tooling in this repository:

```bash
cd ../python
pip install -r requirements-export.txt
python tools/export_onnx.py --name htdemucs --out ../models
```

That produces `models/htdemucs.onnx` and `models/htdemucs.json`. The tool finds
them via `-m`, `$DEMUCS_ONNX_MODEL`, or `models/htdemucs.onnx` relative to the
working directory.

## Run

```bash
JAR=target/demucs-onnx-1.0.0-cli.jar

# four stems, best available device
java -jar $JAR song.wav -o separated

# explicit GPU, four chunks per inference call
java -jar $JAR song.wav -d cuda -b 4

# vocals plus everything else, 16-bit output
java -jar $JAR song.wav --two-stems vocals --format int16

# how fast is this machine?
java -jar $JAR --bench 60 -d cuda -b 8

java -jar $JAR --devices
java -jar $JAR --help
```

Input is WAV (PCM 8/16/24/32 or IEEE float, any sample rate, any channel
count — it is resampled and remixed as needed). For compressed formats, decode
first: `ffmpeg -i song.mp3 -ar 44100 -ac 2 song.wav`.

## Use it as a library

```xml
<dependency>
  <groupId>io.github.hsadeghi</groupId>
  <artifactId>demucs-onnx</artifactId>
  <version>1.0.0</version>
</dependency>
```

```java
Separator.Options options = new Separator.Options();
options.session.device = SessionFactory.Device.CUDA;
options.batch = 4;

try (Separator separator = new Separator(Path.of("models/htdemucs.onnx"), options)) {
    ModelConfig config = separator.config();
    AudioBuffer audio = SincResampler
            .resample(WavFile.read(Path.of("song.wav")), config.sampleRate())
            .remix(config.channels());

    separator.separate(audio.samples(), audio.frames(), (offset, count, block) -> {
        // block is [sources][channels][count], planar.
        // Spans arrive in order and never overlap.
    }, (done, total) -> System.err.printf("%d/%d%n", done, total));
}
```

`separateToArray()` is there when you would rather have the whole result at
once, laid out as `[sources][channels][samples]`.

## How it works

`torch.stft` and `torch.istft` have no ONNX equivalent — there is no ISTFT
operator at all — so the model is cut at the complex boundary:

| stage | where |
|---|---|
| STFT, CaC packing | `Spectrogram.java` (radix-2 real FFT in `RealFft.java`) |
| conv encoder → cross-domain transformer → conv decoder | ONNX Runtime |
| ISTFT, overlap-add, cross-fade | `Spectrogram.java`, `OverlapAdd.java` |

The graph takes `mix [B, 2, 343980]` and `mag [B, 4, 2048, 336]` and returns
`spec [B, 4, 4, 2048, 336]` and `wav [B, 4, 2, 343980]`; the host computes
`stem[s] = wav[s] + ISTFT(spec[s])`.

Three things differ from how upstream demucs runs the same model. None of
them made it faster -- measured on an RTX 4080, PyTorch on CUDA is about
20 % ahead and the two are level on the CPU -- but they are what lets it
run without PyTorch at all:

- **Batching.** Consecutive chunks go into one inference call. Upstream feeds
  chunks one at a time, which leaves a GPU idle between kernels.
- **Pipelining.** The next batch's spectrogram is built on a worker thread
  while the current batch is in the network.
- **Streaming.** Once a sample can no longer be touched by a later chunk it is
  written out and dropped, so peak memory is flat in track length.

The ISTFT reads the spectral branch straight out of ONNX Runtime's own output
buffer (`OnnxTensor.getFloatBuffer()`) rather than copying 44 MB per batch into
a Java array first — it does random access anyway, so there is nothing to gain
from the copy.

Nothing here changes the arithmetic: the chunk offsets, the triangular
cross-fade and the global normalisation are demucs' own, so the output matches
`apply_model(split=True, shifts=0)` to within float32 rounding.

## Tuning

| flag | effect |
|---|---|
| `-b/--batch` | chunks per inference call. The biggest single knob on a GPU; the default of 4 is conservative, try 8 or 16 if the VRAM is there. Leave it at 1 on CPU. |
| `--overlap` | 0.25 matches upstream. 0.1 cuts inference calls by about a fifth and is inaudible on most material; 0.0 is audibly worse at the seams. |
| `-t/--threads` | ONNX Runtime intra-op threads. The spectrogram runs on the common fork-join pool, which you can size with `-Djava.util.concurrent.ForkJoinPool.common.parallelism=N`. |
| `--fp16` | half precision for TensorRT. Pair it with an fp16 graph on CUDA or DirectML. |
| `--cache-dir` | TensorRT engine cache; the first run pays the build, later runs start immediately. |
| `--no-pipeline` | serialise the spectrogram and the network. Useful when profiling. |

Give the JVM room for the decoded track and the tensors:
`java -Xmx4g -jar ...` is enough for a full-length song at batch 8.

## Tests

```bash
mvn test
```

`DspTest` checks the FFT against a direct DFT, the spectrogram round trip
(>100 dB in the interior — the transform deliberately drops the Nyquist bin and
two frames at each edge, exactly as `HTDemucs._spec` does), that a batched
forward equals separate single calls, that cross-faded chunks sum back to
unity, and that the WAV codec and the resampler are sane. None of it needs a
model.

## Layout

```
src/main/java/io/github/hsadeghi/demucs/
  RealFft.java        radix-2 real FFT, numpy conventions
  Spectrogram.java    STFT/ISTFT with demucs' padding, batched and parallel
  OverlapAdd.java     sliding weighted overlap-add and the cross-fade window
  ModelConfig.java    geometry from the graph, stem names from the sidecar
  SessionFactory.java ONNX Runtime session and provider selection
  Separator.java      chunking, batching, pipelining, streaming
  StemSink.java       where finalised output goes
  audio/
    AudioBuffer.java    planar float32 audio
    WavFile.java        RIFF/WAVE reading
    WavWriter.java      incremental RIFF/WAVE writing
    SincResampler.java  windowed-sinc rate conversion
  cli/Main.java       command line
```
