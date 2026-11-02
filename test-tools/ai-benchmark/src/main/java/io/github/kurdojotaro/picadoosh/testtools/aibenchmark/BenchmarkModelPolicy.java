package io.github.kurdojotaro.picadoosh.testtools.aibenchmark;

import android.content.Context;
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactExpectation;
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerification;
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerifier;
import java.io.File;
import java.io.IOException;

/** Exact, app-private location and artifact identity for the M0-04 candidate benchmark. */
public final class BenchmarkModelPolicy {
    public static final String APPLICATION_ID =
            "io.github.kurdojotaro.picadoosh.testtools.aibenchmark";
    public static final String MODEL_FILE_NAME =
            "embeddinggemma-2-text-vision-440m.litertlm";
    public static final long MODEL_BYTE_SIZE = 387_710_976L;
    public static final String MODEL_SHA256 =
            "92dcbea108899e5d6e30d919b0744f90d9967e80c67a4ab5503ac16d54f62eb0";

    private BenchmarkModelPolicy() {}

    public static ModelArtifactExpectation expectation() {
        return new ModelArtifactExpectation(MODEL_FILE_NAME, MODEL_BYTE_SIZE, MODEL_SHA256);
    }

    public static File expectedModelFile(Context context) throws IOException {
        File modelDirectory = context.getExternalFilesDir("models");
        if (modelDirectory == null) {
            throw new IOException("App-private external model directory is unavailable");
        }
        File canonicalDirectory = modelDirectory.getCanonicalFile();
        File candidate = new File(canonicalDirectory, MODEL_FILE_NAME).getCanonicalFile();
        if (!candidate.getParentFile().equals(canonicalDirectory)) {
            throw new IOException("Model path escaped the app-private directory");
        }
        return candidate;
    }

    public static ModelArtifactVerification verify(Context context) throws IOException {
        return ModelArtifactVerifier.INSTANCE.verify(expectedModelFile(context), expectation());
    }
}
