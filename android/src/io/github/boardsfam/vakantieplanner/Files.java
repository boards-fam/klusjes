package io.github.boardsfam.vakantieplanner;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/** Geeft één gekozen bestand door aan een andere app; alleen te lezen met een tijdelijke toestemming. */
public class Files extends ContentProvider {
    static File dir(Context c) { return new File(c.getCacheDir(), "uit"); }

    static Uri uri(File f, String type) {
        return new Uri.Builder().scheme("content").authority("io.github.boardsfam.vakantieplanner.files")
            .appendPath(f.getParentFile().getName()).appendPath(f.getName()).appendQueryParameter("type", type).build();
    }

    private File file(Uri u) throws FileNotFoundException {
        List<String> p = u.getPathSegments();
        if (p.size() != 2 || !p.get(0).matches("[0-9a-f-]{36}") || p.get(1).contains("/") || p.get(1).equals("..")) throw new FileNotFoundException();
        File f = new File(new File(dir(getContext()), p.get(0)), p.get(1));
        if (!f.isFile()) throw new FileNotFoundException();
        return f;
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { String t = u.getQueryParameter("type"); return t == null || t.isEmpty() ? "application/octet-stream" : t; }

    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri u, String[] want, String s, String[] a, String o) {
        try {
            File f = file(u);
            String[] cols = want != null ? want : new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) row[i] = OpenableColumns.DISPLAY_NAME.equals(cols[i]) ? f.getName() : OpenableColumns.SIZE.equals(cols[i]) ? (Object) f.length() : null;
            MatrixCursor c = new MatrixCursor(cols, 1);
            c.addRow(row);
            return c;
        } catch (FileNotFoundException e) { return null; }
    }

    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
