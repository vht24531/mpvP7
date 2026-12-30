package pad7;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import is.xyz.mpv.MPVLib;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;
import org.json.JSONObject;

public final class VideoLink {
    private VideoLink() {}
    private static final AtomicBoolean busy = new AtomicBoolean();

    static String current() {
        try {
            return MPVLib.INSTANCE.getPropertyString("path");
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    public static boolean available() {
        String path = current();
        return path != null && (path.regionMatches(true,0,"https://",0,8)
                || path.regionMatches(true,0,"http://",0,7));
    }

    static boolean remote(URI url) {
        String host = url.getHost();
        return "https".equalsIgnoreCase(url.getScheme()) && host != null
                && host.contains(".") && !host.endsWith(".") && !host.matches("[0-9.]+")
                && !host.toLowerCase(Locale.ROOT).endsWith(".localhost")
                && url.getRawUserInfo() == null && (url.getPort()==-1 || url.getPort()==443);
    }

    // Reject reflected credentials as well as a raw add-on URL. Inspect decoded
    // copies only. Never rebuild a signed URL from the decoded components.
    static boolean reflected(URI source, String destination) throws Exception {
        String path = source.getPath();
        String[] parts = path.split("/");
        for (int i=1;i<parts.length;i++) {
            if ("premiumize".equalsIgnoreCase(parts[i]) && i+1<parts.length
                    && destination.contains(parts[i+1])) return true;
            if ("playback".equalsIgnoreCase(parts[i]) && i>1) {
                String config = parts[i-1];
                if (destination.contains(config)) return true;
                if (!config.startsWith("eyJ")) continue;
                byte[] bytes = Base64.getUrlDecoder().decode(config.replace('+','-').replace('/','_'));
                JSONObject json = new JSONObject(new String(bytes,StandardCharsets.UTF_8));
                JSONArray services = json.getJSONArray("debridServices");
                for(int j=0;j<services.length();j++) {
                    String key=services.getJSONObject(j).optString("apiKey","");
                    if (!key.isEmpty() && destination.contains(key)) return true;
                }
            }
        }
        return false;
    }

    static final class Reply {
        final String redirect;
        final boolean media;
        Reply(String redirect,boolean media) { this.redirect=redirect; this.media=media; }
    }

    interface Request { Reply probe(URI url) throws Exception; }

    static Reply probe(URI url) throws Exception {
        for (java.net.InetAddress address:java.net.InetAddress.getAllByName(url.getHost())) {
            if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress() || address.isMulticastAddress()
                    || (address.getAddress().length==16 && (address.getAddress()[0]&0xfe)==0xfc))
                return null;
        }
        return inspect((HttpsURLConnection)url.toURL().openConnection());
    }

    static Reply inspect(HttpsURLConnection c) throws Exception {
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setConnectTimeout(5000);
        c.setReadTimeout(8000);
        c.setRequestProperty("Range","bytes=0-0");
        c.setRequestProperty("Accept-Encoding","identity");
        try {
            switch(c.getResponseCode()) {
                case 301: case 302: case 303: case 307: case 308:
                    return new Reply(c.getHeaderField("Location"),false);
                case 200: case 206:
                    String type=c.getHeaderField("Content-Type");
                    if (type==null) return null;
                    type=type.split(";",2)[0].trim().toLowerCase(Locale.ROOT);
                    return new Reply(null,type.startsWith("video/") || type.startsWith("audio/")
                            || type.equals("application/octet-stream") || type.equals("application/x-matroska"));
                default: return null;
            }
        } finally { c.disconnect(); }
    }

    static boolean clean(URI source, String link) throws Exception {
        String inspected=link;
        for (int i=0;i<3;i++) {
            String lower=inspected.toLowerCase(Locale.ROOT);
            if (lower.contains("/resolve/") || lower.contains("/playback/")
                || lower.contains("/proxy/") || lower.contains("apikey")
                || lower.contains("api_key") || lower.contains("authkey")
                || lower.contains("/premiumize/") || inspected.contains("eyJ")
                || reflected(source,inspected)) return false;
            if (!inspected.contains("%")) break;
            inspected=URLDecoder.decode(inspected.replace("+","%2B"),"UTF-8");
        }
        return true;
    }

    static String resolve(String raw, Request request) {
        try {
            URI source=new URI(raw), url=source;
            java.util.Set<URI> seen=new java.util.HashSet<>();
            for(int hop=0;hop<=5;hop++) {
                if (!remote(url) || !seen.add(url)) return null;
                if (hop>0 && !clean(source,url.toString())) return null;
                Reply reply=request.probe(url);
                if (reply==null) return null;
                if (reply.media) {
                    // A resolver can proxy a video with status 200. Its URL still contains secrets.
                    if (hop==0 || source.getHost().equalsIgnoreCase(url.getHost())) return null;
                    return url.toString();
                }
                if (reply.redirect==null || reply.redirect.isEmpty()) return null;
                url=url.resolve(reply.redirect);
                if (url.getRawFragment()!=null) return null;
            }
        } catch (Exception unsafe) {
            // URLs and even exception messages may contain credentials.
        }
        return null;
    }

    public static void copy(Context context) {
        String raw=current();
        if (raw==null || !busy.compareAndSet(false,true)) return;
        Context app=context.getApplicationContext();
        Account.toast(app,"Getting download link…");
        new Thread(()->{
            String result=resolve(raw,VideoLink::probe);
            new Handler(Looper.getMainLooper()).post(()->{
                busy.set(false);
                finish(app,raw,result);
            });
        },"DownloadLink").start();
    }

    static void finish(Context context,String original,String result) {
        if (result==null || !original.equals(current())) {
            Account.toast(context,"No verified download link. Nothing copied.");
            return;
        }
        try {
            ClipData clip=ClipData.newPlainText("Download link",result);
            PersistableBundle extras=new PersistableBundle();
            extras.putBoolean("android.content.extra.IS_SENSITIVE",true);
            clip.getDescription().setExtras(extras);
            context.getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        } catch (RuntimeException error) {
            Account.toast(context,"Could not copy download link");
            return;
        }
        Account.toast(context,"Download link copied. Keep it private.");
    }
}
