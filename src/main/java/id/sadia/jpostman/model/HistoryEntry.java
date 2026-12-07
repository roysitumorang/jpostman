package id.sadia.jpostman.model;

/** One sent request, as edited (variables unresolved), with a short result summary. */
public class HistoryEntry {
    public RequestModel request;
    public long timestamp;
    public int status;
    public long timeMillis;
    public String error;

    public HistoryEntry() {
    }

    public HistoryEntry(RequestModel request, ResponseModel response) {
        this.request = request;
        this.timestamp = System.currentTimeMillis();
        this.status = response.status;
        this.timeMillis = response.timeMillis;
        this.error = response.error;
    }
}
