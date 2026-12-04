package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.biometric.BiometricManager;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.data.BackupRepository;
import com.ayoubadoini.documind.data.BackupWorkScheduler;
import com.ayoubadoini.documind.data.DocuMindDb;
import com.ayoubadoini.documind.data.NetworkMonitor;
import com.ayoubadoini.documind.data.ReminderNotifications;
import com.ayoubadoini.documind.data.ReminderScheduler;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.model.Reminder;
import com.ayoubadoini.documind.util.AuthManager;
import com.ayoubadoini.documind.util.AppLockSession;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PinHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ThemeHelper;
import com.ayoubadoini.documind.util.ToastHelper;

import java.io.File;
import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import androidx.work.WorkInfo;

public class ParametresActivity extends BaseActivity {
    private PrefsManager prefs;
    private DocuMindDb database;
    private boolean initializingLanguage = true;
    private BackupRepository backupRepository;
    private com.google.android.material.materialswitch.MaterialSwitch backupSwitch;
    private View backupProgress;
    private boolean changingBackupSwitch;
    private boolean initializingTheme = true;
    private com.google.android.material.materialswitch.MaterialSwitch biometricSwitch;
    private com.google.android.material.materialswitch.MaterialSwitch secureScreenSwitch;
    private com.google.android.material.materialswitch.MaterialSwitch remindersSwitch;
    private ActivityResultLauncher<String> notificationPermissionLauncher;
    private final ExecutorService reminderExecutor = Executors.newSingleThreadExecutor();

