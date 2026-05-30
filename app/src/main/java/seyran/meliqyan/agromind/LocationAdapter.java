package seyran.meliqyan.agromind;
// a
import android.app.Activity;
import android.app.AlertDialog;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class LocationAdapter extends RecyclerView.Adapter<LocationAdapter.ViewHolder> {
    private List<SavedLocation> locations;
    private final OnItemClickListener listener;
    private final OnDeleteClickListener deleteListener;
    private final Set<Integer> revealedPositions = new HashSet<>();
    private MediaPlayer mediaPlayer;
    private SharedViewModel viewModel;
    
    private final String GOOGLE_CLOUD_TTS_API_KEY = BuildConfig.GOOGLE_CLOUD_TTS_API_KEY;

    public interface OnItemClickListener {
        void onItemClick(SavedLocation location);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(int position);
    }

    public LocationAdapter(List<SavedLocation> locations, OnItemClickListener listener, OnDeleteClickListener deleteListener, SharedViewModel viewModel) {
        this.locations = locations;
        this.listener = listener;
        this.deleteListener = deleteListener;
        this.viewModel = viewModel;
    }

    public void updateList(List<SavedLocation> newLocations) {
        this.locations = newLocations;
        revealedPositions.clear();
        notifyDataSetChanged();
    }

    public void revealDelete(int position) {
        revealedPositions.add(position);
        notifyItemChanged(position);
    }

    public void hideDelete(int position) {
        revealedPositions.remove(position);
        notifyItemChanged(position);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_location, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SavedLocation loc = locations.get(position);
        holder.tvName.setText(loc.getName());
        holder.tvCoords.setText(String.format(Locale.US, "Lat: %.4f, Lon: %.4f", loc.getLatitude(), loc.getLongitude()));
        
        if (revealedPositions.contains(position)) {
            holder.mainLayout.setTranslationX(-300f);
            holder.deleteLayout.setVisibility(View.VISIBLE);
        } else {
            holder.mainLayout.setTranslationX(0f);
            holder.deleteLayout.setVisibility(View.GONE);
        }

        holder.btnAnalysis.setOnClickListener(v -> {
            if (loc.getAnalysis() != null && !loc.getAnalysis().isEmpty()) {
                showCustomAnalysisDialog(v.getContext(), loc);
            }
        });

        holder.itemView.setOnClickListener(v -> {
            if (revealedPositions.contains(position)) {
                hideDelete(position);
            } else if (listener != null) {
                listener.onItemClick(loc);
            }
        });

        holder.deleteLayout.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDeleteClick(holder.getAdapterPosition());
            }
        });
    }

    private void showCustomAnalysisDialog(android.content.Context context, SavedLocation loc) {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_analysis_result, null);
        AlertDialog dialog = new AlertDialog.Builder(context).setView(dialogView).create();

        TextView tvTitle = dialogView.findViewById(R.id.tvAnalysisTitle);
        TextView tvContent = dialogView.findViewById(R.id.tvAnalysisContent);
        Button btnDiscuss = dialogView.findViewById(R.id.btnDiscussInChat);
        Button btnSpeak = dialogView.findViewById(R.id.btnSpeakAnalysis);
        Button btnClose = dialogView.findViewById(R.id.btnCloseAnalysis);

        String lang = viewModel.getAppLanguage().getValue();
        boolean isRu = "Russian".equals(lang);

        tvTitle.setText(loc.getName() + " - AI Analysis");
        tvContent.setText(Html.fromHtml(loc.getAnalysis(), Html.FROM_HTML_MODE_LEGACY));

        btnDiscuss.setText(isRu ? "Обсудить в AI чате" : "Discuss in AI Chat");
        btnSpeak.setText(isRu ? "Слушать" : "Listen");
        btnClose.setText(isRu ? "Закрыть" : "Close");

        btnDiscuss.setOnClickListener(v -> {
            viewModel.setLatestAnalysis((isRu ? "Анализ для сохраненного места " : "Analysis for saved location ") + loc.getName() + ": " + loc.getAnalysis(), loc);
            ViewPager2 viewPager = ((Activity) context).findViewById(R.id.viewPager);
            if (viewPager != null) viewPager.setCurrentItem(3, true);
            dialog.dismiss();
        });

        btnSpeak.setOnClickListener(v -> {
            Toast.makeText(context, isRu ? "Генерация голоса..." : "Generating voice...", Toast.LENGTH_SHORT).show();
            speakWithGoogleCloud(context, loc.getAnalysis(), loc.getLanguage());
        });

        btnClose.setOnClickListener(v -> {
            stopAudio();
            dialog.dismiss();
        });

        dialog.setOnDismissListener(d -> stopAudio());
        dialog.show();
    }

    private void speakWithGoogleCloud(android.content.Context context, String text, String language) {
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
            Request request = new Request.Builder().url("https://texttospeech.googleapis.com/v1/text:synthesize?key=" + GOOGLE_CLOUD_TTS_API_KEY).post(body).build();

            client.newCall(request).enqueue(new Callback() {
                @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(context, "TTS Error", Toast.LENGTH_SHORT).show());
                }
                @Override public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    String res = response.body().string();
                    try {
                        JSONObject obj = new JSONObject(res);
                        if (obj.has("audioContent")) playAudio(context, obj.getString("audioContent"));
                    } catch (Exception e) { e.printStackTrace(); }
                }
            });
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void playAudio(android.content.Context context, String base64Audio) {
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                byte[] audioData = Base64.decode(base64Audio, Base64.DEFAULT);
                File tempMp3 = File.createTempFile("tts_audio_loc", "mp3", context.getCacheDir());
                tempMp3.deleteOnExit();
                FileOutputStream fos = new FileOutputStream(tempMp3);
                fos.write(audioData);
                fos.close();
                stopAudio();
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build());
                mediaPlayer.setDataSource(tempMp3.getPath());
                mediaPlayer.prepare();
                mediaPlayer.start();
            } catch (IOException e) { e.printStackTrace(); }
        });
    }

    private void stopAudio() {
        if (mediaPlayer != null) {
            try { if (mediaPlayer.isPlaying()) mediaPlayer.stop(); mediaPlayer.release(); } catch (Exception e) { }
            mediaPlayer = null;
        }
    }

    @Override public int getItemCount() { return locations.size(); }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvCoords;
        ImageButton btnAnalysis;
        LinearLayout mainLayout, deleteLayout;
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvLocationName);
            tvCoords = itemView.findViewById(R.id.tvCoordinates);
            btnAnalysis = itemView.findViewById(R.id.btnShowAnalysis);
            mainLayout = itemView.findViewById(R.id.mainLayout);
            deleteLayout = itemView.findViewById(R.id.deleteLayout);
        }
    }
}
