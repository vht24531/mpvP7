package pad7;

import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

class Cloud {
    static final class Failure extends IOException { Failure(String code){super(code);} }
    static String reason(Exception e){
        return e instanceof Failure ? e.getMessage() : e.getClass().getSimpleName();
    }
    static JSONObject request(String url,JSONObject body) throws Exception {
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(6000); c.setReadTimeout(9000); c.setUseCaches(false);
        try{
            if(body!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json");
                try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            }
            if(c.getResponseCode()!=200)throw new Failure("HTTP_"+c.getResponseCode());
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] b=new byte[16384];int n;
                while((n=in.read(b))!=-1){
                    if(data.size()+n>32*1024*1024)throw new IOException("size");
                    data.write(b,0,n);
                }
            }
            JSONObject reply=new JSONObject(data.toString("UTF-8"));
            if(!reply.isNull("error") || (body!=null && !reply.has("result"))){
                JSONObject error=reply.optJSONObject("error");
                throw new Failure("API_"+(error==null?-1:error.optInt("code",-1)));
            }
            return reply;
        }finally{c.disconnect();}
    }
    static String login(String email,String pass) throws Exception {
        String key=request("https://api.strem.io/api/login",new JSONObject().put("email",email)
            .put("password",pass).put("facebook",false)).getJSONObject("result").getString("authKey");
        if(key.isEmpty())throw new IOException();
        return key;
    }
    static String accountLabel(JSONObject result) throws Failure {
        JSONObject user=result.optJSONObject("user");
        if(user==null)user=result;
        for(String field:new String[]{"email","_id","id"}){
            Object value=user.opt(field);
            if(value instanceof String && !((String)value).trim().isEmpty())return ((String)value).trim();
        }
        throw new Failure("ACCOUNT_UNAVAILABLE");
    }
    String identity() throws Exception {
        return accountLabel(request("https://api.strem.io/api/getUser",new JSONObject().put("authKey",key)).getJSONObject("result"));
    }
    String key;
    Cloud(String key){this.key=key;}
    JSONObject body() throws Exception {return new JSONObject().put("collection","libraryItem").put("authKey",key);}
    JSONArray all() throws Exception {
        return request("https://api.strem.io/api/datastoreGet",body().put("all",true)).getJSONArray("result");
    }
    void put(JSONObject item) throws Exception {
        JSONObject r=request("https://api.strem.io/api/datastorePut",body().put("changes",new JSONArray().put(item)));
        JSONObject result=r.optJSONObject("result");
        if(!Boolean.TRUE.equals(r.opt("result")) && (result==null||!result.optBoolean("success",false)))
            throw new Failure("PUT_unconfirmed");
    }
    JSONObject meta(Library match) throws Exception {
        match.checkType(match.type);
        return request("https://v3-cinemeta.strem.io/meta/"+match.type+"/"+match.id+".json",null).getJSONObject("meta");
    }
    // Serialize all access on one worker. Never replay a queue after a process restart.
    static final class Session {
        final Cloud api;
        final Library match;
        String expected, priorVersion;
        long priorOffset=-1, priorCount;
        int launchOffset=-1;
        long launchCount;
        boolean verified;
        boolean retried;
        boolean blocked,counted;
        int last=-1, duration=-1;
        JSONObject metadata;
        List<String> ids=new ArrayList<>();
        Session(Cloud api,Library m){this.api=api;match=m;}
        static String version(JSONObject item){
            if(item==null)return "absent";
            JSONObject s=item.optJSONObject("state");
            if(s==null)return "empty";
            String watched=s.optString("lastWatched");
            try{watched=Long.toString(java.time.Instant.parse(watched).toEpochMilli());}catch(Exception ignore){}
            return s.optString("video_id",s.optString("videoId"))+"/"+s.optLong("timeOffset",0)+"/"+watched;
        }
        static String video(JSONObject state){
            String v=state.optString("video_id","");
            return v.isEmpty()||v.equals("null")?state.optString("videoId",""):v;
        }
        boolean same(JSONObject state){
            if(state==null)return false;
            String v=video(state);
            return match.video().equals(v)||(match.season<0 && v.isEmpty());
        }
        int resume(JSONObject item){
            if(item==null)return -1;
            JSONObject state=item.optJSONObject("state");
            if(!same(state))return -1;
            long p=state.optLong("timeOffset",-1),d=state.optLong("duration",0);
            if(p<0 || p>Integer.MAX_VALUE || (d>0 && p>=d*0.95))return -1;
            return (int)p;
        }
        int load() throws Exception {
            JSONObject item=match.find(api.all());
            expected=version(item);
            launchOffset=resume(item);
            if(launchOffset>=0)launchCount=item.getJSONObject("state").optLong("timesWatched",0);
            return launchOffset;
        }
        void begin() throws Exception {load();index();}
        void index() throws Exception {
            if("absent".equals(expected)){
                metadata=api.meta(match);
                match.create(metadata);
            }
            if(match.season<0) ids.add(match.id);
            else {
                try{
                    if(metadata==null)metadata=api.meta(match);
                    JSONArray videos=metadata.getJSONArray("videos");
                    for(int i=0;i<videos.length();i++){
                        String id=videos.getJSONObject(i).optString("id","");
                        if(!id.isEmpty())ids.add(id);
                    }
                }catch(Exception noIndex){ids.clear();}
                if(!ids.isEmpty()&&!ids.contains(match.video()))throw new IOException("unknown episode");
            }
        }
        long readBack() throws Exception {
            JSONObject row=match.find(api.all());
            JSONObject st=row==null?null:row.optJSONObject("state");
            if(!same(st))return -1;
            long observed=st.optLong("timeOffset",-1);
            if(observed==last){expected=version(row);verified=true;}
            return observed;
        }
        // Re-read just before a single retry. Never blindly resend the old row.
        String recover(java.util.function.BooleanSupplier valid) throws Exception {
            return recover(valid,false);
        }
        String recover(java.util.function.BooleanSupplier valid,boolean afterExit) throws Exception {
            if(blocked || retried || last<=0 || !valid.getAsBoolean())return "skip";
            JSONObject row=match.find(api.all());
            JSONObject st=row==null?null:row.optJSONObject("state");
            if(!same(st))return "conflict";
            long observed=st.optLong("timeOffset",-1);
            if(observed==last){expected=version(row);return "confirmed";}
            // Permit sub-quarter-second drift only on the same episode, with a
            // large jump and no change to the prior watch count.
            boolean near=priorOffset>0 && observed>0 && Math.abs(observed-priorOffset)<=250
                && Math.abs(last-priorOffset)>3000 && st.optLong("timesWatched",0)==priorCount;
            // An intermediate checkpoint can hide a rollback to the launch position.
            // Only permit the exact launch offset after a confirmed exit save.
            boolean launchReplay=afterExit && verified && !counted && launchOffset>0
                && observed==launchOffset && Math.abs(last-launchOffset)>3000
                && launchCount==priorCount && st.optLong("timesWatched",0)==launchCount
                && st.optLong("duration",duration)>observed;
            if(priorOffset<0 || st.optLong("timesWatched",0)!=priorCount ||
                (!priorVersion.equals(version(row)) && !near && !launchReplay))return "conflict";
            if(Library.complete(last,duration))return "conflict";
            match.update(row,last,duration,ids,counted);
            if(!valid.getAsBoolean())return "skip";
            retried=true;
            api.put(row);
            expected=version(row);
            return "retried";
        }
        String write(int p,int d,java.util.function.BooleanSupplier valid) throws Exception {
            if(blocked || expected==null || p<=0 || d<=0 || p>d || !valid.getAsBoolean())return "skip";
            boolean complete=Library.complete(p,d);
            int next=complete?d:p;
            if(last==next && d==duration)return "duplicate";
            JSONObject row=match.find(api.all());
            if(!expected.equals(version(row))){
                blocked=true;
                return "conflict";
            }
            JSONObject before=row==null?null:row.optJSONObject("state");
            priorOffset=same(before)?before.optLong("timeOffset",-1):-1;
            priorCount=before==null?0:before.optLong("timesWatched",0);
            priorVersion=expected;
            retried=false;verified=false;
            if(row==null)row=match.create(metadata);
            match.update(row,p,d,ids,counted);
            if(!valid.getAsBoolean())return "skip";
            api.put(row);
            expected=version(row);last=next;duration=d;counted|=complete;
            return complete?"complete":"saved";
        }
    }
}
