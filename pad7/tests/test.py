from pathlib import Path
import tempfile,subprocess,sys,base64,zlib
root=Path(__file__).resolve().parents[2]
src=root/'app/src/main/java/pad7'
jar=Path(sys.argv[1]).resolve()
with tempfile.TemporaryDirectory() as d:
 subprocess.run(['javac','-cp',str(jar),'-d',d,src/'Cloud.java',src/'Library.java',root/'pad7/tests/Checks.java'],check=True)
 out=subprocess.check_output(['java','-ea','-cp',d+':'+str(jar),'pad7.Checks'],text=True)
 print(out)
 anchor,length,data=out.splitlines()[0].rsplit(':',2)
 assert anchor=='tt13623608:1:10' and length=='10' and zlib.decompress(base64.b64decode(data))==bytes([2,2])
# Execute the actual handoff against minimal Android/mpv doubles, with no network.
stubs={
'android/content/Context.java':'''package android.content; public class Context {
 public Context getApplicationContext(){return this;}
 public ClipboardManager clipboard=new ClipboardManager();
 public <T> T getSystemService(Class<T> type){return type.cast(clipboard);}
}''',
'android/content/ClipboardManager.java':'''package android.content; public class ClipboardManager {
 public ClipData last;
 public void setPrimaryClip(ClipData data){last=data;}
}''',
'android/content/ClipData.java':'''package android.content; public class ClipData {
 public String text; public boolean sensitive;
 public static ClipData newPlainText(String title,String value){ClipData d=new ClipData();d.text=value;return d;}
 public ClipData getDescription(){return this;}
 public void setExtras(android.os.PersistableBundle b){sensitive=b.flag;}
}''',
'android/os/PersistableBundle.java':'''package android.os; public class PersistableBundle {
 public boolean flag;
 public void putBoolean(String key,boolean value){flag=key.equals("android.content.extra.IS_SENSITIVE")&&value;}
}''',
'android/content/Intent.java':'''package android.content; public class Intent {
 public java.util.Map<String,Object> data=new java.util.HashMap<>();
 public java.util.Map<String,Object> getExtras(){return data;}
 public void removeExtra(String k){data.remove(k);}
 public String getDataString(){return "http://localhost/2?media_id=tt1234567&media_type=movie";}
}''',
'android/app/Activity.java':'''package android.app; import android.content.*; public class Activity extends Context {
 public static final int RESULT_CANCELED=0;
 public int finishes; public void finish(){finishes++;} public int code=1; public String caller="com.stremio.one";
 public Context getApplicationContext(){return this;}
 public Intent intent=new Intent(); public Intent getIntent(){return intent;}
 public void setResult(int c){code=c;} public String getCallingPackage(){return caller;}
}''',
'android/util/Log.java':'package android.util; public class Log { public static int i(String t,String s){return 0;} public static int w(String t,String s){return 0;} }',
'android/os/Handler.java':'''package android.os; public class Handler {
 public Handler(Looper l){} public static java.util.Map<Long,Runnable> timers=new java.util.HashMap<>(); public void postDelayed(Runnable r,long ms){timers.put(ms,r);}
 public void post(Runnable r){r.run();} public void removeCallbacks(Runnable r){}
}''',
'android/os/Looper.java':'package android.os; public class Looper {public static Looper getMainLooper(){return null;}}',
'android/os/SystemClock.java':'package android.os; public class SystemClock {public static long now; public static long elapsedRealtime(){return now;}}',
'pad7/Account.java':'''package pad7; import android.content.Context; class Account {
 static int generation;static boolean on;
 static java.util.concurrent.Executor worker=r->{};
 static String read(Context c){return "";} static boolean enabled(Context c){return on;}
 static String message;static void toast(Context c,String m){message=m;}
}''',
'is/xyz/mpv/MPVLib.java':'''package is.xyz.mpv; public class MPVLib {
 public static MPVLib INSTANCE=new MPVLib(); public double time; public boolean pause;
 public String path;
 public String getPropertyString(String k){assert k.equals("path");return path;}
 public Double getPropertyDouble(String k){return k.equals("time-pos")?time:3200.0;}
 public void setPropertyBoolean(String k,boolean b){pause=b;} public void setPropertyDouble(String k,double t){time=t;}
 public Boolean getPropertyBoolean(String k){return k.equals("pause")&&pause;}
}''',
'pad7/Redirect.java':'''package pad7;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
class Redirect extends HttpsURLConnection {
 final int status;
 final String location, type;
 Redirect(URL u,int status,String location,String type){
   super(u);this.status=status;this.location=location;this.type=type;
 }
 public int getResponseCode(){
    assert !getInstanceFollowRedirects() && !getUseCaches();
    assert "bytes=0-0".equals(getRequestProperty("Range"));
    assert getRequestProperty("Authorization")==null;
    return status;
 }
 public String getHeaderField(String name){if ("Content-Type".equals(name))return type; assert "Location".equals(name);return location;}
 public void connect(){} public void disconnect(){} public boolean usingProxy(){return false;}
 public String getCipherSuite(){return null;}
 public java.security.cert.Certificate[] getLocalCertificates(){return null;}
 public java.security.cert.Certificate[] getServerCertificates(){return null;}
}''',
'pad7/Run.java':'''package pad7; import android.app.Activity; import is.xyz.mpv.MPVLib;
public class Run {
 public static void main(String[] args) throws Exception {
 Activity a=new Activity(); Handoff.start(a); assert !Handoff.active(a) && a.code==1;
 MPVLib player=MPVLib.INSTANCE;
 String torrentio="https://addon.example/resolve/premiumize/dummy-secret/abc/file.mkv";
 String comet="https://comet.example/eyJkZWJyaWRTZXJ2aWNlcyI6W3siYXBpS2V5IjoiZHVtbXktc2VjcmV0In1dfQ==/playback/abc/0/1";
 String cdnTarget="https://stream-eu.energycdn.com/files/a%2Fb/Name%20Here.mkv?sig=a+B%3D&part=1&part=2";
 VideoLink.Reply media=new VideoLink.Reply(null,true);
 for(int status:new int[]{301,302,303,307,308,200,206,403,500}){
   String resolved=VideoLink.resolve(torrentio,u->VideoLink.inspect(new Redirect(u.toURL(),
       u.toString().equals(torrentio)?status:206,cdnTarget,"video/mp4")));
   if(status/100==3)assert cdnTarget.equals(resolved);else assert resolved==null;
 }
 String other="https://another-cdn.example/download/test?signature=a+b%2Fc";
 String middle="https://redirect.example/id";
 assert other.equals(VideoLink.resolve(comet,u->{
   if(u.toString().equals(comet))return new VideoLink.Reply(middle,false);
   if(u.toString().equals(middle))return new VideoLink.Reply(other,false);
   return VideoLink.inspect(new Redirect(u.toURL(),200,null,"application/octet-stream"));
 }));
 for(String type:new String[]{"text/html",null,"application/json"}){
   assert VideoLink.resolve(comet,u->VideoLink.inspect(new Redirect(u.toURL(),
      u.toString().equals(comet)?302:200,other,type)))==null;
 }
 assert VideoLink.resolve(torrentio,u->new VideoLink.Reply(middle,false))==null;
 assert VideoLink.resolve(comet,u->media)==null;
 for(String url:new String[]{torrentio,comet}){
   player.path=url;
   assert VideoLink.available();
   String result=VideoLink.resolve(url,u->u.toString().equals(url)?new VideoLink.Reply(cdnTarget,false):media);
   assert cdnTarget.equals(result);
   VideoLink.finish(a,url,result);
   assert a.clipboard.last.text.equals(cdnTarget) && a.clipboard.last.sensitive;
   assert !Account.message.contains("sig=");
   android.content.ClipData last=a.clipboard.last;
   for(String invalid:new String[]{null,"","https://stream-eu.energycdn.com/dummy%2Dsecret",url,
       "https://stream-eu.energycdn.com/?api%4Bey=abc","https://stream-eu.energycdn.com/%252Fplayback%252Fbad",
       "http://stream-eu.energycdn.com/video","https://user:pass@stream-eu.energycdn.com/video","https://127.0.0.1/video",
       "https://"+new java.net.URI(url).getHost()+"/file.mkv","https://stream-eu.energycdn.com/a"+(char)10+"b"}){
       String blocked=VideoLink.resolve(url,u->u.toString().equals(url)?new VideoLink.Reply(invalid,false):media);
       assert blocked==null;
       VideoLink.finish(a,url,blocked);
       assert a.clipboard.last==last;
   }
   assert VideoLink.resolve(url,u->{throw new java.io.IOException();})==null;
   player.path="file:///tmp/changed";
   VideoLink.finish(a,url,result);
   assert a.clipboard.last==last;
 }
 for(String local:new String[]{null,"file:///tmp/a","http://127.0.0.1:11470/file","https://localhost/a","https://127.0.0.1/a"}){
    assert VideoLink.resolve(local,u->{throw new AssertionError();})==null;
 }
 System.out.println("Redirect, credential rejection, playlist, sensitive flag and no-fallback tests passed");
 Account.on=true; a.caller="another"; Handoff.start(a); assert !Handoff.active(a);
 a.caller="com.stremio.one";a.intent.data.put("position",0);a.intent.data.put("startfrom",55000);
 MPVLib m=MPVLib.INSTANCE;m.time=123;Handoff.start(a);Handoff.latest.answer(-1);Handoff.loaded(a);
 assert Handoff.active(a)&&m.time==0&&a.code==0;
 Handoff h=Handoff.latest;
 Checks.Fake api=new Checks.Fake();
 h.remote=new Cloud.Session(api,new Library(Checks.link));h.remote.begin();
 Account.worker=Runnable::run;
 Handoff.pause(a);assert api.writes==0;
 m.time=1;h.run();m.time=16;android.os.SystemClock.now=16000;h.run();assert api.writes==1;
 m.time=19;m.pause=true;h.run();assert api.writes==2;
 m.time=7;assert Handoff.defer(a);assert a.finishes==1;assert !Handoff.defer(a);Handoff.send(a);Handoff.send(a);Handoff.stop(a);assert api.writes==3;
 assert api.item.getJSONObject("state").getLong("timeOffset")==7000;
 Account.worker=r->{};m.pause=false;a.intent.data.put("position",915164L); Handoff.start(a);Handoff.loaded(a);
 assert m.pause;Handoff.latest.answer(87462);assert m.time==87.462&&!m.pause;assert Handoff.active(a);
 Handoff.stop(a);a.intent.data.put("position",258507);Handoff.start(a);Handoff.latest.answer(0);Handoff.loaded(a);
 assert m.time==0;
 Handoff.stop(a);a.intent.data.put("position",258507);Handoff.start(a);Handoff.loaded(a);
 Handoff.latest.launch();assert m.time==258.507&&!m.pause;Handoff.latest.answer(87462);
 assert m.time==258.507 && Handoff.latest.stale;
 Handoff.stop(a);assert !Handoff.active(a);
 for(int target:new int[]{320987,283033,400000,500000,600000}){
   Activity b=new Activity();m.pause=false;Account.worker=r->{};
   Handoff.start(b);Handoff g=Handoff.latest;g.answer(95012);Handoff.loaded(b);
   Checks.Fake f=new Checks.Fake(){
     @Override org.json.JSONArray all() throws Exception{
       if(writes==1&&target==400000)throw new java.net.SocketTimeoutException();
       return super.all();
     }
   };
   f.item.getJSONObject("state").put("video_id",Checks.id+":1:2").put("timeOffset",95012);
   String old=f.item.toString();
   g.remote=new Cloud.Session(f,new Library(Checks.link));g.remote.begin();
   java.util.ArrayDeque<Runnable> jobs=new java.util.ArrayDeque<>();
   Account.worker=jobs::add;
   g.run();m.time=target/1000.;
   assert Handoff.defer(b);assert Handoff.defer(b);assert b.finishes==0;
   assert jobs.size()==2;
   if(target==500000){g.release(b,"timeout");assert b.finishes==1;}
   jobs.remove().run();assert f.writes==1;
   if(target<400000) f.item=new org.json.JSONObject(old);
   if(target==600000)f.item.getJSONObject("state").put("timeOffset",310000);
   jobs.remove().run();
   assert b.finishes==1 && !g.waiting;
   if(target<400000)assert f.writes==2&&f.item.getJSONObject("state").getInt("timeOffset")==target;
   if(target==600000)assert f.writes==1&&f.item.getJSONObject("state").getInt("timeOffset")==310000;
   if(target>=400000)assert g.warned;
   g.release(b,"timeout");assert b.finishes==1;
   Handoff.stop(b);
 }
 System.out.println("Exit recovery, read failure, timeout, conflict and duplicate Back passed");
 for(int scenario=0;scenario<5;scenario++){
   Activity b=new Activity();m.pause=false;Account.worker=r->{};
   Handoff.start(b);Handoff g=Handoff.latest;g.answer(100017);Handoff.loaded(b);
   Checks.Fake f=new Checks.Fake();
   f.item.getJSONObject("state").put("video_id",Checks.id+":1:2").put("timeOffset",100017).put("duration",3200000);
   String old=f.item.toString();
   g.remote=new Cloud.Session(f,new Library(Checks.link));g.remote.begin();
   Account.worker=Runnable::run;
   g.run();m.time=20.020;Handoff.pause(b);
   android.os.Handler.timers.remove(1800L).run();
   assert g.remote.readBack()==20020;
   m.time=24.983;assert Handoff.defer(b);assert b.finishes==1;
   Handoff.stop(b);
   assert g.remote.verified && f.writes==2;
   f.item=new org.json.JSONObject(old);
   if(scenario==1)f.item.getJSONObject("state").put("timeOffset",100018);
   if(scenario==2)f.item.getJSONObject("state").put("timesWatched",3);
   if(scenario==3)f.item.getJSONObject("state").put("video_id",Checks.id+":1:3");
   android.os.Handler.timers.remove(1800L).run();
   if(scenario==4)f.item.getJSONObject("state").put("timeOffset",345678);
   android.os.Handler.timers.remove(1100L).run();
   if(scenario==0){
      assert f.writes==3;
      android.os.Handler.timers.remove(1800L).run();
      assert !g.warned && g.remote.readBack()==24983;
      Cloud.Session reopen=new Cloud.Session(f,new Library(Checks.link));
      assert reopen.load()==24983;
   }else assert g.warned && f.writes==2;
 }
 System.out.println("Exit replay 100017 -> 20020 -> 24983 -> 100017 -> 24983 and four conflict guards passed");
 System.out.println("Handoff tests passed");
 }
}'''
}
with tempfile.TemporaryDirectory() as d:
 for path,body in stubs.items():
  f=Path(d)/path;f.parent.mkdir(exist_ok=True,parents=True);f.write_text(body)
 subprocess.run(['javac','-cp',str(jar),'-d',d,*stubs,*[src/name for name in ['Cloud.java','Library.java','Handoff.java','Progress.java','VideoLink.java']],root/'pad7/tests/Checks.java'],cwd=d,check=True)
 subprocess.run(['java','-ea','-cp',d+':'+str(jar),'pad7.Run'],check=True)
