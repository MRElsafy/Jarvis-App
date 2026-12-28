package com.mrelsafy.jarvis;
import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
public class Vault {
    private final SharedPreferences prefs;
    public Vault(Context c){ prefs=c.getSharedPreferences("vault",Context.MODE_PRIVATE); }
    private SecretKey key() throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if(ks.containsAlias("jarvis_key")) return ((KeyStore.SecretKeyEntry)ks.getEntry("jarvis_key",null)).getSecretKey();
        KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder("jarvis_key",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return kg.generateKey();
    }
    public void put(String k,String v){
        try{
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key());
            String data=Base64.encodeToString(c.getIV(),0)+":"+Base64.encodeToString(c.doFinal(v.getBytes("UTF-8")),0);
            prefs.edit().putString(k,data).apply();
        }catch(Exception e){}
    }
    public String get(String k){
        try{
            String data=prefs.getString(k,null); if(data==null) return null;
            String[] p=data.split(":");
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],0)));
            return new String(c.doFinal(Base64.decode(p[1],0)),"UTF-8");
        }catch(Exception e){ return null; }
    }
    public void putPlain(String k,String v){ prefs.edit().putString(k,v).apply(); }
    public String getPlain(String k){ return prefs.getString(k,null); }
}
