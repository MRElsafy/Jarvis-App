package com.mrelsafy.jarvis;
import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.*;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

public class Vault {
    private final SharedPreferences prefs;
    private static final String ALIAS = "jarvis_vault_key";

    public Vault(Context c){
        prefs = c.getSharedPreferences("vault", Context.MODE_PRIVATE);
    }

    private SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if(ks.containsAlias(ALIAS))
            return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS, null)).getSecretKey();
        KeyGenerator gen = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build());
        return gen.generateKey();
    }

    public void put(String name, String value){
        try{
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = cipher.getIV();
            byte[] data = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            String stored = Base64.encodeToString(iv, Base64.NO_WRAP)
                + ":" + Base64.encodeToString(data, Base64.NO_WRAP);
            prefs.edit().putString("enc_" + name, stored).apply();
        }catch(Exception e){
            prefs.edit().putString("enc_" + name, null).apply();
        }
    }

    public String get(String name){
        try{
            String stored = prefs.getString("enc_" + name, null);
            if(stored == null || !stored.contains(":")) return null;
            String[] parts = stored.split(":", 2);
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] data = Base64.decode(parts[1], Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(),
                new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        }catch(Exception e){
            return null;
        }
    }

    public void putPlain(String name, String value){
        prefs.edit().putString("plain_" + name, value).apply();
    }

    public String getPlain(String name){
        return prefs.getString("plain_" + name, null);
    }

    public void remove(String name){
        prefs.edit().remove("enc_" + name)
            .remove("plain_" + name).apply();
    }
}
