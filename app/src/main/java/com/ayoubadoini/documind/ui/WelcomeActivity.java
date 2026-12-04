package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.AuthManager;
import com.ayoubadoini.documind.util.PrefsManager;

public class WelcomeActivity extends BaseActivity {
    private PrefsManager prefs;
    private float x1;
    private int slideIndex;
    private String[] titles;
    private String[] bodies;
    private final int[] slideImages = {R.drawable.img_welcome_scan,
            R.drawable.img_welcome_translate, R.drawable.img_welcome_organize,
            R.drawable.img_welcome_summary};
    private final int[] slideDescriptions = {R.string.welcome_image_scan,
            R.string.welcome_image_translate, R.string.welcome_image_organize,
            R.string.welcome_image_summary};
    private TextView titleView;
    private TextView bodyView;
    private ImageView imageView;

    /** Applique la langue choisie avant de creer l'ecran d'accueil. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base,
                new PrefsManager(base).getLanguage()));
    }

    /** Configure le carrousel, la langue et le verrou PIN optionnel. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.Theme_DocuMind);
        super.onCreate(savedInstanceState);
        prefs = new PrefsManager(this);
        setContentView(R.layout.activity_welcome);
        titleView = findViewById(R.id.introTitle);
        bodyView = findViewById(R.id.introBody);
        imageView = findViewById(R.id.introImage);
        titles = getResources().getStringArray(R.array.intro_titles);
        bodies = getResources().getStringArray(R.array.intro_bodies);
        if (savedInstanceState != null) slideIndex = savedInstanceState.getInt("slide", 0);
        showSlide();
        View.OnTouchListener swipe = this::handleSwipe;
        findViewById(R.id.welcomeRoot).setOnTouchListener(swipe);
        titleView.setOnTouchListener(swipe);
        bodyView.setOnTouchListener(swipe);
        imageView.setOnTouchListener(swipe);
        findViewById(R.id.languageButton).setOnClickListener(view -> cycleLanguage());
        findViewById(R.id.getStartedButton).setOnClickListener(view -> requestAccess());
        updateLanguageButton();
    }

    /** Change la langue dans l'ordre anglais, francais, arabe. */
    private void cycleLanguage() {
        String current = prefs.getLanguage();
        String next = "en".equals(current) ? "fr" : ("fr".equals(current) ? "ar" : "en");
        prefs.setLanguage(next);
        com.ayoubadoini.documind.data.DocuMindDb database =
                new com.ayoubadoini.documind.data.DocuMindDb(this);
        database.relocalizeDefaultCategories(LocaleHelper.wrap(this, next)
                .getResources().getStringArray(R.array.default_categories));
        database.close();
        recreate();
    }

    /** Actualise le libelle localise du bouton de langue. */
    private void updateLanguageButton() {
        int label = "fr".equals(prefs.getLanguage()) ? R.string.language_french
                : ("ar".equals(prefs.getLanguage()) ? R.string.language_arabic : R.string.language_english);
        ((android.widget.Button) findViewById(R.id.languageButton)).setText(label);
    }

    /** Gere le balayage horizontal du carrousel avec une seule action tactile. */
    private boolean handleSwipe(View view, MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            x1 = event.getX();
            return true;
        } else if (event.getAction() == MotionEvent.ACTION_UP) {
            float x2 = event.getX();
            float threshold = 80f * getResources().getDisplayMetrics().density;
            if (x2 - x1 > threshold) slideIndex = Math.max(0, slideIndex - 1);
            else if (x1 - x2 > threshold) slideIndex = Math.min(titles.length - 1, slideIndex + 1);
            showSlide();
            return true;
        }
        return true;
    }

    /** Affiche la page courante du carrousel. */
    private void showSlide() {
        slideIndex = Math.max(0, Math.min(slideIndex, slideImages.length - 1));
        titleView.setText(titles[slideIndex]);
        bodyView.setText(bodies[slideIndex]);
        imageView.setImageResource(slideImages[slideIndex]);
        imageView.setContentDescription(getString(slideDescriptions[slideIndex]));
    }

    /** Demande le PIN avant d'ouvrir l'accueil lorsque le verrou est actif. */
    private void requestAccess() {
        openHome();
    }

    /** Ouvre l'activite principale et memorise la fin de l'introduction. */
    private void openHome() {
        prefs.setOnboardingSeen(true);
        if (AuthManager.getInstance().isSignedIn() || prefs.isLocalMode()) {
            startActivity(new android.content.Intent(this, HomeActivity.class));
        } else {
            startActivity(new android.content.Intent(this, LoginActivity.class));
        }
        finish();
    }

    /** Conserve la page du carrousel lors d'une recreation. */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt("slide", slideIndex);
        super.onSaveInstanceState(outState);
    }
}