package id.atharclean.invoice;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.provider.OpenableColumns;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
// Provider minimal pengganti FileProvider (build manual tanpa library):
// hanya menyajikan PDF invoice dari cacheDir/shared ke aplikasi tujuan share.
public class ShareProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String name = new File(uri.getPath()).getName();
        File f = new File(new File(getContext().getCacheDir(), "shared"), name);
        if (!f.exists()) throw new FileNotFoundException(name);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri uri) { return uri.getPath().endsWith(".apk") ? "application/vnd.android.package-archive" : "application/pdf"; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        String name = new File(u.getPath()).getName();
        File f = new File(new File(getContext().getCacheDir(), "shared"), name);
        MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        c.addRow(new Object[]{name, f.exists() ? f.length() : 0L});
        return c;
    }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
