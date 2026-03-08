package com.scburplog;

import burp.api.montoya.http.handler.*;
import burp.api.montoya.http.message.requests.HttpRequest;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class HttpLogger implements HttpHandler {

    private final List<LogEntry> entries;
    private final AtomicInteger counter;
    private Runnable onNewEntry;

    public HttpLogger(List<LogEntry> entries, AtomicInteger counter) {
        this.entries = entries;
        this.counter = counter;
    }

    public void setOnNewEntry(Runnable callback) {
        this.onNewEntry = callback;
    }

    @Override
    public RequestToBeSentAction handleHttpRequestToBeSent(HttpRequestToBeSent request) {
        return RequestToBeSentAction.continueWith(request);
    }

    @Override
    public ResponseReceivedAction handleHttpResponseReceived(HttpResponseReceived response) {
        HttpRequest request = response.initiatingRequest();

        String scheme = request.httpService().secure() ? "https" : "http";
        int port = request.httpService().port();
        String host = request.httpService().host();
        String source = response.toolSource().toolType().toolName();

        LogEntry entry = new LogEntry(
            counter.incrementAndGet(),
            LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            request.method(),
            request.url(),
            host,
            scheme,
            port,
            response.statusCode(),
            source,
            Base64.getEncoder().encodeToString(request.toByteArray().getBytes()),
            Base64.getEncoder().encodeToString(response.toByteArray().getBytes())
        );

        entries.add(entry);

        if (onNewEntry != null) {
            onNewEntry.run();
        }

        return ResponseReceivedAction.continueWith(response);
    }
}
