package com.vgi.feature.qr;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.vgi.R;
import com.vgi.domain.usecases.QrCodes;

import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * FR-033 scans a QR label with the camera. Frames are read on the phone and never stored; the first
 * code found is handed back to the QR screen as the fragment result {@link #RESULT}.
 */
public class ScanFragment extends Fragment {

    public static final String RESULT = "qr_scan";
    public static final String TEXT = "text";

    private final AtomicBoolean done = new AtomicBoolean(false);
    private ExecutorService analyzer;
    private ActivityResultLauncher<String> permission;
    private TextView status;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) startCamera();
            else status.setText("Camera access was not allowed, so codes cannot be scanned here. "
                    + "Use Scan Image with a photo of the label instead, or allow the camera in Android settings.");
        });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_scan, container, false);
        status = root.findViewById(R.id.sc_status);
        analyzer = Executors.newSingleThreadExecutor();
        if (!requireContext().getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            status.setText("This device has no camera. Use Scan Image with a photo of the label instead.");
        } else if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            permission.launch(Manifest.permission.CAMERA);
        }
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        analyzer.shutdown();
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(requireContext());
        future.addListener(() -> {
            if (getView() == null) return;
            try {
                ProcessCameraProvider provider = future.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(((PreviewView) getView().findViewById(R.id.sc_preview)).getSurfaceProvider());
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(analyzer, this::analyze);
                provider.unbindAll();
                provider.bindToLifecycle(getViewLifecycleOwner(), CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis);
            } catch (Exception e) {
                status.setText("The camera could not be started: " + e.getMessage()
                        + ". Use Scan Image with a photo of the label instead.");
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    /** Reads the brightness plane of a frame; a QR code needs nothing else. */
    private void analyze(ImageProxy image) {
        try {
            if (done.get()) return;
            ImageProxy.PlaneProxy y = image.getPlanes()[0];
            ByteBuffer buf = y.getBuffer();
            byte[] data = new byte[buf.remaining()];
            buf.get(data);
            int stride = y.getRowStride(), w = image.getWidth(), h = image.getHeight();
            String text = QrCodes.decode(new PlanarYUVLuminanceSource(data, stride, h, 0, 0, w, h, false));
            if (text != null && done.compareAndSet(false, true)) {
                ContextCompat.getMainExecutor(requireContext()).execute(() -> {
                    if (!isAdded()) return;
                    Bundle b = new Bundle();
                    b.putString(TEXT, text);
                    getParentFragmentManager().setFragmentResult(RESULT, b);
                    getParentFragmentManager().popBackStack();
                });
            }
        } catch (RuntimeException ignored) {
            // A frame that cannot be read is skipped; the next one is tried.
        } finally {
            image.close();
        }
    }
}
