package io.github.kurdojotaro.picadoosh.testtools.aibenchmark;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Debug;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.EmbeddingEngine;
import com.google.ai.edge.litertlm.EmbeddingEngineConfig;
import com.google.ai.edge.litertlm.EmbeddingOptions;
import com.google.ai.edge.litertlm.InputData;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Test-only, open-license photo evaluation. Files are supplied to this isolated app, never to Picadoosh. */
@RunWith(AndroidJUnit4.class)
public final class RealPhotoEvaluationInstrumentedTest {
    private static final String PREFIX = "task: search result | query: ";
    private static final List<QueryPair> QUERIES = List.of(
            new QueryPair("cat", "kedi", "cat"),
            new QueryPair("dog", "köpek", "dog"),
            new QueryPair("car", "araba", "car"),
            new QueryPair("bus", "otobüs", "bus"),
            new QueryPair("pizza", "pizza", "pizza"),
            new QueryPair("cake", "pasta", "cake"),
            new QueryPair("tv", "televizyon", "television"),
            new QueryPair("mountain", "dağ", "mountain"),
            new QueryPair("beach", "sahil", "beach"),
            new QueryPair("building", "bina", "building"),
            new QueryPair("forest", "orman", "forest"),
            new QueryPair("document", "belge", "document"),
            new QueryPair("screenshot", "ekran görüntüsü", "screenshot"),
            new QueryPair("black_cat", "siyah kedi", "black cat"),
            new QueryPair("white_dog", "beyaz köpek", "white dog"));

    @Test
    public void pinnedModelRanksOpenLicensePhotosAndMeasuresPerformance() throws Throwable {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(BenchmarkModelPolicy.Verification.VERIFIED, BenchmarkModelPolicy.verify(context));
        File imageDir = new File(context.getExternalFilesDir("eval"), "images");
        List<Photo> photos = loadManifest(context, imageDir);
        assertEquals(33, photos.size());
        File report = new File(context.getExternalFilesDir("reports"), "ai-evaluation-real-photos-v1.json");
        JSONObject output = new JSONObject();
        output.put("schema", 1);
        output.put("scope", "33 curated open-license evaluation images; not a personal archive or production acceptance");
        output.put("model_sha256", BenchmarkModelPolicy.MODEL_SHA256);
        output.put("image_count", photos.size());
        output.put("pss_before_kb", pssKb());

        try {
            File runtimeCache = new File(context.getCodeCacheDir(), "real-photo-evaluation-runtime");
            assertTrue(runtimeCache.isDirectory() || runtimeCache.mkdirs());
            int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
            Backend.CPU cpu = new Backend.CPU(threads, null);
            EmbeddingEngineConfig config = new EmbeddingEngineConfig(
                    BenchmarkModelPolicy.expectedModelFile(context).getAbsolutePath(), cpu, cpu,
                    null, runtimeCache.getAbsolutePath(), null, 128, 70);
            EmbeddingOptions options = new EmbeddingOptions(true, true, BenchmarkModelPolicy.OUTPUT_DIMENSION, 70);
            EmbeddingEngine engine = new EmbeddingEngine(config);
            boolean initialized = false;
            try {
                long started = SystemClock.elapsedRealtime();
                engine.initialize();
                initialized = true;
                output.put("load_ms", SystemClock.elapsedRealtime() - started);
                output.put("pss_after_load_kb", pssKb());

                Map<String, float[]> imageVectors = new LinkedHashMap<>();
                JSONArray imageTimes = new JSONArray();
                for (Photo photo : photos) {
                    byte[] encoded = Files.readAllBytes(photo.file.toPath());
                    assertEquals("Fixture checksum changed: " + photo.id, photo.sha256, sha256(encoded));
                    byte[] prepared = prepareLikeProduct(encoded);
                    long start = SystemClock.elapsedRealtime();
                    float[] vector = engine.computeEmbedding(List.of(new InputData.Image(prepared)), options)
                            .getEmbedding();
                    imageTimes.put(SystemClock.elapsedRealtime() - start);
                    validate(vector);
                    imageVectors.put(photo.id, vector);
                }
                output.put("image_embedding_ms", imageTimes);
                output.put("pss_after_images_kb", pssKb());

                JSONArray queries = new JSONArray();
                for (QueryPair pair : QUERIES) {
                    queries.put(evaluateQuery(engine, options, pair.label, "tr", pair.tr, photos, imageVectors));
                    queries.put(evaluateQuery(engine, options, pair.label, "en", pair.en, photos, imageVectors));
                }
                queries.put(evaluateQuery(engine, options, "none", "tr", "uzay mekiği", photos, imageVectors));
                queries.put(evaluateQuery(engine, options, "none", "en", "space shuttle", photos, imageVectors));
                output.put("queries", queries);
                output.put("prototype_checks", prototypeChecks(photos, imageVectors));
                output.put("reused_vector_dot_10000_ms", repeatedVectorDotMillis(imageVectors));
                output.put("status", "COMPLETED");
            } finally {
                if (initialized) engine.close();
            }
        } catch (Throwable failure) {
            output.put("status", "FAILED");
            output.put("failure_type", failure.getClass().getName());
            throw failure;
        } finally {
            writeReport(report, output);
        }
    }

