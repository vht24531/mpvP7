package pad7;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.PersistableBundle;
import is.xyz.mpv.MPVLib;
import java.net.URL;
import java.net.MalformedURLException;
import java.util.Locale;

public final class VideoLink {
    private VideoLink() {}

    // mpv's path is the current playlist entry before HTTP redirects.
    // Avoid stream-open-filename, which may contain a temporary CDN URL.
    static String current() {
        try {
            return MPVLib.INSTANCE.getPropertyString("path");
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    static String host(String raw) {
        if (raw == null || !(raw.regionMatches(true,0,"https://",0,8)
                || raw.regionMatches(true,0,"http://",0,7))) return "";
        for (int i=0;i<raw.length();i++) if (Character.isISOControl(raw.charAt(i))) return "";
        try {
            return new URL(raw).getHost().toLowerCase(Locale.ROOT);
        } catch (MalformedURLException e) {
            return "";
        }
    }

    public static boolean available() {
        return !host(current()).isEmpty();
    }

    public static void copy(Context context) {
        // Re-read on tap so advancing the playlist cannot copy a previous item.
        String raw=current();
        String host=host(raw);
        if (host.isEmpty()) {
            Account.toast(context,"No video link available");
            return;
        }
        try {
            // Do not decode, re-encode, follow redirects or log signed URLs.
            ClipData clip=ClipData.newPlainText("Video link",raw);
            PersistableBundle extras=new PersistableBundle();
            extras.putBoolean("android.content.extra.IS_SENSITIVE",true);
            clip.getDescription().setExtras(extras);
            context.getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        } catch (RuntimeException error) {
            Account.toast(context,"Could not copy video link");
            return;
        }
        boolean local=host.equals("localhost") || host.equals("[::1]") || host.startsWith("127.");
        Account.toast(context,local ? "Copied local link. Keep Stremio running on this device." : "Video link copied");
    }
}
