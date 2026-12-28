package com.mrelsafy.jarvis;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

public class Gemini {
    public interface Callback {
        void onResult(String text);
    }

    private static final String MODEL = "gemini-2.5-flash";
    private static final Handler main = new Handler(Looper.getMainLooper());

    public static void ask(String apiKey, String prompt, Callback cb){
        new Thread(() -> {
            String result;
            try{
                JSONObject part = new JSONObject().put("text", prompt);
                JSONObject content = new JSONObject()
                    .put("parts", new JSONArray().put(part));
                JSONObject config = new JSONObject()
                    .put("temperature", 0.8)
                    .put("maxOutputTokens", 2048);
                JSONObject body = new JSONObject()
                    .put("contents", new JSONArray().put(content))
                    .put("generationConfig", config);

                URL url = new URL("https://generativelanguage.googleapis.com"
                    + "/v1beta/models/" + MODEL + ":generateContent");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(60000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("x-goog-api-key", apiKey.trim());

                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();

                int code = conn.getResponseCode();
                InputStream in = code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder sb = new StringBuilder();
                BufferedReader br = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while((line = br.readLine()) != null) sb.append(line);
                br.close();

                if(code < 200 || code >= 300){
                    result = "😢 معلش، Gemini رد بخطأ رقم " + code
                        + "، اتأكد إن المفتاح صح والنت شغال";
                } else {
                    JSONObject json = new JSONObject(sb.toString());
                    JSONArray candidates = json.optJSONArray("candidates");
                    if(candidates == null || candidates.length() == 0){
                        result = "😢 معلش، ما وصلنيش رد، جرب تقولها بطريقة تانية";
                    } else {
                        JSONArray parts = candidates.getJSONObject(0)
                            .getJSONObject("content").getJSONArray("parts");
                        StringBuilder text = new StringBuilder();
                        for(int i = 0; i < parts.length(); i++){
                            String t = parts.getJSONObject(i).optString("text", "");
                            if(!t.isEmpty()){
                                if(text.length() > 0) text.append("\n");
                                text.append(t);
                            }
                        }
                        result = text.length() == 0
                            ? "😢 معلش، الرد وصل فاضي، جرب تاني"
                            : text.toString().trim();
                    }
                }
            }catch(Exception e){
                result = "😢 معلش، ما عرفتش أوصل لعقلي، شوف النت وجرب تاني";
            }
            String finalResult = result;
            main.post(() -> cb.onResult(finalResult));
        }).start();
    }
}
