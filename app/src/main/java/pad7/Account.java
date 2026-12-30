package pad7;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Icon;
import android.security.keystore.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import android.util.AtomicFile;

public final class Account {
    static final ExecutorService worker=Executors.newSingleThreadExecutor();
    static final String ACTION="app.marlboroadvance.pad7x.SYNC", ALIAS="pad7.api.v4";
    static volatile int generation;
    static AtomicFile file(Context c){return new AtomicFile(new File(c.getNoBackupFilesDir(),"api-v4"));}
    static boolean saved(Context c){return file(c).getBaseFile().isFile();}
    static boolean enabled(Context c){return saved(c) && !c.getSharedPreferences("pad7-api",0).getBoolean("paused",false);}
    static SecretKey secret(boolean create) throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!create)throw new IOException();
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    static String read(Context c) throws Exception {
        byte[] raw=file(c).readFully();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,secret(false),new GCMParameterSpec(128,raw,0,12));
        return new String(cipher.doFinal(raw,12,raw.length-12),StandardCharsets.UTF_8);
    }
    static synchronized void store(Context c,String key,int gen) throws Exception {
        if(gen!=generation)return;
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,secret(true));
        byte[] raw=cipher.doFinal(key.getBytes(StandardCharsets.UTF_8));
        AtomicFile f=file(c); FileOutputStream out=f.startWrite();
        try{out.write(cipher.getIV());out.write(raw);f.finishWrite(out);pause(c,false);}
        catch(Exception e){f.failWrite(out);throw e;}
    }
    static synchronized void disable(Context c){generation++;file(c).delete();}
    static void toast(Context c,String s){Toast.makeText(c.getApplicationContext(),s,Toast.LENGTH_LONG).show();}
    public static void setup(Activity a){
        boolean shortcut=ACTION.equals(a.getIntent().getAction());
        try{
            ShortcutManager manager=a.getSystemService(ShortcutManager.class);
            ShortcutInfo info=new ShortcutInfo.Builder(a,"api")
                .setShortLabel("Stremio sync").setIcon(Icon.createWithResource(a,a.getApplicationInfo().icon))
                .setIntent(new Intent(a,a.getClass()).setAction(ACTION)).build();
            manager.addDynamicShortcuts(Collections.singletonList(info));
        }catch(Exception ignored){}
        SharedPreferences pref=a.getSharedPreferences("pad7-api",0);
        if(shortcut || !pref.getBoolean("asked",false)){
            a.getWindow().getDecorView().post(()->{
                if(a.isFinishing()||a.isDestroyed())return;
                show(a);pref.edit().putBoolean("asked",true).apply();
            });
        }
    }
    static synchronized void pause(Context c,boolean paused){
        c.getSharedPreferences("pad7-api",0).edit().putBoolean("paused",paused).apply();
        generation++;
    }
    static LinearLayout panel(Activity a){
        LinearLayout form=new LinearLayout(a);
        form.setOrientation(LinearLayout.VERTICAL);
        int px=Math.round(24*a.getResources().getDisplayMetrics().density);
        form.setPadding(px,px/2,px,px/2);
        return form;
    }
    static void action(LinearLayout form,String label,Runnable task){
        Button b=new Button(form.getContext());
        b.setText(label);
        b.setOnClickListener(v->task.run());
        form.addView(b);
    }
    static void open(AlertDialog d){
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.show();
    }
    public static void show(Context context){
        while(context instanceof ContextWrapper && !(context instanceof Activity))
            context=((ContextWrapper)context).getBaseContext();
        if(context instanceof Activity)settings((Activity)context);
    }
    static void settings(Activity a){
        if(a.isDestroyed()||a.isFinishing())return;
        Context c=a.getApplicationContext();
        int gen=generation;
        boolean account=saved(c), active=enabled(c);
        LinearLayout form=panel(a);
        ScrollView scroll=new ScrollView(a);
        scroll.addView(form);
        AlertDialog d=new AlertDialog.Builder(a).setTitle("Stremio sync")
            .setView(scroll).setNegativeButton("Close",null).create();
        TextView status=new TextView(a);
        status.setTextSize(17);
        status.setText(account?"Checking saved session…":"Signed out");
        form.addView(status);
        TextView info=new TextView(a);
        info.setText(active?"API sync is on for videos opened from Stremio. Use the same account in both apps.":
            account?"API sync is paused. Your session is saved on this device.":
            "Sign in with your Stremio account to sync playback progress.");
        int gap=Math.round(12*a.getResources().getDisplayMetrics().density);
        info.setPadding(0,gap,0,gap);
        form.addView(info);
        action(form,account?"Switch account":"Sign in",()->{d.dismiss();login(a);});
        if(account){
            action(form,active?"Pause sync":"Resume sync",()->{
                if(gen==generation)pause(c,active);
                d.dismiss();settings(a);
            });
            action(form,"Check again",()->{d.dismiss();settings(a);});
            action(form,"Sign out",()->new AlertDialog.Builder(a).setTitle("Sign out of mpvP7?")
                .setMessage("Remove the saved session from this device. Your Stremio app and watch history will stay unchanged.")
                .setNegativeButton("Cancel",null).setPositiveButton("Sign out",(dialog,which)->{
                    if(gen==generation)disable(c);
                    d.dismiss();settings(a);
                }).show());
        }
        open(d);
        if(account)worker.execute(()->{
            if(gen!=generation)return;
            String result;
            try{result="Signed in as\n"+new Cloud(read(c)).identity();}
            catch(Exception e){result="Saved session could not be verified. Check your connection or sign in again.";}
            String message=result;
            a.runOnUiThread(()->{
                if(gen==generation && d.isShowing())status.setText(message);
            });
        });
    }
    static void login(Activity a){
        Context c=a.getApplicationContext();
        int gen=generation;
        LinearLayout form=panel(a);
        EditText email=new EditText(a), password=new EditText(a);
        email.setHint("Stremio email");
        email.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password.setHint("Password or session key");
        password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(email);form.addView(password);
        TextView feedback=new TextView(a);
        feedback.setText("For a session key, leave email empty. Signing in enables API sync. Only the encrypted session key is saved.");
        form.addView(feedback);
        ScrollView scroll=new ScrollView(a);
        scroll.addView(form);
        AlertDialog d=new AlertDialog.Builder(a).setTitle(saved(a)?"Switch Stremio account":"Sign in to Stremio")
            .setView(scroll).setPositiveButton("Sign in",null).setNegativeButton("Cancel",null).create();
        d.setOnDismissListener(dialog->settings(a));
        open(d);
        Button submit=d.getButton(AlertDialog.BUTTON_POSITIVE);
        submit.setOnClickListener(v->{
            String user=email.getText().toString().trim(),pass=password.getText().toString();
            if(pass.isEmpty()){password.setError("Enter a password or session key");return;}
            password.setText("");
            submit.setEnabled(false);
            feedback.setText("Checking Stremio account…");
            worker.execute(()->{
                try{
                    String key=user.isEmpty()?pass.trim():Cloud.login(user,pass);
                    Cloud cloud=new Cloud(key);
                    cloud.identity();
                    cloud.all();
                    a.runOnUiThread(()->{
                        if(!d.isShowing()||a.isDestroyed()||a.isFinishing())return;
                        if(gen!=generation){d.dismiss();return;}
                        try{store(c,key,gen);d.dismiss();}
                        catch(Exception e){feedback.setText("Could not save this session.");submit.setEnabled(true);}
                    });
                }catch(Exception e){
                    a.runOnUiThread(()->{
                        if(!d.isShowing())return;
                        feedback.setText("Sign-in failed. Check your connection and credentials. No changes were made.");
                        submit.setEnabled(true);
                    });
                }
            });
        });
    }
}
