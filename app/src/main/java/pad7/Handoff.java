package pad7;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.*;
import android.util.Log;

import java.util.*;
import is.xyz.mpv.MPVLib;

public final class Handoff implements Runnable {
    static final Handler main=new Handler(Looper.getMainLooper());
    static final String TAG="Pad7Sync";
    static final Map<Activity,Handoff> sessions=Collections.synchronizedMap(new WeakHashMap<>());
    static volatile Handoff latest;
    final Context app;
    final int gen=Account.generation;
    final int incoming;
    int start;
    boolean answered,started,held;
    int cloudMs=-1;
    volatile boolean stale;
    final Progress progress=new Progress();
    boolean loaded,paused,ready,advanced;
    volatile boolean done;
    long sentAt;
    int first=-1,previous=-1;
    long seekDue;
    volatile int serial;
    Cloud.Session remote;
    boolean warned;
    private Handoff(Activity a,int start){app=a.getApplicationContext();incoming=start;this.start=start;}
    public static boolean active(Activity a){return sessions.containsKey(a);}
    static int offset(Intent i){
        if(i==null||i.getExtras()==null)return 0;
        int ms=Progress.incoming(i.getExtras().get("position"));
        if(ms<0)ms=Progress.incoming(i.getExtras().get("startfrom"));
        return Math.max(0,ms);
    }
    public static void start(Activity a){
        stop(a);
        if(!"com.stremio.one".equals(a.getCallingPackage())||!Account.enabled(a))return;
        Intent intent=a.getIntent();
        Handoff h=new Handoff(a,offset(intent));
        sessions.put(a,h);latest=h;
        // A null Android result leaves the external player callback without a position.
        a.setResult(Activity.RESULT_CANCELED);
        String url=intent.getDataString();
        Log.i(TAG,"r8 API only startMs="+h.start);
        Account.worker.execute(()->{
            try{
                if(!h.valid())return;
                Library match=new Library(url);
                Cloud.Session s=new Cloud.Session(new Cloud(Account.read(h.app)),match);
                int ms=s.load();
                main.post(()->h.answer(ms));
                s.index();
                h.remote=s;
                Log.i(TAG,"r8 matched "+match.type);
            }catch(Exception e){
                main.post(()->h.answer(-1));
                h.warn("Could not match or load this Stremio item. Sync skipped.");
            }
        });
    }
    boolean valid(){return latest==this && gen==Account.generation;}
    void warn(String message){
        Log.w(TAG,"r8 "+message);
        if(!warned && valid()){warned=true;main.post(()->Account.toast(app,message));}
    }
    public static void loaded(Activity a){
        Handoff h=sessions.get(a);
        if(h==null || h.done)return;
        if(h.loaded){h.close(false);return;}
        h.loaded=true;
        // Do the only initial seek here. Prevent the original seconds-only seek.
        a.getIntent().removeExtra("position");
        if(h.answered){h.launch();return;}
        try{
            if(Boolean.FALSE.equals(MPVLib.INSTANCE.getPropertyBoolean("pause"))){
                MPVLib.INSTANCE.setPropertyBoolean("pause",true);
                h.held=true;
            }
        }catch(RuntimeException ignored){}
        main.postDelayed(h::launch,3000);
    }
    void answer(int ms){
        if(!valid()||done||answered)return;
        answered=true;cloudMs=ms;
        if(started && ms>=0 && ms!=incoming){
            stale=true;
            warn("Cloud position arrived late. Sync paused to protect it. Reopen to retry.");
        }else if(loaded)launch();
    }
    void launch(){
        if(done||started||!loaded||latest!=this)return;
        started=true;
        start=cloudMs>=0?cloudMs:incoming;
        Log.i(TAG,"r8 source="+(cloudMs>=0?"api":"intent")+" resumeMs="+start+" intentMs="+incoming);
        try{MPVLib.INSTANCE.setPropertyDouble("time-pos",start/1000.0);}
        catch(Exception e){Log.w(TAG,"r8 initial seek unavailable");}
        if(held)try{MPVLib.INSTANCE.setPropertyBoolean("pause",false);}catch(RuntimeException ignored){}
        sentAt=SystemClock.elapsedRealtime();
        main.postDelayed(this,300);
    }
    void sample(boolean closing){
        if(!started||!valid()||stale)return;
        try{
            Double t=MPVLib.INSTANCE.getPropertyDouble("time-pos"),d=MPVLib.INSTANCE.getPropertyDouble("duration");
            if(t==null||t<=0||Boolean.TRUE.equals(MPVLib.INSTANCE.getPropertyBoolean("seeking")))return;
            progress.record(t,d,closing);
            int p=progress.position;
            if(progress.duration<=0)return;
            if(!ready && p>=start-2500){
                ready=true;first=p;
                Log.i(TAG,"r8 observedMs="+p);
            }
            if(!ready)return;
            if(Math.abs(p-first)>=300)advanced=true;
            boolean now=Boolean.TRUE.equals(MPVLib.INSTANCE.getPropertyBoolean("pause"));
            long tick=SystemClock.elapsedRealtime();
            if(previous>=0 && Math.abs(p-previous)>4000)seekDue=tick+850;
            previous=p;
            if(!closing && ((!paused&&now)||(seekDue!=0&&tick>=seekDue)||(!now&&tick-sentAt>=15000))){
                seekDue=0;push();
            }
            paused=now;
        }catch(RuntimeException ignored){}
    }
    void push(){
        if(!advanced || !valid() || !answered || stale)return;
        sentAt=SystemClock.elapsedRealtime();
        final int p=progress.position,d=progress.duration,n=++serial;
        Account.worker.execute(()->{
            if(!valid()||n!=serial||remote==null)return;
            try{
                String status=remote.write(p,d,()->valid()&&n==serial);
                Log.i(TAG,"r8 "+(status.equals("saved")?"submitted":status)+" positionMs="+p);
                if(status.equals("saved")||status.equals("complete")||status.equals("duplicate")){
                    verify(n,remote.last,true);
                }
                if(status.equals("conflict"))warn("Progress changed elsewhere. Sync stopped for this session.");
            }catch(Exception ex){Log.w(TAG,"r8 write failed "+Cloud.reason(ex));warn("Stremio progress update failed. Check connection or sign in again.");}
        });
    }
    void verify(int n,int target,boolean allowRetry){
        main.postDelayed(()->Account.worker.execute(()->{
            if(!valid()||serial!=n||remote.blocked)return;
            try{
                long actual=remote.readBack();
                Log.i(TAG,"r8 verify expectedMs="+target+" actualMs="+actual+" previousMs="+remote.priorOffset);
                if(actual==target || !valid() || n!=serial)return;
                if(allowRetry){
                    main.postDelayed(()->Account.worker.execute(()->{
                        if(!valid()||serial!=n||remote.blocked)return;
                        try{
                            String status=remote.recover(()->valid()&&n==serial,done&&!waiting);
                            Log.i(TAG,"r8 recovery="+status+" targetMs="+target);
                            if(status.equals("retried"))verify(n,target,false);
                            else if(status.equals("conflict"))conflict(n);
                        }catch(Exception e){Log.w(TAG,"r8 recovery failed "+Cloud.reason(e));warn("Stremio progress could not be verified.");}
                    }),1100);
                }else conflict(n);
            }catch(Exception e){Log.w(TAG,"r8 followup failed "+Cloud.reason(e));}
        }),1800);
    }
    void conflict(int n){
        if(!valid()||n!=serial)return;
        remote.blocked=true;
        warn("Different progress on server. Sync stopped for this session.");
    }
    @Override public void run(){
        if(!valid()||done)return;
        sample(false);main.postDelayed(this,450);
    }
    void close(boolean live){
        if(done)return;
        done=true;main.removeCallbacks(this);
        if(live)sample(true);
        push();
    }
    public static void pause(Activity a){
        Handoff h=sessions.get(a);
        if(h!=null&&!h.done){h.sample(true);h.push();}
    }
    volatile boolean waiting;
    // Keep the activity alive until an independent GET confirms the final save.
    // The main looper stays responsive. Re-enter finish once or time out.
    public static boolean defer(Activity a){
        Handoff h=sessions.get(a);
        if(h==null)return false;
        if(h.waiting)return true;
        if(h.done||!h.valid()||h.stale||!h.started||!h.answered)return false;
        h.close(true);
        if(!h.advanced||h.progress.duration<=0||h.progress.position<=0)return false;
        h.waiting=true;
        try{MPVLib.INSTANCE.setPropertyBoolean("pause",true);}catch(RuntimeException ignored){}
        main.postDelayed(()->h.release(a,"timeout"),4000);
        int target=Library.complete(h.progress.position,h.progress.duration)?h.progress.duration:h.progress.position;
        Account.worker.execute(()->{
            String result="no submission";
            try{
                if(h.valid()&&h.remote!=null&&h.remote.last==target&&!h.remote.blocked){
                    long got=h.remote.readBack();
                    Log.i(TAG,"r8 foreground targetMs="+target+" actualMs="+got);
                    if(got!=target && h.valid() && h.waiting){
                        String status=h.remote.recover(()->h.valid()&&h.waiting);
                        Log.i(TAG,"r8 foreground recovery="+status);
                        if(status.equals("retried")||status.equals("confirmed"))got=h.remote.readBack();
                    }
                    result=got==target?"verified":"mismatch";
                }
            }catch(Exception e){result=Cloud.reason(e);}
            String outcome=result;
            main.post(()->h.release(a,outcome));
        });
        return true;
    }
    void release(Activity a,String outcome){
        if(!waiting)return;
        waiting=false;
        if(sessions.get(a)!=this)return;
        Log.i(TAG,"r8 before return="+outcome);
        if(!"verified".equals(outcome))warn("Could not confirm Stremio save ("+outcome+").");
        a.finish();
    }
    public static void send(Activity a){
        Handoff h=sessions.get(a);if(h!=null)h.close(true);
    }
    public static void stop(Activity a){
        Handoff h=sessions.remove(a);if(h!=null)h.close(false);
    }
}
