package com.example.myar;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.google.ar.core.Anchor;
import com.google.ar.sceneform.AnchorNode;
import com.google.ar.sceneform.rendering.ModelRenderable;
import com.google.ar.sceneform.ux.ArFragment;
import com.google.ar.sceneform.ux.TransformableNode;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.CompletableFuture;

public class MainActivity extends AppCompatActivity {

    private ArFragment arFragment;
    private File activeModelFile = null; // The file ready to be placed

    // Request Codes to distinguish between "Scanning" and "Picking File"
    private static final int REQUEST_CODE_PICK_FILE = 101;
    // (QR Scanner uses its own internal request code)

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // --- 1. Setup UI Buttons ---
        Button btnScan = findViewById(R.id.btnScan);
        Button btnImport = findViewById(R.id.btnImport);

        btnScan.setOnClickListener(v -> startQRScanner());
        btnImport.setOnClickListener(v -> openFilePicker());

        // --- 2. Add AR Fragment Manually (Prevents Crashes) ---
        if (savedInstanceState == null) {
            arFragment = new ArFragment();
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.arFragmentContainer, arFragment)
                    .commit();
        } else {
            arFragment = (ArFragment) getSupportFragmentManager().findFragmentById(R.id.arFragmentContainer);
        }

        // --- 3. Setup Tap Listener ---
        getSupportFragmentManager().executePendingTransactions();
        arFragment.setOnTapArPlaneListener((hitResult, plane, motionEvent) -> {
            if (activeModelFile == null) {
                Toast.makeText(this, "No model selected! Scan QR or Import File first.", Toast.LENGTH_SHORT).show();
            } else {
                renderModel(hitResult.createAnchor(), activeModelFile);
            }
        });
    }

    // ==========================================
    // SECTION A: QR SCANNER LOGIC
    // ==========================================
    private void startQRScanner() {
        IntentIntegrator integrator = new IntentIntegrator(this);
        integrator.setOrientationLocked(true);
        integrator.setPrompt("Scan a QR code for a .glb file");
        integrator.initiateScan();
    }

    private void processQRUrl(String url) {
        Toast.makeText(this, "Downloading from QR...", Toast.LENGTH_SHORT).show();

        CompletableFuture.supplyAsync(() -> {
            try {
                // Check for bad links
                if (!url.startsWith("http")) throw new RuntimeException("Invalid URL");

                URL targetUrl = new URL(url);
                HttpURLConnection conn = (HttpURLConnection) targetUrl.openConnection();
                conn.connect();

                // Download to Cache
                File file = new File(getCacheDir(), "qr_model.glb");
                InputStream input = conn.getInputStream();
                FileOutputStream output = new FileOutputStream(file);

                byte[] buffer = new byte[4096];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
                output.close();
                input.close();
                return file;
            } catch (Exception e) {
                throw new RuntimeException("Download Failed: " + e.getMessage());
            }
        }).thenAccept(file -> {
            activeModelFile = file;
            runOnUiThread(() -> Toast.makeText(this, "Download Complete! Tap floor to place.", Toast.LENGTH_LONG).show());
        }).exceptionally(e -> {
            runOnUiThread(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
            return null;
        });
    }

    // ==========================================
    // SECTION B: FILE PICKER LOGIC
    // ==========================================
    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*"); // You can set "application/octet-stream" to be stricter
        startActivityForResult(intent, REQUEST_CODE_PICK_FILE);
    }

    private void processSelectedFile(Uri uri) {
        Toast.makeText(this, "Importing file...", Toast.LENGTH_SHORT).show();
        try {
            InputStream input = getContentResolver().openInputStream(uri);
            File file = new File(getCacheDir(), "imported_model.glb");
            FileOutputStream output = new FileOutputStream(file);

            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            output.close();
            input.close();

            activeModelFile = file;
            Toast.makeText(this, "Import Success! Tap floor to place.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Import Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ==========================================
    // SECTION C: HANDLING RESULTS (The Switchboard)
    // ==========================================
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        // 1. Check if it is a QR Result
        IntentResult qrResult = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (qrResult != null) {
            if (qrResult.getContents() != null) {
                processQRUrl(qrResult.getContents());
            }
            return; // Done
        }

        // 2. Check if it is a File Picker Result
        if (requestCode == REQUEST_CODE_PICK_FILE && resultCode == Activity.RESULT_OK) {
            if (data != null && data.getData() != null) {
                processSelectedFile(data.getData());
            }
        }

        super.onActivityResult(requestCode, resultCode, data);
    }

    // ==========================================
    // SECTION D: RENDERING (The Common Goal)
    // ==========================================
    private void renderModel(Anchor anchor, File file) {
        ModelRenderable.builder()
                .setSource(this, Uri.fromFile(file))
                .setIsFilamentGltf(true)
                .build()
                .thenAccept(renderable -> {
                    AnchorNode anchorNode = new AnchorNode(anchor);
                    anchorNode.setParent(arFragment.getArSceneView().getScene());

                    TransformableNode transformableNode = new TransformableNode(arFragment.getTransformationSystem());
                    transformableNode.setParent(anchorNode);
                    transformableNode.setRenderable(renderable);
                    transformableNode.select();
                })
                .exceptionally(throwable -> {
                    Toast.makeText(this, "Render Error: " + throwable.getMessage(), Toast.LENGTH_LONG).show();
                    return null;
                });
    }
}