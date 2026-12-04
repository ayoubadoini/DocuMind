package com.ayoubadoini.documind.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.model.InfoExtraite;
import com.ayoubadoini.documind.model.Page;
import com.ayoubadoini.documind.model.Reminder;
import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.util.LocaleHelper;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.FileHelper;
import com.ayoubadoini.documind.util.AuthManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

public class DocuMindDb extends SQLiteOpenHelper {
    private static final int VERSION = 2;
    private final Context context;
    private final String profileId;

    public DocuMindDb(Context context) {
        this(context, currentProfileId(context));
    }

    /** Ouvre la base durable du profil local ou du compte demande. */
    public DocuMindDb(Context context, String profileId) {
        super(context, databaseName(profileId), null, VERSION);
        this.context = context.getApplicationContext();
        this.profileId = normalizeProfileId(profileId);
    }

    /** Retourne le profil actif sans melanger mode local et session Google persistante. */
    public static String currentProfileId(Context context) {
        if (new PrefsManager(context).isLocalMode()) return "local";
        String uid = AuthManager.getInstance().getUid();
        return uid.isEmpty() ? "local" : uid;
    }

    /** Retourne l'identifiant du profil auquel cette connexion SQLite est liee. */
    public String getProfileId() {
        return profileId;
    }

    /** Garde la base locale historique et isole les bases de comptes par empreinte UID. */
    private static String databaseName(String profileId) {
        String normalized = normalizeProfileId(profileId);
        if ("local".equals(normalized)) return "documind.db";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(normalized.getBytes(StandardCharsets.UTF_8));
            StringBuilder name = new StringBuilder("documind_");
            for (byte value : digest) name.append(String.format(java.util.Locale.ROOT,
                    "%02x", value & 0xff));
            return name.append(".db").toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    /** Remplace un identifiant de profil absent par le profil local. */
    private static String normalizeProfileId(String profileId) {
        return profileId == null || profileId.trim().isEmpty() ? "local" : profileId;
    }

    /** Cree les tables et les categories de depart. */
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE categorie (id INTEGER PRIMARY KEY AUTOINCREMENT, nom TEXT NOT NULL COLLATE NOCASE UNIQUE, couleurIndex INTEGER NOT NULL, parDefaut INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE document (id INTEGER PRIMARY KEY AUTOINCREMENT, titre TEXT NOT NULL, categorieId INTEGER NOT NULL, langue TEXT NOT NULL, texte TEXT NOT NULL, resume TEXT, nbPages INTEGER NOT NULL, dateCreation TEXT NOT NULL, favori INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(categorieId) REFERENCES categorie(id))");
        db.execSQL("CREATE TABLE page (id INTEGER PRIMARY KEY AUTOINCREMENT, docId INTEGER NOT NULL, fichier TEXT NOT NULL, ordre INTEGER NOT NULL, FOREIGN KEY(docId) REFERENCES document(id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE info (id INTEGER PRIMARY KEY AUTOINCREMENT, docId INTEGER NOT NULL, type TEXT NOT NULL, valeur TEXT NOT NULL, FOREIGN KEY(docId) REFERENCES document(id) ON DELETE CASCADE)");
        createReminderTable(db);
        db.execSQL("CREATE INDEX idx_document_category ON document(categorieId)");
        db.execSQL("CREATE INDEX idx_page_document ON page(docId)");
        db.execSQL("CREATE INDEX idx_info_document ON info(docId)");
        seedCategories(db);
    }

    /** Met a jour le schema de facon explicite. */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 1) {
            onCreate(db);
        }
        if (oldVersion < 2) createReminderTable(db);
    }

    /** Cree la table des rappels sans modifier les donnees deja presentes. */
    private void createReminderTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS reminder (id INTEGER PRIMARY KEY AUTOINCREMENT, docId INTEGER NOT NULL, titre TEXT NOT NULL, triggerAt INTEGER NOT NULL, workId TEXT NOT NULL UNIQUE)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_reminder_document ON reminder(docId)");
    }

    /** Active les contraintes entre documents, pages, categories et informations. */
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    /** Insere les categories initiales dans la langue preferee. */
    private void seedCategories(SQLiteDatabase db) {
        String language = new PrefsManager(context).getLanguage();
        String[] names = LocaleHelper.wrap(context, language)
                .getResources().getStringArray(R.array.default_categories);
        for (int i = 0; i < names.length; i++) {
            ContentValues values = new ContentValues();
            values.put("nom", names[i]);
            values.put("couleurIndex", i % 2);
            values.put("parDefaut", 1);
            db.insertWithOnConflict("categorie", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    /** Enregistre un document et ses pages en une transaction. */
    public long insertDocument(Document document, List<String> pageFiles) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = documentValues(document);
            long id = db.insertOrThrow("document", null, values);
            for (int i = 0; i < pageFiles.size(); i++) {
                ContentValues page = new ContentValues();
                page.put("docId", id);
                page.put("fichier", pageFiles.get(i));
                page.put("ordre", i);
                db.insertOrThrow("page", null, page);
            }
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    /** Restaure un document texte avec son identifiant distant sans creer de pages. */
    public long insertRestoredDocument(Document document) {
        ContentValues values = documentValues(document);
        values.put("id", document.getId());
        return getWritableDatabase().insertOrThrow("document", null, values);
    }

    /** Retourne les noms des images locales rattachees aux pages. */
    public List<String> getAllPageFiles() {
        List<String> files = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query("page", new String[]{"fichier"},
                null, null, null, null, null);
        try {
            while (cursor.moveToNext()) {
                String fileName = cursor.getString(0);
                files.add(fileName);
                files.add(FileHelper.thumbnailFileName(fileName));
            }
        } finally {
            cursor.close();
        }
        return files;
    }

    /** Supprime les documents, pages et informations sans toucher aux categories. */
    public void clearDocumentsForRestore() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("info", null, null);
            db.delete("page", null, null);
            db.delete("reminder", null, null);
            db.delete("document", null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Remplace la liste locale par des documents texte en une transaction SQLite. */
    public void replaceDocumentsFromBackup(List<Document> documents) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("info", null, null);
            db.delete("page", null, null);
            db.delete("reminder", null, null);
            db.delete("document", null, null);
            for (Document document : documents) {
                if (!categoryExists(document.getCategorieId())) document.setCategorieId(6);
                ContentValues values = documentValues(document);
                values.put("id", document.getId());
                db.insertOrThrow("document", null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Verifie qu'un identifiant de categorie existe avant une restauration. */
    public boolean categoryExists(int categoryId) {
        Cursor cursor = getReadableDatabase().query("categorie", new String[]{"id"},
                "id=?", new String[]{String.valueOf(categoryId)}, null, null, null);
        try {
            return cursor.moveToFirst();
        } finally {
            cursor.close();
        }
    }

    /** Modifie les champs persistants du document. */
    public int updateDocument(Document document) {
        return getWritableDatabase().update("document", documentValues(document), "id=?",
                new String[]{String.valueOf(document.getId())});
    }

    /** Supprime un document et ses donnees associees. */
    public int deleteDocument(int id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("page", "docId=?", new String[]{String.valueOf(id)});
        db.delete("info", "docId=?", new String[]{String.valueOf(id)});
        db.delete("reminder", "docId=?", new String[]{String.valueOf(id)});
        return db.delete("document", "id=?", new String[]{String.valueOf(id)});
    }

    /** Enregistre un rappel dans SQLite avec l'identifiant WorkManager associe. */
    public long addReminder(int documentId, String title, long triggerAt, String workId) {
        ContentValues values = new ContentValues();
        values.put("docId", documentId);
        values.put("titre", title);
        values.put("triggerAt", triggerAt);
        values.put("workId", workId);
        return getWritableDatabase().insertOrThrow("reminder", null, values);
    }

    /** Retourne les rappels locaux tries par date de declenchement. */
    public List<Reminder> getReminders() {
        List<Reminder> reminders = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query("reminder", null, null, null,
                null, null, "triggerAt ASC");
        try {
            while (cursor.moveToNext()) reminders.add(readReminder(cursor));
        } finally {
            cursor.close();
        }
        return reminders;
    }

    /** Recherche un rappel par identifiant avant sa notification. */
    public Reminder getReminder(int id) {
        Cursor cursor = getReadableDatabase().query("reminder", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        try {
            return cursor.moveToFirst() ? readReminder(cursor) : null;
        } finally {
            cursor.close();
        }
    }

    /** Recherche le rappel lie a l'identifiant stable du Worker. */
    public Reminder getReminderByWorkId(String workId) {
        Cursor cursor = getReadableDatabase().query("reminder", null, "workId=?",
                new String[]{workId}, null, null, null);
        try {
            return cursor.moveToFirst() ? readReminder(cursor) : null;
        } finally {
            cursor.close();
        }
    }

    /** Supprime un rappel local deja annule ou notifie. */
    public int deleteReminder(int id) {
        return getWritableDatabase().delete("reminder", "id=?",
                new String[]{String.valueOf(id)});
    }

    /** Retourne les documents filtres et tries. */
    public List<Document> getDocuments(String query, int categoryId, boolean favoritesOnly, String sort) {
        List<Document> documents = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (query != null && !query.trim().isEmpty()) {
            where.append(" AND (titre LIKE ? OR texte LIKE ?)");
            String pattern = "%" + query.trim() + "%";
            args.add(pattern);
            args.add(pattern);
        }
        if (categoryId > 0) {
            where.append(" AND categorieId=?");
            args.add(String.valueOf(categoryId));
        }
        if (favoritesOnly) where.append(" AND favori=1");
        String orderBy = "titre".equals(sort) ? "titre COLLATE NOCASE ASC" : "dateCreation DESC";
        if ("favorites".equals(sort)) orderBy = "favori DESC, dateCreation DESC";
        Cursor cursor = db.query("document", null, where.toString(), args.toArray(new String[0]),
                null, null, orderBy);
        try {
            while (cursor.moveToNext()) documents.add(readDocument(cursor));
        } finally {
            cursor.close();
        }
        return documents;
    }

    /** Charge un document par son identifiant. */
    public Document getDocument(int id) {
        Cursor cursor = getReadableDatabase().query("document", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        try {
            return cursor.moveToFirst() ? readDocument(cursor) : null;
        } finally {
            cursor.close();
        }
    }

    /** Retourne les pages ordonnees du document. */
    public List<Page> getPages(int documentId) {
        List<Page> pages = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query("page", null, "docId=?",
                new String[]{String.valueOf(documentId)}, null, null, "ordre ASC");
        try {
            while (cursor.moveToNext()) {
                pages.add(new Page(cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("docId")),
                        cursor.getString(cursor.getColumnIndexOrThrow("fichier")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("ordre"))));
            }
        } finally {
            cursor.close();
        }
        return pages;
    }

    /** Retourne toutes les categories par ordre alphabetique. */
    public List<Categorie> getCategories() {
        List<Categorie> categories = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query("categorie", null, null, null, null, null,
                "parDefaut DESC, nom COLLATE NOCASE ASC");
        try {
            while (cursor.moveToNext()) {
                categories.add(new Categorie(cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                        cursor.getString(cursor.getColumnIndexOrThrow("nom")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("couleurIndex")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("parDefaut")) == 1));
            }
        } finally {
            cursor.close();
        }
        return categories;
    }

    /** Traduit les categories de depart sans modifier leurs identifiants. */
    public void relocalizeDefaultCategories(String[] names) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < Math.min(6, names.length); i++) {
                if (categoryNameExists(names[i], i + 1)) continue;
                ContentValues values = new ContentValues();
                values.put("nom", names[i]);
                db.update("categorie", values, "id=? AND parDefaut=1",
                        new String[]{String.valueOf(i + 1)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Ajoute une categorie si son nom est disponible. */
    public long addCategory(String name) {
        ContentValues values = new ContentValues();
        values.put("nom", name.trim());
        values.put("couleurIndex", getCategories().size() % 2);
        values.put("parDefaut", 0);
        return getWritableDatabase().insertWithOnConflict("categorie", null, values,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    /** Renomme une categorie personnalisee. */
    public int renameCategory(int id, String name) {
        if (categoryNameExists(name, id)) return -1;
        ContentValues values = new ContentValues();
        values.put("nom", name.trim());
        return getWritableDatabase().update("categorie", values, "id=?",
                new String[]{String.valueOf(id)});
    }

    /** Deplace les documents puis retire une categorie personnalisee. */
    public boolean deleteCategory(int id) {
        Categorie category = getCategory(id);
        if (category == null || category.getId() == 6) return false;
        Categorie other = findOtherCategory();
        if (other == null) return false;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            values.put("categorieId", other.getId());
            db.update("document", values, "categorieId=?", new String[]{String.valueOf(id)});
            db.delete("categorie", "id=?", new String[]{String.valueOf(id)});
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /** Compte les documents enregistres. */
    public int getDocumentCount() { return count("SELECT COUNT(*) FROM document"); }

    /** Compte les documents favoris. */
    public int getFavoriteCount() { return count("SELECT COUNT(*) FROM document WHERE favori=1"); }

    /** Compte les documents associes a une categorie. */
    public int getCategoryCount(int id) {
        return count("SELECT COUNT(*) FROM document WHERE categorieId=" + id);
    }

    /** Remplace les informations extraites d'un document. */
    public void replaceInfo(int documentId, List<InfoExtraite> info) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("info", "docId=?", new String[]{String.valueOf(documentId)});
            for (InfoExtraite item : info) {
                ContentValues values = new ContentValues();
                values.put("docId", documentId);
                values.put("type", item.getType());
                values.put("valeur", item.getValeur());
                db.insert("info", null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Lit les informations extraites d'un document. */
    public List<InfoExtraite> getInfo(int documentId) {
        List<InfoExtraite> info = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query("info", null, "docId=?",
                new String[]{String.valueOf(documentId)}, null, null, "type ASC");
        try {
            while (cursor.moveToNext()) info.add(new InfoExtraite(
                    cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("docId")),
                    cursor.getString(cursor.getColumnIndexOrThrow("type")),
                    cursor.getString(cursor.getColumnIndexOrThrow("valeur"))));
        } finally {
            cursor.close();
        }
        return info;
    }

    /** Efface les donnees applicatives en conservant les categories par defaut. */
    public void deleteAllData() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("info", null, null);
            db.delete("page", null, null);
            db.delete("reminder", null, null);
            db.delete("document", null, null);
            db.delete("categorie", "parDefaut=0", null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Convertit les champs d'un document en valeurs SQLite. */
    private ContentValues documentValues(Document document) {
        ContentValues values = new ContentValues();
        values.put("titre", document.getTitre());
        values.put("categorieId", document.getCategorieId());
        values.put("langue", document.getLangue());
        values.put("texte", document.getTexte());
        values.put("resume", document.getResume());
        values.put("nbPages", document.getNbPages());
        values.put("dateCreation", document.getDateCreation());
        values.put("favori", document.isFavori() ? 1 : 0);
        return values;
    }

    /** Construit le modele depuis la ligne courante du curseur. */
    private Document readDocument(Cursor cursor) {
        return new Document(cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("titre")),
                cursor.getInt(cursor.getColumnIndexOrThrow("categorieId")),
                cursor.getString(cursor.getColumnIndexOrThrow("langue")),
                cursor.getString(cursor.getColumnIndexOrThrow("texte")),
                cursor.getString(cursor.getColumnIndexOrThrow("resume")),
                cursor.getInt(cursor.getColumnIndexOrThrow("nbPages")),
                cursor.getString(cursor.getColumnIndexOrThrow("dateCreation")),
                cursor.getInt(cursor.getColumnIndexOrThrow("favori")) == 1);
    }

    /** Convertit une ligne du curseur en rappel immutable. */
    private Reminder readReminder(Cursor cursor) {
        return new Reminder(cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                cursor.getInt(cursor.getColumnIndexOrThrow("docId")),
                cursor.getString(cursor.getColumnIndexOrThrow("titre")),
                cursor.getLong(cursor.getColumnIndexOrThrow("triggerAt")),
                cursor.getString(cursor.getColumnIndexOrThrow("workId")));
    }

    /** Execute un comptage simple et ferme toujours son curseur. */
    private int count(String sql) {
        Cursor cursor = getReadableDatabase().rawQuery(sql, null);
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            cursor.close();
        }
    }

    /** Recherche une categorie par identifiant dans les categories chargees. */
    private Categorie getCategory(int id) {
        for (Categorie category : getCategories()) if (category.getId() == id) return category;
        return null;
    }

    /** Retourne la categorie de repli protegee d'identifiant stable. */
    private Categorie findOtherCategory() {
        Cursor cursor = getReadableDatabase().query("categorie", null, "id=?",
                new String[]{"6"}, null, null, null);
        try {
            if (cursor.moveToFirst()) return new Categorie(
                    cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                    cursor.getString(cursor.getColumnIndexOrThrow("nom")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("couleurIndex")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("parDefaut")) == 1);
            return null;
        } finally {
            cursor.close();
        }
    }

    /** Verifie l'unicite d'un nom en excluant eventuellement une categorie. */
    public boolean categoryNameExists(String name, int excludedId) {
        Cursor cursor = getReadableDatabase().query("categorie", new String[]{"id"}, "nom=? COLLATE NOCASE AND id!=?",
                new String[]{name.trim(), String.valueOf(excludedId)}, null, null, null);
        try {
            return cursor.moveToFirst();
        } finally {
            cursor.close();
        }
    }
}
