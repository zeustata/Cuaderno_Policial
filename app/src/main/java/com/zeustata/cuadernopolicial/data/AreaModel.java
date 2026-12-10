package com.zeustata.cuadernopolicial.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AreaModel {
    public String id;
    public String name;
    public String subtitle;
    public String colorHex;
    public List<String> submodules = new ArrayList<>();
    public long createdAt;

    public AreaModel() {
        this.id = UUID.randomUUID().toString();
        this.colorHex = "#38BDF8";
        this.createdAt = System.currentTimeMillis();
    }

    public AreaModel(String id, String name, String subtitle, String colorHex, List<String> submodules) {
        this.id = id != null ? id : UUID.randomUUID().toString();
        this.name = name != null ? name.trim() : "";
        this.subtitle = subtitle != null ? subtitle.trim() : "";
        this.colorHex = colorHex != null ? colorHex : "#38BDF8";
        this.submodules = submodules != null ? new ArrayList<>(submodules) : new ArrayList<>();
        this.createdAt = System.currentTimeMillis();
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("name", name);
        obj.put("subtitle", subtitle);
        obj.put("colorHex", colorHex);
        obj.put("createdAt", createdAt);
        JSONArray arr = new JSONArray();
        for (String s : submodules) {
            arr.put(s);
        }
        obj.put("submodules", arr);
        return obj;
    }

    public static AreaModel fromJson(JSONObject obj) {
        AreaModel area = new AreaModel();
        area.id = obj.optString("id", UUID.randomUUID().toString());
        area.name = obj.optString("name", "Sin nombre");
        area.subtitle = obj.optString("subtitle", "");
        area.colorHex = obj.optString("colorHex", "#38BDF8");
        area.createdAt = obj.optLong("createdAt", System.currentTimeMillis());
        area.submodules = new ArrayList<>();
        JSONArray arr = obj.optJSONArray("submodules");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "").trim();
                if (!s.isEmpty()) {
                    area.submodules.add(s);
                }
            }
        }
        return area;
    }
}
