package com.halkompleksi.cerceve;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Çerçeveli videoyu Facebook gibi uygulamalara güvenli şekilde verir. */
public class Saglayici extends ContentProvider {
  private File dosya(Uri u) { return new File(new File(getContext().getCacheDir(), "cikti"), new File(u.getPath()).getName()); }
  @Override public boolean onCreate() { return true; }
  @Override public ParcelFileDescriptor openFile(Uri u, String mod) throws FileNotFoundException {
    return ParcelFileDescriptor.open(dosya(u), ParcelFileDescriptor.MODE_READ_ONLY);
  }
  @Override public String getType(Uri u) { return u.getPath().endsWith(".mp4") ? "video/mp4" : "video/webm"; }
  @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
    File f = dosya(u); MatrixCursor c = new MatrixCursor(new String[]{ OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE });
    c.addRow(new Object[]{ f.getName(), f.length() }); return c;
  }
  @Override public Uri insert(Uri u, ContentValues v) { return null; }
  @Override public int delete(Uri u, String s, String[] a) { return 0; }
  @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
