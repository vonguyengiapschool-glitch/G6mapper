package vn.g6mapper;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

final class Store {
    static List<Binding> load(Context c) {
        List<Binding> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("g6", 0).getString("bindings", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Binding b = new Binding();
                b.type = o.getInt("type");
                b.key = o.getInt("key");
                b.x = (float) o.getDouble("x");
                b.y = (float) o.getDouble("y");
                b.radius = (float) o.getDouble("radius");
                b.interval = o.getLong("interval");
                JSONArray s = o.getJSONArray("steps");
                for (int j = 0; j < s.length(); j++) {
                    JSONArray p = s.getJSONArray(j);
                    b.steps.add(new Binding.Step((float) p.getDouble(0), (float) p.getDouble(1), p.getLong(2)));
                }
                list.add(b);
            }
        } catch (JSONException e) {
            list.clear();
        }
        return list;
    }

    static void save(Context c, List<Binding> list) {
        JSONArray a = new JSONArray();
        try {
            for (Binding b : list) {
                JSONArray s = new JSONArray();
                for (Binding.Step p : b.steps) s.put(new JSONArray().put(p.x).put(p.y).put(p.at));
                a.put(new JSONObject().put("type", b.type).put("key", b.key).put("x", b.x).put("y", b.y)
                        .put("radius", b.radius).put("interval", b.interval).put("steps", s));
            }
        } catch (JSONException e) {
            return;
        }
        c.getSharedPreferences("g6", 0).edit().putString("bindings", a.toString()).apply();
    }
}
