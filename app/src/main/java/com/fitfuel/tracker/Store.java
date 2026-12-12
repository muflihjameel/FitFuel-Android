package com.fitfuel.tracker;

import android.content.Context;
import android.util.AtomicFile;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

final class Store {
    private static AtomicFile file(Context c) { return new AtomicFile(new File(c.getFilesDir(), "journal.json")); }
    static synchronized String read(Context c) throws Exception {
        AtomicFile f = file(c);
        if (!f.getBaseFile().exists() && !new File(f.getBaseFile().getPath()+".bak").exists()) return "";
        return new String(f.readFully(), StandardCharsets.UTF_8);
    }
    static synchronized boolean write(Context c, String json) {
        FileOutputStream out = null;
        AtomicFile f = file(c);
        try {
            JSONObject obj = new JSONObject(json);
            if (obj.optJSONArray("weights") == null || obj.optJSONArray("logs") == null || obj.optJSONArray("custom") == null || !obj.has("profile")) return false;
            out = f.startWrite();
            out.write(json.getBytes(StandardCharsets.UTF_8));
            f.finishWrite(out);
            return true;
        } catch (Exception e) { if (out != null) f.failWrite(out); return false; }
    }
    static LocalDate nextDue(Context c) {
        try {
            String data = read(c);
            if (data.isEmpty()) return null;
            JSONArray a = new JSONObject(data).getJSONArray("weights");
            LocalDate latest = null;
            for (int i=0;i<a.length();i++) {
                LocalDate d = LocalDate.parse(a.getJSONObject(i).getString("date"));
                if (!d.isAfter(LocalDate.now()) && (latest == null || d.isAfter(latest))) latest=d;
            }
            return latest == null ? null : latest.plusDays(7);
        } catch (Exception e) { return null; }
    }
}
