package com.ayoubadoini.documind.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.data.DocuMindDb;
import com.ayoubadoini.documind.ml.EntityHelper;
import com.ayoubadoini.documind.ml.LanguageHelper;
import com.ayoubadoini.documind.ml.SummaryHelper;
import com.ayoubadoini.documind.ml.TranslationHelper;
import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.model.InfoExtraite;
import com.ayoubadoini.documind.model.Page;
import com.ayoubadoini.documind.util.Constants;
import com.ayoubadoini.documind.util.FileHelper;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ToastHelper;

import java.io.FileOutputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.bumptech.glide.Glide;

public class DocDetailActivity extends BaseActivity {
    private DocuMindDb database;
    private Document document;
    private List<Page> pages;
    private int pageIndex;
    private ZoomablePageView pageImage;
    private TextView pageIndicator;
    private TextView summaryText;
    private TextView keywordsText;
    private TextView translationResult;
    private android.view.View extractionProgress;
    private android.view.View translationProgress;
    private SeekBar summaryLength;
    private ListView infoList;
    private List<InfoExtraite> extractedInfo = new ArrayList<>();
    private EntityHelper entityHelper;
    private TranslationHelper translationHelper;
    private LanguageHelper languageHelper;
    private String currentSummaryForTranslation = "";
    private final ExecutorService exportExecutor = Executors.newSingleThreadExecutor();

