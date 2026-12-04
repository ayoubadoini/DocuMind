package com.ayoubadoini.documind.ml;

import android.content.Context;
import android.net.Uri;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.IOException;

public class OcrHelper implements AutoCloseable {
    public interface Callback {
        void onSuccess(String text);
        void onFailure(Exception exception);
    }

    private final Context context;
    private final TextRecognizer recognizer;

    /** Prepare le moteur OCR latin. */
    public OcrHelper(Context context) {
        this.context = context.getApplicationContext();
        recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    }

    /** Lit un fichier prive de maniere asynchrone. */
    public void recognizeFile(String fileName, Callback callback) {
        try {
            InputImage image = InputImage.fromFilePath(context,
                    Uri.fromFile(new java.io.File(context.getFilesDir(), fileName)));
            recognizer.process(image)
                    .addOnSuccessListener(result -> callback.onSuccess(result.getText()))
                    .addOnFailureListener(callback::onFailure);
        } catch (IOException exception) {
            callback.onFailure(exception);
        }
    }

    /** Libere le recognizer ML Kit. */
    @Override
    public void close() {
        recognizer.close();
    }
}
