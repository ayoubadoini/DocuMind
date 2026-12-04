package com.ayoubadoini.documind.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.data.DocuMindDb;
import com.ayoubadoini.documind.model.Categorie;
import com.ayoubadoini.documind.model.Document;
import com.ayoubadoini.documind.model.Page;
import com.ayoubadoini.documind.util.FileHelper;

import java.util.ArrayList;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

public class DocumentAdapter extends RecyclerView.Adapter<DocumentAdapter.DocumentHolder> {
    public interface Listener {
        void onDocumentClick(Document document);
        void onDocumentLongClick(Document document);
    }

    private final Context context;
    private final DocuMindDb database;
    private final Listener listener;
    private final List<Document> documents = new ArrayList<>();
    private List<Categorie> categoryLookup;
    private Map<Integer, String> firstPageFiles;

    /** Initialise un adaptateur de documents partage entre les listes. */
    public DocumentAdapter(Context context, DocuMindDb database, Listener listener) {
        this.context = context;
        this.database = database;
        this.listener = listener;
    }

    /** Cree un adaptateur dont les donnees de reference arrivent du repository. */
    public DocumentAdapter(Context context, Listener listener) {
        this(context, null, listener);
    }

    /** Remplace les categories et miniatures prechargees hors du thread UI. */
    public void setLookupData(List<Categorie> categories, Map<Integer, String> pageFiles) {
        categoryLookup = new ArrayList<>(categories);
        firstPageFiles = new HashMap<>(pageFiles);
        notifyDataSetChanged();
    }

    /** Remplace toujours la liste presente pour eviter les doublons. */
    public void submitList(List<Document> items) {
        documents.clear();
        documents.addAll(items);
        notifyDataSetChanged();
    }

    /** Cree la vue associee a une carte de document. */
    @NonNull
    @Override
    public DocumentHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_document, parent, false);
        return new DocumentHolder(view);
    }

    /** Lie les metadonnees et l'image locale de la premiere page. */
    @Override
    public void onBindViewHolder(@NonNull DocumentHolder holder, int position) {
        Document document = documents.get(position);
        holder.title.setText(document.getTitre());
        Categorie category = findCategory(document.getCategorieId());
        holder.category.setText(category == null ? context.getString(R.string.category_other) : category.getNom());
        boolean burgundy = category == null || category.getCouleurIndex() == 0;
        holder.category.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                context.getColor(burgundy ? R.color.burgundy : R.color.sage_light)));
        holder.category.setTextColor(context.getColor(burgundy ? R.color.cream_light : R.color.ink));
        holder.metadata.setText(context.getString(R.string.document_metadata,
                document.getLangue().toUpperCase(java.util.Locale.ROOT), document.getDateCreation()));
        holder.favorite.setVisibility(document.isFavori() ? View.VISIBLE : View.GONE);
        String firstPage = null;
        if (firstPageFiles != null) {
            firstPage = firstPageFiles.get(document.getId());
        } else if (database != null) {
            List<Page> pages = database.getPages(document.getId());
            if (!pages.isEmpty()) firstPage = pages.get(0).getFichier();
        }
        if (firstPage != null) {
            File source = new File(context.getFilesDir(),
                    FileHelper.thumbnailFileName(firstPage));
            if (!source.isFile()) source = new File(context.getFilesDir(), firstPage);
            Glide.with(holder.thumbnail).load(source).override(300, 300).centerCrop()
                    .placeholder(R.drawable.ic_scan).error(R.drawable.ic_scan)
                    .transition(DrawableTransitionOptions.withCrossFade(180))
                    .into(holder.thumbnail);
        } else {
            Glide.with(holder.thumbnail).clear(holder.thumbnail);
            holder.thumbnail.setImageResource(R.drawable.ic_scan);
        }
        holder.itemView.setOnClickListener(view -> listener.onDocumentClick(document));
        holder.itemView.setOnLongClickListener(view -> {
            listener.onDocumentLongClick(document);
            return true;
        });
    }

    /** Retourne le nombre de documents visibles. */
    @Override
    public int getItemCount() {
        return documents.size();
    }

    /** Retire la cle d'image quand une carte est recyclee par le RecyclerView. */
    @Override
    public void onViewRecycled(@NonNull DocumentHolder holder) {
        Glide.with(holder.thumbnail).clear(holder.thumbnail);
        holder.thumbnail.setImageResource(R.drawable.ic_scan);
        super.onViewRecycled(holder);
    }

    /** Resout le nom de la categorie liee au document. */
    private Categorie findCategory(int id) {
        List<Categorie> categories = categoryLookup != null ? categoryLookup
                : database == null ? java.util.Collections.emptyList() : database.getCategories();
        for (Categorie category : categories) {
            if (category.getId() == id) return category;
        }
        return null;
    }

    static class DocumentHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView category;
        final TextView metadata;
        final ImageView thumbnail;
        final ImageView favorite;

        /** Memorise les vues d'une carte. */
        DocumentHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.documentName);
            category = itemView.findViewById(R.id.documentCategory);
            metadata = itemView.findViewById(R.id.documentMetadata);
            thumbnail = itemView.findViewById(R.id.documentThumbnail);
            favorite = itemView.findViewById(R.id.favoriteIndicator);
        }
    }
}
