package seyran.meliqyan.agromind;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.os.Bundle;
import android.text.Html;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.json.JSONObject;

import java.io.IOException;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class AIFragment extends Fragment {

    private EditText etQuestion;
    private TextView tvResponse, tvTitle;
    private SharedViewModel viewModel;
    private boolean isSessionActive = false;
    private String currentGreeting = "Hello: I am AgroMind AI. How can I help?";
    private String currentAppLanguage = "English";

    private final String GROQ_API_KEY = BuildConfig.GROQ_API_KEY;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_ai, container, false);

        tvTitle = view.findViewById(R.id.tvAITitle);
        etQuestion = view.findViewById(R.id.etQuestion);
        tvResponse = view.findViewById(R.id.tvResponse);
        FloatingActionButton btnSend = view.findViewById(R.id.btnSend);
        ImageButton btnHistory = view.findViewById(R.id.btnHistory);

        viewModel = new ViewModelProvider(requireActivity()).get(SharedViewModel.class);

        viewModel.getAppLanguage().observe(getViewLifecycleOwner(), lang -> {
            if (lang == null) return;
            this.currentAppLanguage = lang;
            boolean isRu = lang.equals("Russian");
            currentGreeting = isRu ? "Привет: Я AgroMind AI. Чем могу помочь?" : "Hello: I am AgroMind AI. How can I help?";
            
            if (tvTitle != null) tvTitle.setText(isRu ? "AI Помощник" : "AI Assistant");
            if (etQuestion != null) etQuestion.setHint(isRu ? "Задайте вопрос..." : "Ask a question...");
            
            if (!isSessionActive) {
                tvResponse.setText(currentGreeting);
            }
        });

        viewModel.getChatHistory().observe(getViewLifecycleOwner(), history -> {
            if (isSessionActive && history != null && !history.isEmpty()) {
                tvResponse.setText(Html.fromHtml(history, Html.FROM_HTML_MODE_LEGACY));
            } else if (!isSessionActive) {
                tvResponse.setText(currentGreeting);
            }
        });

        viewModel.getLatestAnalysis().observe(getViewLifecycleOwner(), analysis -> {
            if (analysis != null) {
                isSessionActive = true;
                String currentHistory = viewModel.getChatHistory().getValue();
                if (currentHistory == null || currentHistory.isEmpty()) {
                    viewModel.appendRawToChatHistory("<b>System:</b> " + analysis + "<br><br>");
                }
                viewModel.clearLatestAnalysis();
            }
        });

        btnSend.setOnClickListener(v -> {
            String question = etQuestion.getText().toString().trim();
            if (!question.isEmpty()) {
                isSessionActive = true;
                sendQuestionToAI(question);
            }
        });

        btnHistory.setOnClickListener(v -> showHistoryDialog());

        return view;
    }

    private void showHistoryDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_history_list, null);
        RecyclerView rvHistory = dialogView.findViewById(R.id.rvHistory);
        androidx.appcompat.widget.AppCompatButton btnClose = dialogView.findViewById(R.id.btnCloseHistory);
        TextView tvDialogTitle = dialogView.findViewById(R.id.tvHistoryDialogTitle);
        
        boolean isRu = currentAppLanguage.equals("Russian");
        if (tvDialogTitle != null) tvDialogTitle.setText(isRu ? "История чатов" : "Chat History");
        if (btnClose != null) btnClose.setText(isRu ? "Закрыть" : "Close");

        AlertDialog dialog = new AlertDialog.Builder(getContext(), android.R.style.Theme_DeviceDefault_Light_NoActionBar)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        rvHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        
        HistoryAdapter adapter = new HistoryAdapter(
            item -> {
                if (item.data == null) {
                    isSessionActive = false;
                    viewModel.startNewGeneralChat();
                    dialog.dismiss();
                    Toast.makeText(getContext(), isRu ? "Начат новый сеанс чата" : "Started new chat session", Toast.LENGTH_SHORT).show();
                } else if (item.data instanceof ChatSession) {
                    isSessionActive = true;
                    viewModel.selectGeneralChat((ChatSession) item.data);
                    dialog.dismiss();
                } else if (item.data instanceof SavedLocation) {
                    isSessionActive = true;
                    SavedLocation loc = (SavedLocation) item.data;
                    viewModel.setLatestAnalysis(loc.getAnalysis(), loc);
                    dialog.dismiss();
                } else if (item.data instanceof SavedPlant) {
                    isSessionActive = true;
                    SavedPlant plant = (SavedPlant) item.data;
                    viewModel.setLatestAnalysisForPlant(plant.getAnalysis(), plant);
                    dialog.dismiss();
                }
            },
            (position, item) -> {
                if (item.data instanceof ChatSession) {
                    List<ChatSession> generalChats = viewModel.getGeneralChats().getValue();
                    if (generalChats != null) {
                        int index = generalChats.indexOf(item.data);
                        if (index != -1) {
                            viewModel.removeGeneralChat(index);
                            refreshHistoryList(rvHistory);
                        }
                    }
                } else if (item.data instanceof SavedLocation) {
                    viewModel.clearLocationChat((SavedLocation) item.data);
                    refreshHistoryList(rvHistory);
                    if (isSessionActive) {
                        viewModel.clearChatHistoryOnExit();
                        isSessionActive = false;
                    }
                } else if (item.data instanceof SavedPlant) {
                    viewModel.clearPlantChat((SavedPlant) item.data);
                    refreshHistoryList(rvHistory);
                    if (isSessionActive) {
                        viewModel.clearChatHistoryOnExit();
                        isSessionActive = false;
                    }
                }
            }
        );

        rvHistory.setAdapter(adapter);
        refreshHistoryList(rvHistory);

        ItemTouchHelper.SimpleCallback swipeCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public int getSwipeDirs(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
                int position = viewHolder.getBindingAdapterPosition();
                if (adapter.getItemViewType(position) != HistoryAdapter.TYPE_ITEM) {
                    return 0;
                }
                return super.getSwipeDirs(recyclerView, viewHolder);
            }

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
                if (viewHolder instanceof HistoryAdapter.ItemViewHolder) {
                    int position = viewHolder.getBindingAdapterPosition();
                    if (adapter.getItemViewType(position) == HistoryAdapter.TYPE_ITEM) {
                        float maxSwipe = -200f;
                        float translationX = Math.max(dX, maxSwipe);
                        HistoryAdapter.ItemViewHolder holder = (HistoryAdapter.ItemViewHolder) viewHolder;
                        holder.deleteLayout.setVisibility(View.VISIBLE);
                        holder.mainLayout.setTranslationX(translationX);
                    }
                }
            }
        };
        new ItemTouchHelper(swipeCallback).attachToRecyclerView(rvHistory);

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void refreshHistoryList(RecyclerView rv) {
        HistoryAdapter adapter = (HistoryAdapter) rv.getAdapter();
        if (adapter != null) {
            List<HistoryAdapter.HistoryItem> items = HistoryAdapter.buildList(
                viewModel.getGeneralChats().getValue(),
                viewModel.getLocations().getValue(),
                viewModel.getSavedPlants().getValue()
            );
            adapter.setItems(items);
        }
    }

    private void sendQuestionToAI(String question) {
        viewModel.addToChatHistory("You", question);
        
        String currentHistory = viewModel.getChatHistory().getValue();
        if (currentHistory == null) currentHistory = "";
        
        String thinking = currentAppLanguage.equals("Russian") ? "<i>Thinking...</i>" : "<i>Thinking...</i>";
        tvResponse.setText(Html.fromHtml(currentHistory + "<b>You:</b> " + question + "<br><br>" + thinking, Html.FROM_HTML_MODE_LEGACY));
        etQuestion.setText("");

        OkHttpClient client = new OkHttpClient();
        String systemInstruction = "You are a professional agronomist. Provide a concise response. Respond strictly in " + currentAppLanguage + ". Use bullet points. Do not use any HTML tags.";

        try {
            JSONObject json = new JSONObject();
            json.put("model", "llama-3.1-8b-instant");
            org.json.JSONArray messages = new org.json.JSONArray();
            messages.put(new JSONObject().put("role", "system").put("content", systemInstruction));
            messages.put(new JSONObject().put("role", "user").put("content", "Chat history: " + currentHistory + "\n\nNew Question: " + question));
            json.put("messages", messages);

            RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json; charset=utf-8"));
            Request request = new Request.Builder()
                    .url("https://api.groq.com/openai/v1/chat/completions")
                    .post(body)
                    .addHeader("Authorization", "Bearer " + GROQ_API_KEY)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    Activity activity = getActivity();
                    if (isAdded() && activity != null) {
                        activity.runOnUiThread(() -> tvResponse.setText("Error: " + e.getMessage()));
                    }
                }
                @Override public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if (response.body() == null) return;
                    String res = response.body().string();
                    try {
                        JSONObject obj = new JSONObject(res);
                        if (obj.has("choices")) {
                            String answer = obj.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                            Activity activity = getActivity();
                            if (isAdded() && activity != null) {
                                activity.runOnUiThread(() -> {
                                    String cleanAnswer = Html.fromHtml(answer, Html.FROM_HTML_MODE_LEGACY).toString();
                                    viewModel.addToChatHistory("AI", cleanAnswer);
                                });
                            }
                        }
                    } catch (Exception e) { 
                        Log.e("GroqError", res); 
                    }
                }
            });
        } catch (Exception e) { 
            e.printStackTrace(); 
        }
    }
}
