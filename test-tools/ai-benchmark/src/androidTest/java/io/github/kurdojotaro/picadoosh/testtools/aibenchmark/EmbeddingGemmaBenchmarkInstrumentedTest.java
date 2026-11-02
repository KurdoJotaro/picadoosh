package io.github.kurdojotaro.picadoosh.testtools.aibenchmark;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Build;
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
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class EmbeddingGemmaBenchmarkInstrumentedTest {
    private static final List<QueryMode> QUERY_MODES = List.of(
            new QueryMode("raw_text_no_prefix", ""),
            new QueryMode("litert_lm_guide_search_query", "task: search query | text: "),
            new QueryMode("model_card_search_query", "task: search result | query: "));
    private static final double MIN_TR_RECALL_AT_5 = 0.70;
    private static final double MIN_TR_RECALL_AT_10 = 0.85;
    private static final double MIN_CATEGORY_RECALL_AT_5 = 0.50;

    @Test
    public void cpuTurkishAndEnglishControlRetrieval() throws Throwable {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        BenchmarkModelPolicy.Verification verification = BenchmarkModelPolicy.verify(context);
        assertEquals("Exact model artifact was not verified", BenchmarkModelPolicy.Verification.VERIFIED, verification);

        List<Scene> scenes = readScenes(context);
        List<Query> queries = readQueries(context);
        assertEquals(36, scenes.size());
        assertEquals(60, queries.size());

        File rendered = new File(context.getCacheDir(), "m0-04-eg2-scenes");
        deleteRecursively(rendered);
        assertTrue(rendered.mkdirs());
        File report = new File(context.getExternalFilesDir("reports"), "m0-04-embeddinggemma-cpu.json");
        File cache = new File(context.getCodeCacheDir(), "m0-04-eg2-runtime");
        if (!cache.isDirectory() && !cache.mkdirs()) throw new IllegalStateException("Cannot create runtime cache");

        JSONObject output = baseReport();
        long loadMillis = -1;
        List<Long> imageMillis = new ArrayList<>();
        Map<String, List<Long>> trQueryMillis = new LinkedHashMap<>();
        Map<String, List<Long>> enQueryMillis = new LinkedHashMap<>();
        for (QueryMode mode : QUERY_MODES) {
            trQueryMillis.put(mode.id, new ArrayList<>());
            enQueryMillis.put(mode.id, new ArrayList<>());
        }
        int pssBeforeKb = totalPssKb();
        int pssAfterLoadKb = -1;
        int pssAfterImagesKb = -1;

        try {
            SyntheticSceneRenderer renderer = new SyntheticSceneRenderer();
            Map<String, File> imageFiles = new LinkedHashMap<>();
            for (Scene scene : scenes) {
                File image = new File(rendered, scene.id + ".jpg");
                renderer.render(scene.id, image);
                imageFiles.put(scene.id, image);
            }

            int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
            Backend.CPU cpu = new Backend.CPU(threads, null);
            EmbeddingEngineConfig config = new EmbeddingEngineConfig(
                    BenchmarkModelPolicy.expectedModelFile(context).getAbsolutePath(),
                    cpu,
                    cpu,
                    null,
                    cache.getAbsolutePath(),
                    null,
                    128,
                    70);
            EmbeddingOptions options = new EmbeddingOptions(
                    true,
                    true,
                    BenchmarkModelPolicy.OUTPUT_DIMENSION,
                    70);

            Map<String, float[]> sceneVectors = new LinkedHashMap<>();
            EmbeddingEngine engine = new EmbeddingEngine(config);
            boolean initialized = false;
            try {
                long start = SystemClock.elapsedRealtime();
                engine.initialize();
                initialized = true;
                loadMillis = SystemClock.elapsedRealtime() - start;
                pssAfterLoadKb = totalPssKb();

                for (Scene scene : scenes) {
                    byte[] bytes = Files.readAllBytes(imageFiles.get(scene.id).toPath());
                    long imageStart = SystemClock.elapsedRealtime();
                    float[] vector = engine.computeEmbedding(
                            Collections.singletonList(new InputData.Image(bytes)), options).getEmbedding();
                    imageMillis.add(SystemClock.elapsedRealtime() - imageStart);
                    validateVector(vector);
                    sceneVectors.put(scene.id, vector);
                }
                pssAfterImagesKb = totalPssKb();

                List<ModeResult> modeResults = new ArrayList<>();
                output.put("status", "COMPLETED");
                JSONObject modesJson = new JSONObject();
                for (QueryMode mode : QUERY_MODES) {
                    List<Judgement> tr = new ArrayList<>();
                    List<Judgement> en = new ArrayList<>();
                    for (Query query : queries) {
                        long trStart = SystemClock.elapsedRealtime();
                        float[] trVector = engine.computeEmbedding(
                                Collections.singletonList(new InputData.Text(mode.apply(query.tr))), options)
                                .getEmbedding();
                        trQueryMillis.get(mode.id).add(SystemClock.elapsedRealtime() - trStart);
                        validateVector(trVector);
                        tr.add(new Judgement(query, rank(trVector, sceneVectors)));

                        long enStart = SystemClock.elapsedRealtime();
                        float[] enVector = engine.computeEmbedding(
                                Collections.singletonList(new InputData.Text(mode.apply(query.en))), options)
                                .getEmbedding();
                        enQueryMillis.get(mode.id).add(SystemClock.elapsedRealtime() - enStart);
                        validateVector(enVector);
                        en.add(new Judgement(query, rank(enVector, sceneVectors)));
                    }

                    Metrics trMetrics = Metrics.calculate(tr);
                    Metrics enMetrics = Metrics.calculate(en);
                    Map<String, Metrics> categoryMetrics = byCategory(tr);
                    boolean gatePass = qualityGatePass(trMetrics, categoryMetrics);
                    ModeResult modeResult = new ModeResult(mode, trMetrics, enMetrics, categoryMetrics, gatePass);
                    modeResults.add(modeResult);
                    modesJson.put(mode.id, modeResult.toJson(
                            trQueryMillis.get(mode.id), enQueryMillis.get(mode.id)));
                }
                ModeResult selected = selectMode(modeResults);
                output.put("query_modes", modesJson);
                output.put("selected_query_mode", selected.mode.id);
                output.put("selection_policy", "max_tr_recall5_then_recall10_then_mrr_then_ndcg10_then_id");
                output.put("quality_gate_pass", selected.gatePass);
            } finally {
                if (initialized) engine.close();
            }
        } catch (Throwable failure) {
            output.put("status", "FAILED");
            output.put("failure_type", failure.getClass().getName());
            output.put("failure_message", String.valueOf(failure.getMessage()));
            throw failure;
        } finally {
            output.put("model_load_ms", loadMillis);
            output.put("image_latency_ms", latencyJson(imageMillis));
            output.put("pss_before_kb", pssBeforeKb);
            output.put("pss_after_load_kb", pssAfterLoadKb);
            output.put("pss_after_images_kb", pssAfterImagesKb);
            writeJsonAtomically(report, output);
            deleteRecursively(rendered);
        }

        JSONObject selected = output.getJSONObject("query_modes")
                .getJSONObject(output.getString("selected_query_mode"));
        JSONObject tr = selected.getJSONObject("turkish");
        assertTrue("Turkish Recall@5 below provisional gate", tr.getDouble("recall_at_5") >= MIN_TR_RECALL_AT_5);
        assertTrue("Turkish Recall@10 below provisional gate", tr.getDouble("recall_at_10") >= MIN_TR_RECALL_AT_10);
        assertTrue("At least one category is below the provisional gate", output.getBoolean("quality_gate_pass"));
    }

    private static JSONObject baseReport() throws Exception {
        JSONObject output = new JSONObject();
        output.put("schema", 2);
        output.put("candidate", "EmbeddingGemma 2 text-vision 440M");
        output.put("model_revision", "e301f74d5551b0c2641bd5cb4652a76239d5c5f8");
        output.put("model_sha256", BenchmarkModelPolicy.MODEL_SHA256);
        output.put("runtime_version", BenchmarkModelPolicy.RUNTIME_VERSION);
        output.put("runtime_aar_sha256", BenchmarkModelPolicy.RUNTIME_AAR_SHA256);
        output.put("backend", "CPU");
        output.put("embedding_dimension", BenchmarkModelPolicy.OUTPUT_DIMENSION);
        output.put("normalize", true);
        output.put("insert_special_tokens", true);
        output.put("vision_tokens_per_image", 70);
        output.put("query_modes_tested", QUERY_MODES.size());
        output.put("english_control_semantics", "gold English phrasing; not an offline TR-to-EN translator result");
        output.put("prefix_source_conflict", "LiteRT-LM guide, model card, and raw multimodal example differ; all are measured");
        output.put("device_manufacturer", Build.MANUFACTURER);
        output.put("device_model", Build.MODEL);
        output.put("sdk_int", Build.VERSION.SDK_INT);
        return output;
    }

    private static List<Scene> readScenes(Context context) throws Exception {
        List<Scene> result = new ArrayList<>();
        for (String[] row : readTsv(context, "M0-04_BENCHMARK_SCENES.tsv", 4)) {
            result.add(new Scene(row[0], row[1]));
        }
        return result;
    }

    private static List<Query> readQueries(Context context) throws Exception {
        List<Query> result = new ArrayList<>();
        for (String[] row : readTsv(context, "M0-04_BENCHMARK_QUERIES.tsv", 6)) {
            if (!"GOLD_DEFINED".equals(row[5])) throw new IllegalArgumentException("Undefined gold row");
            result.add(new Query(row[0], row[1], row[2], row[3],
                    new LinkedHashSet<>(Arrays.asList(row[4].split(";")))));
        }
        return result;
    }

    private static List<String[]> readTsv(Context context, String name, int columns) throws Exception {
        List<String[]> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open(name), StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            if (line == null) throw new IllegalArgumentException("Missing TSV header");
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] row = line.split("\\t", -1);
                if (row.length != columns) throw new IllegalArgumentException("Malformed TSV row in " + name);
                result.add(row);
            }
        }
        return result;
    }

    private static void validateVector(float[] vector) {
        assertEquals(BenchmarkModelPolicy.OUTPUT_DIMENSION, vector.length);
        double sumSquares = 0;
        for (float value : vector) {
            assertTrue("Non-finite embedding value", Float.isFinite(value));
            sumSquares += value * (double) value;
        }
        double norm = Math.sqrt(sumSquares);
        assertTrue("Embedding was not L2 normalized: " + norm, Math.abs(norm - 1.0) <= 0.002);
    }

    private static List<String> rank(float[] query, Map<String, float[]> scenes) {
        List<Scored> scored = new ArrayList<>();
        for (Map.Entry<String, float[]> entry : scenes.entrySet()) {
            double score = 0;
            float[] item = entry.getValue();
            for (int i = 0; i < query.length; i++) score += query[i] * (double) item[i];
            scored.add(new Scored(entry.getKey(), score));
        }
        scored.sort(Comparator.comparingDouble((Scored value) -> value.score).reversed()
                .thenComparing(value -> value.id));
        List<String> result = new ArrayList<>();
        for (Scored item : scored) result.add(item.id);
        return result;
    }

    private static Map<String, Metrics> byCategory(List<Judgement> judgements) {
        Map<String, List<Judgement>> grouped = new LinkedHashMap<>();
        for (Judgement judgement : judgements) {
            grouped.computeIfAbsent(judgement.query.category, ignored -> new ArrayList<>()).add(judgement);
        }
        Map<String, Metrics> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<Judgement>> entry : grouped.entrySet()) {
            result.put(entry.getKey(), Metrics.calculate(entry.getValue()));
        }
        return result;
    }

    private static boolean qualityGatePass(Metrics overall, Map<String, Metrics> categories) {
        if (overall.recall5 < MIN_TR_RECALL_AT_5 || overall.recall10 < MIN_TR_RECALL_AT_10) return false;
        for (Metrics metric : categories.values()) if (metric.recall5 < MIN_CATEGORY_RECALL_AT_5) return false;
        return true;
    }

    private static ModeResult selectMode(List<ModeResult> modes) {
        if (modes.isEmpty()) throw new IllegalArgumentException("No query modes");
        return Collections.max(modes, Comparator
                .comparingDouble((ModeResult value) -> value.turkish.recall5)
                .thenComparingDouble(value -> value.turkish.recall10)
                .thenComparingDouble(value -> value.turkish.mrr)
                .thenComparingDouble(value -> value.turkish.ndcg10)
                .thenComparing(value -> value.mode.id, Comparator.reverseOrder()));
    }

    private static JSONObject latencyJson(List<Long> values) throws Exception {
        JSONObject result = new JSONObject();
        if (values.isEmpty()) {
            result.put("count", 0);
            return result;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        long sum = 0;
        for (long value : sorted) sum += value;
        result.put("count", sorted.size());
        result.put("mean", sum / (double) sorted.size());
        result.put("median", percentile(sorted, 0.50));
        result.put("p95", percentile(sorted, 0.95));
        result.put("min", sorted.get(0));
        result.put("max", sorted.get(sorted.size() - 1));
        return result;
    }

    private static long percentile(List<Long> sorted, double fraction) {
        int index = Math.min(sorted.size() - 1, Math.max(0, (int) Math.ceil(sorted.size() * fraction) - 1));
        return sorted.get(index);
    }

    private static int totalPssKb() {
        Debug.MemoryInfo info = new Debug.MemoryInfo();
        Debug.getMemoryInfo(info);
        return info.getTotalPss();
    }

    private static void writeJsonAtomically(File target, JSONObject value) throws Exception {
        File parent = target.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) throw new IllegalStateException("Cannot create report directory");
        File partial = new File(parent, target.getName() + ".partial");
        try (FileOutputStream stream = new FileOutputStream(partial)) {
            stream.write(value.toString(2).getBytes(StandardCharsets.UTF_8));
            stream.getFD().sync();
        }
        if (target.exists() && !target.delete()) throw new IllegalStateException("Cannot replace old benchmark report");
        if (!partial.renameTo(target)) throw new IllegalStateException("Cannot publish benchmark report");
    }

    private static void deleteRecursively(File file) {
        if (!file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteRecursively(child);
        if (!file.delete()) throw new IllegalStateException("Cannot delete synthetic cache file: " + file.getName());
    }

    private record Scene(String id, String category) {}
    private record Query(String id, String category, String tr, String en, Set<String> relevant) {}
    private record Scored(String id, double score) {}
    private record Judgement(Query query, List<String> ranked) {}
    private record QueryMode(String id, String prefix) {
        String apply(String text) {
            String trimmed = text.trim();
            return prefix.isEmpty() ? trimmed : prefix + trimmed;
        }
    }

    private record ModeResult(
            QueryMode mode,
            Metrics turkish,
            Metrics english,
            Map<String, Metrics> categories,
            boolean gatePass) {
        JSONObject toJson(List<Long> turkishLatency, List<Long> englishLatency) throws Exception {
            JSONObject value = new JSONObject();
            value.put("prefix", mode.prefix);
            value.put("turkish", turkish.toJson());
            value.put("english_control", english.toJson());
            JSONObject categoryJson = new JSONObject();
            for (Map.Entry<String, Metrics> entry : categories.entrySet()) {
                categoryJson.put(entry.getKey(), entry.getValue().toJson());
            }
            value.put("turkish_by_category", categoryJson);
            value.put("turkish_query_latency_ms", latencyJson(turkishLatency));
            value.put("english_query_latency_ms", latencyJson(englishLatency));
            value.put("quality_gate_pass", gatePass);
            return value;
        }
    }

    private static final class Metrics {
        final double recall1;
        final double recall5;
        final double recall10;
        final double mrr;
        final double ndcg10;

        Metrics(double recall1, double recall5, double recall10, double mrr, double ndcg10) {
            this.recall1 = recall1; this.recall5 = recall5; this.recall10 = recall10;
            this.mrr = mrr; this.ndcg10 = ndcg10;
        }

        static Metrics calculate(List<Judgement> rows) {
            if (rows.isEmpty()) throw new IllegalArgumentException("No benchmark rows");
            double r1 = 0, r5 = 0, r10 = 0, reciprocal = 0, ndcg = 0;
            for (Judgement row : rows) {
                r1 += recall(row, 1); r5 += recall(row, 5); r10 += recall(row, 10);
                int first = firstRelevant(row);
                reciprocal += first < 0 ? 0 : 1.0 / (first + 1);
                ndcg += ndcg(row, 10);
            }
            int n = rows.size();
            return new Metrics(r1 / n, r5 / n, r10 / n, reciprocal / n, ndcg / n);
        }

        JSONObject toJson() throws Exception {
            JSONObject value = new JSONObject();
            value.put("recall_at_1", recall1); value.put("recall_at_5", recall5);
            value.put("recall_at_10", recall10); value.put("mrr", mrr); value.put("ndcg_at_10", ndcg10);
            return value;
        }

        private static double recall(Judgement row, int k) {
            int found = 0;
            for (String id : row.ranked.subList(0, Math.min(k, row.ranked.size()))) if (row.query.relevant.contains(id)) found++;
            return found / (double) row.query.relevant.size();
        }

        private static int firstRelevant(Judgement row) {
            for (int i = 0; i < row.ranked.size(); i++) if (row.query.relevant.contains(row.ranked.get(i))) return i;
            return -1;
        }

        private static double ndcg(Judgement row, int k) {
            double actual = 0;
            for (int i = 0; i < Math.min(k, row.ranked.size()); i++) if (row.query.relevant.contains(row.ranked.get(i))) actual += 1.0 / log2(i + 2);
            double ideal = 0;
            for (int i = 0; i < Math.min(k, row.query.relevant.size()); i++) ideal += 1.0 / log2(i + 2);
            return ideal == 0 ? 0 : actual / ideal;
        }

        private static double log2(double value) { return Math.log(value) / Math.log(2); }
    }
}
