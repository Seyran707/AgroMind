package seyran.meliqyan.agromind;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class MapFragment extends Fragment implements OnMapReadyCallback {

    private GoogleMap mMap;
    private SharedViewModel viewModel;
    private final String GROQ_API_KEY = BuildConfig.GROQ_API_KEY;
    private final String GOOGLE_CLOUD_TTS_API_KEY = BuildConfig.GOOGLE_CLOUD_TTS_API_KEY;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;

    private static final String[] FRUITS_EN = {"Apple", "Apricot", "Peach", "Pear", "Plum", "Cherry", "Grape", "Walnut", "Hazelnut", "Strawberry", "Raspberry", "Blackberry", "Blueberry", "Watermelon", "Melon", "Fig", "Pomegranate"};
    private static final String[] VEGETABLES_EN = {"Tomato", "Cucumber", "Pepper", "Eggplant", "Potato", "Onion", "Garlic", "Cabbage", "Corn", "Beet", "Carrot", "Spinach", "Lettuce", "Broccoli", "Cauliflower", "Radish"};
    private static final String[] FRUITS_RU = {"Яблоко", "Абрикос", "Персик", "Груша", "Слива", "Вишня", "Виноград", "Грецкий орех", "Фундук", "Клубника", "Малина", "Ежевика", "Черника", "Арбуз", "Дыня", "Инжир", "Гранат"};
    private static final String[] VEGETABLES_RU = {"Помидор", "Огурец", "Перец", "Баклажан", "Картофель", "Лук", "Чеснок", "Капуста", "Кукуруза", "Свекла", "Морковь", "Шпинат", "Салат", "Брокколи", "Цветная капуста", "Редиска"};

    private String currentLanguage = "English";
    private MediaPlayer mediaPlayer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_map, container, false);
        viewModel = new ViewModelProvider(requireActivity()).get(SharedViewModel.class);

        SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager().findFragmentById(R.id.googleMapView);
        if (mapFragment == null) {
            mapFragment = SupportMapFragment.newInstance();
            getChildFragmentManager().beginTransaction().replace(R.id.googleMapView, mapFragment).commit();
        }
        mapFragment.getMapAsync(this);

        SearchView searchView = view.findViewById(R.id.searchView);
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                searchLocation(query);
                return false;
            }
            @Override public boolean onQueryTextChange(String newText) { return false; }
        });

        viewModel.getAppLanguage().observe(getViewLifecycleOwner(), lang -> {
            currentLanguage = lang;
            if (searchView != null) {
                searchView.setQueryHint(lang.equals("Russian") ? "Поиск места..." : "Search location...");
            }
        });

        return view;
    }

    private void searchLocation(String locationName) {
        Geocoder geocoder = new Geocoder(requireContext(), Locale.getDefault());
        try {
            List<Address> addressList = geocoder.getFromLocationName(locationName, 1);
            if (addressList != null && !addressList.isEmpty()) {
                Address address = addressList.get(0);
                LatLng latLng = new LatLng(address.getLatitude(), address.getLongitude());
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 18.0f));
            } else {
                Toast.makeText(getContext(), currentLanguage.equals("Russian") ? "Место не найдено" : "Location not found", Toast.LENGTH_SHORT).show();
            }
        } catch (IOException e) { e.printStackTrace(); }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        LatLng armenia = new LatLng(40.1872, 44.5152);
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(armenia, 8.5f));
        mMap.setPadding(0, 250, 0, 0);

        enableMyLocation();

        viewModel.getSelectedLocation().observe(getViewLifecycleOwner(), location -> {
            if (location != null) {
                LatLng point = new LatLng(location.getLatitude(), location.getLongitude());
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(point, 18.0f));
                viewModel.clearSelectedLocation();
            }
        });

        viewModel.getLocations().observe(getViewLifecycleOwner(), this::updateMarkers);
        mMap.setOnMapClickListener(this::showCropAnalysisDialog);
    }

    private void enableMyLocation() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            if (mMap != null) {
                mMap.setMyLocationEnabled(true);
                mMap.getUiSettings().setMyLocationButtonEnabled(true);
            }
        } else {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation();
            }
        }
    }

    private void updateMarkers(List<SavedLocation> locations) {
        if (mMap == null) return;
        mMap.clear();
        for (SavedLocation loc : locations) {
            mMap.addMarker(new MarkerOptions()
                    .position(new LatLng(loc.getLatitude(), loc.getLongitude()))
                    .title(loc.getName())
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
        }
    }

    private void showCropAnalysisDialog(LatLng p) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_crop_analysis, null);
        AlertDialog dialog = new AlertDialog.Builder(getContext()).setView(dialogView).create();

        TextView tvTitle = dialogView.findViewById(R.id.tvMapDialogTitle);
        TextView tvLangLabel = dialogView.findViewById(R.id.tvMapSelectLangLabel);
        TextView tvCategoryLabel = dialogView.findViewById(R.id.tvMapSelectCategoryLabel);
        TextView tvCropLabel = dialogView.findViewById(R.id.tvMapCropNameLabel);
        
        RadioGroup rgLanguage = dialogView.findViewById(R.id.rgLanguage);
        RadioGroup rgCategory = dialogView.findViewById(R.id.rgCategory);
        RadioButton rbFruit = dialogView.findViewById(R.id.rbFruit);
        RadioButton rbVegetable = dialogView.findViewById(R.id.rbVegetable);
        RadioButton rbEn = dialogView.findViewById(R.id.rbEnglish);
        RadioButton rbRu = dialogView.findViewById(R.id.rbRussian);
        
        AutoCompleteTextView etCropName = dialogView.findViewById(R.id.etCropName);
        Button btnAnalyze = dialogView.findViewById(R.id.btnAnalyze);

        if (currentLanguage.equals("Russian")) rbRu.setChecked(true);
        else rbEn.setChecked(true);

        final Runnable updateTranslations = () -> {
            boolean isRussian = rgLanguage.getCheckedRadioButtonId() == R.id.rbRussian;
            boolean isFruit = rgCategory.getCheckedRadioButtonId() == R.id.rbFruit;
            
            if (isRussian) {
                tvTitle.setText("Анализ урожая");
                tvLangLabel.setText("Выберите язык:");
                tvCategoryLabel.setText("Выберите категорию:");
                rbFruit.setText("Фрукты");
                rbVegetable.setText("Овощи");
                tvCropLabel.setText("Название культуры:");
                etCropName.setHint("Введите или выберите...");
                btnAnalyze.setText("Анализировать с AI");
            } else {
                tvTitle.setText("Crop Analysis");
                tvLangLabel.setText("Select Language:");
                tvCategoryLabel.setText("Select Category:");
                rbFruit.setText("Fruit");
                rbVegetable.setText("Vegetable");
                tvCropLabel.setText("Crop Name:");
                etCropName.setHint("Type or select a crop...");
                btnAnalyze.setText("Analyze with AI");
            }

            String[] crops;
            if (isRussian) crops = isFruit ? FRUITS_RU : VEGETABLES_RU;
            else crops = isFruit ? FRUITS_EN : VEGETABLES_EN;

            ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, crops);
            etCropName.setAdapter(adapter);
        };

        updateTranslations.run();
        rgCategory.setOnCheckedChangeListener((group, id) -> updateTranslations.run());
        rgLanguage.setOnCheckedChangeListener((group, id) -> updateTranslations.run());

        btnAnalyze.setOnClickListener(v -> {
            String cropName = etCropName.getText().toString().trim();
            boolean isRussian = rgLanguage.getCheckedRadioButtonId() == R.id.rbRussian;
            String language = isRussian ? "Russian" : "English";
            String category = isRussian ? (rgCategory.getCheckedRadioButtonId() == R.id.rbFruit ? "Фрукты" : "Овощи") 
                                       : (rgCategory.getCheckedRadioButtonId() == R.id.rbFruit ? "Fruit" : "Vegetable");

            if (!cropName.isEmpty()) analyzeCropLocation(cropName, category, language, p, dialog);
            else Toast.makeText(getContext(), isRussian ? "Введите название культуры" : "Please enter the crop name", Toast.LENGTH_SHORT).show();
        });
        dialog.show();
    }

    private void analyzeCropLocation(String crop, String category, String language, LatLng p, AlertDialog dialog) {
        boolean isRussian = "Russian".equals(language);
        Toast.makeText(getContext(), isRussian ? "AI анализирует..." : "AI is analyzing...", Toast.LENGTH_LONG).show();

        String regionName = "this location";
        Geocoder geocoder = new Geocoder(requireContext(), Locale.getDefault());
        try {
            List<Address> addresses = geocoder.getFromLocation(p.latitude, p.longitude, 1);
            if (addresses != null && !addresses.isEmpty()) {
                String adminArea = addresses.get(0).getAdminArea();
                if (adminArea != null) regionName = adminArea;
            }
        } catch (IOException e) { e.printStackTrace(); }

        String regionalData = "ARMENIA DETAILED DATA:\n" +
                "Aragatsotn: Climate: Spring: cool/windy, Summer: warm (high cool), Autumn: mild/sunny, Winter: cold/snowy (Aparan/Aragats). pH: 6.5–7.5\n" +
                "Ararat: Climate: Spring: fast warming, Summer: very hot/dry (+35C+), Autumn: long/warm, Winter: mild. pH: 7.0–8.5\n" +
                "Armavir: Climate: Spring: warm/sunny, Summer: very hot/dry, Autumn: warm/favorable, Winter: mild/fog. pH: 7.2–8.5\n" +
                "Gegharkunik: Climate: Spring: long/cool, Summer: mild (Sevan), Autumn: cold evenings, Winter: long/severe cold. pH: 5.5–7.0\n" +
                "Lori: Climate: Spring: humid/green, Summer: cool/rainy, Autumn: foggy/rainy, Winter: cold/heavy snow. pH: 5.0–6.8\n" +
                "Kotayk: Climate: Spring: variable, Summer: warm (not too hot), Autumn: mild, Winter: cold/snowy (Tsaghkadzor). pH: 6.0–7.5\n" +
                "Shirak: Climate: Spring: cold/windy, Summer: short/cool, Autumn: fast cooling, Winter: very cold (-30C). pH: 6.0–7.2\n" +
                "Syunik: Climate: Spring: diverse, Summer: cool (Sisian) or hot (Meghri), Autumn: long/sunny, Winter: snowy. pH: 6.0–8.0\n" +
                "Tavush: Climate: Spring: humid/rainy, Summer: warm/green, Autumn: mild/foggy, Winter: mild. pH: 5.0–6.5\n" +
                "Vayots Dzor: Climate: Spring: windy/variable, Summer: dry/sunny, Autumn: warm/colorful, Winter: cold (not severe). pH: 6.5–8.0\n" +
                "Yerevan: Climate: Spring: warming, Summer: very hot/dry, Autumn: long/sunny, Winter: mild. pH: 7.0–8.2";

        OkHttpClient client = new OkHttpClient();
        try {
            JSONObject jsonRequest = new JSONObject();
            jsonRequest.put("model", "llama-3.1-8b-instant");
            JSONArray messages = new JSONArray();
            messages.put(new JSONObject().put("role", "system").put("content", "You are an expert agronomist. Use Armenian regional data: " + regionalData + ". Respond strictly in " + language + " language. Provide response in plain text format without any HTML tags."));
            
            String prompt;
            if (isRussian) {
                prompt = String.format(Locale.US, "Проанализируй выращивание %s в регионе %s. Структура ответа:\n" +
                        "1. Текущие условия: Опиши климат и pH почвы для %s.\n" +
                        "2. Пригодность: Благоприятно? (Да/Нет) и краткое почему.\n" +
                        "3. Рекомендация: Если НЕТ, предложи лучший регион Армении из данных И ОПИШИ ЕГО Климат и pH. Если ДА, предложи конкретный сорт.\n" +
                        "Будь краток. Максимум 100 слов. ОТВЕЧАЙ ТОЛЬКО НА РУССКОМ.", crop, regionName, regionName);
            } else {
                prompt = String.format(Locale.US, "Analyze %s in %s. Structure:\n" +
                        "1. Current Conditions: Describe climate and soil pH for %s.\n" +
                        "2. Suitability: Favorable? (Yes/No) and brief why.\n" +
                        "3. Recommendation: If NO, suggest a better Armenian region and DESCRIBE ITS Climate and Soil pH from the data provided. If YES, suggest a specific variety.\n" +
                        "Be concise. Max 100 words. RESPOND ONLY IN ENGLISH.", crop, regionName, regionName);
            }

            messages.put(new JSONObject().put("role", "user").put("content", prompt));
            jsonRequest.put("messages", messages);

            RequestBody body = RequestBody.create(jsonRequest.toString(), MediaType.parse("application/json; charset=utf-8"));
            Request request = new Request.Builder().url("https://api.groq.com/openai/v1/chat/completions").post(body).addHeader("Authorization", "Bearer " + GROQ_API_KEY).build();

            client.newCall(request).enqueue(new Callback() {
                @Override public void onFailure(Call call, IOException e) {
                    if (isAdded()) requireActivity().runOnUiThread(() -> Toast.makeText(getContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }
                @Override public void onResponse(Call call, Response response) throws IOException {
                    String res = response.body().string();
                    try {
                        JSONObject obj = new JSONObject(res);
                        String answer = obj.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                        if (isAdded()) requireActivity().runOnUiThread(() -> {
                            dialog.dismiss();
                            SavedLocation newLoc = new SavedLocation(crop, p.latitude, p.longitude, answer, language);
                            viewModel.addLocation(newLoc);
                            showResultDialog(newLoc);
                        });
                    } catch (Exception e) { e.printStackTrace(); }
                }
            });
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void showResultDialog(SavedLocation location) {
        String crop = location.getName();
        String result = location.getAnalysis();
        boolean isRussian = "Russian".equals(location.getLanguage());
        
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle(isRussian ? "Результат AI анализа" : "AI Analysis Result")
                .setMessage(Html.fromHtml(result, Html.FROM_HTML_MODE_LEGACY))
                .setPositiveButton("OK", null)
                .setNeutralButton(isRussian ? "Обсудить" : "Discuss", (dialog, which) -> {
                    viewModel.setLatestAnalysis((isRussian ? "Анализ для " : "Analysis for ") + crop + ": " + result, location);
                    ViewPager2 viewPager = getActivity().findViewById(R.id.viewPager);
                    if (viewPager != null) viewPager.setCurrentItem(3, true);
                })
                .setNegativeButton(isRussian ? "Прослушать" : "Listen", null); // Set later

        AlertDialog resultDialog = builder.create();
        resultDialog.show();

        resultDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
            Toast.makeText(getContext(), isRussian ? "Генерация голоса..." : "Generating voice...", Toast.LENGTH_SHORT).show();
            speakWithGoogleCloud(result, location.getLanguage());
        });
        
        resultDialog.setOnDismissListener(d -> stopAudio());
    }

    private void speakWithGoogleCloud(String text, String language) {
        OkHttpClient client = new OkHttpClient();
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

            client.newCall(request).enqueue(new Callback() {
                @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    if (isAdded()) {
                        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(getContext(), "TTS Error", Toast.LENGTH_SHORT).show());
                    }
                }
                @Override public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    String res = response.body().string();
                    try {
                        JSONObject obj = new JSONObject(res);
                        if (obj.has("audioContent")) {
                            playAudio(obj.getString("audioContent"));
                        }
                    } catch (Exception e) { e.printStackTrace(); }
                }
            });
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void playAudio(String base64Audio) {
        if (!isAdded()) return;
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                byte[] audioData = Base64.decode(base64Audio, Base64.DEFAULT);
                File tempMp3 = File.createTempFile("tts_audio_map", "mp3", requireContext().getCacheDir());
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
            } catch (IOException e) { e.printStackTrace(); }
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

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopAudio();
    }
}
