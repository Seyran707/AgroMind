package seyran.meliqyan.agromind;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SharedViewModel extends AndroidViewModel {
    private static final String PREFS_NAME = "AgroMindPrefs";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String TAG = "SharedViewModel";
    
    private final MutableLiveData<List<SavedLocation>> locations = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<ChatSession>> generalChats = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<SavedPlant>> savedPlants = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<SavedLocation> selectedLocation = new MutableLiveData<>();
    
    private final MutableLiveData<String> latestAnalysis = new MutableLiveData<>();
    private final StringBuilder chatHistory = new StringBuilder();
    private final MutableLiveData<String> chatHistoryLiveData = new MutableLiveData<>("");
    private final MutableLiveData<String> appLanguage = new MutableLiveData<>("English");
    private final MutableLiveData<Boolean> darkMode = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isChatActive = new MutableLiveData<>(false);

    private final MutableLiveData<String> userName = new MutableLiveData<>("");
    private final MutableLiveData<String> profilePicUrl = new MutableLiveData<>("");
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();
    
    private SavedLocation currentChatLocation = null;
    private SavedPlant currentChatPlant = null;
    private ChatSession currentGeneralChat = null;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseStorage storage = FirebaseStorage.getInstance();
    private final SharedPreferences sharedPreferences;

    public SharedViewModel(@NonNull Application application) {
        super(application);
        sharedPreferences = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        
        boolean isDark = sharedPreferences.getBoolean(KEY_DARK_MODE, false);
        darkMode.setValue(isDark);
        
        loadDataForCurrentUser();
    }

    private DocumentReference getUserDoc() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = (user != null) ? user.getUid() : "guest";
        return db.collection("users").document(uid);
    }

    private CollectionReference getUserDataCollection(String subCollection) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = (user != null) ? user.getUid() : "guest";
        return db.collection("users").document(uid).collection(subCollection);
    }

    private StorageReference getUserStorageDir(String dir) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = (user != null) ? user.getUid() : "guest";
        return storage.getReference().child("users").child(uid).child(dir);
    }

    public void loadDataForCurrentUser() {
        loadLocations();
        loadGeneralChats();
        loadSavedPlants();
        loadUserProfile();
    }


    public LiveData<String> getUserName() { return userName; }
    public LiveData<String> getProfilePicUrl() { return profilePicUrl; }
    public LiveData<Boolean> getDarkMode() { return darkMode; }
    public LiveData<String> getAppLanguage() { return appLanguage; }
    public LiveData<String> getToastMessage() { return toastMessage; }
    public LiveData<Boolean> getIsChatActive() { return isChatActive; }

    public void setUserName(String name) {
        userName.setValue(name);
        updateUserData("displayName", name);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(name).build());
    }

    public void updateProfilePic(Uri uri) {
        StorageReference ref = getUserStorageDir("profile").child("avatar.jpg");
        ref.putFile(uri).addOnSuccessListener(taskSnapshot -> {
            ref.getDownloadUrl().addOnSuccessListener(downloadUri -> {
                String url = downloadUri.toString();
                profilePicUrl.setValue(url);
                updateUserData("photoUrl", url);
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                if (user != null) user.updateProfile(new UserProfileChangeRequest.Builder().setPhotoUri(Uri.parse(url)).build());
                toastMessage.setValue("Profile picture updated!");
            });
        }).addOnFailureListener(e -> Log.e(TAG, "Profile pic upload failed", e));
    }

    private void updateUserData(String field, Object value) {
        Map<String, Object> data = new HashMap<>();
        data.put(field, value);
        getUserDoc().set(data, SetOptions.merge()).addOnFailureListener(e -> Log.e(TAG, "User data update failed", e));
    }

    private void loadUserProfile() {
        getUserDoc().get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                if (doc.contains("displayName")) userName.setValue(doc.getString("displayName"));
                if (doc.contains("photoUrl")) profilePicUrl.setValue(doc.getString("photoUrl"));
                if (doc.contains("darkMode")) {
                    boolean isDark = doc.getBoolean("darkMode");
                    darkMode.setValue(isDark);
                    sharedPreferences.edit().putBoolean(KEY_DARK_MODE, isDark).apply();
                }
                if (doc.contains("appLanguage")) appLanguage.setValue(doc.getString("appLanguage"));
            }
        }).addOnFailureListener(e -> Log.e(TAG, "Profile load failed", e));
    }

    public void setDarkMode(boolean isDark) {
        darkMode.setValue(isDark);
        sharedPreferences.edit().putBoolean(KEY_DARK_MODE, isDark).apply();
        updateUserData("darkMode", isDark);
    }

    public void setAppLanguage(String lang) {
        appLanguage.setValue(lang);
        updateUserData("appLanguage", lang);
    }

    public LiveData<List<SavedLocation>> getLocations() { return locations; }
    public void addLocation(SavedLocation location) {
        List<SavedLocation> currentList = locations.getValue();
        if (currentList == null) currentList = new ArrayList<>();
        List<SavedLocation> newList = new ArrayList<>(currentList);
        newList.add(0, location);
        locations.postValue(newList);
        saveLocationToFirestore(location);
    }
    public void removeLocation(int position) {
        List<SavedLocation> currentList = locations.getValue();
        if (currentList != null && position < currentList.size()) {
            SavedLocation loc = currentList.remove(position);
            locations.postValue(new ArrayList<>(currentList));
            getUserDataCollection("locations").document(loc.getName()).delete();
        }
    }
    public void saveLocationToFirestore(SavedLocation loc) {
        Map<String, Object> d = new HashMap<>();
        d.put("name", loc.getName()); d.put("lat", loc.getLatitude()); d.put("lon", loc.getLongitude());
        d.put("analysis", loc.getAnalysis()); d.put("lang", loc.getLanguage()); d.put("chat", loc.getChatHistory());
        getUserDataCollection("locations").document(loc.getName()).set(d);
    }
    private void loadLocations() {
        getUserDataCollection("locations").get().addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                List<SavedLocation> l = new ArrayList<>();
                for (QueryDocumentSnapshot doc : t.getResult()) {
                    SavedLocation loc = new SavedLocation(doc.getString("name"), doc.getDouble("lat"), doc.getDouble("lon"), doc.getString("analysis"), doc.getString("lang"));
                    loc.setChatHistory(doc.getString("chat") != null ? doc.getString("chat") : "");
                    l.add(loc);
                }
                locations.postValue(l);
            }
        });
    }

    public LiveData<List<SavedPlant>> getSavedPlants() { return savedPlants; }

    public void addSavedPlant(SavedPlant plant) {
        List<SavedPlant> currentList = savedPlants.getValue();
        if (currentList == null) currentList = new ArrayList<>();
        List<SavedPlant> newList = new ArrayList<>(currentList);
        newList.add(0, plant);
        savedPlants.postValue(newList);

        Log.d(TAG, "Saving plant to Firestore: " + plant.getName());
        savePlantToFirestore(plant);

        String imagePath = plant.getImagePath();
        if (imagePath != null && !imagePath.startsWith("http")) {
            File file = new File(imagePath);
            if (file.exists()) {
                Log.d(TAG, "Uploading plant image to Storage: " + imagePath);
                StorageReference ref = getUserStorageDir("plants").child(file.getName());
                ref.putFile(Uri.fromFile(file)).addOnSuccessListener(taskSnapshot -> {
                    ref.getDownloadUrl().addOnSuccessListener(uri -> {
                        Log.d(TAG, "Upload successful, URL: " + uri.toString());
                        plant.setImagePath(uri.toString());
                        savePlantToFirestore(plant);
                        // Trigger UI update with the new URL
                        savedPlants.postValue(new ArrayList<>(savedPlants.getValue()));
                    });
                }).addOnFailureListener(e -> {
                    Log.e(TAG, "Storage upload failed: " + e.getMessage());
                    toastMessage.postValue("Image sync failed: " + e.getMessage());
                });
            } else {
                Log.e(TAG, "Local file not found: " + imagePath);
            }
        }
    }

    public void removeSavedPlant(int position) {
        List<SavedPlant> currentList = savedPlants.getValue();
        if (currentList != null && position < currentList.size()) {
            SavedPlant plant = currentList.remove(position);
            savedPlants.postValue(new ArrayList<>(currentList));
            if (plant.getId() != null) {
                getUserDataCollection("plants").document(plant.getId()).delete()
                    .addOnFailureListener(e -> Log.e(TAG, "Plant delete failed", e));
            }
        }
    }

    public void savePlantToFirestore(SavedPlant p) {
        Map<String, Object> d = new HashMap<>();
        d.put("name", p.getName()); d.put("analysis", p.getAnalysis()); d.put("image", p.getImagePath());
        d.put("date", p.getDate()); d.put("region", p.getRegion()); d.put("chat", p.getChatHistory());
        d.put("language", p.getLanguage());
        
        if (p.getId() == null) {
            getUserDataCollection("plants").add(d)
                .addOnSuccessListener(doc -> {
                    p.setId(doc.getId());
                    Log.d(TAG, "Plant created in Firestore with ID: " + doc.getId());
                })
                .addOnFailureListener(e -> Log.e(TAG, "Firestore add failed", e));
        } else {
            getUserDataCollection("plants").document(p.getId()).set(d, SetOptions.merge())
                .addOnFailureListener(e -> Log.e(TAG, "Firestore update failed", e));
        }
    }

    private void loadSavedPlants() {
        getUserDataCollection("plants").get().addOnCompleteListener(t -> {
            if (t.isSuccessful() && t.getResult() != null) {
                List<SavedPlant> l = new ArrayList<>();
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                for (QueryDocumentSnapshot doc : t.getResult()) {
                    try {
                        String name = doc.getString("name");
                        String analysis = doc.getString("analysis");
                        String image = doc.getString("image");
                        String date = doc.getString("date");
                        String region = doc.getString("region");
                        String language = doc.getString("language");
                        
                        SavedPlant p = new SavedPlant(name, analysis, image, date, region, language);
                        p.setChatHistory(doc.getString("chat") != null ? doc.getString("chat") : "");
                        p.setId(doc.getId());
                        l.add(p);
                    } catch (Exception e) {
                        Log.e(TAG, "Error parsing plant", e);
                    }
                }
                Collections.sort(l, (p1, p2) -> {
                    try { return sdf.parse(p2.getDate()).compareTo(sdf.parse(p1.getDate())); } catch (Exception e) { return 0; }
                });
                savedPlants.postValue(l);
            }
        });
    }


    public LiveData<String> getChatHistory() { return chatHistoryLiveData; }
    public LiveData<String> getLatestAnalysis() { return latestAnalysis; }
    public LiveData<List<ChatSession>> getGeneralChats() { return generalChats; }
    public LiveData<SavedLocation> getSelectedLocation() { return selectedLocation; }
    public void selectLocation(SavedLocation loc) { selectedLocation.setValue(loc); }
    public void clearSelectedLocation() { selectedLocation.setValue(null); }

    public void setLatestAnalysisForPlant(String analysis, SavedPlant plant) {
        this.currentChatPlant = plant;
        this.currentChatLocation = null;
        this.currentGeneralChat = null;
        chatHistory.setLength(0);
        chatHistory.append(plant != null && plant.getChatHistory() != null ? plant.getChatHistory() : "");
        chatHistoryLiveData.postValue(chatHistory.toString());
        isChatActive.postValue(true);
        this.latestAnalysis.postValue(analysis);
    }
    
    public void setLatestAnalysis(String analysis, SavedLocation loc) {
        this.currentChatLocation = loc;
        this.currentChatPlant = null;
        this.currentGeneralChat = null;
        chatHistory.setLength(0);
        chatHistory.append(loc != null && loc.getChatHistory() != null ? loc.getChatHistory() : "");
        chatHistoryLiveData.postValue(chatHistory.toString());
        isChatActive.postValue(true);
        this.latestAnalysis.postValue(analysis);
    }

    public void clearLatestAnalysis() { latestAnalysis.postValue(null); }

    public void loadGeneralChats() {
        getUserDataCollection("chats").get().addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                List<ChatSession> l = new ArrayList<>();
                for (QueryDocumentSnapshot doc : t.getResult()) l.add(new ChatSession(doc.getString("title"), doc.getString("history")));
                generalChats.postValue(l);
            }
        });
    }

    public void appendRawToChatHistory(String text) {
        if (text == null) return;
        chatHistory.append(text);
        chatHistoryLiveData.postValue(chatHistory.toString());
        saveCurrentChat();
    }

    public void addToChatHistory(String sender, String message) {
        if (sender == null || message == null) return;
        String formatted = "<b>" + sender + ":</b> " + message + "<br><br>";
        appendRawToChatHistory(formatted);
    }

    private synchronized void saveCurrentChat() {
        String history = chatHistory.toString();
        if (currentChatPlant != null) {
            currentChatPlant.setChatHistory(history);
            savePlantToFirestore(currentChatPlant);
        } else if (currentChatLocation != null) {
            currentChatLocation.setChatHistory(history);
            saveLocationToFirestore(currentChatLocation);
        } else {
            if (currentGeneralChat == null) {
                String title = "Chat " + new SimpleDateFormat("dd-MM-yyyy HH-mm", Locale.US).format(new Date());
                currentGeneralChat = new ChatSession(title, history);
                List<ChatSession> list = generalChats.getValue();
                if (list == null) list = new ArrayList<>();
                List<ChatSession> newList = new ArrayList<>(list);
                newList.add(0, currentGeneralChat);
                generalChats.postValue(newList);
            } else {
                currentGeneralChat.setHistory(history);
            }
            saveGeneralChatToFirestore(currentGeneralChat);
        }
    }

    private void saveGeneralChatToFirestore(ChatSession session) {
        if (session == null || session.getTitle() == null) return;
        Map<String, Object> d = new HashMap<>();
        d.put("title", session.getTitle());
        d.put("history", session.getHistory());
        getUserDataCollection("chats").document(session.getTitle()).set(d);
    }

    public void startNewGeneralChat() {
        currentChatPlant = null;
        currentChatLocation = null;
        currentGeneralChat = null;
        chatHistory.setLength(0);
        chatHistoryLiveData.postValue("");
        isChatActive.postValue(true);
    }

    public void selectGeneralChat(ChatSession session) {
        if (session == null) return;
        this.currentGeneralChat = session;
        this.currentChatPlant = null;
        this.currentChatLocation = null;
        chatHistory.setLength(0);
        chatHistory.append(session.getHistory() != null ? session.getHistory() : "");
        chatHistoryLiveData.postValue(chatHistory.toString());
        isChatActive.postValue(true);
    }

    public void removeGeneralChat(int position) {
        List<ChatSession> currentList = generalChats.getValue();
        if (currentList != null && position < currentList.size()) {
            ChatSession session = currentList.remove(position);
            generalChats.postValue(new ArrayList<>(currentList));
            getUserDataCollection("chats").document(session.getTitle()).delete();
        }
    }

    public void clearLocationChat(SavedLocation loc) {
        if (loc == null) return;
        loc.setChatHistory("");
        saveLocationToFirestore(loc);
    }

    public void clearPlantChat(SavedPlant plant) {
        if (plant == null) return;
        plant.setChatHistory("");
        savePlantToFirestore(plant);
    }

    public void clearChatHistoryOnExit() {
        chatHistory.setLength(0);
        chatHistoryLiveData.postValue("");
        isChatActive.postValue(false);
        currentChatPlant = null;
        currentChatLocation = null;
        currentGeneralChat = null;
    }
}
