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
    static boolean enabled(Context c){return file(c).getBaseFile().isFile();}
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
        try{out.write(cipher.getIV());out.write(raw);f.finishWrite(out);generation++;}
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
    static void show(Activity a){
        boolean on=enabled(a);
        AlertDialog.Builder builder=new AlertDialog.Builder(a).setTitle("Stremio sync")
            .setNegativeButton("Close",null);
        if(on){
            builder.setMessage("API sync enabled for Stremio launches. Disable to remove the saved session from this tablet.")
                .setPositiveButton("Disable",(dialog,which)->{disable(a);toast(a,"Stremio API sync disabled");}).show();
            return;
        }
        LinearLayout form=new LinearLayout(a);form.setOrientation(LinearLayout.VERTICAL);
        int px=(int)(24*a.getResources().getDisplayMetrics().density); form.setPadding(px,0,px,0);
        EditText email=new EditText(a), password=new EditText(a);
        email.setHint("Stremio email");email.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password.setHint("Password or session key");
        password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(email);form.addView(password);
        AlertDialog d=builder.setMessage("Enable direct progress updates every 15 seconds and on pause or exit. Sign in with Stremio, or leave email empty to use a session key. Only the encrypted session key is saved. To return, hold the app icon and select Stremio sync.")
            .setView(form).setPositiveButton("Enable",null).create();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.show();
        d.getButton(-1).setOnClickListener(v->{
            String user=email.getText().toString().trim(),pass=password.getText().toString();
            if(pass.isEmpty())return;
            password.setText("");d.dismiss();
            Context c=a.getApplicationContext();int gen=generation;
            toast(c,"Checking Stremio account…");
            worker.execute(()->{
                try{
                    String key=user.isEmpty()?pass.trim():Cloud.login(user,pass);
                    new Cloud(key).all();
                    store(c,key,gen);
                    a.runOnUiThread(()->toast(c,"Stremio API sync enabled"));
                }catch(Exception e){
                    a.runOnUiThread(()->toast(c,"Could not enable sync. Check login or session key and try again."));
                }
            });
        });
    }
}
