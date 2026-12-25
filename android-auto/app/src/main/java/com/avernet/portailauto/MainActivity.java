package com.avernet.portailauto;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Écran téléphone minimal : un bouton "Ouvrir le portail" et le dernier
 * statut. Sert surtout à tester le flux sans brancher la voiture — l'écran
 * principal au quotidien est celui d'Android Auto (voir car/PortailScreen).
 */
public final class MainActivity extends AppCompatActivity {

    private Button openButton;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        openButton = findViewById(R.id.open_button);
        statusText = findViewById(R.id.status_text);

        statusText.setText(R.string.status_idle);
        openButton.setOnClickListener(v -> onOpenClicked());
    }

    private void onOpenClicked() {
        openButton.setEnabled(false);
        statusText.setText(R.string.status_loading);

        IntratoneClient client = ClientFactory.get();
        client.openGate(new IntratoneClient.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                openButton.setEnabled(true);
                statusText.setText(R.string.status_success);
            }

            @Override
            public void onError(Exception error) {
                openButton.setEnabled(true);
                statusText.setText(getString(R.string.status_error, String.valueOf(error.getMessage())));
            }
        });
    }
}
