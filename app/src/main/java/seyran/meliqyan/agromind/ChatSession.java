package seyran.meliqyan.agromind;
// a
public class ChatSession {
    private String title;
    private String history;

    public ChatSession(String title, String history) {
        this.title = title;
        this.history = history;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getHistory() { return history; }
    public void setHistory(String history) { this.history = history; }
}