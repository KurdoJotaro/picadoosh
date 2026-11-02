package io.github.kurdojotaro.picadoosh.testtools.aibenchmark;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;

/** Exact, app-private location and artifact identity for the M0-04 candidate benchmark. */
public final class BenchmarkModelPolicy {
    public static final String APPLICATION_ID =
            "io.github.kurdojotaro.picadoosh.testtools.aibenchmark";
    public static final String MODEL_FILE_NAME =
            "embeddinggemma-2-text-vision-440m.litertlm";
    public static final long MODEL_BYTE_SIZE = 387_710_976L;
    public static final String MODEL_SHA256 =
            "92dcbea108899e5d6e30d919b0744f90d9967e80c67a4ab5503ac16d54f62eb0";
    public static final String RUNTIME_VERSION = "0.18.1";
    public static final String RUNTIME_AAR_SHA256 =
            "05c6bdc8acda834efcca12c0ad5d06d2cd8c83e60770f056d8d222f699f3012b";
    public static final int OUTPUT_DIMENSION = 256;

    private BenchmarkModelPolicy() {}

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

    public static Verification verify(Context context) throws IOException {
        File file = expectedModelFile(context);
        if (!file.exists()) return Verification.MISSING;
        if (Files.isSymbolicLink(file.toPath())) return Verification.SYMBOLIC_LINK_REJECTED;
        if (!file.isFile()) return Verification.NOT_REGULAR_FILE;
        if (!MODEL_FILE_NAME.equals(file.getName())) return Verification.FILE_NAME_MISMATCH;
        if (file.length() != MODEL_BYTE_SIZE) return Verification.SIZE_MISMATCH;
        try {
            return MODEL_SHA256.equalsIgnoreCase(sha256(file))
                    ? Verification.VERIFIED
                    : Verification.HASH_MISMATCH;
        } catch (Exception ignored) {
            return Verification.READ_FAILURE;
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[1024 * 1024];
        try (FileInputStream stream = new FileInputStream(file)) {
            int read;
            while ((read = stream.read(buffer)) >= 0) {
                if (read > 0) digest.update(buffer, 0, read);
            }
        }
        StringBuilder result = new StringBuilder(64);
        for (byte value : digest.digest()) result.append(String.format("%02x", value));
        return result.toString();
    }

    public enum Verification {
        VERIFIED,
        MISSING,
        NOT_REGULAR_FILE,
        SYMBOLIC_LINK_REJECTED,
        FILE_NAME_MISMATCH,
        SIZE_MISMATCH,
        HASH_MISMATCH,
        READ_FAILURE,
    }
}
