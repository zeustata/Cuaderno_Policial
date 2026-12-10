package com.zeustata.cuadernopolicial;

import com.zeustata.cuadernopolicial.data.AreaModel;
import com.zeustata.cuadernopolicial.data.NoteModel;
import com.zeustata.cuadernopolicial.data.NotebookStore;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class NotebookStoreTest {
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void seedsEuroCopAreaAndStarterNote() throws Exception {
        File db = new File(tempFolder.getRoot(), "test_notebook.json");
        NotebookStore store = new NotebookStore(db);

        AreaModel eurocop = store.getAreaById(NotebookStore.EUROCOP_AREA_ID);
        assertNotNull(eurocop);
        assertEquals("EuroCop Police", eurocop.name);
        assertTrue(eurocop.submodules.contains("Tráfico y Euro-OTD"));
        assertEquals(1, store.countNotesForArea(NotebookStore.EUROCOP_AREA_ID));
    }

    @Test
    public void supportsAddingAreasNotesAndBackupRoundTrip() throws Exception {
        File db = new File(tempFolder.getRoot(), "test_notebook_2.json");
        NotebookStore store = new NotebookStore(db);

        AreaModel redes = new AreaModel(null, "Redes y Windows", "Soporte", "#10B981",
                Arrays.asList("Active Directory", "Impresoras"));
        store.addArea(redes);

        NoteModel note = new NoteModel();
        note.areaId = redes.id;
        note.submodule = "Active Directory";
        note.title = "Desbloquear cuenta de usuario";
        note.tag = "Procedimiento";
        note.content = "1. Abrir ADUC\n2. Buscar usuario\n3. Desbloquear cuenta";
        store.upsertNote(note);

        List<NoteModel> found = store.getFilteredNotes(redes.id, "Active Directory", "", "desbloquear");
        assertEquals(1, found.size());
        assertEquals("Desbloquear cuenta de usuario", found.get(0).title);

        String backup = store.exportBackupJson();
        assertTrue(backup.contains("Desbloquear cuenta de usuario"));

        File db2 = new File(tempFolder.getRoot(), "restored.json");
        NotebookStore restored = new NotebookStore(db2);
        assertTrue(restored.importBackupJson(backup));
        assertFalse(restored.getFilteredNotes(redes.id, "", "", "ADUC").isEmpty());
    }
}
