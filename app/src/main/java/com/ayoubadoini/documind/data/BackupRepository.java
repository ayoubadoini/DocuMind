package com.ayoubadoini.documind.data;

import com.ayoubadoini.documind.model.Document;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BackupRepository {
    public interface RestoreCallback {
        void onSuccess(List<Document> documents);
        void onFailure(Exception exception);
    }

    public interface OperationCallback {
        void onSuccess();
        void onFailure(Exception exception);
    }

    private final FirebaseFirestore firestore = FirebaseFirestore.getInstance();

    /** Ecrit uniquement texte et metadonnees dans le sous-espace prive du compte. */
    public void upload(String uid, List<Document> documents, OperationCallback callback) {
        uploadTask(uid, documents)
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(callback::onFailure);
    }

    /** Construit une ecriture idempotente utilisable par un Worker de fond. */
    public Task<Void> uploadTask(String uid, List<Document> documents) {
        List<Task<Void>> writes = new ArrayList<>();
        for (Document document : documents) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("id", document.getId());
            metadata.put("titre", document.getTitre());
            metadata.put("categorieId", document.getCategorieId());
            metadata.put("langue", document.getLangue());
            metadata.put("texte", document.getTexte());
            metadata.put("resume", document.getResume());
            metadata.put("nbPages", document.getNbPages());
            metadata.put("dateCreation", document.getDateCreation());
            metadata.put("favori", document.isFavori());
            writes.add(collection(uid).document(String.valueOf(document.getId()))
                    .set(metadata, SetOptions.merge()));
        }
        return Tasks.whenAll(writes);
    }

    /** Lit les documents sauvegardes et valide les champs avant restauration. */
    public void restore(String uid, RestoreCallback callback) {
        collection(uid).get()
                .addOnSuccessListener(snapshot -> {
                    try {
                        List<Document> documents = new ArrayList<>();
                        for (DocumentSnapshot item : snapshot.getDocuments()) {
                            documents.add(toDocument(item));
                        }
                        callback.onSuccess(documents);
                    } catch (IllegalArgumentException exception) {
                        callback.onFailure(exception);
                    }
                })
                .addOnFailureListener(callback::onFailure);
    }

    /** Supprime tous les documents cloud par lots compatibles avec la limite Firestore. */
    public void deleteAll(String uid, OperationCallback callback) {
        collection(uid).get()
                .addOnSuccessListener(snapshot -> {
                    List<Task<Void>> deletes = new ArrayList<>();
                    for (int start = 0; start < snapshot.size(); start += 450) {
                        com.google.firebase.firestore.WriteBatch batch = firestore.batch();
                        int end = Math.min(start + 450, snapshot.size());
                        for (int index = start; index < end; index++) {
                            batch.delete(snapshot.getDocuments().get(index).getReference());
                        }
                        deletes.add(batch.commit());
                    }
                    Tasks.whenAll(deletes)
                            .addOnSuccessListener(unused -> callback.onSuccess())
                            .addOnFailureListener(callback::onFailure);
                })
                .addOnFailureListener(callback::onFailure);
    }

    /** Retourne la collection isolee par identifiant Firebase utilisateur. */
    private com.google.firebase.firestore.CollectionReference collection(String uid) {
        return firestore.collection("users").document(uid).collection("documents");
    }

    /** Valide les champs de sauvegarde et restaure le modele metadonnees. */
    private Document toDocument(DocumentSnapshot snapshot) {
        Number id = snapshot.get("id", Number.class);
        Number categoryId = snapshot.get("categorieId", Number.class);
        Number pageCount = snapshot.get("nbPages", Number.class);
        String title = snapshot.getString("titre");
        String language = snapshot.getString("langue");
        String text = snapshot.getString("texte");
        String summary = snapshot.getString("resume");
        String createdAt = snapshot.getString("dateCreation");
        Boolean favorite = snapshot.getBoolean("favori");
        if (id == null || categoryId == null || pageCount == null || title == null
                || language == null || text == null || summary == null || createdAt == null
                || favorite == null || id.intValue() <= 0) {
            throw new IllegalArgumentException("Invalid document backup format.");
        }
        return new Document(id.intValue(), title, categoryId.intValue(), language, text,
                summary, pageCount.intValue(), createdAt, favorite);
    }
}