    /** Applique la langue preferee aux commandes du detail. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Charge le document, ses pages et ses sections extractives. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String reminderProfile = getIntent().getStringExtra(Constants.EXTRA_PROFILE_ID);
        if (reminderProfile != null
                && !reminderProfile.equals(DocuMindDb.currentProfileId(this))) {
            ToastHelper.show(this, getString(R.string.reminder_profile_changed));
            finish();
            return;
        }
        setContentView(R.layout.activity_detail);
        database = new DocuMindDb(this);
        document = readDocumentExtra();
        if (document == null) {
            int id = getIntent().getIntExtra(Constants.EXTRA_DOCUMENT_ID, -1);
            document = database.getDocument(id);
        }
        if (document == null) {
            finish();
            return;
        }
        pages = database.getPages(document.getId());
        if (savedInstanceState != null) {
            pageIndex = Math.min(savedInstanceState.getInt("page_index", 0), Math.max(0, pages.size() - 1));
        }
        pageImage = findViewById(R.id.pageImage);
        pageIndicator = findViewById(R.id.pageIndicator);
        summaryText = findViewById(R.id.summaryText);
        keywordsText = findViewById(R.id.keywordsText);
        translationResult = findViewById(R.id.translationResult);
        extractionProgress = findViewById(R.id.loadingOverlay);
        translationProgress = extractionProgress;
        summaryLength = findViewById(R.id.summaryLength);
        infoList = findViewById(R.id.infoList);
        ((TextView) findViewById(R.id.detailTitle)).setText(document.getTitre());
        ((TextView) findViewById(R.id.detailText)).setText(maskSensitive(document.getTexte()));
        showPage();
        pageImage.setPageSwipeListener(direction -> {
            if (direction < 0 && pageIndex < pages.size() - 1) pageIndex++;
            else if (direction > 0 && pageIndex > 0) pageIndex--;
            showPage();
        });
        setupTranslationSpinners();
        renderSummary(3);
        if (document.getResume() != null && !document.getResume().isEmpty()) {
            summaryText.setText(maskSensitive(document.getResume()));
        }
        summaryLength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            /** Aucun recalcul n'est necessaire au debut du glissement. */
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            /** Regene le resume en direct selon le nombre de phrases. */
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                renderSummary(progress + 1);
            }
            /** Termine le changement de longueur sans action supplementaire. */
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        findViewById(R.id.saveSummaryButton).setOnClickListener(view -> saveSummary());
        findViewById(R.id.translateDocumentButton).setOnClickListener(view -> confirmTranslation());
        findViewById(R.id.shareButton).setOnClickListener(view -> shareText());
        findViewById(R.id.exportButton).setOnClickListener(view -> exportText());
        findViewById(R.id.exportPdfButton).setOnClickListener(view -> exportPdf());
        findViewById(R.id.favoriteButton).setOnClickListener(view -> toggleFavorite());
        findViewById(R.id.changeCategoryButton).setOnClickListener(view -> chooseCategory());
        findViewById(R.id.deleteDocumentButton).setOnClickListener(view -> confirmDelete());
        updateFavoriteLabel();
        loadExtractedInfo();
    }

    /** Lit l'extra Serializable avec l'API adaptee a la version Android. */
    @SuppressWarnings("deprecation")
    private Document readDocumentExtra() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return getIntent().getSerializableExtra(Constants.EXTRA_DOCUMENT, Document.class);
        }
        Object value = getIntent().getSerializableExtra(Constants.EXTRA_DOCUMENT);
        return value instanceof Document ? (Document) value : null;
    }

    /** Affiche la page courante et le compteur de pages. */
    private void showPage() {
        if (pages.isEmpty()) {
            pageImage.setVisibility(android.view.View.GONE);
            pageIndicator.setVisibility(android.view.View.GONE);
            return;
        }
        pageImage.setVisibility(android.view.View.VISIBLE);
        pageIndicator.setVisibility(android.view.View.VISIBLE);
        String fileName = pages.get(pageIndex).getFichier();
        pageImage.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            int width = Math.max(pageImage.getWidth(), getResources().getDisplayMetrics().widthPixels);
            int height = Math.max(pageImage.getHeight(), getResources().getDisplayMetrics().heightPixels);
            Glide.with(pageImage).load(new java.io.File(getFilesDir(), fileName))
                    .override(width, height).fitCenter()
                    .placeholder(R.drawable.ic_scan).error(R.drawable.ic_scan)
                    .into(pageImage);
        });
        pageIndicator.setText(getString(R.string.page_number_format, pageIndex + 1, pages.size()));
    }

    /** Affiche les informations deja extraites ou lance ML Kit et les motifs locaux. */
    private void loadExtractedInfo() {
        extractedInfo = database.getInfo(document.getId());
        if (!extractedInfo.isEmpty()) {
            showExtractedInfo();
            return;
        }
        extractionProgress.setVisibility(android.view.View.VISIBLE);
        entityHelper = new EntityHelper(document.getLangue());
        entityHelper.extract(document.getTexte(), document.getId(), (info, usedFallback, modelError) ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    extractionProgress.setVisibility(android.view.View.GONE);
                    extractedInfo = info;
                    database.replaceInfo(document.getId(), info);
                    showExtractedInfo();
                    if (modelError != null) ToastHelper.show(this, getString(R.string.entity_failed));
                }));
    }

    /** Groupe visuellement les valeurs extraites par type. */
    private void showExtractedInfo() {
        List<String> rows = new ArrayList<>();
        for (InfoExtraite item : extractedInfo) {
            rows.add(getString(R.string.info_row, infoTypeLabel(item.getType()), item.getValeur()));
        }
        if (rows.isEmpty()) rows.add(getString(R.string.no_extracted_info));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, rows);
        infoList.setAdapter(adapter);
        infoList.setOnItemClickListener((parent, view, position, id) -> {
            if (position < extractedInfo.size()) actOnInfo(extractedInfo.get(position));
        });
        infoList.setOnItemLongClickListener((parent, view, position, id) -> {
            if (position < extractedInfo.size()) copyValue(extractedInfo.get(position).getValeur());
            return true;
        });
    }

    /** Convertit les types d'extraction en libelles localises. */
    private String infoTypeLabel(String type) {
        if ("EMAIL".equals(type)) return getString(R.string.info_email);
        else if ("PHONE".equals(type)) return getString(R.string.info_phone);
        else if ("URL".equals(type)) return getString(R.string.info_url);
        else if ("DATE".equals(type)) return getString(R.string.info_date);
        else if ("MONEY".equals(type)) return getString(R.string.info_money);
        else if ("ADDRESS".equals(type)) return getString(R.string.info_address);
        else if ("IBAN".equals(type)) return getString(R.string.info_iban);
        return getString(R.string.info_other);
    }

    /** Lance l'action systeme adaptee a une information selectionnee. */
    private void actOnInfo(InfoExtraite info) {
        String value = info.getValeur();
        Intent intent = null;
        if ("PHONE".equals(info.getType())) intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(value)));
        else if ("EMAIL".equals(info.getType())) intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(value)));
        else if ("URL".equals(info.getType())) {
            String url = value.startsWith("http") ? value : "https://" + value;
            intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        } else if ("DATE".equals(info.getType())) {
            showDateActions(info);
            return;
        } else if ("ADDRESS".equals(info.getType())) {
            intent = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(value)));
        } else if ("MONEY".equals(info.getType()) || "IBAN".equals(info.getType())) {
            copyValue(value);
            return;
        }
        launchImplicit(intent);
    }

    /** Propose l'ajout calendrier ou la creation d'un rappel local pour une date. */
    private void showDateActions(InfoExtraite info) {
        String[] actions = {getString(R.string.add_to_calendar), getString(R.string.remind_me)};
        new AlertDialog.Builder(this).setTitle(R.string.info_date).setItems(actions, (dialog, which) -> {
            if (which == 0) addDateToCalendar(info.getValeur());
            else if (which == 1) createReminder(info.getValeur());
        }).show();
    }

    /** Ouvre le calendrier systeme pour la date extraite. */
    private void addDateToCalendar(String value) {
        Long time = parseDate(value);
        if (time == null) {
            ToastHelper.show(this, getString(R.string.date_invalid));
            return;
        }
        Intent intent = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI);
        intent.putExtra(CalendarContract.Events.TITLE, document.getTitre());
        intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, time);
        launchImplicit(intent);
    }

    /** Prepare un rappel a 9 h la veille puis autorise le choix de date et heure. */
    private void createReminder(String value) {
        Long eventTime = parseDate(value);
        if (eventTime == null) {
            ToastHelper.show(this, getString(R.string.date_invalid));
            return;
        }
        java.util.Calendar reminder = java.util.Calendar.getInstance();
        reminder.setTimeInMillis(eventTime);
        reminder.add(java.util.Calendar.DAY_OF_MONTH, -1);
        reminder.set(java.util.Calendar.HOUR_OF_DAY, 9);
        reminder.set(java.util.Calendar.MINUTE, 0);
        reminder.set(java.util.Calendar.SECOND, 0);
        reminder.set(java.util.Calendar.MILLISECOND, 0);
        java.util.Calendar initial = (java.util.Calendar) reminder.clone();
        new DatePickerDialog(this, (picker, year, month, day) -> {
            java.util.Calendar selected = (java.util.Calendar) initial.clone();
            selected.set(year, month, day);
            new TimePickerDialog(this, (timePicker, hour, minute) -> {
                selected.set(java.util.Calendar.HOUR_OF_DAY, hour);
                selected.set(java.util.Calendar.MINUTE, minute);
                selected.set(java.util.Calendar.SECOND, 0);
                selected.set(java.util.Calendar.MILLISECOND, 0);
                scheduleReminder(selected.getTimeInMillis());
            }, initial.get(java.util.Calendar.HOUR_OF_DAY),
                    initial.get(java.util.Calendar.MINUTE),
                    android.text.format.DateFormat.is24HourFormat(this)).show();
        }, initial.get(java.util.Calendar.YEAR), initial.get(java.util.Calendar.MONTH),
                initial.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    /** Persiste le rappel et le programme avec WorkManager hors du thread UI. */
    private void scheduleReminder(long triggerAt) {
        if (!new PrefsManager(this).isRemindersEnabled()) {
            ToastHelper.show(this, getString(R.string.reminders_disabled));
            return;
        }
        if (triggerAt <= System.currentTimeMillis()) {
            ToastHelper.show(this, getString(R.string.reminder_time_invalid));
            return;
        }
        setTranslationLoading(true);
        exportExecutor.execute(() -> {
            try {
                com.ayoubadoini.documind.data.ReminderScheduler.schedule(
                        getApplicationContext(), document, triggerAt);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setTranslationLoading(false);
                    ToastHelper.show(this, getString(R.string.reminder_scheduled));
                });
            } catch (RuntimeException exception) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setTranslationLoading(false);
                    ToastHelper.show(this, getString(R.string.reminder_schedule_failed));
                });
            }
        });
    }

    /** Convertit les formats de date courants en temps calendrier. */
    private Long parseDate(String value) {
        String[] patterns = {"yyyy-MM-dd", "dd/MM/yyyy", "MM/dd/yyyy", "dd-MM-yyyy"};
        for (String pattern : patterns) {
            try {
                Date date = new SimpleDateFormat(pattern, Locale.ROOT).parse(value);
                if (date != null) return date.getTime();
            } catch (ParseException ignored) {
                // Essaie le format suivant sans exposer de donnees de document.
            }
        }
        return null;
    }

    /** Demarre une intention implicite ou signale l'absence d'application. */
    private void launchImplicit(Intent intent) {
        if (intent == null) return;
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException exception) {
            ToastHelper.show(this, getString(R.string.open_failed));
        }
    }

    /** Copie une valeur dans le presse-papiers sans l'enregistrer ailleurs. */
    private void copyValue(String value) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), value));
        ToastHelper.show(this, getString(R.string.copied));
    }

    /** Regene le resume extractif et ses cinq mots-cles. */
    private void renderSummary(int sentenceCount) {
        SummaryHelper.Summary summary = SummaryHelper.summarize(
                maskSensitive(document.getTexte()), document.getLangue(), sentenceCount);
        summaryText.setText(summary.text.isEmpty() ? getString(R.string.no_summary) : summary.text);
        keywordsText.setText(getString(R.string.keywords_format,
                TextUtils.join(", ", summary.keywords)));
    }

    /** Enregistre le resume actuellement visible dans SQLite. */
    private void saveSummary() {
        SummaryHelper.Summary summary = SummaryHelper.summarize(maskSensitive(document.getTexte()),
                document.getLangue(), summaryLength.getProgress() + 1);
        document.setResume(summary.text);
        database.updateDocument(document);
        ToastHelper.show(this, getString(R.string.summary_saved));
    }

    /** Configure les listes de langues source et cible du traducteur local. */
    private void setupTranslationSpinners() {
        ArrayAdapter<CharSequence> source = ArrayAdapter.createFromResource(this,
                R.array.translation_source_names, android.R.layout.simple_spinner_item);
        source.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        ((Spinner) findViewById(R.id.sourceLanguage)).setAdapter(source);
        ArrayAdapter<CharSequence> target = ArrayAdapter.createFromResource(this,
                R.array.language_names, android.R.layout.simple_spinner_item);
        target.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        Spinner targetSpinner = findViewById(R.id.targetLanguage);
        targetSpinner.setAdapter(target);
        String preferred = new PrefsManager(this).getTargetLanguage();
        String[] codes = getResources().getStringArray(R.array.language_codes);
        for (int i = 0; i < codes.length; i++) if (codes[i].equals(preferred)) targetSpinner.setSelection(i);
    }

    /** Demande confirmation avant le telechargement du modele de traduction. */
    private void confirmTranslation() {
        new AlertDialog.Builder(this).setTitle(R.string.translation_download_title)
                .setMessage(R.string.translation_download_message)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.translate, (dialog, which) -> translateDocument())
                .show();
    }

    /** Detecte la source automatique puis traduit le document et son resume. */
    private void translateDocument() {
        setTranslationLoading(true);
        currentSummaryForTranslation = SummaryHelper.summarize(maskSensitive(document.getTexte()),
                document.getLangue(), summaryLength.getProgress() + 1).text;
        Spinner source = findViewById(R.id.sourceLanguage);
        String sourceCode = getResources().getStringArray(R.array.translation_source_codes)[source.getSelectedItemPosition()];
        Spinner target = findViewById(R.id.targetLanguage);
        String targetCode = getResources().getStringArray(R.array.language_codes)[target.getSelectedItemPosition()];
        if ("auto".equals(sourceCode)) {
            languageHelper = new LanguageHelper();
            LanguageHelper activeLanguageHelper = languageHelper;
            activeLanguageHelper.identify(document.getTexte(), new LanguageHelper.Callback() {
                /** Lance la traduction apres detection de la source. */
                @Override public void onSuccess(String code) {
                    if (isFinishing() || isDestroyed()) return;
                    activeLanguageHelper.close();
                    languageHelper = null;
                    translateWithSource(code, targetCode);
                }
                /** Signale l'echec de detection de langue. */
                @Override public void onFailure(Exception exception) {
                    if (isFinishing() || isDestroyed()) return;
                    activeLanguageHelper.close();
                    languageHelper = null;
                    setTranslationLoading(false);
                    ToastHelper.show(DocDetailActivity.this, getString(R.string.language_failed));
                }
            });
        } else translateWithSource(sourceCode, targetCode);
    }

    /** Traduit le document puis le resume, avec le meme modele local. */
    private void translateWithSource(String source, String target) {
        if ("und".equals(source)) {
            setTranslationLoading(false);
            ToastHelper.show(this, getString(R.string.language_failed));
            return;
        }
        if (source.equals(target)) {
            completeTranslation(maskSensitive(document.getTexte()), currentSummaryForTranslation);
            setTranslationLoading(false);
            return;
        }
        if (translationHelper != null) translationHelper.close();
        translationHelper = new TranslationHelper(source, target);
        translationHelper.translate(maskSensitive(document.getTexte()), new TranslationHelper.Callback() {
            /** Traduit ensuite le resume s'il existe. */
            @Override public void onSuccess(String translatedText) {
                if (isFinishing() || isDestroyed()) return;
                if (currentSummaryForTranslation.isEmpty()) {
                    completeTranslation(translatedText, "");
                } else {
                    translationHelper.translate(currentSummaryForTranslation, new TranslationHelper.Callback() {
                        /** Affiche les deux resultats traduits. */
                        @Override public void onSuccess(String translatedSummary) {
                            if (isFinishing() || isDestroyed()) return;
                            completeTranslation(translatedText, translatedSummary);
                        }
                        /** Signale l'echec du resume traduit. */
                        @Override public void onFailure(Exception exception) {
                            if (isFinishing() || isDestroyed()) return;
                            setTranslationLoading(false);
                            ToastHelper.show(DocDetailActivity.this, getString(R.string.translation_failed));
                        }
                    });
                }
            }
            /** Signale l'echec de traduction du document. */
            @Override public void onFailure(Exception exception) {
                if (isFinishing() || isDestroyed()) return;
                setTranslationLoading(false);
                ToastHelper.show(DocDetailActivity.this, getString(R.string.translation_failed));
            }
        });
    }

    /** Met en page le texte et le resume traduits. */
    private void completeTranslation(String translatedText, String translatedSummary) {
        setTranslationLoading(false);
        String output = getString(R.string.translation_source_result, translatedText);
        if (!translatedSummary.isEmpty()) output += "\n\n"
                + getString(R.string.translation_summary_result, translatedSummary);
        translationResult.setText(output);
    }

    /** Partage le texte original via l'API Android. */
    private void shareText() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, maskSensitive(document.getTexte()));
        startActivity(Intent.createChooser(intent, getString(R.string.share)));
    }

    /** Exporte le texte dans un fichier prive de l'application. */
    private void exportText() {
        String base = document.getTitre().replaceAll("[^A-Za-z0-9._-]", "_");
        if (base.length() > 80) base = base.substring(0, 80);
        String fileName = "export_" + (base.isEmpty() ? "document" : base) + ".txt";
        try (FileOutputStream output = openFileOutput(fileName, MODE_PRIVATE)) {
            output.write(maskSensitive(document.getTexte()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            ToastHelper.show(this, getString(R.string.export_done, fileName));
        } catch (java.io.IOException exception) {
            ToastHelper.show(this, getString(R.string.export_failed));
        }
    }

    /** Genere le PDF hors du thread principal puis propose partage ou apercu. */
    private void exportPdf() {
        List<Categorie> categories = database.getCategories();
        setTranslationLoading(true);
        List<Page> pagesCopy = new ArrayList<>(pages);
        List<InfoExtraite> infoCopy = new ArrayList<>(extractedInfo);
        exportExecutor.execute(() -> {
            try {
                String category = getString(R.string.category_other);
                for (Categorie item : categories) {
                    if (item.getId() == document.getCategorieId()) {
                        category = item.getNom();
                        break;
                    }
                }
                File file = com.ayoubadoini.documind.util.PdfExporter.export(
                        getApplicationContext(), document, category, pagesCopy, infoCopy);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setTranslationLoading(false);
                    SuccessDialogHelper.show(this, getString(R.string.pdf_export_ready),
                            () -> showPdfActions(file));
                });
            } catch (IOException | RuntimeException exception) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setTranslationLoading(false);
                    ToastHelper.show(this, getString(R.string.export_failed));
                });
            }
        });
    }

    /** Propose l'envoi ou l'ouverture du PDF prive genere. */
    private void showPdfActions(File file) {
        String[] actions = {getString(R.string.share), getString(R.string.open_export)};
        new AlertDialog.Builder(this).setTitle(R.string.export_pdf).setItems(actions, (dialog, which) -> {
            if (which == 0) com.ayoubadoini.documind.util.FileShareHelper.share(
                    this, file, "application/pdf");
            else if (which == 1) com.ayoubadoini.documind.util.FileShareHelper.open(
                    this, file, "application/pdf");
        }).show();
    }

    /** Inverse le favori du document et actualise son bouton. */
    private void toggleFavorite() {
        document.setFavori(!document.isFavori());
        database.updateDocument(document);
        updateFavoriteLabel();
    }

    /** Affiche le libelle adapte a l'etat favori du document. */
    private void updateFavoriteLabel() {
        ((android.widget.Button) findViewById(R.id.favoriteButton)).setText(
                document.isFavori() ? R.string.favorite_remove : R.string.favorite);
    }

    /** Propose une categorie existante et sauvegarde la selection. */
    private void chooseCategory() {
        List<Categorie> categories = database.getCategories();
        String[] names = new String[categories.size()];
        for (int i = 0; i < categories.size(); i++) names[i] = categories.get(i).getNom();
        new AlertDialog.Builder(this).setTitle(R.string.select_category).setItems(names, (dialog, which) -> {
            document.setCategorieId(categories.get(which).getId());
            database.updateDocument(document);
        }).show();
    }

    /** Confirme la suppression du document, des pages privees et de ses donnees. */
    private void confirmDelete() {
        new AlertDialog.Builder(this).setTitle(R.string.delete)
                .setMessage(R.string.delete_document_confirm)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    for (Page page : pages) FileHelper.deletePrivateFile(this, page.getFichier());
                    database.deleteDocument(document.getId());
                    finish();
                }).show();
    }

    /** Affiche ou retire l'etat de chargement du traducteur. */
    private void setTranslationLoading(boolean loading) {
        translationProgress.setVisibility(loading ? android.view.View.VISIBLE : android.view.View.GONE);
        findViewById(R.id.translateDocumentButton).setEnabled(!loading);
    }

    /** Masque les numeros de carte avant affichage, traduction ou partage. */
    private String maskSensitive(String text) {
        return EntityHelper.maskPaymentCards(text, getString(R.string.masked_sensitive_value));
    }

    /** Conserve l'index de page affiche pendant une rotation. */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt("page_index", pageIndex);
        super.onSaveInstanceState(outState);
    }

    /** Ferme les ressources ML Kit et la base locale. */
    @Override
    protected void onDestroy() {
        if (entityHelper != null) entityHelper.close();
        if (languageHelper != null) languageHelper.close();
        if (translationHelper != null) translationHelper.close();
        if (database != null) database.close();
        exportExecutor.shutdown();
        super.onDestroy();
    }
}