    private static JSONObject evaluateQuery(
            EmbeddingEngine engine, EmbeddingOptions options, String label, String language,
            String queryText, List<Photo> photos, Map<String, float[]> vectors) throws Exception {
        long started = SystemClock.elapsedRealtime();
        float[] query = engine.computeEmbedding(List.of(new InputData.Text(PREFIX + queryText)), options)
                .getEmbedding();
        long embeddingMs = SystemClock.elapsedRealtime() - started;
        validate(query);
        started = SystemClock.elapsedRealtime();
        List<Scored> ranked = rank(query, vectors);
        long rankingMs = SystemClock.elapsedRealtime() - started;
        int relevantTotal = 0;
        for (Photo photo : photos) if (photo.labels.contains(label)) relevantTotal++;
        int relevant5 = 0;
        int relevant10 = 0;
        int first = -1;
        JSONArray top = new JSONArray();
        for (int index = 0; index < Math.min(10, ranked.size()); index++) {
            Scored item = ranked.get(index);
            boolean relevant = labelFor(photos, item.id).contains(label);
            if (relevant && index < 5) relevant5++;
            if (relevant) relevant10++;
            if (relevant && first < 0) first = index + 1;
            top.put(new JSONObject().put("id", item.id).put("score", item.score).put("relevant", relevant));
        }
        return new JSONObject()
                .put("label", label).put("language", language).put("text", queryText)
                .put("gold_count", relevantTotal).put("precision_at_5", relevant5 / 5.0)
                .put("recall_at_5", relevantTotal == 0 ? JSONObject.NULL : relevant5 / (double) relevantTotal)
                .put("recall_at_10", relevantTotal == 0 ? JSONObject.NULL : relevant10 / (double) relevantTotal)
                .put("reciprocal_rank", first < 0 ? 0.0 : 1.0 / first)
                .put("embedding_ms", embeddingMs).put("ranking_ms", rankingMs)
                .put("top_10", top);
    }

