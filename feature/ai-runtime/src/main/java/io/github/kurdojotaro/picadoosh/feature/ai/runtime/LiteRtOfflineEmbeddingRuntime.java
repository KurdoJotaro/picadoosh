package io.github.kurdojotaro.picadoosh.feature.ai.runtime;

import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.EmbeddingEngine;
import com.google.ai.edge.litertlm.EmbeddingEngineConfig;
import com.google.ai.edge.litertlm.EmbeddingOptions;
import com.google.ai.edge.litertlm.InputData;
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingInput;
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingVector;
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerification;
import io.github.kurdojotaro.picadoosh.feature.ai.ModelSpaceManifest;
import io.github.kurdojotaro.picadoosh.feature.ai.OfflineEmbeddingRuntime;
import java.io.File;
import java.util.Collections;

/**
 * CPU-first LiteRT-LM adapter. Its public surface contains no Android context, resolver, network,
 * MediaStore, or mutation capability.
 */
public final class LiteRtOfflineEmbeddingRuntime implements OfflineEmbeddingRuntime {
    private static final String SEARCH_QUERY_PREFIX = "task: search result | query: ";
    private static final int MAX_INPUT_TOKENS = 128;
    private static final int VISION_TOKENS_PER_IMAGE = 70;

    private final ModelSpaceManifest manifest;
    private EmbeddingEngine engine;
    private boolean initialized;

    public LiteRtOfflineEmbeddingRuntime(ModelSpaceManifest manifest) {
        if (manifest == null) throw new IllegalArgumentException("manifest is required");
        this.manifest = manifest;
    }

    @Override
    public ModelSpaceManifest getManifest() {
        return manifest;
    }

    @Override
    public synchronized void initialize(
            ModelArtifactVerification.Verified verifiedModel,
            File cacheDirectory) {
        if (initialized || engine != null) throw new IllegalStateException("Runtime already initialized");
        if (verifiedModel == null) throw new IllegalArgumentException("verifiedModel is required");
        if (cacheDirectory == null) throw new IllegalArgumentException("cacheDirectory is required");
        if (!cacheDirectory.isDirectory() && !cacheDirectory.mkdirs()) {
            throw new IllegalStateException("Runtime cache directory could not be created");
        }

        int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
        Backend.CPU cpu = new Backend.CPU(threads, null);
        EmbeddingEngineConfig config = new EmbeddingEngineConfig(
                verifiedModel.getFile().getAbsolutePath(),
                cpu,
                cpu,
                null,
                cacheDirectory.getAbsolutePath(),
                null,
                MAX_INPUT_TOKENS,
                VISION_TOKENS_PER_IMAGE);
        EmbeddingEngine candidate = new EmbeddingEngine(config);
        try {
            candidate.initialize();
            engine = candidate;
            initialized = true;
        } catch (Throwable failure) {
            engine = null;
            initialized = false;
            throw failure;
        }
    }

    @Override
    public synchronized EmbeddingVector embed(EmbeddingInput input) {
        if (!initialized || engine == null) throw new IllegalStateException("Runtime is not initialized");
        if (input == null) throw new IllegalArgumentException("input is required");

        InputData runtimeInput;
        if (input instanceof EmbeddingInput.Text) {
            String value = ((EmbeddingInput.Text) input).getValue().trim();
            runtimeInput = new InputData.Text(SEARCH_QUERY_PREFIX + value);
        } else if (input instanceof EmbeddingInput.ImageBytes) {
            runtimeInput = new InputData.Image(((EmbeddingInput.ImageBytes) input).copyBytes());
        } else {
            throw new IllegalArgumentException("Unsupported embedding input");
        }

        EmbeddingOptions options = new EmbeddingOptions(
                true,
                true,
                manifest.getEmbeddingDimension(),
                VISION_TOKENS_PER_IMAGE);
        float[] values = engine.computeEmbedding(
                Collections.singletonList(runtimeInput), options).getEmbedding();
        return EmbeddingVector.Companion.checked(
                values,
                manifest.getEmbeddingDimension(),
                manifest.getNormalization());
    }

    @Override
    public synchronized void close() {
        EmbeddingEngine active = engine;
        engine = null;
        boolean wasInitialized = initialized;
        initialized = false;
        if (active != null && wasInitialized) active.close();
    }
}
