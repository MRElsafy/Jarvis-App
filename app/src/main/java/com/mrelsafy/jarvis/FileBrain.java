package com.mrelsafy.jarvis;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

public class FileBrain {
    public interface Callback { void onDone(String name, String content); }

    public static void read(Context ctx, Uri uri, Callback cb){
        new Thread(() -> {
            String name = "ملف";
            StringBuilder out = new StringBuilder();
            try{
                Cursor c = ctx.getContentResolver().query(uri, null, null, null, null);
                if(c != null && c.moveToFirst()){
                    int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if(i >= 0) name = c.getString(i);
                    c.close();
                }
                byte[] data = readAll(ctx.getContentResolver().openInputStream(uri));
                String lower = name.toLowerCase();
                out.append("اسم الملف: ").append(name)
                   .append("\nحجمه: ").append(data.length / 1024).append(" كيلوبايت\n\n");
                if(lower.endsWith(".docx") || lower.endsWith(".xlsx")
                        || lower.endsWith(".pptx")){
                    out.append(readOffice(data));
                } else if(lower.endsWith(".pdf")){
                    out.append(readPdf(data));
                } else if(lower.endsWith(".apk") || lower.endsWith(".zip")
                        || lower.endsWith(".jar")){
                    out.append(readArchive(data));
                } else if(isText(lower)){
                    out.append(new String(data, StandardCharsets.UTF_8));
                } else {
                    out.append("ملف ثنائي، أول نصوص مقروءة جواه:\n")
                       .append(extractStrings(data, 3000));
                }
            }catch(Exception e){
                out.append("ما عرفتش أقرا الملف: ").append(e.getMessage());
            }
            String content = out.toString();
            if(content.length() > 14000)
                content = content.substring(0, 14000) + "\n... (اتقص عشان طويل)";
            String finalName = name;
            String finalContent = content;
            new android.os.Handler(android.os.Looper.getMainLooper())
                .post(() -> cb.onDone(finalName, finalContent));
        }).start();
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    private static boolean isText(String n){
        String[] ext = {".txt",".md",".java",".kt",".py",".js",".ts",".html",
            ".css",".xml",".json",".csv",".gradle",".properties",".c",".cpp",
            ".h",".php",".rb",".go",".rs",".sh",".yml",".yaml",".sql"};
        for(String e : ext) if(n.endsWith(e)) return true;
        return false;
    }

    private static String readOffice(byte[] data) throws Exception {
        StringBuilder sb = new StringBuilder();
        ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data));
        ZipEntry e;
        while((e = zip.getNextEntry()) != null){
            String n = e.getName();
            if(n.endsWith("document.xml") || n.contains("sharedStrings")
                    || n.contains("slides/slide")){
                String xml = new String(readAll(zip), StandardCharsets.UTF_8);
                sb.append(xml.replaceAll("<[^>]+>", " ")
                             .replaceAll("\\s+", " ")).append("\n");
            }
        }
        zip.close();
        return sb.length() == 0 ? "ما لقيتش نص جوه الملف" : sb.toString();
    }

    private static String readArchive(byte[] data) throws Exception {
        StringBuilder sb = new StringBuilder("بنية الملف من جوه:\n");
        ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data));
        ZipEntry e;
        int count = 0;
        byte[] dex = null;
        while((e = zip.getNextEntry()) != null){
            count++;
            if(count <= 120)
                sb.append("- ").append(e.getName())
                  .append(" (").append(e.getSize() / 1024).append(" كيلو)\n");
            if(e.getName().endsWith(".dex") && dex == null)
                dex = readAll(zip);
        }
        zip.close();
        sb.append("إجمالي الملفات جواه: ").append(count).append("\n");
        if(dex != null)
            sb.append("\nأسماء ونصوص من الكود المترجم:\n")
              .append(extractStrings(dex, 5000));
        return sb.toString();
    }

    private static String readPdf(byte[] data){
        StringBuilder sb = new StringBuilder();
        String raw = new String(data, StandardCharsets.ISO_8859_1);
        int idx = 0;
        while(true){
            int s = raw.indexOf("stream", idx);
            if(s < 0) break;
            int start = s + 6;
            if(start < raw.length() && raw.charAt(start) == '\r') start++;
            if(start < raw.length() && raw.charAt(start) == '\n') start++;
            int end = raw.indexOf("endstream", start);
            if(end < 0) break;
            idx = end + 9;
            try{
                byte[] chunk = Arrays.copyOfRange(data, start, end);
                InflaterInputStream inf = new InflaterInputStream(
                    new ByteArrayInputStream(chunk));
                String text = new String(readAll(inf), StandardCharsets.ISO_8859_1);
                sb.append(extractPdfText(text)).append("\n");
            }catch(Exception ignored){}
        }
        String result = sb.toString().trim();
        return result.isEmpty()
            ? "البي دي إف ده شكله صور ممسوحة، ما فيهوش نص أقراه"
            : result;
    }

    private static String extractPdfText(String s){
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while(i < s.length()){
            if(s.charAt(i) == '('){
                StringBuilder t = new StringBuilder();
                i++;
                int depth = 1;
                while(i < s.length() && depth > 0){
                    char ch = s.charAt(i);
                    if(ch == '\\' && i + 1 < s.length()){ t.append(s.charAt(i + 1)); i += 2; }
                    else if(ch == '('){ depth++; t.append(ch); i++; }
                    else if(ch == ')'){ depth--; if(depth > 0) t.append(ch); i++; }
                    else { t.append(ch); i++; }
                }
                if(t.length() > 0) sb.append(t).append(" ");
            } else i++;
        }
        return sb.toString();
    }

    private static String extractStrings(byte[] data, int limit){
        StringBuilder sb = new StringBuilder();
        StringBuilder cur = new StringBuilder();
        for(byte b : data){
            int v = b & 0xFF;
            if(v >= 32 && v < 127) cur.append((char) v);
            else {
                if(cur.length() >= 5) sb.append(cur).append("\n");
                cur.setLength(0);
                if(sb.length() > limit) break;
            }
        }
        return sb.toString();
    }
}