    private static JSONArray prototypeChecks(List<Photo> photos, Map<String, float[]> vectors) throws Exception {
        JSONArray checks = new JSONArray();
        Map<String, String> negativeLabels = Map.of(
                "cat", "dog", "dog", "cat", "car", "cat", "pizza", "cake", "forest", "mountain");
        for (String label : List.of("cat", "dog", "car", "pizza", "forest")) {
            Photo seed = null;
            Photo rejectedSeed = null;
            for (Photo photo : photos) {
                if (photo.labels.contains(label) && photo.split.equals("calibration")) { seed = photo; break; }
            }
            if (seed == null) continue;
            for (Photo photo : photos) {
                if (photo.labels.contains(negativeLabels.get(label)) && !photo.labels.contains(label)
                        && photo.split.equals("calibration")) { rejectedSeed = photo; break; }
            }
            if (rejectedSeed == null) continue;
            List<Scored> ranked = rank(vectors.get(seed.id), vectors);
            JSONArray top = new JSONArray();
            for (Scored item : ranked) {
                if (item.id.equals(seed.id) || item.id.equals(rejectedSeed.id)) continue;
                Photo photo = find(photos, item.id);
                if (!photo.split.equals("test")) continue;
                boolean match = photo.labels.contains(label);
                top.put(new JSONObject().put("id", item.id).put("score", item.score).put("relevant", match));
                if (top.length() == 10) break;
            }
            List<Scored> relative = new ArrayList<>();
            for (Photo photo : photos) {
                if (!photo.split.equals("test") || photo.id.equals(seed.id) || photo.id.equals(rejectedSeed.id)) continue;
                float[] candidate = vectors.get(photo.id);
                double positive = dot(candidate, vectors.get(seed.id));
                double negative = dot(candidate, vectors.get(rejectedSeed.id));
                relative.add(new Scored(photo.id, positive - Math.max(negative, 0.0)));
            }
            relative.sort(Comparator.comparingDouble((Scored item) -> item.score).reversed().thenComparing(item -> item.id));
            JSONArray currentTop = new JSONArray();
            JSONArray abstainedTop = new JSONArray();
            int eligible = 0;
            for (Scored item : relative) {
                boolean match = labelFor(photos, item.id).contains(label);
                if (currentTop.length() < 5) {
                    currentTop.put(new JSONObject().put("id", item.id).put("score", item.score).put("relevant", match));
                }
                if (item.score > 0) {
                    eligible++;
                    if (abstainedTop.length() < 5) {
                        abstainedTop.put(new JSONObject().put("id", item.id).put("score", item.score).put("relevant", match));
                    }
                }
            }
            checks.put(new JSONObject().put("label", label).put("seed_id", seed.id)
                    .put("negative_seed_id", rejectedSeed.id)
                    .put("positive_only_precision_at_5", precision(top, 5)).put("positive_top_10", top)
                    .put("current_relative_precision_at_5", precision(currentTop, 5))
                    .put("abstained_precision_at_5", precision(abstainedTop, 5))
                    .put("eligible_count", eligible).put("current_top_5", currentTop)
                    .put("abstained_top_5", abstainedTop));
        }
        return checks;
    }

    private static double precision(JSONArray top, int count) throws Exception {
        int match = 0;
        for (int i = 0; i < Math.min(count, top.length()); i++) if (top.getJSONObject(i).getBoolean("relevant")) match++;
        return match / (double) count;
    }

