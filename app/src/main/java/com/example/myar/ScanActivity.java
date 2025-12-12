package com.example.myar;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;
public class ScanActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // We create a simple button programmatically to avoid XML setup for this example
        Button scanButton = new Button(this);
        scanButton.setText("Scan QR Code");
        scanButton.setOnClickListener(v -> {
            // Start the QR Scanner
            IntentIntegrator integrator = new IntentIntegrator(this);
            integrator.setOrientationLocked(true);
            integrator.setPrompt("Scan a QR code containing a GLB URL");
            integrator.initiateScan();
        });

        setContentView(scanButton);
    }

    // This handles the result when the Scanner closes
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        IntentResult result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (result != null) {
            if (result.getContents() == null) {
                Toast.makeText(this, "Cancelled", Toast.LENGTH_LONG).show();
            } else {
                // QR Found! Get the URL string
                String scannedUrl = result.getContents();

                // Start the AR Activity and pass the URL
                Intent intent = new Intent(this, MainActivity.class);
                intent.putExtra("model_url", scannedUrl);
                startActivity(intent);
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }
}
