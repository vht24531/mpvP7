package pad7;
import java.util.*;
import org.json.*;
public class Checks {
 static final String id="tt13623608";
 static final String link="http://localhost/2?torrent_name=The.Curse.2023.S01E02.2160p.mkv&media_id="+id+"&media_type=series";
 static class Fake extends Cloud {
    int writes;
    JSONObject item;
    Fake() throws Exception {super("");item=new JSONObject().put("_id",id).put("type","series").put("temp",true)
        .put("removed",true).put("name","The Curse").put("state",new JSONObject().put("timeOffset",1205000)
        .put("foreign",42).put("timesWatched",2));}
    JSONArray all() throws Exception {return item==null?new JSONArray():new JSONArray().put(new JSONObject(item.toString()));}
    JSONObject meta(Library match)throws Exception{
        JSONArray videos=new JSONArray();
        for(int i=1;i<=12;i++)videos.put(new JSONObject().put("id",id+":1:"+i));
        return new JSONObject().put("videos",videos).put("id",id).put("type","series").put("name","The Curse");
    }
    void put(JSONObject row){writes++;item=row;}
 }
 public static void main(String[] args) throws Exception {
    assert Cloud.accountLabel(new JSONObject().put("email"," test@example.org ")).equals("test@example.org");
    assert Cloud.accountLabel(new JSONObject().put("user",new JSONObject().put("_id","abc"))).equals("abc");
    try {Cloud.accountLabel(new JSONObject().put("authKey","dummy")); throw new AssertionError();}
    catch(Cloud.Failure expected){assert expected.getMessage().equals("ACCOUNT_UNAVAILABLE");}
    Fake api=new Fake();
    Library m=new Library(link);
    assert m.video().equals(id+":1:2");
    assert new Library("http://x/"+id+"%3A1%3A2").video().equals(m.video());
    assert new Library("http://x/The.Curse.S01E02.mkv").find(api.all())!=null;
    boolean rejected=false;
    try{new Library("http://x/The.Curse.S01E02.mkv").find(api.all().put(api.item));}catch(Exception e){rejected=true;}
    assert rejected;
    Cloud.Session s=new Cloud.Session(api,m);s.begin();
    assert s.write(0,2000000,()->true).equals("skip");
    assert s.write(12221,2000000,()->true).equals("saved");
    assert s.write(12221,2000000,()->true).equals("duplicate");
    assert s.write(112988,2000000,()->false).equals("skip");
    JSONObject state=api.item.getJSONObject("state");
    assert state.getInt("timeOffset")==12221 && state.getInt("foreign")==42 && api.writes==1;
    assert state.getString("video_id").equals(m.video()) && api.item.getBoolean("temp");
    s.write(1899999,2000000,()->true);
    assert api.item.getJSONObject("state").getInt("timesWatched")==2;
    assert s.write(1900000,2000000,()->true).equals("complete");
    assert s.write(1990000,2000000,()->true).equals("duplicate");
    state=api.item.getJSONObject("state");
    assert state.getInt("timesWatched")==3 && state.getInt("timeOffset")==2000000;
    String bits=Library.mark(state.getString("watched"),s.ids,id+":1:10");
    System.out.println(bits);
    assert Library.mark(bits,Collections.singletonList(id+":1:1"),id+":1:1").equals(bits);
    state.put("timeOffset",555);
    assert s.write(400000,2000000,()->true).equals("conflict") && api.writes==3;
    api.item=null;s=new Cloud.Session(api,new Library(link));s.begin();s.write(1000,2000,()->true);
    assert api.item.getBoolean("temp") && api.item.getBoolean("removed");
    assert new Library("https://x/movie?media_id=tt1234567&media_type=movie").video().equals("tt1234567");
    Fake r=new Fake();
    JSONObject st=r.item.getJSONObject("state");
    st.put("videoId",id+":1:2").put("timeOffset",87462);
    Cloud.Session check=new Cloud.Session(r,new Library(link));
    assert check.load()==87462;
    st.put("timeOffset",0);assert check.load()==0;
    st.put("videoId",id+":1:3");assert check.load()==-1;
    st.put("videoId",id+":1:2").put("duration",10000).put("timeOffset",9600);
    assert check.load()==-1;
    check.begin();check.write(8000,10000,()->true);
    assert check.readBack()==8000;
    r.item.getJSONObject("state").put("timeOffset",5000);assert check.readBack()==5000;
    assert Library.norm("Pokémon & Girl’s (2023)").equals("pokemon and girls");
    assert new Library("http://x/%5BGroup%5DThe.Curse.1080p.WEB-DL.mkv").title.equals("the curse");
    assert new Library("http://x/The.Curse.S01E02.1080p.mkv").episode==2;
    for(int[] run:new int[][]{{99308,94928},{657574,94928},{445111,95012},{445111,300000},{445111,445111}}){
        Fake cloud=new Fake();
        cloud.item.getJSONObject("state").put("video_id",id+":1:2").put("timeOffset",94928);
        String old=cloud.item.toString();
        Cloud.Session session=new Cloud.Session(cloud,new Library(link));session.begin();
        assert session.write(run[0],3237193,()->true).equals("saved");
        cloud.item=new JSONObject(old);
        cloud.item.getJSONObject("state").put("timeOffset",run[1]).put("foreign",77);
        assert session.readBack()==run[1];
        assert session.recover(()->false).equals("skip");
        String outcome=session.recover(()->true);
        if(run[1]==300000){assert outcome.equals("conflict") && cloud.writes==1;}
        else if(run[1]==run[0]){assert outcome.equals("confirmed") && cloud.writes==1;}
        else {
            assert outcome.equals("retried") && session.readBack()==run[0];
            assert session.recover(()->true).equals("skip") && cloud.writes==2;
            assert cloud.item.getJSONObject("state").getInt("foreign")==77;
        }
    }
    System.out.println("API fixture and guarded recovery tests passed");
 }
}
