package com.zeustata.cuadernopolicial.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class NoteModel {
    public static final String[] TAGS = new String[]{
            "Procedimiento",
            "Ruta de menú",
            "Error / Solución",
            "Chuleta",
            "Pendiente",
            "General"
    };

    public String id;
    public String areaId;
    public String submodule;
    public String title;
    public String tag;
    public String content;
    public boolean pinned;
    public String imageFileName;
    public List<String> photoFiles = new ArrayList<>();
    public List<String> slideStrokes = new ArrayList<>();
    public List<String> slidePins = new ArrayList<>();
    public String strokesJson;
    public String pinsJson;
    public String paperStyle;
    public long createdAt;
    public long updatedAt;

    public NoteModel() {
        long now = System.currentTimeMillis();
        this.id = UUID.randomUUID().toString();
        this.areaId = "";
        this.submodule = "";
        this.title = "";
        this.tag = "Procedimiento";
        this.content = "";
        this.pinned = false;
        this.imageFileName = "";
        this.strokesJson = "[]";
        this.pinsJson = "[]";
        this.paperStyle = "grid";
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean hasPhoto() {
        return !photoFiles.isEmpty() || (imageFileName != null && !imageFileName.trim().isEmpty());
    }

    public List<String> getAllPhotos() {
        if (photoFiles.isEmpty() && imageFileName != null && !imageFileName.trim().isEmpty()) {
            photoFiles.add(imageFileName.trim());
        }
        return photoFiles;
    }

    public void addPhotoFile(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) return;
        getAllPhotos();
        ensureSlideArrays();
        photoFiles.add(fileName.trim());
        slideStrokes.add("[]");
        slidePins.add("[]");
        imageFileName = photoFiles.get(0);
    }

    public void removePhotoAt(int index) {
        getAllPhotos();
        ensureSlideArrays();
        if (index >= 0 && index < photoFiles.size()) {
            photoFiles.remove(index);
            if (index < slideStrokes.size()) slideStrokes.remove(index);
            if (index < slidePins.size()) slidePins.remove(index);
        }
        imageFileName = photoFiles.isEmpty() ? "" : photoFiles.get(0);
    }

    private void ensureSlideArrays() {
        int count = Math.max(1, photoFiles.size());
        while (slideStrokes.size() < count) {
            slideStrokes.add(slideStrokes.isEmpty() && strokesJson != null ? strokesJson : "[]");
        }
        while (slidePins.size() < count) {
            slidePins.add(slidePins.isEmpty() && pinsJson != null ? pinsJson : "[]");
        }
    }

    public String getStrokesForSlide(int index) {
        ensureSlideArrays();
        int idx = Math.max(0, Math.min(index, slideStrokes.size() - 1));
        return slideStrokes.get(idx);
    }

    public void setStrokesForSlide(int index, String json) {
        ensureSlideArrays();
        String val = json != null ? json : "[]";
        if (index >= 0 && index < slideStrokes.size()) {
            slideStrokes.set(index, val);
        }
        if (index == 0) strokesJson = val;
    }

    public String getPinsForSlide(int index) {
        ensureSlideArrays();
        int idx = Math.max(0, Math.min(index, slidePins.size() - 1));
        return slidePins.get(idx);
    }

    public void setPinsForSlide(int index, String json) {
        ensureSlideArrays();
        String val = json != null ? json : "[]";
        if (index >= 0 && index < slidePins.size()) {
            slidePins.set(index, val);
        }
        if (index == 0) pinsJson = val;
    }

    public boolean hasInk() {
        return (strokesJson != null && strokesJson.trim().length() > 4)
                || (pinsJson != null && pinsJson.trim().length() > 4);
    }

    public boolean matchesQuery(String query) {
        if (query == null || query.trim().isEmpty()) {
            return true;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        return contains(title, q)
                || contains(submodule, q)
                || contains(tag, q)
                || contains(content, q);
    }

    private boolean contains(String field, String q) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(q);
    }

    public String getFormattedDate() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault());
        return sdf.format(new Date(updatedAt > 0 ? updatedAt : createdAt));
    }

    public String formatAsPlainText(String areaName) {
        StringBuilder sb = new StringBuilder();
        sb.append("CUADERNO POLICIAL\n");
        sb.append("========================================\n");
        sb.append("Título: ").append(title != null ? title : "").append("\n");
        if (areaName != null && !areaName.isEmpty()) {
            sb.append("Área: ").append(areaName).append("\n");
        }
        if (submodule != null && !submodule.isEmpty()) {
            sb.append("Módulo: ").append(submodule).append("\n");
        }
        if (tag != null && !tag.isEmpty()) {
            sb.append("Tipo: ").append(tag).append("\n");
        }
        sb.append("Actualizado: ").append(getFormattedDate()).append("\n");
        sb.append("----------------------------------------\n\n");
        sb.append(content != null ? content : "").append("\n");
        return sb.toString();
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("areaId", areaId);
        obj.put("submodule", submodule);
        obj.put("title", title);
        obj.put("tag", tag);
        obj.put("content", content);
        obj.put("pinned", pinned);
        obj.put("imageFileName", imageFileName != null ? imageFileName : "");
        JSONArray photosArr = new JSONArray();
        for (String pf : getAllPhotos()) {
            photosArr.put(pf);
        }
        obj.put("photoFiles", photosArr);
        JSONArray stArr = new JSONArray();
        for (String st : slideStrokes) stArr.put(st != null ? st : "[]");
        obj.put("slideStrokes", stArr);
        JSONArray pnArr = new JSONArray();
        for (String pn : slidePins) pnArr.put(pn != null ? pn : "[]");
        obj.put("slidePins", pnArr);
        obj.put("strokesJson", strokesJson != null ? strokesJson : "[]");
        obj.put("pinsJson", pinsJson != null ? pinsJson : "[]");
        obj.put("paperStyle", paperStyle != null ? paperStyle : "grid");
        obj.put("createdAt", createdAt);
        obj.put("updatedAt", updatedAt);
        return obj;
    }

    public static NoteModel fromJson(JSONObject obj) {
        NoteModel n = new NoteModel();
        n.id = obj.optString("id", UUID.randomUUID().toString());
        n.areaId = obj.optString("areaId", "");
        n.submodule = obj.optString("submodule", "");
        n.title = obj.optString("title", "Sin título");
        n.tag = obj.optString("tag", "General");
        n.content = obj.optString("content", "");
        n.pinned = obj.optBoolean("pinned", false);
        n.imageFileName = obj.optString("imageFileName", "");
        n.photoFiles = new ArrayList<>();
        JSONArray photosArr = obj.optJSONArray("photoFiles");
        if (photosArr != null) {
            for (int i = 0; i < photosArr.length(); i++) {
                String pf = photosArr.optString(i, "").trim();
                if (!pf.isEmpty()) n.photoFiles.add(pf);
            }
        }
        if (n.photoFiles.isEmpty() && !n.imageFileName.trim().isEmpty()) {
            n.photoFiles.add(n.imageFileName.trim());
        }
        n.strokesJson = obj.optString("strokesJson", "[]");
        n.pinsJson = obj.optString("pinsJson", "[]");
        n.slideStrokes = new ArrayList<>();
        JSONArray stArr = obj.optJSONArray("slideStrokes");
        if (stArr != null) {
            for (int i = 0; i < stArr.length(); i++) n.slideStrokes.add(stArr.optString(i, "[]"));
        }
        n.slidePins = new ArrayList<>();
        JSONArray pnArr = obj.optJSONArray("slidePins");
        if (pnArr != null) {
            for (int i = 0; i < pnArr.length(); i++) n.slidePins.add(pnArr.optString(i, "[]"));
        }
        n.ensureSlideArrays();
        n.paperStyle = obj.optString("paperStyle", "grid");
        n.createdAt = obj.optLong("createdAt", System.currentTimeMillis());
        n.updatedAt = obj.optLong("updatedAt", n.createdAt);
        return n;
    }
}
