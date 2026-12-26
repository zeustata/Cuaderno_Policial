package com.zeustata.cuadernopolicial.data;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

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
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class NotebookStore {
    private static final String LEGACY_PLAIN_FILE_NAME = "cuaderno_policial_v1.json";
    private static final String ENCRYPTED_FILE_NAME = "cuaderno_policial_v1.enc";
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String KEY_ALIAS = "zeustata_cuaderno_policial_v1";
    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    public static final String EUROCOP_AREA_ID = "area_eurocop_police";

    private final File storageFile;
    private final File legacyPlainFile;
    private final boolean useEncryption;
    private boolean loadFailed = false;
    private final List<AreaModel> areas = new ArrayList<>();
    private final List<NoteModel> notes = new ArrayList<>();

    public NotebookStore(Context context) {
        File dir = context.getApplicationContext().getFilesDir();
        this.storageFile = new File(dir, ENCRYPTED_FILE_NAME);
        this.legacyPlainFile = new File(dir, LEGACY_PLAIN_FILE_NAME);
        this.useEncryption = true;
        load();
    }

    public NotebookStore(File storageFile) {
        this.storageFile = storageFile;
        this.legacyPlainFile = null;
        this.useEncryption = false;
        load();
    }

    public synchronized boolean isLoadFailed() {
        return loadFailed;
    }

    public synchronized void load() {
        areas.clear();
        notes.clear();
        loadFailed = false;
        if (useEncryption) {
            if (storageFile.exists() && storageFile.length() > 0L) {
                try {
                    String json = readEncryptedFile(storageFile);
                    parseJsonIntoMemory(json);
                    removePreinstalledEurocopIfUnused();
                    if (legacyPlainFile != null && legacyPlainFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        legacyPlainFile.delete();
                    }
                    return;
                } catch (Exception e) {
                    // Nunca sobrescribir un archivo cifrado existente con un cuaderno vacío ante fallo puntual de KeyStore
                    areas.clear();
                    notes.clear();
                    loadFailed = true;
                    return;
                }
            }
            if (legacyPlainFile != null && legacyPlainFile.exists() && legacyPlainFile.length() > 0L) {
                try {
                    String json = readFile(legacyPlainFile);
                    parseJsonIntoMemory(json);
                    removePreinstalledEurocopIfUnused();
                    if (save()) {
                        //noinspection ResultOfMethodCallIgnored
                        legacyPlainFile.delete();
                    }
                    return;
                } catch (Exception e) {
                    areas.clear();
                    notes.clear();
                    loadFailed = true;
                    return;
                }
            }
            save();
            return;
        }
        if (!storageFile.exists()) {
            save();
            return;
        }
        try {
            String json = readFile(storageFile);
            parseJsonIntoMemory(json);
            removePreinstalledEurocopIfUnused();
        } catch (Exception e) {
            areas.clear();
            notes.clear();
            if (storageFile.length() > 0L) {
                loadFailed = true;
            }
        }
    }

    private void removePreinstalledEurocopIfUnused() {
        AreaModel preinstalled = null;
        for (AreaModel a : areas) {
            if (EUROCOP_AREA_ID.equals(a.id)) {
                preinstalled = a;
                break;
            }
        }
        if (preinstalled == null) return;

        List<NoteModel> eurocopNotes = new ArrayList<>();
        boolean hasUserNotes = false;
        for (NoteModel n : notes) {
            if (EUROCOP_AREA_ID.equals(n.areaId)) {
                eurocopNotes.add(n);
                boolean isStarter = "Mapa rápido de módulos de EuroCop Police".equals(n.title)
                        && (n.getAllPhotos().isEmpty());
                if (!isStarter) {
                    hasUserNotes = true;
                }
            }
        }
        if (!hasUserNotes) {
            areas.remove(preinstalled);
            notes.removeAll(eurocopNotes);
            save();
        }
    }

    public synchronized boolean save() {
        if (loadFailed && areas.isEmpty() && notes.isEmpty()
                && storageFile.exists() && storageFile.length() > 0L) {
            return false;
        }
        try {
            String json = exportBackupJson();
            byte[] plainBytes = json.getBytes(StandardCharsets.UTF_8);
            byte[] outBytes = useEncryption ? encryptBytes(plainBytes) : plainBytes;
            File tmp = new File(storageFile.getParentFile(), storageFile.getName() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(outBytes);
                fos.getFD().sync();
            }
            if (tmp.renameTo(storageFile)) {
                loadFailed = false;
                return true;
            }
            if (storageFile.exists() && storageFile.delete() && tmp.renameTo(storageFile)) {
                loadFailed = false;
                return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] encryptBytes(byte[] plainBytes) throws Exception {
        SecretKey key = getOrCreateSecretKey();
        Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] iv = cipher.getIV();
        byte[] cipherBytes = cipher.doFinal(plainBytes);
        byte[] payload = new byte[1 + iv.length + cipherBytes.length];
        payload[0] = (byte) iv.length;
        System.arraycopy(iv, 0, payload, 1, iv.length);
        System.arraycopy(cipherBytes, 0, payload, 1 + iv.length, cipherBytes.length);
        return payload;
    }

    private static String readEncryptedFile(File file) throws Exception {
        byte[] allBytes = readRawBytes(file);
        if (allBytes.length < 2) {
            throw new IllegalStateException("Archivo cifrado vacío");
        }
        int ivLen = allBytes[0] & 0xFF;
        if (ivLen <= 0 || 1 + ivLen >= allBytes.length) {
            throw new IllegalStateException("Formato de archivo cifrado inválido");
        }
        byte[] iv = new byte[ivLen];
        System.arraycopy(allBytes, 1, iv, 0, ivLen);
        byte[] cipherBytes = new byte[allBytes.length - 1 - ivLen];
        System.arraycopy(allBytes, 1 + ivLen, cipherBytes, 0, cipherBytes.length);
        SecretKey key = getOrCreateSecretKey();
        Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        byte[] plainBytes = cipher.doFinal(cipherBytes);
        return new String(plainBytes, StandardCharsets.UTF_8);
    }

    private static SecretKey getOrCreateSecretKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER);
        keyStore.load(null);
        KeyStore.Entry entry = keyStore.getEntry(KEY_ALIAS, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build();
        keyGenerator.init(spec);
        return keyGenerator.generateKey();
    }

    private static byte[] readRawBytes(File file) throws Exception {
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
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
            loadFailed = false;
            return save();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Exporta copia completa local (.zip): JSON de libretas/apuntes/pines/trazos + TODAS las fotos.
     */
    public synchronized boolean exportFullBackupZip(OutputStream out, File imagesDir) {
        return exportFullBackupZip(out, imagesDir, null);
    }

    /**
     * Exporta copia completa local (.zip) incluyendo opcionalmente el Visor de Aula Windows (.html)
     * y una guía sencilla LEEME_COMO_ABRIR.txt para cualquier compañero.
     */
    public synchronized boolean exportFullBackupZip(OutputStream out, File imagesDir, byte[] visorHtmlBytes) {
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            zos.putNextEntry(new ZipEntry("cuaderno_policial_v1.json"));
            zos.write(exportBackupJson().getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            if (visorHtmlBytes != null && visorHtmlBytes.length > 0) {
                zos.putNextEntry(new ZipEntry("Visor_Aula_CuadernoPolicial.html"));
                zos.write(visorHtmlBytes);
                zos.closeEntry();

                String readme = "====================================================\r\n"
                        + "  CUADERNO POLICIAL - COMO ABRIR EN WINDOWS (AULA)\r\n"
                        + "====================================================\r\n\r\n"
                        + "No necesitas instalar ningun programa ni tener internet.\r\n\r\n"
                        + "PASO 1:\r\n"
                        + "  Saca (extrae o arrastra) el archivo 'Visor_Aula_CuadernoPolicial.html'\r\n"
                        + "  de este ZIP al Escritorio o a una carpeta del ordenador.\r\n\r\n"
                        + "PASO 2:\r\n"
                        + "  Haz doble clic en 'Visor_Aula_CuadernoPolicial.html'.\r\n"
                        + "  Se abrira automaticamente en Chrome o Edge.\r\n\r\n"
                        + "PASO 3:\r\n"
                        + "  Pulsa 'Elegir archivo .zip' (o arrastra este mismo archivo\r\n"
                        + "  CuadernoPolicial_Backup.zip encima de la pantalla).\r\n\r\n"
                        + "LISTO:\r\n"
                        + "  - Pulsa 'Pantalla completa' (o F11) para proyectar en el aula.\r\n"
                        + "  - Toca los pines numerados (1) (2) (3) para ver las explicaciones.\r\n"
                        + "  - Usa 'Laser' para senalar con el dedo en la pantalla tactil.\r\n";
                zos.putNextEntry(new ZipEntry("LEEME_COMO_ABRIR.txt"));
                zos.write(readme.getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }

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
