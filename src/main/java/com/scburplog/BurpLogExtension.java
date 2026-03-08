package com.scburplog;

import burp.api.montoya.BurpExtension;
import burp.api.montoya.MontoyaApi;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class BurpLogExtension implements BurpExtension {

    @Override
    public void initialize(MontoyaApi api) {
        api.extension().setName("SCBurpLogs v.1");

        List<LogEntry> entries = new CopyOnWriteArrayList<>();
        AtomicInteger counter = new AtomicInteger(0);

        LoggerTab tab = new LoggerTab(api, entries);
        HttpLogger logger = new HttpLogger(entries, counter);
        logger.setOnNewEntry(tab::refresh);

        api.http().registerHttpHandler(logger);
        api.userInterface().registerSuiteTab("SCBurpLogs", tab);
        api.extension().registerUnloadingHandler(tab::shutdown);

        api.logging().logToOutput("SCBurpLogs v.1 loaded.");
    }
}