    /** Applique la langue preferee a l'ecran de parametres. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base, new PrefsManager(base).getLanguage()));
    }

    /** Charge les preferences et connecte les actions de securite locale. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted) enableReminders();
                    else {
                        prefs.setRemindersEnabled(false);
                        remindersSwitch.setChecked(false);
                        ToastHelper.show(this, getString(R.string.notification_permission_denied));
                    }
                });
        prefs = new PrefsManager(this);
        database = new DocuMindDb(this);
        backupRepository = new BackupRepository();
        setupLanguagePreference();
        setupTargetAndSort();
        setupBackupControls();
        setupSecurityControls();
        setupAppearance();
        setupReminderControls();
        findViewById(R.id.pinButton).setOnClickListener(view -> managePin());
        findViewById(R.id.settingsCodeButton).setOnClickListener(view ->
                startActivity(new Intent(this, CodeScanActivity.class)));
        findViewById(R.id.deleteAllButton).setOnClickListener(view -> confirmDeleteAll());
    }

    /** Initialise le choix clair, sombre ou systeme de l'application. */
    private void setupAppearance() {
        Spinner themeSpinner = findViewById(R.id.themeModeSpinner);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.theme_mode_names, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        themeSpinner.setAdapter(adapter);
        String[] modes = getResources().getStringArray(R.array.theme_mode_codes);
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(prefs.getThemeMode())) themeSpinner.setSelection(i);
        }
        themeSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            /** Enregistre et applique la preference d'apparence. */
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                       int position, long id) {
                if (initializingTheme) return;
                String mode = modes[position];
                if (!mode.equals(prefs.getThemeMode())) {
                    prefs.setThemeMode(mode);
                    ThemeHelper.apply(ParametresActivity.this, mode);
                }
            }

            /** Conserve le mode courant sans selection. */
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        themeSpinner.post(() -> initializingTheme = false);
    }

    /** Configure les options de biometrie disponible et de capture securisee. */
    private void setupSecurityControls() {
        biometricSwitch = findViewById(R.id.biometricSwitch);
        secureScreenSwitch = findViewById(R.id.secureScreenSwitch);
        boolean biometricAvailable = BiometricManager.from(this).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG)
                == BiometricManager.BIOMETRIC_SUCCESS;
        biometricSwitch.setVisibility(biometricAvailable && !prefs.getPinHash().isEmpty()
                ? View.VISIBLE : View.GONE);
        biometricSwitch.setChecked(prefs.isBiometricUnlockEnabled());
        biometricSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (checked && (!biometricAvailable || prefs.getPinHash().isEmpty())) {
                biometricSwitch.setChecked(false);
                return;
            }
            prefs.setBiometricUnlockEnabled(checked);
        });
        secureScreenSwitch.setChecked(prefs.isSecureScreenEnabled());
        secureScreenSwitch.setOnCheckedChangeListener((button, checked) -> {
            prefs.setSecureScreenEnabled(checked);
            if (checked) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        });
    }

    /** Demande le consentement avant d'activer les notifications systeme. */
    private void setupReminderControls() {
        remindersSwitch = findViewById(R.id.remindersSwitch);
        remindersSwitch.setChecked(prefs.isRemindersEnabled());
        remindersSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) {
                prefs.setRemindersEnabled(false);
                return;
            }
            new AlertDialog.Builder(this).setTitle(R.string.reminders_permission_title)
                    .setMessage(R.string.reminders_permission_message)
                    .setNegativeButton(R.string.cancel, (dialog, which) ->
                            remindersSwitch.setChecked(false))
                    .setPositiveButton(R.string.yes, (dialog, which) -> requestNotificationPermission())
                    .show();
        });
        findViewById(R.id.manageRemindersButton).setOnClickListener(view -> loadReminders());
    }

    /** Demande la permission Android 13 uniquement apres validation de l'explication. */
    private void requestNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
        } else enableReminders();
    }

    /** Cree le canal local apres acceptation de la permission. */
    private void enableReminders() {
        prefs.setRemindersEnabled(true);
        ReminderNotifications.createChannel(this);
    }

    /** Charge les rappels persistants puis propose leur annulation. */
    private void loadReminders() {
        reminderExecutor.execute(() -> {
            DocuMindDb reminderDatabase = new DocuMindDb(getApplicationContext());
            List<Reminder> reminders;
            try {
                reminders = reminderDatabase.getReminders();
            } catch (RuntimeException exception) {
                runOnUiThread(() -> ToastHelper.show(this,
                        getString(R.string.reminder_cancel_failed)));
                return;
            } finally {
                reminderDatabase.close();
            }
            runOnUiThread(() -> showReminderList(reminders));
        });
    }

    /** Affiche les rappels locaux et ouvre une confirmation d'annulation. */
    private void showReminderList(List<Reminder> reminders) {
        if (isFinishing() || isDestroyed()) return;
        if (reminders.isEmpty()) {
            new AlertDialog.Builder(this).setTitle(R.string.manage_reminders)
                    .setMessage(R.string.no_reminders)
                    .setPositiveButton(R.string.yes, (dialog, which) -> dialog.dismiss()).show();
            return;
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
        String[] items = new String[reminders.size()];
        for (int i = 0; i < reminders.size(); i++) {
            Reminder reminder = reminders.get(i);
            items[i] = getString(R.string.reminder_list_item, reminder.getTitle(),
                    format.format(new Date(reminder.getTriggerAt())));
        }
        new AlertDialog.Builder(this).setTitle(R.string.manage_reminders).setItems(items,
                (dialog, which) -> confirmCancelReminder(reminders.get(which))).show();
    }

    /** Confirme et annule une tache WorkManager ainsi que sa ligne SQLite. */
    private void confirmCancelReminder(Reminder reminder) {
        new AlertDialog.Builder(this).setTitle(R.string.cancel_reminder_title)
                .setMessage(R.string.cancel_reminder_message)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.yes, (dialog, which) -> reminderExecutor.execute(() -> {
                    try {
                        ReminderScheduler.cancel(getApplicationContext(), reminder);
                        runOnUiThread(() -> ToastHelper.show(this,
                                getString(R.string.reminder_cancelled)));
                    } catch (RuntimeException exception) {
                        runOnUiThread(() -> ToastHelper.show(this,
                                getString(R.string.reminder_cancel_failed)));
                    }
                })).show();
    }

    /** Affiche l'etat du compte et reserve le backup aux comptes authentifies. */
    private void setupBackupControls() {
        backupSwitch = findViewById(R.id.backupSwitch);
        backupProgress = findViewById(R.id.loadingOverlay);
        backupSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (changingBackupSwitch) return;
            if (!AuthManager.getInstance().isSignedIn() || prefs.isLocalMode()) {
                changingBackupSwitch = true;
                backupSwitch.setChecked(false);
                changingBackupSwitch = false;
                ToastHelper.show(this, getString(R.string.backup_switch_requires_account));
                return;
            }
            prefs.setBackupEnabled(checked);
            BackupWorkScheduler.setPeriodicEnabled(this,
                    checked && prefs.hasAcceptedBackupWarning());
            updateBackupControls();
        });
        findViewById(R.id.backupNowButton).setOnClickListener(view -> requestBackup());
        findViewById(R.id.restoreBackupButton).setOnClickListener(view -> restoreBackup());
        findViewById(R.id.settingsSignInButton).setOnClickListener(view ->
                startActivity(new Intent(this, LoginActivity.class)));
        updateBackupControls();
    }

    /** Actualise le statut de compte et les commandes de sauvegarde. */
    private void updateBackupControls() {
        boolean signedIn = AuthManager.getInstance().isSignedIn() && !prefs.isLocalMode();
        android.widget.TextView status = findViewById(R.id.settingsAccountStatus);
        View signIn = findViewById(R.id.settingsSignInButton);
        signIn.setVisibility(signedIn ? View.GONE : View.VISIBLE);
        if (signedIn) {
            String name = AuthManager.getInstance().getDisplayName();
            if (name.isEmpty()) name = getString(R.string.account_name_fallback);
            status.setText(getString(R.string.account_signed_in, name, AuthManager.getInstance().getEmail()));
        } else {
            status.setText(prefs.isLocalMode()
                    ? getString(R.string.account_local_detail)
                    : getString(R.string.backup_requires_account));
        }
        changingBackupSwitch = true;
        backupSwitch.setChecked(signedIn && prefs.isBackupEnabled());
        changingBackupSwitch = false;
        backupSwitch.setEnabled(signedIn && !isBackupRunning());
        findViewById(R.id.backupNowButton).setEnabled(signedIn && prefs.isBackupEnabled()
                && !isBackupRunning() && NetworkMonitor.isConnected());
        findViewById(R.id.restoreBackupButton).setEnabled(
                signedIn && !isBackupRunning() && NetworkMonitor.isConnected());
        findViewById(R.id.offlineBanner).setVisibility(NetworkMonitor.isConnected()
                ? View.GONE : View.VISIBLE);
    }

    /** Indique si une operation distante est en cours. */
    private boolean isBackupRunning() {
        return backupProgress != null && backupProgress.getVisibility() == View.VISIBLE;
    }

    /** Demande confirmation de confidentialite avant le premier envoi de texte. */
    private void requestBackup() {
        if (!AuthManager.getInstance().isSignedIn() || prefs.isLocalMode()) {
            ToastHelper.show(this, getString(R.string.backup_requires_account));
            return;
        }
        if (!prefs.isBackupEnabled()) return;
        if (prefs.hasAcceptedBackupWarning()) {
            uploadBackup();
            return;
        }
        new AlertDialog.Builder(this).setTitle(R.string.backup_privacy_title)
                .setMessage(R.string.backup_privacy_message)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    prefs.setBackupWarningAccepted(true);
                    BackupWorkScheduler.setPeriodicEnabled(this, prefs.isBackupEnabled());
                    uploadBackup();
                }).show();
    }

    /** Envoie le texte et les metadonnees sans joindre de page image. */
    private void uploadBackup() {
        setBackupLoading(true);
        java.util.UUID requestId = BackupWorkScheduler.enqueueNow(this);
        androidx.lifecycle.Observer<WorkInfo> observer = new androidx.lifecycle.Observer<WorkInfo>() {
            /** Ferme le chargement et presente le resultat du transfert differre. */
            @Override
            public void onChanged(WorkInfo info) {
                if (info == null) return;
                if (info.getState() == WorkInfo.State.SUCCEEDED) {
                    setBackupLoading(false);
                    BackupWorkScheduler.setPeriodicEnabled(ParametresActivity.this,
                            prefs.isBackupEnabled() && prefs.hasAcceptedBackupWarning());
                    SuccessDialogHelper.show(ParametresActivity.this,
                            getString(R.string.backup_success), null);
                } else if (info.getState() == WorkInfo.State.FAILED
                        || info.getState() == WorkInfo.State.CANCELLED) {
                    setBackupLoading(false);
                    ToastHelper.show(ParametresActivity.this, getString(R.string.backup_failed));
                }
            }
        };
        androidx.work.WorkManager.getInstance(this).getWorkInfoByIdLiveData(requestId)
                .observe(this, observer);
    }

    /** Lit la sauvegarde et remplace les documents locaux sans doublons. */
    private void restoreBackup() {
        String uid = AuthManager.getInstance().getUid();
        if (uid.isEmpty() || prefs.isLocalMode()) {
            ToastHelper.show(this, getString(R.string.backup_requires_account));
            return;
        }
        setBackupLoading(true);
        backupRepository.restore(uid, new BackupRepository.RestoreCallback() {
            /** Remplace les lignes locales seulement lorsqu'une sauvegarde existe. */
            @Override public void onSuccess(List<Document> documents) {
                setBackupLoading(false);
                if (documents.isEmpty()) {
                    ToastHelper.show(ParametresActivity.this, getString(R.string.restore_empty));
                    return;
                }
                for (String fileName : database.getAllPageFiles()) {
                    new File(getFilesDir(), fileName).delete();
                }
                database.replaceDocumentsFromBackup(documents);
                SuccessDialogHelper.show(ParametresActivity.this,
                        getString(R.string.restore_success), null);
            }
            /** Signale les erreurs de lecture ou de format Firestore. */
            @Override public void onFailure(Exception exception) {
                setBackupLoading(false);
                ToastHelper.show(ParametresActivity.this, getString(R.string.restore_failed));
            }
        });
    }

    /** Affiche le ProgressBar et bloque les actions concurrentes. */
    private void setBackupLoading(boolean loading) {
        backupProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        updateBackupControls();
    }

    /** Initialise la langue et relaie les changements aux categories SQLite. */
    private void setupLanguagePreference() {
        Spinner languageSpinner = findViewById(R.id.appLanguageSpinner);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.language_names, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        languageSpinner.setAdapter(adapter);
        String[] codes = getResources().getStringArray(R.array.language_codes);
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(prefs.getLanguage())) languageSpinner.setSelection(i);
        }
        languageSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            /** Change la langue de l'application apres un choix utilisateur. */
            @Override public void onItemSelected(android.widget.AdapterView<?> parent,
                                                 View view, int position, long id) {
                if (initializingLanguage) return;
                String next = codes[position];
                if (!next.equals(prefs.getLanguage())) {
                    prefs.setLanguage(next);
                    database.relocalizeDefaultCategories(LocaleHelper.wrap(
                            ParametresActivity.this, next).getResources()
                            .getStringArray(R.array.default_categories));
                    recreate();
                }
            }
            /** Aucun changement n'est applique sans selection. */
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        languageSpinner.post(() -> initializingLanguage = false);
    }

    /** Restaure les valeurs de langue cible et tri par defaut. */
    private void setupTargetAndSort() {
        Spinner targetSpinner = findViewById(R.id.defaultTargetSpinner);
        ArrayAdapter<CharSequence> target = ArrayAdapter.createFromResource(this,
                R.array.language_names, android.R.layout.simple_spinner_item);
        target.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        targetSpinner.setAdapter(target);
        String[] codes = getResources().getStringArray(R.array.language_codes);
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(prefs.getTargetLanguage())) targetSpinner.setSelection(i);
        }
        targetSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            /** Enregistre la langue cible apres interaction. */
            @Override public void onItemSelected(android.widget.AdapterView<?> parent,
                                                 View view, int position, long id) {
                prefs.setTargetLanguage(codes[position]);
            }
            /** Aucun traitement sans selection. */
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        RadioGroup sort = findViewById(R.id.defaultSortGroup);
        sort.check("title".equals(prefs.getSortOrder()) ? R.id.defaultSortTitle : R.id.defaultSortDate);
        sort.setOnCheckedChangeListener((group, checkedId) ->
                prefs.setSortOrder(checkedId == R.id.defaultSortTitle ? "title" : "date"));
    }

    /** Propose l'activation, le changement ou la desactivation du PIN. */
    private void managePin() {
        if (prefs.getPinHash().isEmpty()) {
            showPinEditor(false);
            return;
        }
        String[] actions = {getString(R.string.pin_change), getString(R.string.pin_disable)};
        new AlertDialog.Builder(this).setItems(actions, (dialog, which) -> {
            if (which == 0) showPinEditor(true);
            else showPinDisable();
        }).show();
    }

    /** Verifie le PIN actuel puis enregistre un nouveau hash PBKDF2 sale. */
    private void showPinEditor(boolean changing) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        form.setPadding(padding, padding, padding, 0);
        EditText currentPin = null;
        if (changing) {
            currentPin = new EditText(this);
            currentPin.setHint(R.string.pin_current);
            currentPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            form.addView(currentPin);
        }
        EditText newPin = new EditText(this);
        newPin.setHint(R.string.pin_new_hint);
        newPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        form.addView(newPin);
        EditText currentField = currentPin;
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(
                        changing ? R.string.pin_change : R.string.pin_new)
                .setView(form).setNegativeButton(R.string.cancel, (d, which) -> d.dismiss())
                .setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (changing && !PinHelper.verify(prefs, currentField.getText().toString())) {
                currentField.setError(PinHelper.getRemainingLockoutMillis(prefs) > 0
                        ? getString(R.string.pin_locked_out_short) : getString(R.string.pin_wrong));
                return;
            }
            String value = newPin.getText().toString();
            if (!value.matches("\\d{4,12}")) {
                newPin.setError(getString(R.string.pin_invalid));
                return;
            }
            prefs.setPinHash(PinHelper.createHash(value));
            prefs.setPinFailedAttempts(0);
            prefs.setPinLockoutUntil(0L);
            ToastHelper.show(this, getString(R.string.pin_saved));
            dialog.dismiss();
        }));
        dialog.show();
    }

    /** Verifie le code courant avant de retirer le verrou PIN. */
    private void showPinDisable() {
        EditText input = new EditText(this);
        input.setHint(R.string.pin_current);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.pin_disable)
                .setView(input).setNegativeButton(R.string.cancel, (d, which) -> d.dismiss())
                .setPositiveButton(R.string.yes, null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (!PinHelper.verify(prefs, input.getText().toString())) {
                input.setError(PinHelper.getRemainingLockoutMillis(prefs) > 0
                        ? getString(R.string.pin_locked_out_short) : getString(R.string.pin_wrong));
            } else {
                prefs.setPinHash("");
                prefs.setPinFailedAttempts(0);
                prefs.setPinLockoutUntil(0L);
                prefs.setBiometricUnlockEnabled(false);
                AppLockSession.clear();
                ToastHelper.show(this, getString(R.string.pin_disabled));
                dialog.dismiss();
            }
        }));
        dialog.show();
    }

    /** Demande deux confirmations distinctes avant de supprimer toutes les donnees. */
    private void confirmDeleteAll() {
        new AlertDialog.Builder(this).setTitle(R.string.delete_all)
                .setMessage(R.string.delete_all_first)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.yes, (dialog, which) -> confirmDeleteAllAgain()).show();
    }

    /** Confirme une seconde fois puis supprime les lignes et fichiers locaux. */
    private void confirmDeleteAllAgain() {
        new AlertDialog.Builder(this).setTitle(R.string.delete_all)
                .setMessage(R.string.delete_all_second)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    File[] files = getFilesDir().listFiles();
                    if (files != null) {
                        for (File file : files) {
                            if (file.getName().startsWith("page_")
                                    || file.getName().startsWith("export_")) file.delete();
                        }
                    }
                    database.deleteAllData();
                    ToastHelper.show(this, getString(R.string.data_deleted));
                    if (AuthManager.getInstance().isSignedIn() && !prefs.isLocalMode()) {
                        confirmDeleteCloudBackup();
                    }
                }).show();
    }

    /** Demande une confirmation distincte avant d'effacer la sauvegarde Firestore. */
    private void confirmDeleteCloudBackup() {
        new AlertDialog.Builder(this).setTitle(R.string.delete_cloud_title)
                .setMessage(R.string.delete_cloud_message)
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    setBackupLoading(true);
                    backupRepository.deleteAll(AuthManager.getInstance().getUid(),
                            new BackupRepository.OperationCallback() {
                                /** Confirme la suppression cloud de tous les documents utilisateur. */
                                @Override public void onSuccess() {
                                    setBackupLoading(false);
                                    ToastHelper.show(ParametresActivity.this,
                                            getString(R.string.delete_cloud_success));
                                }
                                /** Signale l'echec de suppression distante. */
                                @Override public void onFailure(Exception exception) {
                                    setBackupLoading(false);
                                    ToastHelper.show(ParametresActivity.this,
                                            getString(R.string.delete_cloud_failed));
                                }
                            });
                }).show();
    }

    /** Actualise l'etat du compte apres retour de l'ecran de connexion. */
    @Override
    protected void onResume() {
        super.onResume();
        if (backupSwitch != null) updateBackupControls();
        if (biometricSwitch != null) {
            boolean available = BiometricManager.from(this).canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    == BiometricManager.BIOMETRIC_SUCCESS;
            biometricSwitch.setVisibility(available && !prefs.getPinHash().isEmpty()
                    ? View.VISIBLE : View.GONE);
            if (prefs.getPinHash().isEmpty()) {
                biometricSwitch.setChecked(false);
                prefs.setBiometricUnlockEnabled(false);
            }
        }
    }

    /** Ferme la base SQLite utilisee dans les parametres. */
    @Override
    protected void onDestroy() {
        reminderExecutor.shutdown();
        if (database != null) database.close();
        super.onDestroy();
    }
}
