package com.scburplog;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class SessionManager {

    private static final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public static void saveSession(List<LogEntry> entries, File file) throws IOException {
        SessionFile session = new SessionFile();
        session.created = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        session.entries = entries;

        try (Writer writer = new FileWriter(file)) {
            gson.toJson(session, writer);
        }
    }

    public static SessionFile loadSession(File file) throws IOException {
        try (Reader reader = new FileReader(file)) {
            return gson.fromJson(reader, SessionFile.class);
        }
    }
}
