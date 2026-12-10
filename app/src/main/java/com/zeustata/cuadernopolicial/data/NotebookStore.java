package com.zeustata.cuadernopolicial.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class NotebookStore {
    private static final String FILE_NAME = "cuaderno_policial_v1.json";
    public static final String EUROCOP_AREA_ID = "area_eurocop_police";

    private final File storageFile;
    private final List<AreaModel> areas = new ArrayList<>();
    private final List<NoteModel> notes = new ArrayList<>();

    public NotebookStore(Context context) {
        this(new File(context.getFilesDir(), FILE_NAME));
    }

    public NotebookStore(File storageFile) {
        this.storageFile = storageFile;
        load();
    }

    public synchronized void load() {
        areas.clear();
        notes.clear();
        if (!storageFile.exists()) {
            seedDefaults();
            save();
            return;
        }
        try {
            String json = readFile(storageFile);
            parseJsonIntoMemory(json);
            if (areas.isEmpty()) {
                seedDefaults();
                save();
            } else {
                migrateLegacyStarterNote();
            }
        } catch (Exception e) {
            seedDefaults();
        }
    }

    private void migrateLegacyStarterNote() {
        boolean changed = false;
        for (NoteModel n : notes) {
            if (n.content != null && n.content.contains("Resumen de bloques principales para orientarte en el despacho:")) {
                n.content = n.content.replace(
                        "Resumen de bloques principales para orientarte en el despacho:",
                        "Resumen de bloques principales:");
                changed = true;
            }
        }
        if (changed) {
            save();
        }
    }

    private void seedDefaults() {
        AreaModel eurocop = new AreaModel(
                EUROCOP_AREA_ID,
                "EuroCop Police",
                "ERP Policial · Desktop y Mobile",
                "#38BDF8",
                Arrays.asList(
                        "Administración y Permisos",
                        "Tráfico y Euro-OTD",
                        "SIGEM-092",
                        "Atestados y Judicial",
                        "Turnos e Inventario",
                        "EuroCop Mobile",
                        "Incidencias y Trucos"
                )
        );
        areas.add(eurocop);

        NoteModel guide = new NoteModel();
        guide.areaId = EUROCOP_AREA_ID;
        guide.submodule = "Administración y Permisos";
        guide.title = "Mapa rápido de módulos de EuroCop Police";
        guide.tag = "Chuleta";
        guide.pinned = true;
        guide.content = "Resumen de bloques principales:\n\n"
                + "1. Administración y Parametrización\n"
                + "   - Alta/baja de agentes, perfiles, permisos y plantillas.\n"
                + "   - Callejero municipal / GIS y mantenimiento de tablas.\n\n"
                + "2. Tráfico y Sanciones (EuroCop Traffic / Euro-OTD)\n"
                + "   - Atestados, accidentes, grúa y expedientes sancionadores.\n"
                + "   - Integración con DGT, TESTRA y radares/OCR.\n\n"
                + "3. Emergencias y Sala (SIGEM-092)\n"
                + "   - Recepción de avisos, despacho de patrullas y enlace 112.\n\n"
                + "4. Gestión Interna y Movilidad\n"
                + "   - Cuadrantes/turnos, inventario/armería, registro y EuroCop Mobile.\n\n"
                + "[ ] Anotar contacto de soporte interno / técnico de EuroCop\n"
                + "[ ] Apuntar rutas de menús más usadas en el despacho";
        notes.add(guide);
    }

    public synchronized boolean save() {
        try {
            String json = exportBackupJson();
            File tmp = new File(storageFile.getParentFile(), storageFile.getName() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(json.getBytes(StandardCharsets.UTF_8));
                fos.getFD().sync();
            }
            if (storageFile.exists() && !storageFile.delete()) {
                // Fallback: renameTo may still overwrite on Linux/Android
            }
            return tmp.renameTo(storageFile);
        } catch (Exception e) {
            return false;
        }
    }

    public synchronized String exportBackupJson() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("schemaVersion", 1);
        root.put("exportedAt", System.currentTimeMillis());

        JSONArray areasArr = new JSONArray();
        for (AreaModel a : areas) {
            areasArr.put(a.toJson());
        }
        root.put("areas", areasArr);

        JSONArray notesArr = new JSONArray();
        for (NoteModel n : notes) {
            notesArr.put(n.toJson());
        }
        root.put("notes", notesArr);
        return root.toString(2);
    }

    public synchronized boolean importBackupJson(String json) {
        try {
            List<AreaModel> prevAreas = new ArrayList<>(areas);
            List<NoteModel> prevNotes = new ArrayList<>(notes);
            areas.clear();
            notes.clear();
            parseJsonIntoMemory(json);
            if (areas.isEmpty()) {
                areas.addAll(prevAreas);
                notes.addAll(prevNotes);
                return false;
            }
            return save();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Exporta copia completa local (.zip): JSON de libretas/apuntes/pines/trazos + TODAS las fotos.
     */
    public synchronized boolean exportFullBackupZip(OutputStream out, File imagesDir) {
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            zos.putNextEntry(new ZipEntry("cuaderno_policial_v1.json"));
            zos.write(exportBackupJson().getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            if (imagesDir != null && imagesDir.exists() && imagesDir.isDirectory()) {
                File[] files = imagesDir.listFiles();
                if (files != null) {
                    byte[] buf = new byte[8192];
                    for (File f : files) {
                        if (f.isFile()) {
                            zos.putNextEntry(new ZipEntry("page_images/" + f.getName()));
                            try (FileInputStream fis = new FileInputStream(f)) {
                                int len;
                                while ((len = fis.read(buf)) > 0) {
                                    zos.write(buf, 0, len);
                                }
                            }
                            zos.closeEntry();
                        }
                    }
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Restaura copia completa local (.zip) con apuntes y fotos.
     */
    public synchronized boolean importFullBackupZip(InputStream in, File imagesDir) {
        try (ZipInputStream zis = new ZipInputStream(in)) {
            if (imagesDir != null && !imagesDir.exists()) imagesDir.mkdirs();
            String restoredJson = null;
            byte[] buf = new byte[8192];
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if ("cuaderno_policial_v1.json".equals(name)) {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    int len;
                    while ((len = zis.read(buf)) > 0) {
                        baos.write(buf, 0, len);
                    }
                    restoredJson = baos.toString("UTF-8");
                } else if (name.startsWith("page_images/") && !name.contains("..") && imagesDir != null) {
                    String fileName = name.substring("page_images/".length());
                    if (!fileName.isEmpty() && !fileName.contains("/")) {
                        File outFile = new File(imagesDir, fileName);
                        try (FileOutputStream fos = new FileOutputStream(outFile)) {
                            int len;
                            while ((len = zis.read(buf)) > 0) {
                                fos.write(buf, 0, len);
                            }
                        }
                    }
                }
                zis.closeEntry();
            }
            return restoredJson != null && importBackupJson(restoredJson);
        } catch (Exception e) {
            return false;
        }
    }

    private void parseJsonIntoMemory(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONArray areasArr = root.optJSONArray("areas");
        if (areasArr != null) {
            for (int i = 0; i < areasArr.length(); i++) {
                JSONObject obj = areasArr.optJSONObject(i);
                if (obj != null) {
                    areas.add(AreaModel.fromJson(obj));
                }
            }
        }
        JSONArray notesArr = root.optJSONArray("notes");
        if (notesArr != null) {
            for (int i = 0; i < notesArr.length(); i++) {
                JSONObject obj = notesArr.optJSONObject(i);
                if (obj != null) {
                    notes.add(NoteModel.fromJson(obj));
                }
            }
        }
    }

    public synchronized List<AreaModel> getAreas() {
        return new ArrayList<>(areas);
    }

    public synchronized AreaModel getAreaById(String areaId) {
        if (areaId == null) return null;
        for (AreaModel a : areas) {
            if (areaId.equals(a.id)) return a;
        }
        return null;
    }

    public synchronized void addArea(AreaModel area) {
        areas.add(area);
        save();
    }

    public synchronized void addSubmoduleToArea(String areaId, String submodule) {
        AreaModel area = getAreaById(areaId);
        if (area != null && submodule != null && !submodule.trim().isEmpty()) {
            String clean = submodule.trim();
            if (!area.submodules.contains(clean)) {
                area.submodules.add(clean);
                save();
            }
        }
    }

    public synchronized void deleteArea(String areaId) {
        for (int i = areas.size() - 1; i >= 0; i--) {
            if (areaId.equals(areas.get(i).id)) {
                areas.remove(i);
            }
        }
        for (int i = notes.size() - 1; i >= 0; i--) {
            if (areaId.equals(notes.get(i).areaId)) {
                notes.remove(i);
            }
        }
        save();
    }

    public synchronized int countNotesForArea(String areaId) {
        int count = 0;
        for (NoteModel n : notes) {
            if (areaId == null || areaId.isEmpty() || areaId.equals(n.areaId)) {
                count++;
            }
        }
        return count;
    }

    public synchronized List<NoteModel> getFilteredNotes(String areaId, String submodule, String tag, String query) {
        List<NoteModel> result = new ArrayList<>();
        for (NoteModel n : notes) {
            if (areaId != null && !areaId.isEmpty() && !areaId.equals(n.areaId)) {
                continue;
            }
            if (submodule != null && !submodule.isEmpty() && !submodule.equals(n.submodule)) {
                continue;
            }
            if (tag != null && !tag.isEmpty() && !tag.equals(n.tag)) {
                continue;
            }
            if (!n.matchesQuery(query)) {
                continue;
            }
            result.add(n);
        }
        Collections.sort(result, new Comparator<NoteModel>() {
            @Override
            public int compare(NoteModel a, NoteModel b) {
                if (a.pinned != b.pinned) {
                    return a.pinned ? -1 : 1;
                }
                return Long.compare(b.updatedAt, a.updatedAt);
            }
        });
        return result;
    }

    public synchronized NoteModel getNoteById(String noteId) {
        if (noteId == null) return null;
        for (NoteModel n : notes) {
            if (noteId.equals(n.id)) return n;
        }
        return null;
    }

    public synchronized void upsertNote(NoteModel note) {
        note.updatedAt = System.currentTimeMillis();
        for (int i = 0; i < notes.size(); i++) {
            if (note.id.equals(notes.get(i).id)) {
                notes.set(i, note);
                save();
                return;
            }
        }
        notes.add(0, note);
        save();
    }

    public synchronized void deleteNote(String noteId) {
        for (int i = notes.size() - 1; i >= 0; i--) {
            if (noteId.equals(notes.get(i).id)) {
                notes.remove(i);
            }
        }
        save();
    }

    public synchronized void togglePin(String noteId) {
        NoteModel n = getNoteById(noteId);
        if (n != null) {
            n.pinned = !n.pinned;
            save();
        }
    }

    private String readFile(File file) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}
