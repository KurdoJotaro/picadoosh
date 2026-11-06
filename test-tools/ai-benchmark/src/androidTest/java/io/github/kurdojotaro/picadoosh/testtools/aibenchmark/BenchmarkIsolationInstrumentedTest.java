package io.github.kurdojotaro.picadoosh.testtools.aibenchmark;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class BenchmarkIsolationInstrumentedTest {
    @Test
    public void benchmarkAppIsPermissionlessAndCorpusIsControlled() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(BenchmarkModelPolicy.APPLICATION_ID, context.getPackageName());
        assertEquals(
                PackageManager.PERMISSION_DENIED,
                context.getPackageManager().checkPermission(
                        Manifest.permission.INTERNET,
                        context.getPackageName()));
        assertEquals(36, countDataRows(context, "M0-04_BENCHMARK_SCENES.tsv"));
        assertEquals(60, countDataRows(context, "M0-04_BENCHMARK_QUERIES.tsv"));

        File model = BenchmarkModelPolicy.expectedModelFile(context);
        boolean existedBefore = model.exists();
        File appExternal = context.getExternalFilesDir(null).getCanonicalFile();
        assertTrue(model.getCanonicalPath().startsWith(appExternal.getCanonicalPath() + File.separator));
        assertEquals("The isolation check must not create or download a model", existedBefore, model.exists());
        BenchmarkModelPolicy.Verification verification = BenchmarkModelPolicy.verify(context);
        if (existedBefore) {
            assertEquals(BenchmarkModelPolicy.Verification.VERIFIED, verification);
        } else {
            assertEquals(BenchmarkModelPolicy.Verification.MISSING, verification);
        }
    }

    private static int countDataRows(Context context, String assetName) throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open(assetName), StandardCharsets.UTF_8))) {
            int count = 0;
            boolean header = true;
            String line;
            while ((line = reader.readLine()) != null) {
                if (header) {
                    header = false;
                } else if (!line.isBlank()) {
                    count++;
                }
            }
            return count;
        }
    }
}
