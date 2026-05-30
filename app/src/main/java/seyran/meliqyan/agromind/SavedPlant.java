package seyran.meliqyan.agromind;

public class SavedPlant {
    private String id;
    private String name;
    private String analysis;
    private String imagePath;
    private String date;
    private String region;
    private String chatHistory;
    private String language;

    public SavedPlant(String name, String analysis, String imagePath, String date, String region, String language) {
        this.name = name;
        this.analysis = analysis;
        this.imagePath = imagePath;
        this.date = date;
        this.region = region;
        this.language = language;
        this.chatHistory = "";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public String getAnalysis() { return analysis; }
    public String getImagePath() { return imagePath; }
    public String getDate() { return date; }
    public String getRegion() { return region; }
    public String getChatHistory() { return chatHistory; }
    public String getLanguage() { return language != null ? language : "English"; }

    public void setName(String name) { this.name = name; }
    public void setAnalysis(String analysis) { this.analysis = analysis; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public void setDate(String date) { this.date = date; }
    public void setRegion(String region) { this.region = region; }
    public void setChatHistory(String chatHistory) { this.chatHistory = chatHistory; }
    public void setLanguage(String language) { this.language = language; }
}
