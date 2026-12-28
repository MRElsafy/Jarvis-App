package com.mrelsafy.jarvis;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
public class Gemini {
    public interface Callback{ void onReply(String text); }
    public static void ask(String apiKey,String prompt,Callback cb){
        new Thread(()->{
            try{
                URL url=new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent");
                HttpURLConnection con=(HttpURLConnection)url.openConnection();
                con.setRequestMethod("POST"); con.setDoOutput(true);
                con.setRequestProperty("Content-Type","application/json");
                con.setRequestProperty("x-goog-api-key",apiKey);
                JSONObject body=new JSONObject();
                JSONArray parts=new JSONArray();
                parts.put(new JSONObject().put("text","انت Jarvis، مساعد مصري ذكي ومختصر، رد بالعربي المصري. طلب صاحبك: "+prompt));
                body.put("contents",new JSONArray().put(new JSONObject().put("parts",parts)));
                OutputStream os=con.getOutputStream(); os.write(body.toString().getBytes("UTF-8")); os.close();
                BufferedReader br=new BufferedReader(new InputStreamReader(
                    con.getResponseCode()<400?con.getInputStream():con.getErrorStream(),"UTF-8"));
                StringBuilder sb=new StringBuilder(); String line;
                while((line=br.readLine())!=null) sb.append(line);
                JSONObject res=new JSONObject(sb.toString());
                String text=res.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
                cb.onReply(text);
            }catch(Exception e){ cb.onReply("حصلت مشكلة في الاتصال بـ Gemini، اتأكد من النت والمفتاح."); }
        }).start();
    }
}
