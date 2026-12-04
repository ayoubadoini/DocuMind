package com.ayoubadoini.documind.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import androidx.lifecycle.ViewModelProvider;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.data.StatsRepository;
import com.ayoubadoini.documind.data.StatsAggregator;
import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ToastHelper;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StatsActivity extends BaseActivity {
    private StatsViewModel viewModel;
    private StatsRepository.Snapshot snapshot;
    private long customStart;
    private long customEnd = Long.MAX_VALUE;
    private int periodIndex;

    /** Applique la langue de l'application avant l'affichage des statistiques. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Connecte les filtres et observe les statistiques de SQLite. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stats);
        viewModel = new ViewModelProvider(this).get(StatsViewModel.class);
        setupPeriodFilter();
        viewModel.snapshot.observe(this, this::renderSnapshot);
        viewModel.error.observe(this, exception -> {
            if (exception != null) {
                findViewById(R.id.statsShimmer).setVisibility(View.GONE);
                ToastHelper.show(this, getString(R.string.statistics_load_failed));
            }
        });
        findViewById(R.id.statsScanButton).setOnClickListener(view ->
                startActivity(new android.content.Intent(this, ScanActivity.class)));
        viewModel.load();
    }

    /** Configure les periodes et ouvre les selecteurs de plage personnalisee. */
    private void setupPeriodFilter() {
        Spinner period = findViewById(R.id.statsPeriod);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.stats_periods, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        period.setAdapter(adapter);
        period.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            /** Actualise les graphiques apres le choix d'une periode. */
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                       int position, long id) {
                periodIndex = position;
                if (position == 3) chooseCustomStart();
                else renderSnapshot(snapshot);
            }

            /** Ne modifie pas le filtre en l'absence de choix. */
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
    }

    /** Demande la date initiale de la plage personnalisee. */
    private void chooseCustomStart() {
        Calendar today = Calendar.getInstance();
        new DatePickerDialog(this, (picker, year, month, day) -> {
            Calendar start = Calendar.getInstance();
            start.set(year, month, day, 0, 0, 0);
            start.set(Calendar.MILLISECOND, 0);
            customStart = start.getTimeInMillis();
            chooseCustomEnd();
        }, today.get(Calendar.YEAR), today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)).show();
    }

    /** Demande la date finale et valide l'ordre de la plage. */
    private void chooseCustomEnd() {
        Calendar today = Calendar.getInstance();
        new DatePickerDialog(this, (picker, year, month, day) -> {
            Calendar end = Calendar.getInstance();
            end.set(year, month, day, 23, 59, 59);
            end.set(Calendar.MILLISECOND, 999);
            if (end.getTimeInMillis() < customStart) {
                ToastHelper.show(this, getString(R.string.stats_invalid_range));
                return;
            }
            customEnd = end.getTimeInMillis();
            renderSnapshot(snapshot);
        }, today.get(Calendar.YEAR), today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)).show();
    }

    /** Affiche les cartes et graphiques construits depuis les documents filtres. */
    private void renderSnapshot(StatsRepository.Snapshot data) {
        if (data == null) return;
        snapshot = data;
        List<Document> filtered = filterDocuments(data.documents);
        boolean empty = filtered.isEmpty();
        findViewById(R.id.statsShimmer).setVisibility(View.GONE);
        findViewById(R.id.statsCharts).setVisibility(empty ? View.GONE : View.VISIBLE);
        findViewById(R.id.statsEmptyState).setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) return;
        int pages = 0;
        int favorites = 0;
        int thisMonth = StatsAggregator.countCurrentMonth(filtered, System.currentTimeMillis());
        for (Document document : filtered) {
            pages += document.getNbPages();
            if (document.isFavori()) favorites++;
        }
        setCount(R.id.statsTotal, filtered.size());
        setCount(R.id.statsPages, pages);
        setCount(R.id.statsFavorites, favorites);
        setCount(R.id.statsThisMonth, thisMonth);
        renderCategoryChart((PieChart) findViewById(R.id.categoryChart), filtered, data.categories);
        renderMonthChart((BarChart) findViewById(R.id.monthChart), filtered);
        renderLanguageChart((PieChart) findViewById(R.id.languageChart), filtered);
    }

    /** Filtre les documents selon la periode relative ou personnalisee. */
    private List<Document> filterDocuments(List<Document> documents) {
        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        if (periodIndex == 0) start.add(Calendar.DAY_OF_YEAR, -6);
        else if (periodIndex == 1) start.add(Calendar.DAY_OF_YEAR, -29);
        else if (periodIndex == 2) {
            start.set(Calendar.DAY_OF_MONTH, 1);
            start.add(Calendar.MONTH, -11);
        } else if (periodIndex == 3) {
            start.setTimeInMillis(customStart);
        } else {
            start.setTimeInMillis(0L);
        }
        long startMillis = start.getTimeInMillis();
        long endMillis = periodIndex == 3 ? customEnd : System.currentTimeMillis();
        return StatsAggregator.filter(documents, startMillis, endMillis);
    }

    /** Calcule les totaux de documents pour chaque categorie persistante. */
    private void renderCategoryChart(PieChart chart, List<Document> documents,
                                     List<Categorie> categories) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (Document document : documents) {
            counts.put(document.getCategorieId(),
                    counts.getOrDefault(document.getCategorieId(), 0) + 1);
        }
        List<PieEntry<Object>> entries = new ArrayList<>();
        for (Categorie category : categories) {
            int count = counts.getOrDefault(category.getId(), 0);
            if (count > 0) entries.add(new PieEntry<>(count, category.getNom(), null, null));
        }
        showPie(chart, entries);
    }

    /** Regroupe les documents sur les douze mois affiches. */
    private void renderMonthChart(BarChart chart, List<Document> documents) {
        Calendar month = Calendar.getInstance();
        month.set(Calendar.DAY_OF_MONTH, 1);
        month.set(Calendar.HOUR_OF_DAY, 0);
        month.set(Calendar.MINUTE, 0);
        month.set(Calendar.SECOND, 0);
        month.set(Calendar.MILLISECOND, 0);
        month.add(Calendar.MONTH, -11);
        List<String> labels = new ArrayList<>();
        List<BarEntry<Object>> entries = new ArrayList<>();
        SimpleDateFormat keyFormat = new SimpleDateFormat("yyyy-MM", Locale.ROOT);
        SimpleDateFormat labelFormat = new SimpleDateFormat("MMM", Locale.getDefault());
        for (int i = 0; i < 12; i++) {
            String key = keyFormat.format(month.getTime());
            labels.add(labelFormat.format(month.getTime()));
            float count = 0f;
            for (Document document : documents) {
                if (document.getDateCreation() != null
                        && document.getDateCreation().startsWith(key)) count++;
            }
            entries.add(new BarEntry<>(i, count, null, null));
            month.add(Calendar.MONTH, 1);
        }
        BarDataSet<Object> set = new BarDataSet<>(entries, getString(R.string.stats_documents));
        set.setColor(getColor(R.color.burgundy));
        set.setValueTextColor(getColor(R.color.ink));
        chart.setData(new BarData(set));
        chart.getDescription().setEnabled(false);
        chart.setFitBarsEnabled(true);
        chart.getLegend().setTextColor(getColor(R.color.ink));
        XAxis xAxis = chart.getXAxis();
        xAxis.setValueFormatter(new IndexAxisValueFormatter(labels));
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f);
        xAxis.setTextColor(getColor(R.color.ink));
        xAxis.setLabelRotationAngle(-30f);
        chart.getAxisLeft().setTextColor(getColor(R.color.ink));
        chart.getAxisRight().setEnabled(false);
        chart.invalidate();
    }

    /** Repartit les langues detectees dans un graphique circulaire. */
    private void renderLanguageChart(PieChart chart, List<Document> documents) {
        Map<String, Integer> counts = new HashMap<>();
        for (Document document : documents) {
            String language = document.getLangue() == null ? "und" : document.getLangue();
            counts.put(language, counts.getOrDefault(language, 0) + 1);
        }
        List<PieEntry<Object>> entries = new ArrayList<>();
        for (String code : new String[]{"en", "fr", "ar", "und"}) {
            int count = counts.getOrDefault(code, 0);
            if (count > 0) entries.add(new PieEntry<>(count, languageName(code), null, null));
        }
        showPie(chart, entries);
    }

    /** Configure un graphique circulaire avec les couleurs de la marque. */
    private void showPie(PieChart chart, List<PieEntry<Object>> entries) {
        PieDataSet<Object> set = new PieDataSet<>(entries, "");
        set.setColors(getColor(R.color.burgundy), getColor(R.color.sage),
                getColor(R.color.sage_light), getColor(R.color.cream_light));
        set.setValueTextColor(getColor(R.color.ink));
        set.setValueTextSize(12f);
        chart.setData(new PieData(set));
        chart.setUsePercentValuesEnabled(true);
        chart.setHoleRadius(42f);
        chart.getDescription().setEnabled(false);
        chart.setEntryLabelColor(getColor(R.color.ink));
        chart.getLegend().setTextColor(getColor(R.color.ink));
        chart.invalidate();
    }

    /** Retourne le libelle de langue localise pour une tranche. */
    private String languageName(String code) {
        if ("en".equals(code)) return getString(R.string.language_english);
        if ("fr".equals(code)) return getString(R.string.language_french);
        if ("ar".equals(code)) return getString(R.string.language_arabic);
        return getString(R.string.unknown_language);
    }

    /** Affiche un nombre reelle dans une carte de resume. */
    private void setCount(int viewId, int count) {
        ((android.widget.TextView) findViewById(viewId)).setText(String.valueOf(count));
    }
}
