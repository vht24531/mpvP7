package pad7;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import java.net.URLDecoder;
import java.time.Instant;
import org.json.*;

// StremioVideoSync wire format. Keep unrelated library and episode state intact.
final class Library {
    static final Pattern ID=Pattern.compile("(?i)(tt[0-9]{6,10})(?::([0-9]{1,3}):([0-9]{1,5}))?");
    static final Pattern EP=Pattern.compile("(?i)\\bS(\\d{1,3})[ ._-]*E(\\d{1,5})(?!\\d)");
    String id="", title="", type="", year="";
    int season=-1,episode=-1;
    static String norm(String s) {
        return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFKD)
            .replaceAll("\\p{M}+","").replaceAll("\\((?:19|20)\\d{2}\\)"," ")
            .replaceAll("['‘’ʼ`]", "").replace("&"," and ").toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
    }
    void ep(String a,String b) throws IOException {
        int x=Integer.parseInt(a),y=Integer.parseInt(b);
        if(season>=0 && (season!=x || episode!=y)) throw new IOException("episode conflict");
        season=x;episode=y;
    }
    void identifier(String s) throws IOException {
        Matcher m=ID.matcher(s);
        if(!m.matches()) return;
        String next=m.group(1).toLowerCase(Locale.ROOT);
        if(!id.isEmpty()&&!next.equals(id)) throw new IOException("id conflict");
        id=next;
        if(m.group(2)!=null) ep(m.group(2),m.group(3));
    }
    static String decode(String s) throws Exception {return URLDecoder.decode(s,"UTF-8");}
    Library(String url) throws Exception {
        String[] parts=url.split("#",2)[0].split("\\?",2);
        Map<String,String> q=new HashMap<>();
        if(parts.length>1) for(String pair:parts[1].split("&")){
            String[] kv=pair.split("=",2);
            if(kv.length==2)q.put(decode(kv[0]),decode(kv[1]));
        }
        for(String key:new String[]{"media_id","videoId","video_id","imdb","imdbId","imdb_id","id"})
            if(q.containsKey(key)) identifier(q.get(key));
        String declared=q.get("media_type");
        if("movie".equals(declared)||"series".equals(declared)) type=declared;
        List<String> names=new ArrayList<>();
        for(String k:new String[]{"filename","file","torrent_name","title","name"})
            if(q.containsKey(k)) names.add(q.get(k));
        for(String raw:parts[0].split("/")){
            String s=decode(raw);
            identifier(s);
            if(s.matches("(?i).*\\.(mkv|avi|mp4|mov|webm|m4v|ts)$")) names.add(0,s);
        }
        for(String name:names){
            String clean=name.replace('_',' ').replaceAll("(?i)\\.(mkv|avi|mp4|mov|webm|m4v|ts)$","");
            clean=clean.replaceFirst("^(?:[\\[{][^\\]}]*[\\]}][ ._-]*)+","");
            clean=clean.replaceFirst("(?i)\\b(?:2160p|1080p|720p|480p|bluray|blu-ray|bdrip|brrip|web-?dl|web-?rip|webrip|hdrip|dvdrip|remux|x264|x265|h\\.?264|h\\.?265|hevc|xvid|aac|ac3|dts|hdr|10bit)\\b.*$","");
            Matcher m=EP.matcher(clean);
            if(m.find()){
                if(clean.substring(m.end()).matches("(?i)^[- .]*E\\d+.*")) throw new IOException("multi episode");
                ep(m.group(1),m.group(2));
                clean=clean.substring(0,m.start());
            }
            Matcher y=Pattern.compile("\\b((?:19|20)\\d{2})\\b").matcher(clean);
            if(y.find()&&y.start()>0){year=y.group(1);clean=clean.substring(0,y.start());}
            if(title.isEmpty())title=norm(clean);
        }
        if(season>=0){
            if("movie".equals(type))throw new IOException("type conflict");
            type="series";
        }
    }
    JSONObject find(JSONArray all) throws Exception {
        JSONObject hit=null;
        for(int i=0;i<all.length();i++){
            JSONObject row=all.optJSONObject(i);
            if(row==null) continue;
            if(!id.isEmpty()){
                if(!id.equals(row.optString("_id"))) continue;
            }else{
                if(title.isEmpty() || !title.equals(norm(row.optString("name")))) continue;
                if(!year.isEmpty() && !row.optString("year","").isEmpty() && !row.optString("year").startsWith(year))continue;
                if(!type.isEmpty()&&!type.equals(row.optString("type")))continue;
            }
            if(hit!=null)throw new IOException("ambiguous");
            hit=row;
        }
        if(hit!=null){
            id=hit.getString("_id");
            checkType(hit.getString("type"));
            if(hit.optBoolean("removed")&&!hit.optBoolean("temp")) throw new IOException("removed");
        }
        return hit;
    }
    void checkType(String t) throws Exception {
        if(!ID.matcher(id).matches() || id.contains(":") || (!type.isEmpty()&&!type.equals(t)) ||
           !("movie".equals(t)||"series".equals(t)) || ("series".equals(t) && episode<0))
            throw new IOException("unresolved");
        type=t;
    }
    String video(){ return season<0?id:id+":"+season+":"+episode; }
    static String now(){return Instant.ofEpochMilli(System.currentTimeMillis()).toString();}
    JSONObject create(JSONObject meta) throws Exception {
        if(!id.equals(meta.getString("id")))throw new IOException("metadata");
        checkType(meta.getString("type"));
        JSONObject item=new JSONObject().put("_id",id).put("type",type).put("name",meta.getString("name"))
            .put("removed",true).put("temp",true).put("_ctime",now())
            .put("year",meta.optString("releaseInfo",meta.optString("year","")));
        for(String key:new String[]{"poster","posterShape","background","logo","behaviorHints"})
            if(meta.has(key))item.put(key,meta.get(key));
        item.put("state",new JSONObject().put("timeWatched",0).put("overallTimeWatched",0)
            .put("timesWatched",0).put("flaggedWatched",0).put("watched","").put("noNotif",false));
        return item;
    }
    static String mark(String prev,List<String> ids,String vid) throws Exception {
        int target=ids.indexOf(vid);
        if(target<0 || ids.size()>100000 || new HashSet<>(ids).size()!=ids.size())return prev;
        BitSet bits=new BitSet();
        if(!prev.isEmpty()){
            int k=prev.lastIndexOf(':'),j=prev.lastIndexOf(':',k-1);
            if(j<0 || prev.length()>100000)return prev;
            int anchor=ids.indexOf(prev.substring(0,j));
            int length=Integer.parseInt(prev.substring(j+1,k));
            if(anchor<0 || length<=0 || length>100000)return prev;
            byte[] raw=new byte[(length+7)/8];
            try(InputStream in=new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(prev.substring(k+1))))){
                new DataInputStream(in).readFully(raw);
            }
            BitSet before=BitSet.valueOf(raw);
            if(!before.get(length-1))return prev;
            for(int i=0;i<length;i++)if(before.get(i)){
                int at=i+anchor+1-length;
                if(at<0 || at>=ids.size())return prev;
                bits.set(at);
            }
        }
        bits.set(target);
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(OutputStream z=new DeflaterOutputStream(buf)){z.write(Arrays.copyOf(bits.toByteArray(),(ids.size()+7)/8));}
        return ids.get(bits.length()-1)+":"+bits.length()+":"+Base64.getEncoder().encodeToString(buf.toByteArray());
    }
    void update(JSONObject row,int p,int d,List<String> ids,boolean counted) throws Exception {
        JSONObject s=row.optJSONObject("state");
        if(s==null){s=new JSONObject();row.put("state",s);}
        String stamp=now(),v=video();
        boolean finish=complete(p,d);
        if(!v.equals(s.optString("video_id",s.optString("videoId")))) s.put("flaggedWatched",0);
        s.put("video_id",v).put("videoId",v).put("timeOffset",finish?d:p).put("duration",d).put("lastWatched",stamp);
        if(season>=0)s.put("season",season).put("episode",episode);
        if(finish){
            s.put("flaggedWatched",1);
            if(!counted)s.put("timesWatched",s.optLong("timesWatched",0)+1);
            try{String w=mark(s.optString("watched",""),ids,v);if(!w.isEmpty())s.put("watched",w);}
            catch(Exception malformed){ /* retain old bitfield */ }
        }
        row.put("_mtime",stamp);
    }
    static boolean complete(int p,int d){return d>0 && 100L*p>=95L*d;}
}
