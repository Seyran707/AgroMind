package seyran.meliqyan.agromind;
// a
public class SavedLocation {
    private String name;
    private double latitude;
    private double longitude;
    private String analysis;
    private String language;
    private String chatHistory;

    public SavedLocation(String name, double latitude, double longitude) {
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.analysis = "";
        this.language = "English";
        this.chatHistory = "";
    }

    public SavedLocation(String name, double latitude, double longitude, String analysis, String language) {
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.analysis = analysis;
        this.language = language;
        this.chatHistory = "";
    }

    public String getName() { return name; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getAnalysis() { return analysis; }
    public String getLanguage() { return language; }
    
    public String getChatHistory() { return chatHistory; }
    public void setChatHistory(String chatHistory) { this.chatHistory = chatHistory; }
}