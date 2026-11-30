package io.github.kurdojotaro.picadoosh;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

public final class TestBackupDocumentProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String candidate = uri.getLastPathSegment();
        String name = candidate != null && candidate.matches("[A-Za-z0-9_-]{1,64}")
                ? candidate
                : "test";
        if ("write-only".equals(name) && mode.contains("r") && mode.contains("w")) {
            throw new FileNotFoundException("Test provider accepts exclusive writes only");
        }
        File file = new File(requireContextCacheDir(), "backup-document-" + name + ".bin");
        int flags = mode.indexOf('w') >= 0
                ? ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE
                    | ParcelFileDescriptor.MODE_READ_WRITE
                : ParcelFileDescriptor.MODE_READ_ONLY;
        return ParcelFileDescriptor.open(file, flags);
    }

    private File requireContextCacheDir() throws FileNotFoundException {
        if (getContext() == null) {
            throw new FileNotFoundException("Provider context unavailable");
        }
        return getContext().getCacheDir();
    }

    @Override
    public Cursor query(
            Uri uri,
            String[] projection,
            String selection,
            String[] selectionArgs,
            String sortOrder
    ) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return "application/octet-stream";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
