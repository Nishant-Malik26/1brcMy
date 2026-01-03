import java.io.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

public class Main {

    private static final int CHUNK_SIZE = 256 * 1024 * 1024; // 256MB

    public static void main(String[] args) throws Exception {

        Instant start = Instant.now();
        System.out.println("Started...");

        Path path = Path.of("..", "..", "1brc", "1brc", "measurements.txt");

        int threads = Runtime.getRuntime().availableProcessors();
        ExecutorService pool = Executors.newFixedThreadPool(threads);

        List<Future<Map<String, WeatherStation>>> futures = new ArrayList<>();

        // ❗ DO NOT use try-with-resources here
        FileChannel channel = FileChannel.open(path, StandardOpenOption.READ);

        long fileSize = channel.size();

        // ---------- SUBMIT PARSING TASKS ----------
        for (long pos = 0; pos < fileSize; pos += CHUNK_SIZE) {
            long startPos = pos;
            long mapSize = Math.min(CHUNK_SIZE, fileSize - pos);

            futures.add(pool.submit(() ->
                    parseChunk(channel, startPos, mapSize)));
        }

        // ---------- MERGE RESULTS ----------
        Map<String, WeatherStation> result = new HashMap<>();

        for (Future<Map<String, WeatherStation>> f : futures) {
            Map<String, WeatherStation> local = f.get();
            for (WeatherStation ws : local.values()) {
                result.merge(ws.name, ws, WeatherStation::merge);
            }
        }

        // ---------- CLEANUP (NOW SAFE) ----------
        channel.close();
        pool.shutdown();

        // ---------- OUTPUT ----------
        try (BufferedWriter out = Files.newBufferedWriter(
                Path.of("output.txt"),
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING)) {

            out.write("{ ");
            boolean first = true;

            for (String key : new TreeSet<>(result.keySet())) {
                if (!first) out.write(", ");
                first = false;

                WeatherStation w = result.get(key);
                double mean = w.sum / w.count;

                out.write(String.format(
                        "%s=%.1f/%.1f/%.1f",
                        w.name, w.min, mean, w.max
                ));
            }

            out.write(" }");
        }

        System.out.println("Total time (ms): " +
                Duration.between(start, Instant.now()).toMillis());
    }

    // ------------------------------------------------------------

    private static Map<String, WeatherStation> parseChunk(
            FileChannel channel, long start, long size) throws IOException {

        Map<String, WeatherStation> map = new HashMap<>();

        MappedByteBuffer buf =
                channel.map(FileChannel.MapMode.READ_ONLY, start, size);

        byte[] line = new byte[128];
        int len = 0;

        // Skip partial line at chunk start
        if (start != 0) {
            while (buf.hasRemaining() && buf.get() != '\n') ;
        }

        while (buf.hasRemaining()) {
            byte b = buf.get();

            if (b == '\n') {
                processLine(line, len, map);
                len = 0;
            } else {
                if (len == line.length) {
                    line = Arrays.copyOf(line, line.length * 2);
                }
                line[len++] = b;
            }
        }

        if (len > 0) {
            processLine(line, len, map);
        }

        return map;
    }

    // ------------------------------------------------------------

    private static void processLine(byte[] buf, int len,
                                    Map<String, WeatherStation> map) {

        if (len == 0) return;

        int i = 0;
        while (buf[i] != ';') i++;

        String name = new String(buf, 0, i);
        i++;

        boolean neg = false;
        if (buf[i] == '-') {
            neg = true;
            i++;
        }

        int intPart = 0;
        while (buf[i] != '.') {
            intPart = intPart * 10 + (buf[i++] - '0');
        }

        int frac = buf[++i] - '0';
        double val = intPart + frac / 10.0;
        if (neg) val = -val;

        map.computeIfAbsent(name, WeatherStation::new)
                .accept(val);
    }

    // ------------------------------------------------------------

    static class WeatherStation {
        String name;
        int count;
        double sum;
        double min = Double.MAX_VALUE;
        double max = Double.MIN_VALUE;

        WeatherStation(String name) {
            this.name = name;
        }

        void accept(double v) {
            count++;
            sum += v;
            min = Math.min(min, v);
            max = Math.max(max, v);
        }

        static WeatherStation merge(WeatherStation a, WeatherStation b) {
            a.count += b.count;
            a.sum += b.sum;
            a.min = Math.min(a.min, b.min);
            a.max = Math.max(a.max, b.max);
            return a;
        }
    }
}
