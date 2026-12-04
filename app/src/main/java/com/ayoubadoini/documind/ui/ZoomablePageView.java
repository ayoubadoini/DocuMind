package com.ayoubadoini.documind.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.github.chrisbanes.photoview.PhotoView;

public class ZoomablePageView extends PhotoView {
    public interface PageSwipeListener {
        void onPageSwipe(int direction);
    }

    private float downX;
    private PageSwipeListener pageSwipeListener;

    public ZoomablePageView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    /** Definit le rappel de navigation sans remplacer le gestionnaire de zoom PhotoView. */
    public void setPageSwipeListener(PageSwipeListener listener) {
        pageSwipeListener = listener;
    }

    /** Detecte un balayage horizontal tout en laissant PhotoView traiter le zoom. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
        }
        boolean handled = super.dispatchTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_UP && pageSwipeListener != null) {
            float delta = event.getX() - downX;
            float threshold = 60f * getResources().getDisplayMetrics().density;
            if (Math.abs(delta) > threshold) pageSwipeListener.onPageSwipe(delta < 0 ? -1 : 1);
        }
        return handled;
    }
}
