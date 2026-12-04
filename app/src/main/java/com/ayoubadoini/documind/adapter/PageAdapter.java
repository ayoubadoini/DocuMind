package com.ayoubadoini.documind.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ayoubadoini.documind.R;
import com.ayoubadoini.documind.util.FileHelper;

import java.util.ArrayList;
import java.io.File;
import java.util.List;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

public class PageAdapter extends RecyclerView.Adapter<PageAdapter.PageHolder> {
    private final Context context;
    private final List<String> fileNames = new ArrayList<>();

    /** Cree un adaptateur de miniatures stockees dans l'espace prive. */
    public PageAdapter(Context context) {
        this.context = context;
    }

    /** Remplace les pages affichees. */
    public void submitList(List<String> files) {
        fileNames.clear();
        fileNames.addAll(files);
        notifyDataSetChanged();
    }

    /** Construit une cellule de miniature. */
    @NonNull
    @Override
    public PageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new PageHolder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_page, parent, false));
    }

    /** Charge l'image locale de la page. */
    @Override
    public void onBindViewHolder(@NonNull PageHolder holder, int position) {
        File source = new File(context.getFilesDir(),
                FileHelper.thumbnailFileName(fileNames.get(position)));
        if (!source.isFile()) source = new File(context.getFilesDir(), fileNames.get(position));
        Glide.with(holder.image).load(source).override(300, 300).centerCrop()
                .placeholder(R.drawable.ic_scan).error(R.drawable.ic_scan)
                .transition(DrawableTransitionOptions.withCrossFade(180))
                .into(holder.image);
    }

    /** Retourne le nombre de pages. */
    @Override
    public int getItemCount() {
        return fileNames.size();
    }

    /** Ignore les decodages d'une ancienne page apres recyclage de la vignette. */
    @Override
    public void onViewRecycled(@NonNull PageHolder holder) {
        Glide.with(holder.image).clear(holder.image);
        holder.image.setImageResource(R.drawable.ic_scan);
        super.onViewRecycled(holder);
    }

    static class PageHolder extends RecyclerView.ViewHolder {
        final ImageView image;

        /** Memorise la vue de miniature. */
        PageHolder(@NonNull View itemView) {
            super(itemView);
            image = itemView.findViewById(R.id.pageThumbnail);
        }
    }
}
