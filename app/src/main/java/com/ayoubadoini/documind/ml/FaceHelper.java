package com.ayoubadoini.documind.ml;

import android.content.Context;
import android.net.Uri;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import java.io.File;
import java.io.IOException;
import java.util.List;

public class FaceHelper implements AutoCloseable {
    public interface Callback {
        void onSuccess(int faceCount);
        void onFailure(Exception exception);
    }

    private final Context context;
    private final FaceDetector detector;

    /** Configure une detection de visages rapide sans classification. */
    public FaceHelper(Context context) {
        this.context = context.getApplicationContext();
        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .build();
        detector = FaceDetection.getClient(options);
    }

    /** Compte les visages detectes dans une image privee. */
    public void countFaces(String fileName, Callback callback) {
        try {
            InputImage input = InputImage.fromFilePath(context,
                    Uri.fromFile(new File(context.getFilesDir(), fileName)));
            detector.process(input)
                    .addOnSuccessListener((List<Face> faces) -> callback.onSuccess(faces.size()))
                    .addOnFailureListener(callback::onFailure);
        } catch (IOException exception) {
            callback.onFailure(exception);
        }
    }

    /** Ferme le detecteur de visages. */
    @Override
    public void close() {
        detector.close();
    }
}
