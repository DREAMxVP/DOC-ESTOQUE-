package com.docestoque.app;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import com.docestoque.app.core.ProductBarcodeRules;

import java.io.IOException;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScannerActivity extends AppCompatActivity {
    public static final String EXTRA_ENTRY_MODE = "scanner_entry_mode";
    public static final String EXTRA_BARCODE = "scanner_barcode";
    public static final String EXTRA_PRODUCT_NAME = "scanner_product_name";
    public static final String EXTRA_PRODUCT_DESCRIPTION = "scanner_product_description";
    public static final String EXTRA_PRODUCT_CATEGORY = "scanner_product_category";
    public static final String EXTRA_PRODUCT_IMAGE = "scanner_product_image";
    public static final String EXTRA_LOOKUP_SOURCE = "scanner_lookup_source";
    public static final String EXTRA_LOOKUP_FAILED = "scanner_lookup_failed";

    private static final String PREFS_NAME = "estoque_settings";
    private static final long CAMERA_REARM_DELAY_MS = 850L;

    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService cameraExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable rearmCameraCode = () -> acceptedCameraCode = null;
    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                    this::onCameraPermissionResult);

    private DatabaseHelper databaseHelper;
    private BarcodeScanner barcodeScanner;
    private PreviewView previewView;
    private TextView tvStatus;
    private TextView tvProductName;
    private TextView tvProductDetails;
    private TextView tvMovements;
    private ImageView imgProduct;
    private EditText etKeyboard;
    private CheckBox cbSound;
    private MaterialButtonToggleGroup stockModeGroup;
    private boolean entryMode = true;
    private boolean processingCode;
    private String acceptedCameraCode;
    private long lastKeyboardScanAt;
    private String lastKeyboardCode;
    private ToneGenerator toneGenerator;

    private void onCameraPermissionResult(boolean granted) {
        if (granted) {
            startCamera();
        } else if (tvStatus != null) {
            tvStatus.setText("Câmera negada. Use um leitor USB/Bluetooth abaixo.");
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyThemeSelection();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scanner);

        databaseHelper = new DatabaseHelper(this);
        previewView = findViewById(R.id.scannerPreview);
        tvStatus = findViewById(R.id.tvScannerStatus);
        tvProductName = findViewById(R.id.tvScannedProductName);
        tvProductDetails = findViewById(R.id.tvScannedProductDetails);
        tvMovements = findViewById(R.id.tvScannerMovements);
        imgProduct = findViewById(R.id.imgScannedProduct);
        etKeyboard = findViewById(R.id.etScannerKeyboard);
        cbSound = findViewById(R.id.cbScannerSound);
        stockModeGroup = findViewById(R.id.stockModeGroup);

        entryMode = getIntent().getBooleanExtra(EXTRA_ENTRY_MODE, true);
        stockModeGroup.check(entryMode ? R.id.btnScannerEntry : R.id.btnScannerExit);
        stockModeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                entryMode = checkedId == R.id.btnScannerEntry;
                tvStatus.setText(entryMode ? "Modo entrada: cada bipagem adiciona 1 unidade"
                        : "Modo saída: cada bipagem retira 1 unidade");
            }
        });
        findViewById(R.id.btnScannerClose).setOnClickListener(v -> finish());
        etKeyboard.setOnEditorActionListener((view, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO || enter) {
                submitKeyboardCode();
                return true;
            }
            return false;
        });

        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build();
        barcodeScanner = BarcodeScanning.getClient(options);
        requestCameraIfAvailable();
    }

    private void applyThemeSelection() {
        SharedPreferences preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String theme = preferences.getString("theme", "white");
        if ("black".equals(theme)) {
            setTheme(R.style.AppTheme_Black);
        } else if ("amber".equals(theme)) {
            setTheme(R.style.AppTheme_LightGold);
        } else {
            setTheme(R.style.AppTheme_White);
        }
    }

    private void requestCameraIfAvailable() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(cameraExecutor, this::analyzeImage);
                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA,
                        preview, analysis);
                tvStatus.setText(entryMode ? "Aponte a câmera para o código • Entrada +1"
                        : "Aponte a câmera para o código • Saída -1");
            } catch (Exception exception) {
                Log.e("ScannerActivity", "Não foi possível iniciar a câmera", exception);
                tvStatus.setText("Câmera indisponível. Use um leitor USB/Bluetooth abaixo.");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analyzeImage(@NonNull ImageProxy imageProxy) {
        android.media.Image mediaImage = imageProxy.getImage();
        if (mediaImage == null) {
            imageProxy.close();
            return;
        }

        InputImage inputImage = InputImage.fromMediaImage(mediaImage,
                imageProxy.getImageInfo().getRotationDegrees());
        barcodeScanner.process(inputImage)
                .addOnSuccessListener(barcodes -> {
                    String rawValue = firstBarcodeValue(barcodes);
                    if (rawValue == null) {
                        noteCameraCodeAbsent();
                    } else {
                        mainHandler.removeCallbacks(rearmCameraCode);
                        submitCameraCode(rawValue);
                    }
                })
                .addOnFailureListener(exception -> {
                    Log.w("ScannerActivity", "Falha ao analisar imagem da câmera", exception);
                    mainHandler.post(() -> tvStatus.setText("Falha na leitura. Tente novamente."));
                })
                .addOnCompleteListener(task -> imageProxy.close());
    }

    private String firstBarcodeValue(List<Barcode> barcodes) {
        for (Barcode barcode : barcodes) {
            String value = ProductBarcodeRules.normalize(barcode.getRawValue());
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private void noteCameraCodeAbsent() {
        mainHandler.removeCallbacks(rearmCameraCode);
        mainHandler.postDelayed(rearmCameraCode, CAMERA_REARM_DELAY_MS);
    }

    private void submitCameraCode(String barcode) {
        if (processingCode || barcode.equals(acceptedCameraCode)) {
            return;
        }
        acceptedCameraCode = barcode;
        processBarcode(barcode);
    }

    private void submitKeyboardCode() {
        String barcode = ProductBarcodeRules.normalize(etKeyboard.getText() == null
                ? null : etKeyboard.getText().toString());
        etKeyboard.setText("");
        if (barcode == null) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (barcode.equals(lastKeyboardCode) && now - lastKeyboardScanAt < 400L) {
            return;
        }
        lastKeyboardCode = barcode;
        lastKeyboardScanAt = now;
        processBarcode(barcode);
    }

    private void processBarcode(String barcode) {
        if (processingCode) {
            return;
        }
        processingCode = true;
        boolean entry = entryMode;
        tvStatus.setText("Consultando produto…");
        databaseExecutor.execute(() -> {
            try {
                DatabaseHelper.StockAdjustment adjustment = databaseHelper.adjustStockByBarcode(
                        barcode, entry, 1, entry ? "SCAN_ENTRY" : "SCAN_EXIT");
                if (adjustment.getStatus() == DatabaseHelper.StockAdjustmentStatus.PRODUCT_NOT_FOUND) {
                    lookupUnknownBarcode(barcode, entry);
                    return;
                }
                List<Movement> movements = adjustment.getStatus()
                        == DatabaseHelper.StockAdjustmentStatus.UPDATED
                        ? databaseHelper.getRecentMovements(5) : null;
                mainHandler.post(() -> showAdjustmentResult(adjustment, movements, entry));
            } catch (RuntimeException exception) {
                Log.e("ScannerActivity", "Falha ao registrar bipagem", exception);
                mainHandler.post(() -> {
                    processingCode = false;
                    tvStatus.setText("Não foi possível atualizar o estoque.");
                    Toast.makeText(this, "A movimentação não foi registrada. Tente novamente.",
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void lookupUnknownBarcode(String barcode, boolean entry) {
        BarcodeProductLookup.Result lookup = null;
        boolean lookupFailed = false;
        try {
            lookup = BarcodeProductLookup.lookup(getApplicationContext(), barcode);
        } catch (IOException exception) {
            lookupFailed = true;
            Log.i("ScannerActivity", "Consulta de produto indisponível", exception);
        }

        BarcodeProductLookup.Result result = lookup;
        boolean failed = lookupFailed;
        mainHandler.post(() -> {
            Intent data = new Intent();
            data.putExtra(EXTRA_BARCODE, barcode);
            data.putExtra(EXTRA_ENTRY_MODE, entry);
            data.putExtra(EXTRA_LOOKUP_FAILED, failed);
            if (result != null) {
                data.putExtra(EXTRA_PRODUCT_NAME, result.getName());
                data.putExtra(EXTRA_PRODUCT_DESCRIPTION, result.getDescription());
                data.putExtra(EXTRA_PRODUCT_CATEGORY, result.getCategory());
                data.putExtra(EXTRA_PRODUCT_IMAGE, result.getImagePath());
                data.putExtra(EXTRA_LOOKUP_SOURCE, result.getSource());
            }
            setResult(RESULT_OK, data);
            finish();
        });
    }

    private void showAdjustmentResult(DatabaseHelper.StockAdjustment adjustment,
                                      List<Movement> movements, boolean entry) {
        processingCode = false;
        DatabaseHelper.StockAdjustmentStatus status = adjustment.getStatus();
        if (status == DatabaseHelper.StockAdjustmentStatus.UPDATED) {
            Product product = adjustment.getProduct();
            tvStatus.setText(entry ? "Entrada registrada" : "Saída registrada");
            showProduct(product);
            if (movements != null) {
                updateRecentMovements(movements);
            }
            if (cbSound.isChecked()) {
                playConfirmationTone();
            }
        } else if (status == DatabaseHelper.StockAdjustmentStatus.INSUFFICIENT_STOCK) {
            Product product = adjustment.getProduct();
            tvStatus.setText("Estoque insuficiente — saída não realizada");
            showProduct(product);
            Toast.makeText(this, "Não é possível deixar o estoque negativo.",
                    Toast.LENGTH_SHORT).show();
        } else {
            tvStatus.setText("Quantidade inválida");
        }
    }

    private void showProduct(Product product) {
        tvProductName.setText(product.getName() == null ? "Produto sem nome" : product.getName());
        StringBuilder details = new StringBuilder("Código: ")
                .append(product.getBarcode() == null ? "—" : product.getBarcode())
                .append("\nEstoque atual: ").append(product.getQuantity());
        if (product.getCategory() != null && !product.getCategory().trim().isEmpty()) {
            details.append("\nCategoria: ").append(product.getCategory());
        }
        tvProductDetails.setText(details.toString());
        imgProduct.setImageResource(R.drawable.ic_inventory_empty);
        if (product.getImagePath() != null && !product.getImagePath().trim().isEmpty()) {
            imgProduct.setImageURI(android.net.Uri.parse(product.getImagePath()));
        }
    }

    private void updateRecentMovements(List<Movement> movements) {
        if (movements.isEmpty()) {
            return;
        }
        StringBuilder text = new StringBuilder();
        DateFormat timeFormat = DateFormat.getTimeInstance(DateFormat.SHORT, new Locale("pt", "BR"));
        for (Movement movement : movements) {
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append(timeFormat.format(new Date(movement.getCreatedAt())))
                    .append(" • ")
                    .append("IN".equals(movement.getType()) ? "Entrada +" : "Saída -")
                    .append(movement.getQuantity()).append(" • ")
                    .append(movement.getProductName());
            if (movement.getBarcode() != null && !movement.getBarcode().isEmpty()) {
                text.append(" • ").append(movement.getBarcode());
            }
            if (movement.getStockBefore() != null && movement.getStockAfter() != null) {
                text.append(" • ").append(movement.getStockBefore())
                        .append(" → ").append(movement.getStockAfter());
            }
        }
        tvMovements.setText(text.toString());
    }

    private void playConfirmationTone() {
        if (toneGenerator == null) {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70);
        }
        toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 100);
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacks(rearmCameraCode);
        if (toneGenerator != null) {
            toneGenerator.release();
        }
        if (barcodeScanner != null) {
            barcodeScanner.close();
        }
        databaseExecutor.shutdownNow();
        cameraExecutor.shutdownNow();
        super.onDestroy();
    }
}