    // This isolates 10k cosine operations; it is not a production index or end-to-end search timer.
    private static long repeatedVectorDotMillis(Map<String, float[]> vectors) {
        float[][] all = vectors.values().toArray(new float[0][]);
        float[] query = all[0];
        double best = Double.NEGATIVE_INFINITY;
        long start = SystemClock.elapsedRealtimeNanos();
        for (int row = 0; row < 10_000; row++) {
            float[] vector = all[row % all.length];
            best = Math.max(best, dot(query, vector));
        }
        if (!Double.isFinite(best)) throw new IllegalStateException("Non-finite score");
        return (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000;
    }

    private static List<Scored> rank(float[] query, Map<String, float[]> vectors) {
        List<Scored> result = new ArrayList<>();
        for (Map.Entry<String, float[]> entry : vectors.entrySet()) {
            result.add(new Scored(entry.getKey(), dot(query, entry.getValue())));
        }
        result.sort(Comparator.comparingDouble((Scored item) -> item.score).reversed().thenComparing(item -> item.id));
        return result;
    }

    private static double dot(float[] left, float[] right) {
        double sum = 0;
        for (int i = 0; i < left.length; i++) sum += left[i] * right[i];
        return sum;
    }

    private static void validate(float[] values) {
        assertEquals(BenchmarkModelPolicy.OUTPUT_DIMENSION, values.length);
        double norm = 0;
        for (float value : values) {
            assertTrue(Float.isFinite(value));
            norm += value * value;
        }
        assertTrue("Embedding is not normalized", Math.abs(Math.sqrt(norm) - 1.0) < 0.002);
    }

    private static byte[] prepareLikeProduct(byte[] encoded) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(encoded, 0, encoded.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IllegalArgumentException("Invalid photo");
        int sample = 1;
        while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded = BitmapFactory.decodeByteArray(encoded, 0, encoded.length, options);
        if (decoded == null) throw new IllegalArgumentException("Photo decode failed");
        Bitmap rgb = decoded;
        try {
            if (decoded.hasAlpha()) {
                rgb = Bitmap.createBitmap(decoded.getWidth(), decoded.getHeight(), Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(rgb);
                canvas.drawColor(Color.WHITE);
                canvas.drawBitmap(decoded, 0f, 0f, null);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!rgb.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw new IllegalArgumentException("JPEG failed");
            return out.toByteArray();
        } finally {
            if (rgb != decoded) rgb.recycle();
            decoded.recycle();
        }
    }

    private static List<Photo> loadManifest(Context context, File images) throws Exception {
        List<Photo> result = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open("AI_EVALUATION_DATASET_v1.tsv"), StandardCharsets.UTF_8))) {
            assertEquals("id\tfilename\tlabels\tset\tlicense\tsource_url\tsha256", reader.readLine());
            String line;
            while ((line = reader.readLine()) != null) {
                String[] columns = line.split("\t", -1);
                assertEquals(7, columns.length);
                assertTrue(ids.add(columns[0]));
                assertTrue(columns[1].matches("[A-Za-z0-9_-]+\\.(jpg|png)"));
                assertTrue(columns[3].equals("calibration") || columns[3].equals("test"));
                assertTrue(columns[4].equals("CC BY 2.0") || columns[4].equals("CC0")
                        || columns[4].equals("Public domain"));
                File file = new File(images, columns[1]);
                assertTrue("Missing evaluation photo: " + columns[0], file.isFile());
                result.add(new Photo(columns[0], file, new LinkedHashSet<>(Arrays.asList(columns[2].split(";"))),
                        columns[3], columns[6]));
            }
        }
        return result;
    }

    private static Photo find(List<Photo> photos, String id) {
        for (Photo photo : photos) if (photo.id.equals(id)) return photo;
        throw new IllegalArgumentException("Unknown photo id");
    }

    private static Set<String> labelFor(List<Photo> photos, String id) { return find(photos, id).labels; }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder result = new StringBuilder();
        for (byte b : digest) result.append(String.format("%02X", b & 0xff));
        return result.toString();
    }

    private static int pssKb() {
        Debug.MemoryInfo info = new Debug.MemoryInfo();
        Debug.getMemoryInfo(info);
        return info.getTotalPss();
    }

    private static void writeReport(File file, JSONObject report) throws Exception {
        File parent = file.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) throw new IllegalStateException("No report dir");
        File temporary = new File(parent, file.getName() + ".partial");
        try (FileOutputStream stream = new FileOutputStream(temporary)) {
            stream.write(report.toString(2).getBytes(StandardCharsets.UTF_8));
            stream.getFD().sync();
        }
        if (file.exists() && !file.delete()) throw new IllegalStateException("Cannot replace old report");
        if (!temporary.renameTo(file)) throw new IllegalStateException("Cannot publish report");
    }

    private record QueryPair(String label, String tr, String en) {}
    private record Photo(String id, File file, Set<String> labels, String split, String sha256) {}
    private record Scored(String id, double score) {}
}
