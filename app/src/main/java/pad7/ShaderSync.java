package pad7;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.util.AtomicFile;
import android.util.Log;
import java.io.*;

public final class ShaderSync {
    // Use only the tree explicitly selected in Advanced. Never execute scripts.
    public static void copy(Context context, Uri root) {
        try {
            ContentResolver resolver = context.getContentResolver();
            File dir = new File(context.getFilesDir(), "shaders");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("shaders directory");
            visit(resolver, root, DocumentsContract.getDocumentId(root), dir, false);
        } catch (Exception e) {
            Log.w("Pad7Sync","Shader import failed: "+e.getClass().getSimpleName());
        }
    }
    private static void visit(ContentResolver r, Uri root, String id, File dest, boolean files)
            throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(root,id);
        String[] fields = {Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE};
        try (Cursor c = r.query(children,fields,null,null,null)) {
            if (c == null) return;
            while (c.moveToNext()) {
                String name = c.getString(1);
                boolean folder = Document.MIME_TYPE_DIR.equals(c.getString(2));
                if (!files && folder && "shaders".equals(name))
                    visit(r,root,c.getString(0),dest,true);
                if (!files || folder || name == null || !name.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,120}[.](glsl|hook)")) continue;
                Uri src = DocumentsContract.buildDocumentUriUsingTree(root,c.getString(0));
                AtomicFile target = new AtomicFile(new File(dest,name));
                try (InputStream in = r.openInputStream(src)) {
                    if (in == null) continue;
                    FileOutputStream out = target.startWrite();
                    try {
                        byte[] buf = new byte[16384];
                        int n, count=0;
                        while ((n=in.read(buf)) != -1) {
                            if ((count += n) > 4*1024*1024) throw new IOException("Shader too large");
                            out.write(buf,0,n);
                        }
                        if (count == 0) throw new IOException("Empty shader");
                        target.finishWrite(out);
                        Log.i("Pad7Sync","Imported "+name);
                    } catch (IOException | RuntimeException e) {
                        target.failWrite(out);
                        throw e;
                    }
                }
            }
        }
    }
}
