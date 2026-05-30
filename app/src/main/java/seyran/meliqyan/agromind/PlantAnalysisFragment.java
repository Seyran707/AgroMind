package seyran.meliqyan.agromind;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.util.Base64;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.common.util.concurrent.ListenableFuture;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class PlantAnalysisFragment extends Fragment {

    private static final String TAG = "PlantAnalysisFragment";
    private static final int REQUEST_CODE_PERMISSIONS = 10;
    private static final String[] REQUIRED_PERMISSIONS = new String[]{Manifest.permission.CAMERA};

    private final String GEMINI_API_KEY = BuildConfig.GEMINI_API_KEY;
    private final String GOOGLE_CLOUD_TTS_API_KEY = BuildConfig.GOOGLE_CLOUD_TTS_API_KEY;

    private View cameraLayout;
    private PreviewView viewFinder;
    private ImageButton btnCapture, btnCloseCamera, btnGallery, btnTorch;
    private ProgressBar pbLoading;
    private FloatingActionButton fabCamera, fabGalleryMain;
    private RecyclerView rvSavedPlants;
    private TextView tvEmpty;
    
    private ImageCapture imageCapture;
    private Camera camera;
    private boolean isTorchOn = false;
    private ExecutorService cameraExecutor;
    private SharedViewModel viewModel;
    private PlantAdapter adapter;
    private String currentAppLanguage = "English";
    private OkHttpClient httpClient;
    private MediaPlayer mediaPlayer;

    private final String[] ARMENIAN_REGIONS_EN = {
            "Aragatsotn", "Ararat", "Armavir", "Gegharkunik", "Lori",
            "Kotayk", "Shirak", "Syunik", "Tavush", "Vayots Dzor", "Yerevan"
    };

    private final String[] ARMENIAN_REGIONS_RU = {
            "Арагацотн", "Арарат", "Армавир", "Гегаркуник", "Лори",
            "Котайк", "Ширак", "Сюник", "Тавуш", "Вайոց Дзор", "Ереван"
    };

    private final ActivityResultLauncher<String> galleryLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    processImageUri(uri);
                }
            }
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_plant_analysis, container, false);

        cameraLayout = view.findViewById(R.id.cameraLayout);
        viewFinder = view.findViewById(R.id.viewFinder);
        btnCapture = view.findViewById(R.id.btnCapture);
        btnCloseCamera = view.findViewById(R.id.btnCloseCamera);
        btnGallery = view.findViewById(R.id.btnGallery);
        btnTorch = view.findViewById(R.id.btnTorch);
        pbLoading = view.findViewById(R.id.pbLoading);
        fabCamera = view.findViewById(R.id.fabCamera);
        fabGalleryMain = view.findViewById(R.id.fabGalleryMain);
        rvSavedPlants = view.findViewById(R.id.rvSavedPlants);
        tvEmpty = view.findViewById(R.id.tvEmpty);

        viewModel = new ViewModelProvider(requireActivity()).get(SharedViewModel.class);
        cameraExecutor = Executors.newSingleThreadExecutor();
        
        httpClient = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build();

        setupRecyclerView();

        fabCamera.setOnClickListener(v -> {
            if (allPermissionsGranted()) {
                showCamera(true);
                startCamera();
            } else {
                requestPermissions(REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS);
            }
        });

        fabGalleryMain.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        btnGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        btnCloseCamera.setOnClickListener(v -> showCamera(false));
        btnCapture.setOnClickListener(v -> takePhoto());
        btnTorch.setOnClickListener(v -> toggleTorch());

        viewModel.getAppLanguage().observe(getViewLifecycleOwner(), lang -> {
            this.currentAppLanguage = lang;
            tvEmpty.setText(lang.equals("Russian") ? "Растения еще не сохранены" : "No plants saved yet");
        });

        return view;
    }

    private void toggleTorch() {
        if (camera != null && camera.getCameraInfo().hasFlashUnit()) {
            isTorchOn = !isTorchOn;
            camera.getCameraControl().enableTorch(isTorchOn);
            btnTorch.setImageResource(isTorchOn ? android.R.drawable.btn_star_big_on : android.R.drawable.btn_star_big_off);
            btnTorch.setColorFilter(isTorchOn ? 0xFFFFD700 : 0xFFFFFFFF);
        }
    }

    private void showCamera(boolean show) {
        cameraLayout.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show && camera != null) {
            camera.getCameraControl().enableTorch(false);
            isTorchOn = false;
            btnTorch.setImageResource(android.R.drawable.btn_star_big_off);
            btnTorch.setColorFilter(0xFFFFFFFF);
        }
        if (getActivity() instanceof MainPageActivity) {
            View navBar = getActivity().findViewById(R.id.bottomNavBar);
            if (navBar != null) navBar.setVisibility(show ? View.GONE : View.VISIBLE);
        }
    }

    private void setupRecyclerView() {
        rvSavedPlants.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new PlantAdapter(null, this::showPlantDetails, position -> viewModel.removeSavedPlant(position));
        rvSavedPlants.setAdapter(adapter);

        ItemTouchHelper.SimpleCallback swipeCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getBindingAdapterPosition();
                adapter.revealDelete(position, -200f);
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY, int actionState, boolean isCurrentlyActive) {
                if (viewHolder instanceof PlantAdapter.ViewHolder) {
                    float maxSwipe = -200f;
                    float translationX = Math.max(dX, maxSwipe);
                    PlantAdapter.ViewHolder holder = (PlantAdapter.ViewHolder) viewHolder;
                    holder.deleteLayout.setVisibility(View.VISIBLE);
                    holder.mainLayout.setTranslationX(translationX);
                }
            }
        };
        new ItemTouchHelper(swipeCallback).attachToRecyclerView(rvSavedPlants);

        viewModel.getSavedPlants().observe(getViewLifecycleOwner(), plants -> {
            if (plants != null && !plants.isEmpty()) {
                tvEmpty.setVisibility(View.GONE);
                rvSavedPlants.setVisibility(View.VISIBLE);
                adapter.updateList(plants);
            } else {
                tvEmpty.setVisibility(View.VISIBLE);
                rvSavedPlants.setVisibility(View.GONE);
            }
        });
    }

    private void showPlantDetails(SavedPlant plant) {
        boolean isRuApp = "Russian".equals(currentAppLanguage);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_plant_details, null);
        ImageView ivPlant = dialogView.findViewById(R.id.ivPlantDetail);
        TextView tvTitle = dialogView.findViewById(R.id.tvPlantDetailTitle);
        TextView tvRegion = dialogView.findViewById(R.id.tvPlantDetailRegion);
        TextView tvAnalysis = dialogView.findViewById(R.id.tvPlantDetailAnalysis);
        Button btnDiscuss = dialogView.findViewById(R.id.btnDiscussPlant);
        Button btnListen = dialogView.findViewById(R.id.btnListenPlant);

        String imagePath = plant.getImagePath();
        if (imagePath != null && !imagePath.startsWith("http")) {
            Glide.with(this).load(new File(imagePath)).into(ivPlant);
        } else {
            Glide.with(this).load(imagePath).into(ivPlant);
        }

        tvTitle.setText(isRuApp ? "Детали растения" : "Plant Details");
        tvRegion.setText((isRuApp ? "Регион: " : "Region: ") + plant.getRegion());
        if (plant.getAnalysis() != null) {
            tvAnalysis.setText(Html.fromHtml(plant.getAnalysis(), Html.FROM_HTML_MODE_LEGACY));
        }

        btnDiscuss.setText(isRuApp ? "Обсудить" : "Discuss");
        btnListen.setText(isRuApp ? "Прослушать" : "Listen");

        final AlertDialog dialog = new AlertDialog.Builder(getContext(), android.R.style.Theme_DeviceDefault_Light_NoActionBar_Fullscreen)
                .setView(dialogView)
                .create();

        btnDiscuss.setOnClickListener(v -> {
            String prefix = isRuApp ? "Анализ для " : "Analysis for ";
            String regionPrefix = isRuApp ? " (Регион: " : " (Region: ";
            viewModel.setLatestAnalysisForPlant(prefix + plant.getName() + regionPrefix + plant.getRegion() + "): " + plant.getAnalysis(), plant);
            if (getActivity() instanceof MainPageActivity) {
                ((MainPageActivity) getActivity()).switchToTab(3);
            }
            stopAudio();
            dialog.dismiss();
        });

        btnListen.setOnClickListener(v -> {
            Toast.makeText(getContext(), isRuApp ? "Генерация голоса..." : "Generating voice...", Toast.LENGTH_SHORT).show();
            speakWithGoogleCloud(plant.getAnalysis(), plant.getLanguage());
        });

        dialogView.findViewById(R.id.btnCloseDetail).setOnClickListener(v -> {
            stopAudio();
            dialog.dismiss();
        });
        dialog.setOnDismissListener(d -> stopAudio());
        dialog.show();
    }

    private void speakWithGoogleCloud(String text, String language) {
        String langCode = "en-US";
        String voiceName = "en-US-Wavenet-C";
        if (Pattern.compile("[\\u0530-\\u058F]").matcher(text).find() || "Armenian".equalsIgnoreCase(language)) {
            langCode = "hy-AM";
            voiceName = "hy-AM-Standard-A";
        } else if (Pattern.compile("[\\u0400-\\u04FF]").matcher(text).find() || "Russian".equalsIgnoreCase(language)) {
            langCode = "ru-RU";
            voiceName = "ru-RU-Wavenet-C";
        }

        try {
            JSONObject json = new JSONObject();
            JSONObject input = new JSONObject();
            String cleanText = Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY).toString().replaceAll("[\\*#]", "");
            input.put("text", cleanText);
            json.put("input", input);
            JSONObject voice = new JSONObject();
            voice.put("languageCode", langCode);
            voice.put("name", voiceName);
            json.put("voice", voice);
            JSONObject audioConfig = new JSONObject();
            audioConfig.put("audioEncoding", "MP3");
            json.put("audioConfig", audioConfig);

            RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json; charset=utf-8"));
            Request request = new Request.Builder()
                    .url("https://texttospeech.googleapis.com/v1/text:synthesize?key=" + GOOGLE_CLOUD_TTS_API_KEY)
                    .post(body)
                    .build();

            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    if (isAdded()) {
                        requireActivity().runOnUiThread(() -> Toast.makeText(getContext(), "TTS Error", Toast.LENGTH_SHORT).show());
                    }
                }
                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    String res = response.body().string();
                    try {
                        JSONObject obj = new JSONObject(res);
                        if (obj.has("audioContent")) {
                            playAudio(obj.getString("audioContent"));
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void playAudio(String base64Audio) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> {
            try {
                byte[] audioData = Base64.decode(base64Audio, Base64.DEFAULT);
                File tempMp3 = File.createTempFile("tts_audio_plant", "mp3", requireContext().getCacheDir());
                tempMp3.deleteOnExit();
                FileOutputStream fos = new FileOutputStream(tempMp3);
                fos.write(audioData);
                fos.close();
                stopAudio();
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build());
                mediaPlayer.setDataSource(tempMp3.getPath());
                mediaPlayer.prepare();
                mediaPlayer.start();
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
    }

    private void stopAudio() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception e) { }
            mediaPlayer = null;
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext());
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(viewFinder.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();
                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;
                cameraProvider.unbindAll();
                camera = cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);
            } catch (Exception e) {
                Log.e(TAG, "Binding failed", e);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void takePhoto() {
        if (imageCapture == null) return;
        pbLoading.setVisibility(View.VISIBLE);
        btnCapture.setEnabled(false);

        imageCapture.takePicture(ContextCompat.getMainExecutor(requireContext()), new ImageCapture.OnImageCapturedCallback() {
            @Override
            public void onCaptureSuccess(@NonNull androidx.camera.core.ImageProxy image) {
                Bitmap bitmap = imageProxyToBitmap(image);
                image.close();
                requireActivity().runOnUiThread(() -> {
                    pbLoading.setVisibility(View.GONE);
                    btnCapture.setEnabled(true);
                    if (bitmap != null) showNameInputDialog(bitmap);
                    else Toast.makeText(getContext(), "Failed to process image", Toast.LENGTH_SHORT).show();
                });
            }
            @Override
            public void onError(@NonNull ImageCaptureException e) {
                requireActivity().runOnUiThread(() -> {
                    pbLoading.setVisibility(View.GONE);
                    btnCapture.setEnabled(true);
                    Toast.makeText(getContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private Bitmap imageProxyToBitmap(androidx.camera.core.ImageProxy image) {
        ByteBuffer buffer = image.getPlanes()[0].getBuffer();
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        if (image.getImageInfo().getRotationDegrees() != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(image.getImageInfo().getRotationDegrees());
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        }
        return bitmap;
    }

    private void processImageUri(Uri uri) {
        try {
            InputStream is = requireContext().getContentResolver().openInputStream(uri);
            Bitmap bitmap = BitmapFactory.decodeStream(is);
            if (bitmap != null) showNameInputDialog(bitmap);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showNameInputDialog(Bitmap bitmap) {
        if (!isAdded()) return;
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_plant_name_input, null);
        TextView tvDialogTitle = dialogView.findViewById(R.id.tvDialogTitle);
        TextView tvSelectLanguageLabel = dialogView.findViewById(R.id.tvSelectLanguageLabel);
        TextView tvPlantNameLabel = dialogView.findViewById(R.id.tvPlantNameLabel);
        TextView tvProblemLabel = dialogView.findViewById(R.id.tvProblemLabel);
        TextView tvSelectRegionLabel = dialogView.findViewById(R.id.tvSelectRegionLabel);
        EditText etPlantName = dialogView.findViewById(R.id.etPlantName);
        EditText etPlantProblem = dialogView.findViewById(R.id.etPlantProblem);
        AutoCompleteTextView spRegion = dialogView.findViewById(R.id.spRegion);
        RadioGroup rgLanguage = dialogView.findViewById(R.id.rgLanguagePlant);
        RadioButton rbEnglish = dialogView.findViewById(R.id.rbEnglishPlant);
        RadioButton rbRussian = dialogView.findViewById(R.id.rbRussianPlant);
        Button btnSave = dialogView.findViewById(R.id.btnSave);
        Button btnCancel = dialogView.findViewById(R.id.btnCancel);

        Runnable updateUI = () -> {
            boolean isRu = rbRussian.isChecked();
            if (tvDialogTitle != null) tvDialogTitle.setText(isRu ? "Информация о растении" : "Crop & Plant Analysis");
            if (tvSelectLanguageLabel != null) tvSelectLanguageLabel.setText(isRu ? "Выберите язык:" : "Select Language:");
            if (tvPlantNameLabel != null) tvPlantNameLabel.setText(isRu ? "Название растения:" : "Crop / Plant Name:");
            if (tvProblemLabel != null) tvProblemLabel.setText(isRu ? "Опишите проблему (опционально):" : "Describe Problem (Optional):");
            if (tvSelectRegionLabel != null) tvSelectRegionLabel.setText(isRu ? "Выберите регион:" : "Select Region:");
            etPlantName.setHint(isRu ? "например, Помидор, Яблоко..." : "e.g. Tomato, Apple, Wheat...");
            etPlantProblem.setHint(isRu ? "например, Желтые листья..." : "e.g. Yellow leaves, spots...");
            spRegion.setHint(isRu ? "Выберите регион" : "Select Region");
            btnSave.setText(isRu ? "Анализировать" : "Analyze with AI");
            btnCancel.setText(isRu ? "Отмена" : "Cancel");
            String[] regions = isRu ? ARMENIAN_REGIONS_RU : ARMENIAN_REGIONS_EN;
            ArrayAdapter<String> regionAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, regions);
            spRegion.setAdapter(regionAdapter);
        };

        if ("Russian".equals(currentAppLanguage)) rbRussian.setChecked(true);
        else rbEnglish.setChecked(true);
        updateUI.run();
        rgLanguage.setOnCheckedChangeListener((group, checkedId) -> updateUI.run());

        final AlertDialog dialog = new AlertDialog.Builder(requireContext()).setView(dialogView).setCancelable(false).create();
        btnSave.setOnClickListener(v -> {
            String name = etPlantName.getText().toString().trim();
            boolean isRu = rbRussian.isChecked();
            if (name.isEmpty()) name = isRu ? "Мое растение" : "My Plant";
            String problem = etPlantProblem.getText().toString().trim();
            String region = spRegion.getText().toString().trim();
            if (region.isEmpty()) region = isRu ? "Ереван" : "Yerevan";
            String selectedLang = isRu ? "Russian" : "English";
            dialog.dismiss();
            pbLoading.setVisibility(View.VISIBLE);
            analyzeImage(bitmap, name, problem, region, selectedLang);
        });
        btnCancel.setOnClickListener(v -> {
            dialog.dismiss();
            pbLoading.setVisibility(View.GONE);
            btnCapture.setEnabled(true);
        });
        dialog.show();
    }

    private void analyzeImage(Bitmap bitmap, String plantName, String problem, String region, String language) {
        File photoFile = new File(requireContext().getFilesDir(), "plant_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream out = new FileOutputStream(photoFile)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
        } catch (IOException e) {
            e.printStackTrace();
            pbLoading.setVisibility(View.GONE);
            return;
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 50, baos); 
        byte[] imageBytes = baos.toByteArray();
        String base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP);

        try {
            JSONObject json = new JSONObject();
            JSONArray contents = new JSONArray();
            JSONObject content = new JSONObject();
            JSONArray parts = new JSONArray();
            String prompt = String.format("Identify this plant: %s. Region: %s. Problem: %s. " +
                    "Provide a professional, concise analysis in %s. Cover: 1. Identification, " +
                    "2. Health Status, 3. Brief Actionable Advice. Keep it direct and avoid long explanations. " +
                    "Plain text only, no HTML.", plantName, region, problem.isEmpty() ? "None" : problem, language);
            parts.put(new JSONObject().put("text", prompt));
            parts.put(new JSONObject().put("inline_data", new JSONObject().put("mime_type", "image/jpeg").put("data", base64Image)));
            content.put("parts", parts);
            contents.put(content);
            json.put("contents", contents);

            RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json; charset=utf-8"));
            Request request = new Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + GEMINI_API_KEY)
                    .post(body)
                    .build();

            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    if (isAdded()) requireActivity().runOnUiThread(() -> {
                        pbLoading.setVisibility(View.GONE);
                        Toast.makeText(getContext(), "Network Error", Toast.LENGTH_SHORT).show();
                    });
                }
                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    String resStr = response.body() != null ? response.body().string() : "";
                    if (isAdded()) requireActivity().runOnUiThread(() -> {
                        pbLoading.setVisibility(View.GONE);
                        if (!response.isSuccessful()) {
                            Log.e(TAG, "Error: " + resStr);
                            Toast.makeText(getContext(), response.code() == 429 ? "Rate limit exceeded. Wait 1 min." : "AI Error " + response.code(), Toast.LENGTH_SHORT).show();
                            return;
                        }
                        try {
                            JSONObject resJson = new JSONObject(resStr);
                            String answer = resJson.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
                            String dateStr = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date());
                            SavedPlant plant = new SavedPlant(plantName, answer, photoFile.getAbsolutePath(), dateStr, region, language);
                            viewModel.addSavedPlant(plant);
                            showCamera(false);
                        } catch (Exception e) { e.printStackTrace(); }
                    });
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
            pbLoading.setVisibility(View.GONE);
        }
    }

    private boolean allPermissionsGranted() {
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(requireContext(), permission) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) cameraExecutor.shutdown();
        stopAudio();
    }
}
