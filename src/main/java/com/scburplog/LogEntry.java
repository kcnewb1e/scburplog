package com.scburplog;

public class LogEntry {
    public int id;
    public String timestamp;
    public String method;
    public String url;
    public String host;
    public String scheme;
    public int port;
    public int statusCode;
    public String source;
    public String rawRequest;
    public String rawResponse;

    public LogEntry() {}

    public LogEntry(int id, String timestamp, String method, String url,
                    String host, String scheme, int port,
                    int statusCode, String source, String rawRequest, String rawResponse) {
        this.id = id;
        this.timestamp = timestamp;
        this.method = method;
        this.url = url;
        this.host = host;
        this.scheme = scheme;
        this.port = port;
        this.statusCode = statusCode;
        this.source = source;
        this.rawRequest = rawRequest;
        this.rawResponse = rawResponse;
    }
}
