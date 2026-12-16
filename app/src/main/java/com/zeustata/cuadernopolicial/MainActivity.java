package com.zeustata.cuadernopolicial;

import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.zeustata.cuadernopolicial.data.AppPreferences;
import com.zeustata.cuadernopolicial.data.AreaModel;
import com.zeustata.cuadernopolicial.data.NoteModel;
import com.zeustata.cuadernopolicial.data.NotebookStore;
import com.zeustata.cuadernopolicial.data.PagePdfExporter;
import com.zeustata.cuadernopolicial.data.UpdateChecker;
import com.zeustata.cuadernopolicial.ui.AmbientAuroraView;
import com.zeustata.cuadernopolicial.ui.DrawingCanvasView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {
    public static final String CURRENT_APP_VERSION = BuildConfig.VERSION_NAME;

    private static final String[] AREA_COLOR_NAMES = new String[]{
            "Azul Policial", "Esmeralda", "Ámbar", "Índigo", "Coral", "Turquesa"
    };
    private static final String[] AREA_COLOR_HEXES = new String[]{
            "#38BDF8", "#10B981", "#F59E0B", "#818CF8", "#FB7185", "#2DD4BF"
    };

    private NotebookStore store;
    private AppPreferences prefs;
    private NotebookAdapter notebookAdapter;
    private NoteAdapter pageAdapter;
    private NoteAdapter globalSearchAdapter;

    // Navigation state
    private AreaModel activeNotebook = null;
    private NoteModel activePage = null;
    private String pageSearchQuery = "";
    private boolean isPenMode = true;
    private boolean isChecklistMode = false;
    private int activePhotoIndex = 0;
    private String pendingCameraFileName = null;

    // 3 Screens + Aurora
    private AmbientAuroraView ambientAurora;
    private View screenShelf;
    private View screenPages;
    private View screenEditor;

    // Shelf views
    private EditText etGlobalSearch;
    private RecyclerView rvNotebooks;
    private RecyclerView rvGlobalResults;

    // Pages views
    private TextView tvActiveNotebookTitle;
    private EditText etSearchPages;
    private RecyclerView rvPages;
    private TextView tvEmptyPages;

    // Editor views
    private EditText etPageTitle;
    private View scrollPhotoStrip;
    private LinearLayout containerPhotoTabs;
    private View containerTextEditor;
    private TextView tvPinFocusBanner;
    private TextView btnToggleChecklist;
    private EditText etPageContent;
    private View scrollChecklistView;
    private LinearLayout containerChecklistItems;
    private DrawingCanvasView drawingCanvas;
    private View toolbarPen;
    private TextView btnModePen;
    private TextView btnModeText;
    private TextView btnPenPaper;
    private TextView btnPenStylusOnly;
    private TextView btnPenPin;
    private TextView btnPageRemovePhoto;

    // Launchers
    private ActivityResultLauncher<Uri> takePictureLauncher;
    private ActivityResultLauncher<String> pickGalleryLauncher;
    private ActivityResultLauncher<Intent> exportBackupLauncher;
    private ActivityResultLauncher<Intent> importBackupLauncher;
    private ActivityResultLauncher<Intent> exportSaveAsLauncher;
    private ActivityResultLauncher<Intent> speechLauncher;

    private String pendingExportFormat = "pdf"; // "pdf", "docx", "txt"
    private EditText activeDictationTarget = null;
    private boolean redTriangleMode = false;
    private String activeToolId = "blue"; // "pin", "blue", "white", "red", "arrow", "censor", "class", "highlight", "eraser"
    private boolean studyMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new AppPreferences(this);
        applyScreenshotProtection();
        setContentView(R.layout.activity_main);

        store = new NotebookStore(this);

        View root = findViewById(R.id.root_main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        setupLaunchers();
        bindViews();
        setupListeners();
        setupBackNavigation();

        showShelfScreen();
        checkForUpdates(true);
    }

    private void applyScreenshotProtection() {
        if (prefs.isFlagSecureEnabled()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    private void setupLaunchers() {
        takePictureLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (success && pendingCameraFileName != null && activePage != null) {
                        saveCurrentSlideInkToModel();
                        activePage.addPhotoFile(pendingCameraFileName);
                        activePhotoIndex = activePage.getAllPhotos().size() - 1;
                        loadActivePhotoIntoCanvas();
                        setEditorMode(true);
                        saveActivePageSilent();
                        Toast.makeText(this, "Página " + (activePhotoIndex + 1) + " añadida · Lienzo limpio listo", Toast.LENGTH_SHORT).show();
                    }
                    pendingCameraFileName = null;
                });

        pickGalleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null && activePage != null) {
                        String savedName = copyImageFromUriToInternal(uri);
                        if (savedName != null) {
                            saveCurrentSlideInkToModel();
                            activePage.addPhotoFile(savedName);
                            activePhotoIndex = activePage.getAllPhotos().size() - 1;
                            loadActivePhotoIntoCanvas();
                            setEditorMode(true);
                            saveActivePageSilent();
                            Toast.makeText(this, "Página " + (activePhotoIndex + 1) + " añadida · Lienzo limpio listo", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "No se pudo cargar la imagen", Toast.LENGTH_SHORT).show();
                        }
                    }
                });

        exportBackupLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                                if (os != null && store.exportFullBackupZip(os, getPageImagesDir(), loadVisorHtmlAsset())) {
                                    Toast.makeText(this, "Copia completa (.zip con fotos) guardada en local", Toast.LENGTH_LONG).show();
                                } else {
                                    Toast.makeText(this, "Error al guardar copia", Toast.LENGTH_LONG).show();
                                }
                            } catch (Exception e) {
                                Toast.makeText(this, "Error al guardar copia", Toast.LENGTH_LONG).show();
                            }
                        }
                    }
                });

        importBackupLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            boolean ok = false;
                            try (InputStream is = getContentResolver().openInputStream(uri)) {
                                if (is != null) {
                                    ok = store.importFullBackupZip(is, getPageImagesDir());
                                }
                            } catch (Exception ignored) {
                            }
                            if (!ok) {
                                // Retrocompatibilidad con copias antiguas .json
                                String json = readTextFromUri(uri);
                                ok = json != null && store.importBackupJson(json);
                            }
                            if (ok) {
                                showShelfScreen();
                                Toast.makeText(this, "Copia restaurada (apuntes y fotos)", Toast.LENGTH_LONG).show();
                            } else {
                                Toast.makeText(this, "Archivo de copia no válido", Toast.LENGTH_LONG).show();
                            }
                        }
                    }
                });

        exportSaveAsLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null && activePage != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                                if (os != null) {
                                    writeExportToStream(os, pendingExportFormat);
                                    Toast.makeText(this, "Exportado correctamente (" + pendingExportFormat.toUpperCase() + ")", Toast.LENGTH_SHORT).show();
                                }
                            } catch (Exception e) {
                                Toast.makeText(this, "Error al exportar archivo", Toast.LENGTH_LONG).show();
                            }
                        }
                    }
                });

        speechLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        java.util.ArrayList<String> matches = result.getData()
                                .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                        if (matches != null && !matches.isEmpty() && activeDictationTarget != null) {
                            String spoken = matches.get(0).trim();
                            if (!spoken.isEmpty()) {
                                String cur = activeDictationTarget.getText().toString();
                                String sep = cur.trim().isEmpty() ? "" : (cur.endsWith(" ") || cur.endsWith("\n") ? "" : " ");
                                activeDictationTarget.append(sep + spoken);
                            }
                        }
                    }
                });
    }

    private void bindViews() {
        ambientAurora = findViewById(R.id.ambient_aurora);
        screenShelf = findViewById(R.id.screen_shelf);
        screenPages = findViewById(R.id.screen_pages);
        screenEditor = findViewById(R.id.screen_editor);

        TextView brandTitle = findViewById(R.id.tv_shelf_brand);
        brandTitle.post(() -> {
            float width = brandTitle.getPaint().measureText(brandTitle.getText().toString());
            if (width > 0) {
                Shader shader = new LinearGradient(0, 0, width, 0,
                        new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#F8FAFC"), Color.parseColor("#FACC15")},
                        new float[]{0f, 0.55f, 1f},
                        Shader.TileMode.CLAMP);
                brandTitle.getPaint().setShader(shader);
                brandTitle.invalidate();
            }
        });

        TextView versionBadge = findViewById(R.id.btn_version_badge);
        versionBadge.setText("v" + CURRENT_APP_VERSION);
        versionBadge.setOnClickListener(v -> showChangelogDialog());

        etGlobalSearch = findViewById(R.id.et_global_search);
        rvNotebooks = findViewById(R.id.rv_notebooks);
        int spanCount = getResources().getConfiguration().smallestScreenWidthDp >= 600 ? 3 : 2;
        rvNotebooks.setLayoutManager(new GridLayoutManager(this, spanCount));
        notebookAdapter = new NotebookAdapter(store, new NotebookAdapter.Listener() {
            @Override
            public void onNotebookClicked(AreaModel area) {
                openNotebook(area);
            }

            @Override
            public void onNotebookLongClicked(AreaModel area) {
                showEditNotebookDialog(area);
            }
        });
        rvNotebooks.setAdapter(notebookAdapter);

        rvGlobalResults = findViewById(R.id.rv_global_results);
        rvGlobalResults.setLayoutManager(new LinearLayoutManager(this));
        globalSearchAdapter = new NoteAdapter(store, note -> {
            AreaModel nb = store.getAreaById(note.areaId);
            if (nb != null) activeNotebook = nb;
            openPage(note);
        });
        rvGlobalResults.setAdapter(globalSearchAdapter);

        tvActiveNotebookTitle = findViewById(R.id.tv_active_notebook_title);
        etSearchPages = findViewById(R.id.et_search_pages);
        rvPages = findViewById(R.id.rv_pages);
        tvEmptyPages = findViewById(R.id.tv_empty_pages);
        rvPages.setLayoutManager(new LinearLayoutManager(this));
        pageAdapter = new NoteAdapter(store, new NoteAdapter.Listener() {
            @Override
            public void onNoteSelected(NoteModel note) {
                openPage(note);
            }

            @Override
            public void onNoteLongPressed(NoteModel note) {
                showRenameTutorialDialog(note);
            }
        });
        rvPages.setAdapter(pageAdapter);

        etPageTitle = findViewById(R.id.et_page_title);
        scrollPhotoStrip = findViewById(R.id.scroll_photo_strip);
        containerPhotoTabs = findViewById(R.id.container_photo_tabs);
        containerTextEditor = findViewById(R.id.container_text_editor);
        tvPinFocusBanner = findViewById(R.id.tv_pin_focus_banner);
        btnToggleChecklist = findViewById(R.id.btn_toggle_checklist);
        etPageContent = findViewById(R.id.et_page_content);
        scrollChecklistView = findViewById(R.id.scroll_checklist_view);
        containerChecklistItems = findViewById(R.id.container_checklist_items);
        drawingCanvas = findViewById(R.id.drawing_canvas);
        toolbarPen = findViewById(R.id.toolbar_pen);
        btnModePen = findViewById(R.id.btn_mode_pen);
        btnModeText = findViewById(R.id.btn_mode_text);
        btnPenPaper = findViewById(R.id.btn_pen_paper);
        btnPenStylusOnly = findViewById(R.id.btn_pen_stylus_only);
        btnPenPin = findViewById(R.id.btn_pen_tools_menu);
        btnPageRemovePhoto = findViewById(R.id.btn_page_remove_photo);
    }

    private void setupListeners() {
        findViewById(R.id.btn_menu_options).setOnClickListener(this::showOptionsMenu);
        findViewById(R.id.btn_new_notebook).setOnClickListener(v -> showAddNotebookDialog());

        etGlobalSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s != null ? s.toString().trim() : "";
                if (q.isEmpty()) {
                    rvNotebooks.setVisibility(View.VISIBLE);
                    rvGlobalResults.setVisibility(View.GONE);
                } else {
                    rvNotebooks.setVisibility(View.GONE);
                    rvGlobalResults.setVisibility(View.VISIBLE);
                    globalSearchAdapter.submitList(store.getFilteredNotes("", "", "", q));
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.btn_add_check_step).setOnClickListener(v -> {
            setChecklistMode(false);
            int start = Math.max(etPageContent.getSelectionStart(), 0);
            Editable ed = etPageContent.getText();
            if (ed != null) {
                String prefix = (ed.length() == 0 || ed.toString().endsWith("\n")) ? "[ ] " : "\n[ ] ";
                ed.insert(start, prefix);
                etPageContent.requestFocus();
            }
        });

        btnToggleChecklist.setOnClickListener(v -> setChecklistMode(!isChecklistMode));

        findViewById(R.id.btn_back_to_shelf).setOnClickListener(v -> showShelfScreen());
        findViewById(R.id.btn_new_page).setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            createNewPage();
        });

        etSearchPages.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                pageSearchQuery = s != null ? s.toString() : "";
                refreshPagesList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.btn_back_to_pages).setOnClickListener(v -> {
            saveActivePageSilent();
            showPagesScreen();
        });

        btnModePen.setOnClickListener(v -> setEditorMode(true));
        btnModeText.setOnClickListener(v -> setEditorMode(false));

        findViewById(R.id.btn_page_dictate).setOnClickListener(v -> {
            setEditorMode(false);
            launchVoiceDictation(etPageContent);
        });

        findViewById(R.id.btn_page_photo).setOnClickListener(v -> showPhotoSourceDialog());
        findViewById(R.id.btn_page_save).setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            new AlertDialog.Builder(this)
                    .setTitle("Guardar tutorial")
                    .setMessage("¿Quieres guardar los cambios de este tutorial?")
                    .setPositiveButton("Guardar", (d, w) -> {
                        saveActivePageSilent();
                        Toast.makeText(this, "Tutorial guardado", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
        });

        // Desplegable tipo Office para herramientas de creación/edición
        TextView btnToolsMenu = findViewById(R.id.btn_pen_tools_menu);
        btnToolsMenu.setOnClickListener(v -> showCreationToolsMenu(v));

        drawingCanvas.setPinListener(new DrawingCanvasView.PinListener() {
            @Override
            public void onPinTapped(DrawingCanvasView.PinMarker pin) {
                showPinDetailDialog(pin);
            }

            @Override
            public void onAddPinRequested(float nx, float ny) {
                showCreatePinDialog(nx, ny);
            }
        });

        findViewById(R.id.btn_pen_class).setOnClickListener(v -> {
            boolean next = !drawingCanvas.isLaserMode();
            if (next) studyMode = false;
            drawingCanvas.setLaserMode(next);
            activeToolId = next ? "class" : "blue";
            if (!next) drawingCanvas.setPenTool(Color.parseColor("#38BDF8"), 3.2f, false, "oval");
            updateToolHighlights();
            if (activePage != null) renderPhotoStrip(activePage.getAllPhotos());
        });
        findViewById(R.id.btn_pen_study).setOnClickListener(v -> {
            studyMode = !studyMode;
            if (studyMode) drawingCanvas.setLaserMode(false);
            updateToolHighlights();
            if (activePage != null) renderPhotoStrip(activePage.getAllPhotos());
        });
        findViewById(R.id.btn_exit_presentation).setOnClickListener(v -> {
            drawingCanvas.setLaserMode(false);
            studyMode = false;
            activeToolId = "blue";
            drawingCanvas.setPenTool(Color.parseColor("#38BDF8"), 3.2f, false, "oval");
            updateToolHighlights();
            if (activePage != null) renderPhotoStrip(activePage.getAllPhotos());
        });
        findViewById(R.id.btn_pen_undo).setOnClickListener(v -> drawingCanvas.undo());

        btnPenPaper.setOnClickListener(v -> {
            String cur = drawingCanvas.getPaperStyle();
            String next = "grid".equals(cur) ? "lined" : ("lined".equals(cur) ? "plain" : "grid");
            drawingCanvas.setPaperStyle(next);
            updatePaperButtonLabel(next);
        });

        btnPenStylusOnly.setOnClickListener(v -> {
            boolean next = !drawingCanvas.isStylusOnlyMode();
            drawingCanvas.setStylusOnlyMode(next);
            btnPenStylusOnly.setText(next ? "✋ Palma ON" : "✋ Palma");
            btnPenStylusOnly.setTextColor(getColor(next ? R.color.accent_emerald : R.color.text_primary));
        });

        findViewById(R.id.btn_pen_reset_zoom).setOnClickListener(v -> {
            drawingCanvas.resetZoom();
            Toast.makeText(this, "Zoom 100 %", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btn_page_export).setOnClickListener(v -> {
            if (activePage == null) return;
            saveActivePageSilent();
            showExportFormatDialog();
        });

        btnPageRemovePhoto.setOnClickListener(v -> {
            if (activePage != null && activePage.hasPhoto()) {
                activePage.removePhotoAt(activePhotoIndex);
                if (activePhotoIndex >= activePage.getAllPhotos().size()) {
                    activePhotoIndex = Math.max(0, activePage.getAllPhotos().size() - 1);
                }
                loadActivePhotoIntoCanvas();
                saveActivePageSilent();
            }
        });

        findViewById(R.id.btn_page_delete).setOnClickListener(v -> confirmDeleteActivePage());
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (screenEditor.getVisibility() == View.VISIBLE) {
                    saveActivePageSilent();
                    showPagesScreen();
                } else if (screenPages.getVisibility() == View.VISIBLE) {
                    showShelfScreen();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (screenEditor.getVisibility() != View.VISIBLE && ambientAurora != null) {
            ambientAurora.startAurora();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (ambientAurora != null) {
            ambientAurora.pauseAurora();
        }
    }

    private void showShelfScreen() {
        screenShelf.setVisibility(View.VISIBLE);
        screenPages.setVisibility(View.GONE);
        screenEditor.setVisibility(View.GONE);
        if (ambientAurora != null) {
            ambientAurora.setVisibility(View.VISIBLE);
            ambientAurora.startAurora();
        }
        notebookAdapter.submitList(store.getAreas());
    }

    private void openNotebook(AreaModel area) {
        activeNotebook = area;
        pageSearchQuery = "";
        etSearchPages.setText("");
        tvActiveNotebookTitle.setText(area.name);
        showPagesScreen();
    }

    private void showPagesScreen() {
        screenShelf.setVisibility(View.GONE);
        screenPages.setVisibility(View.VISIBLE);
        screenEditor.setVisibility(View.GONE);
        if (ambientAurora != null) {
            ambientAurora.setVisibility(View.VISIBLE);
            ambientAurora.startAurora();
        }
        refreshPagesList();
    }

    private void refreshPagesList() {
        if (activeNotebook == null) return;
        List<NoteModel> list = store.getFilteredNotes(activeNotebook.id, "", "", pageSearchQuery);
        pageAdapter.submitList(list);
        tvEmptyPages.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void createNewPage() {
        if (activeNotebook == null) return;
        NoteModel page = new NoteModel();
        page.areaId = activeNotebook.id;
        page.title = "";
        page.content = "";
        page.strokesJson = "[]";
        page.paperStyle = "grid";
        openPage(page);
    }

    private void openPage(NoteModel page) {
        activePage = page;
        screenShelf.setVisibility(View.GONE);
        screenPages.setVisibility(View.GONE);
        screenEditor.setVisibility(View.VISIBLE);
        if (ambientAurora != null) {
            ambientAurora.pauseAurora();
            ambientAurora.setVisibility(View.GONE);
        }

        etPageTitle.setText(page.title);
        etPageContent.setText(page.content);
        isChecklistMode = false;
        setChecklistMode(false);
        drawingCanvas.setPaperStyle(page.paperStyle);
        updatePaperButtonLabel(page.paperStyle);
        drawingCanvas.importStrokesJson(page.strokesJson);
        drawingCanvas.importPinsJson(page.pinsJson);
        drawingCanvas.resetZoom();
        drawingCanvas.setPinMode(false);
        updatePinButtonState();

        activePhotoIndex = 0;
        loadActivePhotoIntoCanvas();

        // Si la página tiene foto o trazos (o es nueva), abre directo en modo Lápiz; si solo tiene texto, abre en Texto
        boolean openInPen = page.hasPhoto() || page.hasInk() || (page.content == null || page.content.trim().isEmpty());
        setEditorMode(openInPen);
    }

    private void setEditorMode(boolean penMode) {
        isPenMode = penMode;
        drawingCanvas.setVisibility(penMode ? View.VISIBLE : View.GONE);
        toolbarPen.setVisibility(penMode ? View.VISIBLE : View.GONE);
        scrollPhotoStrip.setVisibility(penMode && activePage != null && activePage.hasPhoto() ? View.VISIBLE : View.GONE);
        containerTextEditor.setVisibility(penMode ? View.GONE : View.VISIBLE);
        if (penMode) {
            tvPinFocusBanner.setVisibility(View.GONE);
            clearTextHighlightSpans();
        }

        btnModePen.setBackgroundResource(penMode ? R.drawable.bg_pill_selected : R.drawable.bg_pill_glass);
        btnModePen.setTextColor(getColor(penMode ? R.color.accent_sky : R.color.text_secondary));
        btnModeText.setBackgroundResource(!penMode ? R.drawable.bg_pill_selected : R.drawable.bg_pill_glass);
        btnModeText.setTextColor(getColor(!penMode ? R.color.accent_sky : R.color.text_secondary));
    }

    private void updatePaperButtonLabel(String style) {
        if ("lined".equals(style)) {
            btnPenPaper.setText("☰ Rayado");
        } else if ("plain".equals(style)) {
            btnPenPaper.setText("▢ Liso");
        } else {
            btnPenPaper.setText("⊞ Cuadrícula");
        }
    }

    private void saveActivePageSilent() {
        if (activePage == null) return;
        String title = etPageTitle.getText().toString().trim();
        String content = etPageContent.getText().toString();
        String strokes = drawingCanvas.exportStrokesJson();

        boolean isCompletelyEmpty = title.isEmpty()
                && content.trim().isEmpty()
                && !drawingCanvas.hasInk()
                && !activePage.hasPhoto();
        if (isCompletelyEmpty) return;

        activePage.title = title.isEmpty() ? "Apunte " + activePage.getFormattedDate() : title;
        activePage.content = content;
        activePage.setStrokesForSlide(activePhotoIndex, strokes);
        activePage.setPinsForSlide(activePhotoIndex, drawingCanvas.exportPinsJson());
        activePage.paperStyle = drawingCanvas.getPaperStyle();
        store.upsertNote(activePage);
    }

    private void updatePinButtonState() {
        updateToolHighlights();
    }

    private void showCreationToolsMenu(View anchor) {
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(14), dp(10), dp(14), dp(14));
        container.setBackgroundColor(Color.parseColor("#0B1120"));
        scroll.addView(container);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Herramientas de creación")
                .setView(scroll)
                .setNegativeButton("Cerrar", null)
                .create();

        String[][] tools = new String[][]{
                {"pin", "①", "Pin numerado", "Añade un punto con explicación o salto a página", "#FACC15"},
                {"blue", "◯", "Rodear (Azul)", "Círculo u óvalo limpio para destacar botones", "#38BDF8"},
                {"white", "✎", "Trazo libre (Blanco)", "Escritura o dibujo a mano alzada con el lápiz", "#F8FAFC"},
                {"rect", "▭", "Recuadro (Rojo)", "Rectángulo para enmarcar zonas o menús", "#FB7185"},
                {"triangle", "△", "Triángulo (Rojo)", "Alerta o señalización triangular", "#FB7185"},
                {"arrow", "↗", "Flecha señalizadora", "Flecha amarilla directa hacia un campo clave", "#FACC15"},
                {"censor", "⬛", "Tapar datos (LOPD)", "Bloque opaco para ocultar DNI, nombres o matrículas", "#94A3B8"},
                {"highlight", "🖍", "Subrayador recto", "Resaltado translúcido amarillo sobre texto", "#FACC15"},
                {"eraser", "⌫", "Goma de borrar", "Toca cualquier trazo o forma para eliminarlo", "#E2E8F0"}
        };

        String currentKey = activeToolId;
        if ("red".equals(activeToolId)) {
            currentKey = redTriangleMode ? "triangle" : "rect";
        }

        for (String[] t : tools) {
            final String key = t[0];
            String icon = t[1];
            String title = t[2];
            String desc = t[3];
            int accent = Color.parseColor(t[4]);
            boolean selected = key.equals(currentKey);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(android.view.Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(4), 0, dp(4));
            card.setLayoutParams(lp);

            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setCornerRadius(dp(12));
            bg.setColor(selected ? Color.parseColor("#1E293B") : Color.parseColor("#111827"));
            bg.setStroke(dp(selected ? 2 : 1), selected ? accent : Color.parseColor("#243247"));
            card.setBackground(bg);

            TextView tvIcon = new TextView(this);
            tvIcon.setText(icon);
            tvIcon.setTextSize(20);
            tvIcon.setTextColor(accent);
            tvIcon.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            iconLp.setMarginEnd(dp(12));
            tvIcon.setLayoutParams(iconLp);
            android.graphics.drawable.GradientDrawable iconBg = new android.graphics.drawable.GradientDrawable();
            iconBg.setCornerRadius(dp(10));
            iconBg.setColor(Color.parseColor("#172033"));
            tvIcon.setBackground(iconBg);
            card.addView(tvIcon);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvTitle = new TextView(this);
            tvTitle.setText(selected ? (title + "  ·  ACTIVA") : title);
            tvTitle.setTextColor(selected ? accent : Color.parseColor("#F8FAFC"));
            tvTitle.setTextSize(15);
            tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            textCol.addView(tvTitle);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(desc);
            tvDesc.setTextColor(Color.parseColor("#94A3B8"));
            tvDesc.setTextSize(12);
            textCol.addView(tvDesc);

            card.addView(textCol);

            card.setOnClickListener(v -> {
                switch (key) {
                    case "pin":
                        drawingCanvas.setPinMode(true);
                        activeToolId = "pin";
                        Toast.makeText(this, "Toca en la página donde quieras poner el punto ①", Toast.LENGTH_SHORT).show();
                        break;
                    case "blue":
                        drawingCanvas.setPenTool(Color.parseColor("#38BDF8"), 3.4f, false, "oval");
                        activeToolId = "blue";
                        break;
                    case "white":
                        drawingCanvas.setPenTool(Color.parseColor("#F8FAFC"), 3.2f, false, "free");
                        activeToolId = "white";
                        break;
                    case "rect":
                        redTriangleMode = false;
                        drawingCanvas.setPenTool(Color.parseColor("#FB7185"), 3.4f, false, "rect");
                        activeToolId = "red";
                        break;
                    case "triangle":
                        redTriangleMode = true;
                        drawingCanvas.setPenTool(Color.parseColor("#FB7185"), 3.4f, false, "triangle");
                        activeToolId = "red";
                        break;
                    case "arrow":
                        drawingCanvas.setPenTool(Color.parseColor("#FACC15"), 3.8f, false, "arrow");
                        activeToolId = "arrow";
                        break;
                    case "censor":
                        drawingCanvas.setPenTool(Color.parseColor("#090D16"), 2.0f, false, "censor");
                        activeToolId = "censor";
                        break;
                    case "highlight":
                        drawingCanvas.setPenTool(Color.parseColor("#FACC15"), 14f, true, "free");
                        activeToolId = "highlight";
                        break;
                    case "eraser":
                        drawingCanvas.setEraserMode(true);
                        activeToolId = "eraser";
                        break;
                }
                updateToolHighlights();
                dialog.dismiss();
            });

            container.addView(card);
        }

        dialog.show();
    }

    private void updateToolHighlights() {
        boolean pinActive = drawingCanvas.isPinMode();
        if (pinActive) activeToolId = "pin";
        else if ("pin".equals(activeToolId)) activeToolId = "blue";

        String label = "◯ Rodear ▾";
        int color = Color.parseColor("#38BDF8");
        if ("pin".equals(activeToolId)) { label = "① Pin ON ▾"; color = Color.parseColor("#FACC15"); }
        else if ("white".equals(activeToolId)) { label = "✎ Libre ▾"; color = Color.parseColor("#F8FAFC"); }
        else if ("red".equals(activeToolId)) { label = redTriangleMode ? "△ Triángulo ▾" : "▭ Recuadro ▾"; color = Color.parseColor("#FB7185"); }
        else if ("arrow".equals(activeToolId)) { label = "↗ Flecha ▾"; color = Color.parseColor("#FACC15"); }
        else if ("censor".equals(activeToolId)) { label = "⬛ Tapar ▾"; color = Color.parseColor("#CBD5E1"); }
        else if ("highlight".equals(activeToolId)) { label = "🖍 Subrayar ▾"; color = Color.parseColor("#FACC15"); }
        else if ("eraser".equals(activeToolId)) { label = "⌫ Goma ▾"; color = Color.parseColor("#E2E8F0"); }

        btnPenPin.setText(label);
        btnPenPin.setTextColor(color);
        btnPenPin.setBackgroundResource(drawingCanvas.isLaserMode() ? R.drawable.bg_pill_glass : R.drawable.bg_pill_selected);

        boolean inPres = isPresentationMode();
        TextView btnClass = findViewById(R.id.btn_pen_class);
        TextView btnStudy = findViewById(R.id.btn_pen_study);
        TextView btnExitPres = findViewById(R.id.btn_exit_presentation);
        View headerBar = findViewById(R.id.toolbar_editor_header);

        if (inPres) {
            headerBar.setVisibility(View.GONE);
            toolbarPen.setVisibility(View.GONE);
            btnClass.setVisibility(View.GONE);
            btnStudy.setVisibility(View.GONE);
            btnExitPres.setVisibility(View.VISIBLE);
            btnExitPres.setText(drawingCanvas.isLaserMode() ? "✕ Salir de Aula" : "✕ Salir de Estudio");
            screenEditor.setPadding(dp(4), dp(4), dp(4), dp(4));
        } else {
            headerBar.setVisibility(View.VISIBLE);
            toolbarPen.setVisibility(isPenMode ? View.VISIBLE : View.GONE);
            btnClass.setVisibility(View.VISIBLE);
            btnStudy.setVisibility(View.VISIBLE);
            btnExitPres.setVisibility(View.GONE);
            btnClass.setBackgroundResource(R.drawable.bg_pill_glass);
            btnClass.setText("▶ Aula");
            btnStudy.setBackgroundResource(R.drawable.bg_pill_glass);
            btnStudy.setText("👁 Estudio");
            screenEditor.setPadding(dp(12), dp(12), dp(12), dp(12));
        }
    }

    private boolean isPresentationMode() {
        return drawingCanvas.isLaserMode() || studyMode;
    }

    private android.widget.Spinner buildPinActionSpinner(int initialTargetSlide) {
        int totalSlides = (activePage != null) ? activePage.getAllPhotos().size() : 0;
        java.util.List<String> options = new java.util.ArrayList<>();
        options.add("💬 Solo mostrar texto explicativo");
        for (int i = 0; i < totalSlides; i++) {
            options.add("➡ Ir a Página " + (i + 1));
        }
        android.widget.Spinner spinner = new android.widget.Spinner(this);
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, options);
        spinner.setAdapter(adapter);
        if (initialTargetSlide >= 0 && initialTargetSlide < totalSlides) {
            spinner.setSelection(initialTargetSlide + 1);
        } else {
            spinner.setSelection(0);
        }
        return spinner;
    }

    private void showCreatePinDialog(float nx, float ny) {
        int nextNum = drawingCanvas.getNextPinNumber();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(18);
        box.setPadding(p, dp(10), p, dp(4));

        EditText et = new EditText(this);
        et.setHint("Explicación del punto " + nextNum + " (escribe o dicta)…");
        box.addView(et);

        TextView btnDictate = new TextView(this);
        btnDictate.setText("🎤 Dictar explicación por voz");
        btnDictate.setTextColor(getColor(R.color.accent_gold));
        btnDictate.setPadding(0, dp(10), 0, dp(8));
        btnDictate.setOnClickListener(v -> launchVoiceDictation(et));
        box.addView(btnDictate);

        TextView lblAction = new TextView(this);
        lblAction.setText("Al pulsar este pin:");
        lblAction.setTextColor(Color.parseColor("#94A3B8"));
        lblAction.setTextSize(13);
        lblAction.setPadding(0, dp(4), 0, dp(4));
        box.addView(lblAction);

        android.widget.Spinner spAction = buildPinActionSpinner(-1);
        box.addView(spAction);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Nuevo punto " + nextNum)
                .setView(box)
                .setPositiveButton("Guardar punto", (d, w) -> {
                    String explanation = et.getText().toString().trim();
                    int sel = spAction.getSelectedItemPosition();
                    int targetSlide = (sel > 0) ? (sel - 1) : -1;
                    DrawingCanvasView.PinMarker pin = new DrawingCanvasView.PinMarker(nextNum, nx, ny, explanation, targetSlide);
                    drawingCanvas.addPin(pin);
                    drawingCanvas.setPinMode(false);
                    updatePinButtonState();
                    if (!explanation.isEmpty()) {
                        syncPinTextIntoEditor(nextNum, explanation);
                    }
                    saveActivePageSilent();
                })
                .setNegativeButton("Cancelar", (d, w) -> {
                    drawingCanvas.setPinMode(false);
                    updatePinButtonState();
                })
                .create();
        attachStylusKeyboardSupport(dlg, et);
        dlg.show();
    }

    private void showPinDetailDialog(DrawingCanvasView.PinMarker pin) {
        if (studyMode) {
            new AlertDialog.Builder(this)
                    .setTitle("🧠 Modo Repaso · Punto " + pin.number)
                    .setMessage("¿Recuerdas qué hace este punto o paso?\n\nPiénsalo antes de revelar la respuesta.")
                    .setPositiveButton("👁 Revelar explicación", (d, w) -> showPinDetailDialogInternal(pin))
                    .setNegativeButton("Cerrar", null)
                    .show();
            return;
        }
        showPinDetailDialogInternal(pin);
    }

    private void showPinDetailDialogInternal(DrawingCanvasView.PinMarker pin) {
        String display = (pin.text != null && !pin.text.trim().isEmpty())
                ? pin.text.trim()
                : extractNumberedLineFromText(pin.number);
        if (display.isEmpty()) {
            display = "(Sin explicación todavía. Pulsa «Editar» para añadirla.)";
        }
        int totalPhotos = (activePage != null) ? activePage.getAllPhotos().size() : 0;
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Punto " + pin.number)
                .setMessage(display);
        if (!isPresentationMode()) {
            builder.setNeutralButton("Editar", (d, w) -> showEditPinDialog(pin))
                    .setNegativeButton("Quitar pin", (d, w) -> {
                        drawingCanvas.removePin(pin);
                        saveActivePageSilent();
                    });
        }
        if (pin.targetSlide >= 0 && pin.targetSlide < totalPhotos) {
            final int destSlide = pin.targetSlide;
            builder.setPositiveButton("➡ Ir a página " + (destSlide + 1), (d, w) -> {
                saveCurrentSlideInkToModel();
                activePhotoIndex = destSlide;
                loadActivePhotoIntoCanvas();
            });
        } else {
            builder.setPositiveButton("Cerrar", null);
        }
        builder.show();
    }

    private void showEditPinDialog(DrawingCanvasView.PinMarker pin) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(18);
        box.setPadding(p, dp(10), p, dp(4));

        EditText et = new EditText(this);
        et.setText(pin.text);
        box.addView(et);

        TextView btnDictate = new TextView(this);
        btnDictate.setText("🎤 Dictar por voz");
        btnDictate.setTextColor(getColor(R.color.accent_gold));
        btnDictate.setPadding(0, dp(10), 0, dp(8));
        btnDictate.setOnClickListener(v -> launchVoiceDictation(et));
        box.addView(btnDictate);

        TextView lblAction = new TextView(this);
        lblAction.setText("Al pulsar este pin:");
        lblAction.setTextColor(Color.parseColor("#94A3B8"));
        lblAction.setTextSize(13);
        lblAction.setPadding(0, dp(4), 0, dp(4));
        box.addView(lblAction);

        android.widget.Spinner spAction = buildPinActionSpinner(pin.targetSlide);
        box.addView(spAction);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Editar punto " + pin.number)
                .setView(box)
                .setPositiveButton("Guardar", (d, w) -> {
                    pin.text = et.getText().toString().trim();
                    int sel = spAction.getSelectedItemPosition();
                    pin.targetSlide = (sel > 0) ? (sel - 1) : -1;
                    if (!pin.text.isEmpty()) {
                        syncPinTextIntoEditor(pin.number, pin.text);
                    }
                    saveActivePageSilent();
                })
                .setNegativeButton("Cancelar", null)
                .create();
        attachStylusKeyboardSupport(dlg, et);
        dlg.show();
    }

    private void launchVoiceDictation(EditText target) {
        activeDictationTarget = target;
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES");
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla para dictar tu apunte…");
            speechLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Dictado de voz no disponible en este dispositivo", Toast.LENGTH_LONG).show();
        }
    }

    private void showExportFormatDialog() {
        String[] formats = new String[]{
                "🖥️ Tutorial interactivo Windows (.html) — Solo este tutorial",
                "📘 Manual de Formación (.pdf) — Oficial Policía Local",
                "📄 PDF sencillo (.pdf) — con foto y lápiz",
                "📝 Word (.docx)",
                "📃 Texto (.txt)"
        };
        new AlertDialog.Builder(this)
                .setTitle("Exportar tutorial · Elige formato")
                .setItems(formats, (d, which) -> {
                    if (which == 0) pendingExportFormat = "html";
                    else if (which == 1) pendingExportFormat = "manual";
                    else if (which == 2) pendingExportFormat = "pdf";
                    else if (which == 3) pendingExportFormat = "docx";
                    else pendingExportFormat = "txt";
                    showExportDestinationDialog();
                })
                .show();
    }

    private void showExportDestinationDialog() {
        String[] actions = new String[]{"↗ Compartir (Telegram, correo, etc.)", "💾 Guardar como…"};
        new AlertDialog.Builder(this)
                .setTitle("Exportar como " + pendingExportFormat.toUpperCase())
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        shareExportedPage(pendingExportFormat);
                    } else {
                        saveAsExportedPage(pendingExportFormat);
                    }
                })
                .show();
    }

    private String getMimeForFormat(String fmt) {
        if ("html".equals(fmt)) return "text/html";
        if ("docx".equals(fmt)) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        if ("txt".equals(fmt)) return "text/plain";
        return "application/pdf";
    }

    private void writeExportToStream(OutputStream os, String fmt) throws Exception {
        String nbName = activeNotebook != null ? activeNotebook.name : "";
        if ("html".equals(fmt)) {
            saveCurrentSlideInkToModel();
            byte[] templateBytes = loadVisorHtmlAsset();
            if (templateBytes == null) throw new IllegalStateException("Plantilla HTML no encontrada");
            String template = new String(templateBytes, StandardCharsets.UTF_8);

            org.json.JSONObject root = new org.json.JSONObject();
            root.put("schemaVersion", 1);
            org.json.JSONArray areasArr = new org.json.JSONArray();
            if (activeNotebook != null) areasArr.put(activeNotebook.toJson());
            root.put("areas", areasArr);
            org.json.JSONArray notesArr = new org.json.JSONArray();
            notesArr.put(activePage.toJson());
            root.put("notes", notesArr);
            String dbJson = root.toString().replace("</", "<\\/");

            StringBuilder imgJson = new StringBuilder("{");
            File imgDir = getPageImagesDir();
            boolean firstImg = true;
            for (String pf : activePage.getAllPhotos()) {
                if (pf == null || pf.isEmpty() || "__BLANK__".equals(pf)) continue;
                File f = new File(imgDir, pf);
                if (!f.exists() || !f.isFile()) continue;
                byte[] data = compressImageForAulaHtml(f);
                String b64 = android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
                if (!firstImg) imgJson.append(',');
                firstImg = false;
                imgJson.append(org.json.JSONObject.quote(pf))
                        .append(":\"data:image/jpeg;base64,").append(b64).append('"');
            }
            imgJson.append('}');

            String payload = "<script>window.__EMBEDDED_DB__=" + dbJson
                    + ";window.__EMBEDDED_IMAGES__=" + imgJson + ";</script>";
            String finalHtml = template.replace("<!--__EMBEDDED_PAYLOAD__-->", payload);
            os.write(finalHtml.getBytes(StandardCharsets.UTF_8));
            return;
        }
        if ("docx".equals(fmt)) {
            PagePdfExporter.exportPageToDocx(os, nbName, activePage);
        } else if ("txt".equals(fmt)) {
            PagePdfExporter.exportPageToTxt(os, nbName, activePage);
        } else if ("manual".equals(fmt)) {
            Bitmap snap = (activePage.hasPhoto() || drawingCanvas.hasInk())
                    ? drawingCanvas.renderToBitmap(1200, 800)
                    : null;
            List<Bitmap> extras = new java.util.ArrayList<>();
            List<String> files = activePage.photoFiles;
            if (files != null) {
                File imgDir = new File(getFilesDir(), "page_images");
                for (int i = 0; i < files.size(); i++) {
                    if (i == activePhotoIndex) continue;
                    File f = new File(imgDir, files.get(i));
                    if (f.exists()) {
                        Bitmap extra = BitmapFactory.decodeFile(f.getAbsolutePath());
                        if (extra != null) extras.add(extra);
                    }
                }
            }
            PagePdfExporter.exportTrainingManualToPdf(this, os, nbName, activePage, snap, extras);
            if (snap != null) snap.recycle();
            for (Bitmap b : extras) if (b != null && !b.isRecycled()) b.recycle();
        } else {
            Bitmap snap = (activePage.hasPhoto() || drawingCanvas.hasInk())
                    ? drawingCanvas.renderToBitmap(1200, 800)
                    : null;
            PagePdfExporter.exportPageToPdf(os, nbName, activePage, snap);
            if (snap != null) snap.recycle();
        }
    }

    private void saveAsExportedPage(String fmt) {
        String safeName = (activePage.title != null ? activePage.title : "apunte")
                .replaceAll("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_-]", "_");
        String ext = "manual".equals(fmt) ? "pdf" : fmt;
        String prefix = "manual".equals(fmt) ? "Manual_Formacion_" : "";
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(getMimeForFormat(fmt));
        intent.putExtra(Intent.EXTRA_TITLE, prefix + safeName + "." + ext);
        exportSaveAsLauncher.launch(intent);
    }

    private void shareExportedPage(String fmt) {
        try {
            File dir = new File(getCacheDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            String safeName = (activePage.title != null ? activePage.title : "apunte")
                    .replaceAll("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_-]", "_");
            String ext = "manual".equals(fmt) ? "pdf" : fmt;
            String prefix = "manual".equals(fmt) ? "Manual_Formacion_" : "";
            File outFile = new File(dir, prefix + safeName + "." + ext);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                writeExportToStream(fos, fmt);
            }
            Uri uri = FileProvider.getUriForFile(this, BuildConfig.APPLICATION_ID + ".fileprovider", outFile);
            String mime = getMimeForFormat(fmt);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(mime);
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.setClipData(ClipData.newRawUri(safeName, uri));
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Compartir apunte"));
        } catch (Exception e) {
            Toast.makeText(this, "Error al compartir archivo", Toast.LENGTH_LONG).show();
        }
    }

    private void syncPinTextIntoEditor(int number, String explanation) {
        String current = etPageContent.getText().toString();
        String prefix = number + ". ";
        String[] lines = current.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        boolean replaced = false;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().startsWith(prefix)) {
                sb.append(prefix).append(explanation);
                replaced = true;
            } else {
                sb.append(lines[i]);
            }
            if (i < lines.length - 1) sb.append("\n");
        }
        if (!replaced) {
            if (!current.trim().isEmpty()) {
                sb.append("\n");
            }
            sb.append(prefix).append(explanation);
        }
        etPageContent.setText(sb.toString());
    }

    private String extractNumberedLineFromText(int number) {
        String current = etPageContent.getText().toString();
        String prefix = number + ".";
        for (String line : current.split("\n")) {
            if (line.trim().startsWith(prefix)) {
                return line.trim();
            }
        }
        return "";
    }

    private void clearTextHighlightSpans() {
        Editable ed = etPageContent.getText();
        if (ed == null) return;
        for (BackgroundColorSpan s : ed.getSpans(0, ed.length(), BackgroundColorSpan.class)) {
            ed.removeSpan(s);
        }
        for (ForegroundColorSpan s : ed.getSpans(0, ed.length(), ForegroundColorSpan.class)) {
            ed.removeSpan(s);
        }
        for (StyleSpan s : ed.getSpans(0, ed.length(), StyleSpan.class)) {
            ed.removeSpan(s);
        }
    }

    private void jumpToNumberInText(int number) {
        setEditorMode(false);
        clearTextHighlightSpans();
        Editable ed = etPageContent.getText();
        String text = ed != null ? ed.toString() : "";
        String prefix = number + ".";
        int idx = text.indexOf(prefix);
        etPageContent.requestFocus();
        if (idx >= 0 && ed != null) {
            int lineEnd = text.indexOf('\n', idx);
            if (lineEnd < 0) lineEnd = text.length();
            // Resaltado luminoso dorado directamente sobre la línea exacta del punto
            ed.setSpan(new BackgroundColorSpan(Color.parseColor("#55FACC15")), idx, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            ed.setSpan(new ForegroundColorSpan(Color.parseColor("#FEF08A")), idx, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            ed.setSpan(new StyleSpan(Typeface.BOLD), idx, lineEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            etPageContent.setSelection(lineEnd);
        } else {
            etPageContent.setSelection(text.length());
        }
        tvPinFocusBanner.setText("✨ Punto " + number + " enfocado");
        tvPinFocusBanner.setVisibility(View.VISIBLE);
    }

    private void checkForUpdates(boolean silent) {
        UpdateChecker.check(new UpdateChecker.Callback() {
            @Override
            public void onUpdateAvailable(UpdateChecker.UpdateInfo info) {
                if (isFinishing()) return;
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Nueva versión disponible · v" + info.versionName)
                        .setMessage((info.notes != null && !info.notes.isEmpty() ? info.notes + "\n\n" : "")
                                + "¿Quieres descargar la nueva APK desde GitHub?")
                        .setPositiveButton("Descargar APK", (d, w) -> {
                            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl));
                            startActivity(i);
                        })
                        .setNegativeButton("Más tarde", null)
                        .show();
            }

            @Override
            public void onUpToDate() {
                if (!silent) {
                    Toast.makeText(MainActivity.this, "Ya tienes la última versión (v" + CURRENT_APP_VERSION + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError() {
                if (!silent) {
                    Toast.makeText(MainActivity.this, "Sin conexión o repositorio aún no publicado", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void confirmDeleteActivePage() {
        if (activePage == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Borrar tutorial")
                .setMessage("¿Seguro que quieres eliminar este tutorial?")
                .setPositiveButton("Borrar", (d, w) -> {
                    store.deleteNote(activePage.id);
                    activePage = null;
                    showPagesScreen();
                    Toast.makeText(this, "Tutorial eliminado", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void showPhotoSourceDialog() {
        String[] options = new String[]{
                "⬜ Página en blanco (16:9)",
                "🖼 Elegir foto de la galería",
                "📷 Hacer foto con la cámara"
        };
        new AlertDialog.Builder(this)
                .setTitle("Nueva página")
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        if (activePage == null) return;
                        saveCurrentSlideInkToModel();
                        activePage.addPhotoFile("__BLANK__");
                        activePhotoIndex = activePage.getAllPhotos().size() - 1;
                        setEditorMode(true);
                        loadActivePhotoIntoCanvas();
                        saveActivePageSilent();
                        Toast.makeText(this, "Página " + (activePhotoIndex + 1) + " en blanco añadida", Toast.LENGTH_SHORT).show();
                    } else if (which == 1) {
                        pickGalleryLauncher.launch("image/*");
                    } else {
                        launchCameraForPage();
                    }
                })
                .show();
    }

    private void launchCameraForPage() {
        try {
            File dir = getPageImagesDir();
            String fileName = "page_" + UUID.randomUUID().toString().substring(0, 8) + ".jpg";
            File file = new File(dir, fileName);
            Uri uri = FileProvider.getUriForFile(this, BuildConfig.APPLICATION_ID + ".fileprovider", file);
            pendingCameraFileName = fileName;
            takePictureLauncher.launch(uri);
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir la cámara", Toast.LENGTH_LONG).show();
        }
    }

    private File getPageImagesDir() {
        File dir = new File(getFilesDir(), "page_images");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private String copyImageFromUriToInternal(Uri uri) {
        try {
            File dir = getPageImagesDir();
            String fileName = "page_" + UUID.randomUUID().toString().substring(0, 8) + ".jpg";
            File outFile = new File(dir, fileName);
            try (InputStream is = getContentResolver().openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(outFile)) {
                if (is == null) return null;
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) > 0) {
                    fos.write(buf, 0, len);
                }
            }
            return fileName;
        } catch (Exception e) {
            return null;
        }
    }

    private void saveCurrentSlideInkToModel() {
        if (activePage == null || drawingCanvas == null) return;
        activePage.setStrokesForSlide(activePhotoIndex, drawingCanvas.exportStrokesJson());
        activePage.setPinsForSlide(activePhotoIndex, drawingCanvas.exportPinsJson());
    }

    private void loadActivePhotoIntoCanvas() {
        if (activePage == null || !activePage.hasPhoto()) {
            drawingCanvas.setBackgroundPhoto(null);
            if (activePage != null) {
                drawingCanvas.importStrokesJson(activePage.getStrokesForSlide(0));
                drawingCanvas.importPinsJson(activePage.getPinsForSlide(0));
            }
            btnPageRemovePhoto.setVisibility(View.GONE);
            scrollPhotoStrip.setVisibility(View.GONE);
            return;
        }
        List<String> photos = activePage.getAllPhotos();
        if (activePhotoIndex < 0 || activePhotoIndex >= photos.size()) {
            activePhotoIndex = 0;
        }
        drawingCanvas.importStrokesJson(activePage.getStrokesForSlide(activePhotoIndex));
        drawingCanvas.importPinsJson(activePage.getPinsForSlide(activePhotoIndex));
        String currentSlideFile = photos.get(activePhotoIndex);
        if ("__BLANK__".equals(currentSlideFile)) {
            Bitmap whiteSheet = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
            whiteSheet.eraseColor(Color.WHITE);
            drawingCanvas.setBackgroundPhoto(whiteSheet);
            drawingCanvas.resetZoom();
            btnPageRemovePhoto.setVisibility(View.GONE);
        } else {
            loadPhotoIntoCanvas(currentSlideFile);
        }
        renderPhotoStrip(photos);
    }

    private void renderPhotoStrip(List<String> photos) {
        containerPhotoTabs.removeAllViews();
        if (photos.isEmpty()) {
            scrollPhotoStrip.setVisibility(View.GONE);
            return;
        }
        scrollPhotoStrip.setVisibility(isPenMode ? View.VISIBLE : View.GONE);
        for (int i = 0; i < photos.size(); i++) {
            final int idx = i;
            TextView tab = new TextView(this);
            tab.setText("📄 Pág. " + (i + 1));
            tab.setTextSize(11.5f);
            tab.setPadding(dp(10), dp(4), dp(10), dp(4));
            boolean sel = (i == activePhotoIndex);
            tab.setBackgroundResource(sel ? R.drawable.bg_pill_selected : R.drawable.bg_pill_glass);
            tab.setTextColor(getColor(sel ? R.color.accent_sky : R.color.text_secondary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            tab.setLayoutParams(lp);
            tab.setOnClickListener(v -> {
                if (idx == activePhotoIndex) return;
                saveCurrentSlideInkToModel();
                activePhotoIndex = idx;
                loadActivePhotoIntoCanvas();
            });
            containerPhotoTabs.addView(tab);
        }
        if (isPresentationMode()) return;

        if (photos.size() > 1 && activePhotoIndex > 0) {
            TextView moveLeft = new TextView(this);
            moveLeft.setText("◀ Mover");
            moveLeft.setTextSize(11.5f);
            moveLeft.setPadding(dp(9), dp(4), dp(9), dp(4));
            moveLeft.setBackgroundResource(R.drawable.bg_pill_glass);
            moveLeft.setTextColor(getColor(R.color.accent_gold));
            LinearLayout.LayoutParams lpMl = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lpMl.setMarginEnd(dp(6));
            moveLeft.setLayoutParams(lpMl);
            moveLeft.setOnClickListener(v -> {
                saveCurrentSlideInkToModel();
                int target = activePhotoIndex - 1;
                if (activePage.swapSlides(activePhotoIndex, target)) {
                    activePhotoIndex = target;
                    loadActivePhotoIntoCanvas();
                    saveActivePageSilent();
                }
            });
            containerPhotoTabs.addView(moveLeft);
        }

        if (photos.size() > 1 && activePhotoIndex < photos.size() - 1) {
            TextView moveRight = new TextView(this);
            moveRight.setText("Mover ▶");
            moveRight.setTextSize(11.5f);
            moveRight.setPadding(dp(9), dp(4), dp(9), dp(4));
            moveRight.setBackgroundResource(R.drawable.bg_pill_glass);
            moveRight.setTextColor(getColor(R.color.accent_gold));
            LinearLayout.LayoutParams lpMr = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lpMr.setMarginEnd(dp(6));
            moveRight.setLayoutParams(lpMr);
            moveRight.setOnClickListener(v -> {
                saveCurrentSlideInkToModel();
                int target = activePhotoIndex + 1;
                if (activePage.swapSlides(activePhotoIndex, target)) {
                    activePhotoIndex = target;
                    loadActivePhotoIntoCanvas();
                    saveActivePageSilent();
                }
            });
            containerPhotoTabs.addView(moveRight);
        }

        TextView addMore = new TextView(this);
        addMore.setText("+ Página");
        addMore.setTextSize(11.5f);
        addMore.setPadding(dp(10), dp(4), dp(10), dp(4));
        addMore.setBackgroundResource(R.drawable.bg_pill_glass);
        addMore.setTextColor(getColor(R.color.accent_emerald));
        LinearLayout.LayoutParams lpAdd = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpAdd.setMarginEnd(dp(6));
        addMore.setLayoutParams(lpAdd);
        addMore.setOnClickListener(v -> showPhotoSourceDialog());
        containerPhotoTabs.addView(addMore);

        TextView delSlide = new TextView(this);
        delSlide.setText("🗑 Borrar pág. " + (activePhotoIndex + 1));
        delSlide.setTextSize(11.5f);
        delSlide.setPadding(dp(10), dp(4), dp(10), dp(4));
        delSlide.setBackgroundResource(R.drawable.bg_pill_glass);
        delSlide.setTextColor(getColor(R.color.accent_rose));
        delSlide.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Borrar Página " + (activePhotoIndex + 1))
                    .setMessage("¿Quieres eliminar esta página?")
                    .setPositiveButton("Borrar", (d, w) -> {
                        activePage.removePhotoAt(activePhotoIndex);
                        if (activePhotoIndex >= activePage.getAllPhotos().size()) {
                            activePhotoIndex = Math.max(0, activePage.getAllPhotos().size() - 1);
                        }
                        loadActivePhotoIntoCanvas();
                        saveActivePageSilent();
                        Toast.makeText(this, "Página eliminada", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
        });
        containerPhotoTabs.addView(delSlide);
    }

    private void setChecklistMode(boolean enabled) {
        isChecklistMode = enabled;
        etPageContent.setVisibility(enabled ? View.GONE : View.VISIBLE);
        scrollChecklistView.setVisibility(enabled ? View.VISIBLE : View.GONE);
        btnToggleChecklist.setBackgroundResource(enabled ? R.drawable.bg_pill_selected : R.drawable.bg_pill_glass);
        btnToggleChecklist.setText(enabled ? "✎ Editar texto" : "☑ Modo Checklist");
        if (enabled) {
            renderChecklistView();
        }
    }

    private void renderChecklistView() {
        containerChecklistItems.removeAllViews();
        String text = etPageContent.getText() != null ? etPageContent.getText().toString() : "";
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            final int lineIdx = i;
            String raw = lines[i];
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) continue;

            boolean isUnchecked = trimmed.startsWith("[ ]");
            boolean isChecked = trimmed.startsWith("[x]") || trimmed.startsWith("[X]");

            TextView row = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            row.setLayoutParams(lp);

            if (isUnchecked || isChecked) {
                String label = trimmed.substring(3).trim();
                row.setText((isChecked ? "✅  " : "⬜  ") + label);
                row.setTextSize(15.5f);
                row.setPadding(dp(14), dp(12), dp(14), dp(12));
                row.setBackgroundResource(isChecked ? R.drawable.bg_pill_selected : R.drawable.bg_glass_card);
                row.setTextColor(getColor(isChecked ? R.color.accent_emerald : R.color.text_primary));
                if (isChecked) {
                    row.setPaintFlags(row.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                }
                row.setOnClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    lines[lineIdx] = (isChecked ? "[ ] " : "[x] ") + label;
                    StringBuilder rebuilt = new StringBuilder();
                    for (int k = 0; k < lines.length; k++) {
                        rebuilt.append(lines[k]);
                        if (k < lines.length - 1) rebuilt.append("\n");
                    }
                    etPageContent.setText(rebuilt.toString());
                    saveActivePageSilent();
                    renderChecklistView();
                });
            } else {
                row.setText(trimmed);
                row.setTextSize(14.5f);
                row.setTextColor(getColor(R.color.text_secondary));
                row.setPadding(dp(4), dp(6), dp(4), dp(4));
            }
            containerChecklistItems.addView(row);
        }
    }

    private void loadPhotoIntoCanvas(String fileName) {
        File f = new File(getPageImagesDir(), fileName);
        if (!f.exists() || f.length() == 0) {
            drawingCanvas.setBackgroundPhoto(null);
            btnPageRemovePhoto.setVisibility(View.GONE);
            Toast.makeText(this, "Archivo de foto no encontrado", Toast.LENGTH_SHORT).show();
            return;
        }
        Bitmap bmp = null;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                android.graphics.ImageDecoder.Source src = android.graphics.ImageDecoder.createSource(f);
                bmp = android.graphics.ImageDecoder.decodeBitmap(src, (decoder, info, source) -> {
                    decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                    int w = info.getSize().getWidth();
                    int h = info.getSize().getHeight();
                    int maxDim = 2048;
                    if (w > maxDim || h > maxDim) {
                        float ratio = Math.min((float) maxDim / w, (float) maxDim / h);
                        decoder.setTargetSize(Math.max(1, Math.round(w * ratio)), Math.max(1, Math.round(h * ratio)));
                    }
                });
            }
        } catch (Exception ignored) {
            bmp = null;
        }
        if (bmp == null) {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
            int maxDim = 2048;
            int sample = 1;
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                    sample *= 2;
                }
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        }
        drawingCanvas.resetZoom();
        drawingCanvas.setBackgroundPhoto(bmp);
        btnPageRemovePhoto.setVisibility(bmp != null ? View.VISIBLE : View.GONE);
        if (bmp == null) {
            Toast.makeText(this, "No se pudo decodificar la foto", Toast.LENGTH_SHORT).show();
        }
    }

    private void showAddNotebookDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(4));

        EditText etName = new EditText(this);
        etName.setHint("Nombre de la libreta (ej. Redes, DGT, Impresoras…)");
        layout.addView(etName);

        EditText etSub = new EditText(this);
        etSub.setHint("Descripción corta (opcional)");
        layout.addView(etSub);

        final int[] chosenColorIdx = {1};
        TextView tvColor = new TextView(this);
        tvColor.setText("Color: " + AREA_COLOR_NAMES[chosenColorIdx[0]] + " (toca para cambiar)");
        tvColor.setPadding(0, dp(12), 0, dp(4));
        tvColor.setTextColor(Color.parseColor(AREA_COLOR_HEXES[chosenColorIdx[0]]));
        tvColor.setOnClickListener(v -> {
            chosenColorIdx[0] = (chosenColorIdx[0] + 1) % AREA_COLOR_HEXES.length;
            tvColor.setText("Color: " + AREA_COLOR_NAMES[chosenColorIdx[0]] + " (toca para cambiar)");
            tvColor.setTextColor(Color.parseColor(AREA_COLOR_HEXES[chosenColorIdx[0]]));
        });
        layout.addView(tvColor);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Nueva libreta")
                .setView(layout)
                .setPositiveButton("Crear", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) return;
                    String sub = etSub.getText().toString().trim();
                    AreaModel newArea = new AreaModel(null, name,
                            sub.isEmpty() ? "Libreta de apuntes" : sub,
                            AREA_COLOR_HEXES[chosenColorIdx[0]],
                            Collections.emptyList());
                    store.addArea(newArea);
                    notebookAdapter.submitList(store.getAreas());
                    Toast.makeText(this, "Libreta «" + name + "» creada", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .create();
        attachStylusKeyboardSupport(dlg, etName, etSub);
        dlg.show();
    }

    private void showEditNotebookDialog(AreaModel area) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(4));

        EditText etName = new EditText(this);
        etName.setHint("Nombre de la libreta");
        etName.setText(area.name);
        etName.setSelection(etName.getText().length());
        layout.addView(etName);

        EditText etSub = new EditText(this);
        etSub.setHint("Descripción corta (opcional)");
        etSub.setText(area.subtitle != null ? area.subtitle : "");
        layout.addView(etSub);

        int initialIdx = 0;
        for (int i = 0; i < AREA_COLOR_HEXES.length; i++) {
            if (AREA_COLOR_HEXES[i].equalsIgnoreCase(area.colorHex)) {
                initialIdx = i;
                break;
            }
        }
        final int[] chosenColorIdx = {initialIdx};
        TextView tvColor = new TextView(this);
        tvColor.setText("Color: " + AREA_COLOR_NAMES[chosenColorIdx[0]] + " (toca para cambiar)");
        tvColor.setPadding(0, dp(12), 0, dp(4));
        tvColor.setTextColor(Color.parseColor(AREA_COLOR_HEXES[chosenColorIdx[0]]));
        tvColor.setOnClickListener(v -> {
            chosenColorIdx[0] = (chosenColorIdx[0] + 1) % AREA_COLOR_HEXES.length;
            tvColor.setText("Color: " + AREA_COLOR_NAMES[chosenColorIdx[0]] + " (toca para cambiar)");
            tvColor.setTextColor(Color.parseColor(AREA_COLOR_HEXES[chosenColorIdx[0]]));
        });
        layout.addView(tvColor);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Editar libreta")
                .setView(layout)
                .setPositiveButton("Guardar", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) return;
                    String sub = etSub.getText().toString().trim();
                    area.name = name;
                    area.subtitle = sub.isEmpty() ? "Libreta de apuntes" : sub;
                    area.colorHex = AREA_COLOR_HEXES[chosenColorIdx[0]];
                    store.save();
                    notebookAdapter.submitList(store.getAreas());
                    Toast.makeText(this, "Libreta actualizada", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Eliminar", (d, w) -> new AlertDialog.Builder(this)
                        .setTitle("Eliminar libreta")
                        .setMessage("¿Seguro que quieres borrar «" + area.name + "» y todos sus tutoriales?")
                        .setPositiveButton("Borrar", (d2, w2) -> {
                            store.deleteArea(area.id);
                            notebookAdapter.submitList(store.getAreas());
                            Toast.makeText(this, "Libreta eliminada", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show())
                .setNegativeButton("Cancelar", null)
                .create();
        attachStylusKeyboardSupport(dlg, etName, etSub);
        dlg.show();
    }

    private void showRenameTutorialDialog(NoteModel note) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(4));

        EditText etTitle = new EditText(this);
        etTitle.setHint("Título del tutorial");
        etTitle.setText(note.title != null ? note.title : "");
        etTitle.setSelection(etTitle.getText().length());
        layout.addView(etTitle);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Editar tutorial")
                .setView(layout)
                .setPositiveButton("Guardar", (d, w) -> {
                    String title = etTitle.getText().toString().trim();
                    if (title.isEmpty()) return;
                    note.title = title;
                    store.upsertNote(note);
                    refreshPagesList();
                    Toast.makeText(this, "Tutorial renombrado", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Eliminar", (d, w) -> new AlertDialog.Builder(this)
                        .setTitle("Borrar tutorial")
                        .setMessage("¿Seguro que quieres eliminar «" + (note.title != null && !note.title.isEmpty() ? note.title : "este tutorial") + "»?")
                        .setPositiveButton("Borrar", (d2, w2) -> {
                            store.deleteNote(note.id);
                            refreshPagesList();
                            Toast.makeText(this, "Tutorial eliminado", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show())
                .setNegativeButton("Cancelar", null)
                .create();
        attachStylusKeyboardSupport(dlg, etTitle);
        dlg.show();
    }

    private void attachStylusKeyboardSupport(AlertDialog dialog, EditText primaryField, EditText... extraFields) {
        java.util.List<EditText> all = new java.util.ArrayList<>();
        all.add(primaryField);
        if (extraFields != null) {
            for (EditText e : extraFields) {
                if (e != null) all.add(e);
            }
        }
        for (EditText et : all) {
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                et.setAutoHandwritingEnabled(false);
            }
            et.setOnClickListener(v -> forceShowKeyboard(et));
        }
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(
                    android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        dialog.setOnShowListener(d -> primaryField.postDelayed(() -> forceShowKeyboard(primaryField), 120));
    }

    private void forceShowKeyboard(EditText et) {
        et.requestFocus();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(et, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void showOptionsMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 6, 0, "🖥️ Enviar Visor de Aula (1 archivo .html)");
        popup.getMenu().add(0, 1, 1, "💾 Guardar copia local (.zip con fotos)");
        popup.getMenu().add(0, 2, 2, "Restaurar copia local (.zip / .json)");
        popup.getMenu().add(0, 3, 3, prefs.isFlagSecureEnabled()
                ? "Anti-capturas (FLAG_SECURE): ACTIVADO"
                : "Anti-capturas (FLAG_SECURE): DESACTIVADO");
        popup.getMenu().add(0, 4, 4, "Novedades (v" + CURRENT_APP_VERSION + ")");
        popup.getMenu().add(0, 5, 5, "Buscar actualizaciones");
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 6:
                    shareBackupZipDirectly();
                    return true;
                case 1:
                    Intent exp = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    exp.addCategory(Intent.CATEGORY_OPENABLE);
                    exp.setType("application/zip");
                    exp.putExtra(Intent.EXTRA_TITLE, "CuadernoPolicial_Backup.zip");
                    exportBackupLauncher.launch(exp);
                    return true;
                case 2:
                    Intent imp = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    imp.addCategory(Intent.CATEGORY_OPENABLE);
                    imp.setType("*/*");
                    importBackupLauncher.launch(imp);
                    return true;
                case 3:
                    boolean next = !prefs.isFlagSecureEnabled();
                    prefs.setFlagSecureEnabled(next);
                    applyScreenshotProtection();
                    Toast.makeText(this, next ? "Anti-capturas activado" : "Anti-capturas desactivado", Toast.LENGTH_SHORT).show();
                    return true;
                case 4:
                    showChangelogDialog();
                    return true;
                case 5:
                    Toast.makeText(this, "Comprobando actualizaciones…", Toast.LENGTH_SHORT).show();
                    checkForUpdates(false);
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void shareBackupZipDirectly() {
        try {
            byte[] templateBytes = loadVisorHtmlAsset();
            if (templateBytes == null) {
                Toast.makeText(this, "No se encontró la plantilla del Visor de Aula", Toast.LENGTH_LONG).show();
                return;
            }
            String template = new String(templateBytes, StandardCharsets.UTF_8);
            String dbJson = store.exportBackupJson().replace("</", "<\\/");

            StringBuilder imgJson = new StringBuilder("{");
            File imgDir = getPageImagesDir();
            boolean firstImg = true;
            if (imgDir != null && imgDir.exists() && imgDir.isDirectory()) {
                File[] files = imgDir.listFiles();
                if (files != null) {
                    for (File f : files) {
                        if (!f.isFile()) continue;
                        byte[] data = compressImageForAulaHtml(f);
                        String b64 = android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
                        if (!firstImg) imgJson.append(',');
                        firstImg = false;
                        imgJson.append(org.json.JSONObject.quote(f.getName()))
                                .append(":\"data:image/jpeg;base64,").append(b64).append('"');
                    }
                }
            }
            imgJson.append('}');

            String payload = "<script>window.__EMBEDDED_DB__=" + dbJson
                    + ";window.__EMBEDDED_IMAGES__=" + imgJson + ";</script>";
            String finalHtml = template.replace("<!--__EMBEDDED_PAYLOAD__-->", payload);

            File dir = new File(getCacheDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            String stamp = new java.text.SimpleDateFormat("dd-MM-yyyy_HH-mm", java.util.Locale.getDefault())
                    .format(new java.util.Date());
            File out = new File(dir, "CuadernoPolicial_Aula_" + stamp + ".html");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(finalHtml.getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(this, BuildConfig.APPLICATION_ID + ".fileprovider", out);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/html");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_SUBJECT, "Cuaderno Policial · Visor de Aula (doble clic para abrir)");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Enviar Visor de Aula (.html)…"));
        } catch (Exception e) {
            Toast.makeText(this, "Error al generar Visor de Aula: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private byte[] compressImageForAulaHtml(File file) throws Exception {
        try {
            Bitmap bmp;
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                android.graphics.ImageDecoder.Source src = android.graphics.ImageDecoder.createSource(file);
                bmp = android.graphics.ImageDecoder.decodeBitmap(src, (decoder, info, s) ->
                        decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE));
            } else {
                bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
            }
            if (bmp != null) {
                int w = bmp.getWidth();
                int h = bmp.getHeight();
                int maxDim = 1920;
                if (w > maxDim || h > maxDim) {
                    float ratio = Math.min((float) maxDim / w, (float) maxDim / h);
                    Bitmap scaled = Bitmap.createScaledBitmap(bmp, Math.round(w * ratio), Math.round(h * ratio), true);
                    if (scaled != bmp) bmp.recycle();
                    bmp = scaled;
                }
                java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos);
                bmp.recycle();
                return baos.toByteArray();
            }
        } catch (Exception ignored) {
        }
        return java.nio.file.Files.readAllBytes(file.toPath());
    }

    private byte[] loadVisorHtmlAsset() {
        try (InputStream is = getAssets().open("Visor_Aula_CuadernoPolicial.html")) {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int len;
            while ((len = is.read(buf)) > 0) {
                baos.write(buf, 0, len);
            }
            return baos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private void showChangelogDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Cuaderno Policial · v" + CURRENT_APP_VERSION)
                .setMessage("• Novedades v1.5.0 (build 20):\n"
                        + "• Acción configurable por pin: elige si el pin solo muestra texto explicativo o si salta a una página concreta.\n"
                        + "• Nuevo panel visual de herramientas de creación con tarjetas oscuras, icono, color y descripción.\n"
                        + "• Pines y trazos independientes por cada página.")
                .setPositiveButton("Entendido", null)
                .show();
    }

    private String readTextFromUri(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
