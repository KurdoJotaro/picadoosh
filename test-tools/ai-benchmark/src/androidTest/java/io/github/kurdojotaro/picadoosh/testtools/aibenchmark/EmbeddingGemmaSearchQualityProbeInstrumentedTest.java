package io.github.kurdojotaro.picadoosh.testtools.aibenchmark;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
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
import java.util.Collections;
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

/**
 * Diagnostic-only short-query probe over Picadoosh-owned synthetic drawings.
 * It does not read MediaStore or assert that synthetic relevance transfers to real photos.
 */
@RunWith(AndroidJUnit4.class)
public final class EmbeddingGemmaSearchQualityProbeInstrumentedTest {
    private static final String QUERY_PREFIX = "task: search result | query: ";

    @Test
    public void shortTurkishQueriesProduceOrderedSyntheticDiagnostics() throws Throwable {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(
                "Exact model artifact was not verified",
                BenchmarkModelPolicy.Verification.VERIFIED,
                BenchmarkModelPolicy.verify(context));

        List<String> sceneIds = readSceneIds(context);
        List<Probe> probes = readProbes(context);
        assertEquals(36, sceneIds.size());
        assertEquals(5, probes.size());

        File rendered = new File(context.getCacheDir(), "ai-search-quality-probes");
        deleteRecursively(rendered);
        assertTrue(rendered.mkdirs());
        File cache = new File(context.getCodeCacheDir(), "ai-search-quality-runtime");
        if (!cache.isDirectory() && !cache.mkdirs()) {
            throw new IllegalStateException("Cannot create runtime cache");
        }
        File report = new File(
                context.getExternalFilesDir("reports"),
                "ai-search-quality-01.json");

        JSONObject output = new JSONObject();
        output.put("schema", 1);
        output.put("scope", "Picadoosh synthetic drawings only; real-photo quality NOT VERIFIED");
        output.put("query_prefix", QUERY_PREFIX);
        output.put("model_sha256", BenchmarkModelPolicy.MODEL_SHA256);
        JSONArray rows = new JSONArray();
        try {
            SyntheticSceneRenderer renderer = new SyntheticSceneRenderer();
            Map<String, File> files = new LinkedHashMap<>();
            for (String sceneId : sceneIds) {
                File image = new File(rendered, sceneId + ".jpg");
                renderer.render(sceneId, image);
                files.put(sceneId, image);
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

            EmbeddingEngine engine = new EmbeddingEngine(config);
            boolean initialized = false;
            try {
                engine.initialize();
                initialized = true;
                Map<String, float[]> sceneVectors = new LinkedHashMap<>();
                for (Map.Entry<String, File> entry : files.entrySet()) {
                    float[] vector = engine.computeEmbedding(
                            Collections.singletonList(
                                    new InputData.Image(Files.readAllBytes(entry.getValue().toPath()))),
                            options).getEmbedding();
                    validateVector(vector);
                    sceneVectors.put(entry.getKey(), vector);
                }

                for (Probe probe : probes) {
                    float[] query = engine.computeEmbedding(
                            Collections.singletonList(new InputData.Text(QUERY_PREFIX + probe.query)),
                            options).getEmbedding();
                    validateVector(query);
                    List<Scored> ranked = rank(query, sceneVectors);
                    assertOrdered(ranked);
                    rows.put(toJson(probe, ranked));
                }
                output.put("status", "COMPLETED");
                output.put("probes", rows);
            } finally {
                if (initialized) engine.close();
            }
        } catch (Throwable failure) {
            output.put("status", "FAILED");
            output.put("failure_type", failure.getClass().getName());
            throw failure;
        } finally {
            writeJsonAtomically(report, output);
            deleteRecursively(rendered);
        }
    }

    private static JSONObject toJson(Probe probe, List<Scored> ranked) throws Exception {
        JSONObject value = new JSONObject();
        value.put("probe_id", probe.id);
        value.put("query_tr", probe.query);
        value.put("gold_scene_ids", new JSONArray(probe.relevant));
        JSONArray top = new JSONArray();
        int relevantInTop5 = 0;
        int relevantInTop10 = 0;
        int firstRelevantRank = -1;
        for (int index = 0; index < Math.min(10, ranked.size()); index++) {
            Scored item = ranked.get(index);
            boolean relevant = probe.relevant.contains(item.id);
            if (relevant && index < 5) relevantInTop5++;
            if (relevant) relevantInTop10++;
            if (relevant && firstRelevantRank < 0) firstRelevantRank = index + 1;
            JSONObject rankedItem = new JSONObject();
            rankedItem.put("rank", index + 1);
            rankedItem.put("scene_id", item.id);
            rankedItem.put("cosine_score", item.score);
            rankedItem.put("gold_relevant", relevant);
            top.put(rankedItem);
        }
        value.put("top_10", top);
        value.put("recall_at_5", relevantInTop5 / (double) probe.relevant.size());
        value.put("recall_at_10", relevantInTop10 / (double) probe.relevant.size());
        value.put("first_relevant_rank", firstRelevantRank);
        return value;
    }

    private static List<Scored> rank(float[] query, Map<String, float[]> candidates) {
        List<Scored> result = new ArrayList<>();
        for (Map.Entry<String, float[]> entry : candidates.entrySet()) {
            result.add(new Scored(entry.getKey(), dot(query, entry.getValue())));
        }
        result.sort(Comparator.comparingDouble((Scored item) -> item.score)
                .reversed()
                .thenComparing(item -> item.id));
        return result;
    }

    private static void assertOrdered(List<Scored> ranked) {
        Set<String> unique = new LinkedHashSet<>();
        double previous = Double.POSITIVE_INFINITY;
        for (Scored item : ranked) {
            assertTrue("Score order changed", item.score <= previous + 1e-7);
            assertTrue("Duplicate scene identity", unique.add(item.id));
            previous = item.score;
        }
    }

    private static double dot(float[] left, float[] right) {
        if (left.length != right.length) throw new IllegalArgumentException("Dimension mismatch");
        double value = 0;
        for (int i = 0; i < left.length; i++) value += left[i] * right[i];
        return value;
    }

    private static void validateVector(float[] values) {
        assertEquals(BenchmarkModelPolicy.OUTPUT_DIMENSION, values.length);
        for (float value : values) assertTrue("Non-finite embedding", Float.isFinite(value));
    }

    private static List<String> readSceneIds(Context context) throws Exception {
        List<String> result = new ArrayList<>();
        for (String[] row : readTsv(context, "M0-04_BENCHMARK_SCENES.tsv", 4)) {
            result.add(row[0]);
        }
        return result;
    }

    private static List<Probe> readProbes(Context context) throws Exception {
        List<Probe> result = new ArrayList<>();
        for (String[] row : readTsv(context, "AI_SEARCH_QUALITY_PROBES.tsv", 4)) {
            if (!"GOLD_DEFINED".equals(row[3])) throw new IllegalArgumentException("Undefined gold row");
            result.add(new Probe(row[0], row[1], new LinkedHashSet<>(List.of(row[2].split(";")))));
        }
        return result;
    }

    private static List<String[]> readTsv(Context context, String asset, int columns) throws Exception {
        List<String[]> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open(asset), StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            if (line == null) throw new IllegalArgumentException("Missing TSV header");
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] row = line.split("\\t", -1);
                if (row.length != columns) throw new IllegalArgumentException("Malformed TSV row");
                result.add(row);
            }
        }
        return result;
    }

    private static void writeJsonAtomically(File target, JSONObject value) throws Exception {
        File parent = target.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            throw new IllegalStateException("Cannot create report directory");
        }
        File temporary = new File(parent, target.getName() + ".tmp");
        try (FileOutputStream stream = new FileOutputStream(temporary)) {
            stream.write(value.toString(2).getBytes(StandardCharsets.UTF_8));
            stream.getFD().sync();
        }
        if (target.exists() && !target.delete()) throw new IllegalStateException("Cannot replace report");
        if (!temporary.renameTo(target)) throw new IllegalStateException("Cannot publish report");
    }

    private static void deleteRecursively(File file) throws Exception {
        if (!file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) throw new IllegalStateException("Cannot list synthetic cache");
            for (File child : children) deleteRecursively(child);
        }
        if (!file.delete()) throw new IllegalStateException("Cannot delete synthetic cache");
    }

    private record Probe(String id, String query, Set<String> relevant) {}
    private record Scored(String id, double score) {}
}
