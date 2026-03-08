package com.scburplog;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.core.ByteArray;
import burp.api.montoya.http.HttpService;
import burp.api.montoya.http.message.requests.HttpRequest;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.List;

public class LoggerTab extends JPanel {

    private static final int AUTO_SAVE_INTERVAL_MIN = 30;

    private final MontoyaApi api;
    private final List<LogEntry> entries;
    private final LogTableModel tableModel;
    private final JTable table;
    private final JTextArea requestArea;
    private final JTextArea responseArea;
    private final JLabel statusLabel;
    private final JCheckBox autoSaveCheckbox;
    private final ScheduledExecutorService scheduler;
    private File autoSaveDir = resolveDefaultSaveDir();
    private final ProAppearanceManager proAppearance = new ProAppearanceManager();

    public LoggerTab(MontoyaApi api, List<LogEntry> entries) {
        this.api = api;
        this.entries = entries;

        setLayout(new BorderLayout());

        // --- Toolbar ---
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton saveBtn = new JButton("Save Session");
        JButton loadBtn = new JButton("Load Session");
        JButton clearBtn = new JButton("Clear");
        JButton settingsBtn = new JButton("⚙ Settings");
        autoSaveCheckbox = new JCheckBox("Auto Save (" + AUTO_SAVE_INTERVAL_MIN + " min)", true);
        statusLabel = new JLabel("Ready - 0 entries");

        toolbar.add(saveBtn);
        toolbar.add(loadBtn);
        toolbar.add(clearBtn);
        toolbar.add(Box.createHorizontalStrut(10));
        toolbar.add(new JSeparator(JSeparator.VERTICAL));
        toolbar.add(Box.createHorizontalStrut(10));
        toolbar.add(autoSaveCheckbox);
        toolbar.add(Box.createHorizontalStrut(10));
        toolbar.add(new JSeparator(JSeparator.VERTICAL));
        toolbar.add(Box.createHorizontalStrut(10));
        toolbar.add(settingsBtn);
        toolbar.add(Box.createHorizontalStrut(10));
        toolbar.add(statusLabel);

        // --- Table ---
        tableModel = new LogTableModel();
        table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.getColumnModel().getColumn(0).setPreferredWidth(40);   // #
        table.getColumnModel().getColumn(1).setPreferredWidth(70);   // Source
        table.getColumnModel().getColumn(2).setPreferredWidth(60);   // Method
        table.getColumnModel().getColumn(3).setPreferredWidth(60);   // Status
        table.getColumnModel().getColumn(4).setPreferredWidth(300);  // URL
        table.getColumnModel().getColumn(5).setPreferredWidth(140);  // Timestamp

        JScrollPane tableScroll = new JScrollPane(table);

        // --- Request / Response areas ---
        requestArea = new JTextArea();
        requestArea.setEditable(false);
        requestArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        responseArea = new JTextArea();
        responseArea.setEditable(false);
        responseArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JPanel requestPanel = new JPanel(new BorderLayout());
        requestPanel.add(new JLabel("Request"), BorderLayout.NORTH);
        requestPanel.add(new JScrollPane(requestArea), BorderLayout.CENTER);

        JPanel responsePanel = new JPanel(new BorderLayout());
        responsePanel.add(new JLabel("Response"), BorderLayout.NORTH);
        responsePanel.add(new JScrollPane(responseArea), BorderLayout.CENTER);

        JSplitPane reqRespSplit = new JSplitPane(
            JSplitPane.HORIZONTAL_SPLIT, requestPanel, responsePanel);
        reqRespSplit.setResizeWeight(0.5);

        JSplitPane mainSplit = new JSplitPane(
            JSplitPane.VERTICAL_SPLIT, tableScroll, reqRespSplit);
        mainSplit.setResizeWeight(0.55);

        add(toolbar, BorderLayout.NORTH);
        add(mainSplit, BorderLayout.CENTER);

        // --- Table selection → show request/response ---
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = table.getSelectedRow();
                if (row >= 0 && row < entries.size()) {
                    LogEntry entry = entries.get(row);
                    requestArea.setText(decode(entry.rawRequest));
                    responseArea.setText(decode(entry.rawResponse));
                    requestArea.setCaretPosition(0);
                    responseArea.setCaretPosition(0);
                }
            }
        });

        // --- Right-click context menu ---
        JPopupMenu popup = new JPopupMenu();
        JMenuItem sendToRepeater = new JMenuItem("Send to Repeater");
        JMenuItem copyUrl = new JMenuItem("Copy URL");
        popup.add(sendToRepeater);
        popup.add(copyUrl);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                handlePopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                handlePopup(e);
            }

            private void handlePopup(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    int row = table.rowAtPoint(e.getPoint());
                    if (row >= 0) {
                        table.setRowSelectionInterval(row, row);
                        popup.show(e.getComponent(), e.getX(), e.getY());
                    }
                }
            }
        });

        sendToRepeater.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0 && row < entries.size()) {
                sendEntryToRepeater(entries.get(row));
            }
        });

        copyUrl.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0 && row < entries.size()) {
                String url = entries.get(row).url;
                Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(url), null);
                statusLabel.setText("URL copied: " + url);
            }
        });

        // --- Button actions ---
        saveBtn.addActionListener(e -> saveSession());
        loadBtn.addActionListener(e -> loadSession());
        clearBtn.addActionListener(e -> clearEntries());
        settingsBtn.addActionListener(e -> showSettingsDialog());

        // --- Auto save scheduler ---
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "scburplogs-autosave");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(this::autoSave,
            AUTO_SAVE_INTERVAL_MIN, AUTO_SAVE_INTERVAL_MIN, TimeUnit.MINUTES);
    }

    private static String decode(String b64) {
        if (b64 == null) return "";
        try {
            return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return b64; // fallback: entry lama yang belum base64
        }
    }

    private void sendEntryToRepeater(LogEntry entry) {
        try {
            boolean secure = "https".equalsIgnoreCase(entry.scheme);
            int port = entry.port > 0 ? entry.port : (secure ? 443 : 80);
            HttpService service = HttpService.httpService(entry.host, port, secure);
            byte[] reqBytes = Base64.getDecoder().decode(entry.rawRequest);
            HttpRequest req = HttpRequest.httpRequest(service, ByteArray.byteArray(reqBytes));
            api.repeater().sendToRepeater(req);
            statusLabel.setText("Sent to Repeater: " + entry.url);
        } catch (Exception ex) {
            api.logging().logToError("Send to Repeater failed: " + ex.getMessage());
            JOptionPane.showMessageDialog(this,
                "Failed to send to Repeater: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void saveSession() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        JFileChooser fc = new JFileChooser(autoSaveDir);
        fc.setDialogTitle("Save Session");
        fc.setSelectedFile(new File(autoSaveDir, "scburplogs_" + timestamp + ".json"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File selected = fc.getSelectedFile();
            try {
                SessionManager.saveSession(entries, selected);
                autoSaveDir = selected.getParentFile();
                statusLabel.setText("Saved: " + selected.getName()
                    + " (" + entries.size() + " entries)");
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this,
                    "Save failed: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void autoSave() {
        if (!autoSaveCheckbox.isSelected() || entries.isEmpty()) return;
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        File file = new File(autoSaveDir, "scburplogs_autosave_" + timestamp + ".json");
        try {
            SessionManager.saveSession(entries, file);
            SwingUtilities.invokeLater(() ->
                statusLabel.setText("Auto-saved: " + file.getName()
                    + " (" + entries.size() + " entries)"));
            api.logging().logToOutput("Auto-saved: " + file.getAbsolutePath());
        } catch (IOException ex) {
            api.logging().logToError("Auto-save failed: " + ex.getMessage());
        }
    }

    private static File resolveDefaultSaveDir() {
        try {
            // Resolve "saved/" relative to the JAR location
            File jarDir = new File(LoggerTab.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI()).getParentFile();
            File saved = new File(jarDir, "saved");
            if (!saved.exists()) saved.mkdirs();
            return saved;
        } catch (Exception e) {
            // Fallback to home directory
            return new File(System.getProperty("user.home"));
        }
    }

    private void showSettingsDialog() {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this),
            "SCBurpLogs - Settings", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setLayout(new BorderLayout(10, 10));
        dialog.setResizable(false);

        JPanel content = new JPanel(new GridBagLayout());
        content.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets   = new Insets(4, 4, 4, 4);
        gbc.anchor   = GridBagConstraints.WEST;
        gbc.fill     = GridBagConstraints.HORIZONTAL;
        gbc.weightx  = 1.0;
        gbc.gridwidth = 2;

        // --- Section label ---
        JLabel sectionLabel = new JLabel("Pro Appearance");
        sectionLabel.setFont(sectionLabel.getFont().deriveFont(Font.BOLD));
        gbc.gridx = 0; gbc.gridy = 0;
        content.add(sectionLabel, gbc);

        // --- Checkbox ---
        JCheckBox proCheckbox = new JCheckBox(
            "Make Burp look like Professional edition", proAppearance.isActive());
        gbc.gridy = 1;
        content.add(proCheckbox, gbc);

        // --- Licensed to row (label + field in one row) ---
        JPanel licenseRow = new JPanel(new BorderLayout(8, 0));
        JLabel licenseLabel = new JLabel("Licensed to:");
        licenseLabel.setPreferredSize(new Dimension(90, licenseLabel.getPreferredSize().height));
        JTextField nameField = new JTextField();
        nameField.setEnabled(proCheckbox.isSelected());
        licenseRow.add(licenseLabel, BorderLayout.WEST);
        licenseRow.add(nameField, BorderLayout.CENTER);
        gbc.gridy = 2;
        content.add(licenseRow, gbc);

        // --- Preview label ---
        JLabel previewLabel = new JLabel(" ");
        previewLabel.setFont(previewLabel.getFont().deriveFont(Font.ITALIC, 11f));
        previewLabel.setForeground(Color.GRAY);
        gbc.gridy = 3;
        content.add(previewLabel, gbc);

        // --- Live preview update ---
        Runnable updatePreview = () -> {
            if (proCheckbox.isSelected()) {
                previewLabel.setText("Preview: " + proAppearance.buildTitle(nameField.getText()));
            } else {
                previewLabel.setText(" ");
            }
        };
        nameField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e)  { updatePreview.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e)  { updatePreview.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { updatePreview.run(); }
        });
        proCheckbox.addActionListener(e -> {
            nameField.setEnabled(proCheckbox.isSelected());
            updatePreview.run();
        });
        updatePreview.run();

        // --- Buttons ---
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton applyBtn  = new JButton("Apply");
        JButton cancelBtn = new JButton("Cancel");
        btnPanel.add(cancelBtn);
        btnPanel.add(applyBtn);

        applyBtn.addActionListener(e -> {
            if (proCheckbox.isSelected()) {
                proAppearance.apply(nameField.getText());
                statusLabel.setText("Pro appearance enabled");
            } else {
                proAppearance.reset();
                statusLabel.setText("Pro appearance disabled");
            }
            dialog.dispose();
        });
        cancelBtn.addActionListener(e -> dialog.dispose());

        dialog.add(content, BorderLayout.CENTER);
        dialog.add(btnPanel, BorderLayout.SOUTH);
        dialog.setSize(520, 210);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    public void shutdown() {
        scheduler.shutdownNow();
        if (proAppearance.isActive()) proAppearance.reset();
    }

    private void loadSession() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Load Session");
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                SessionFile session = SessionManager.loadSession(fc.getSelectedFile());
                if (session.entries == null || session.entries.isEmpty()) {
                    statusLabel.setText("File loaded but no entries found.");
                    return;
                }
                entries.clear();
                entries.addAll(session.entries);
                SwingUtilities.invokeLater(() -> {
                    tableModel.fireTableDataChanged();
                    statusLabel.setText("Loaded: " + fc.getSelectedFile().getName()
                        + " (" + session.entries.size() + " entries)"
                        + (session.created != null ? " | Created: " + session.created : ""));
                });
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this,
                    "Load failed: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void clearEntries() {
        int confirm = JOptionPane.showConfirmDialog(this,
            "Clear all " + entries.size() + " entries?",
            "Confirm Clear", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            entries.clear();
            requestArea.setText("");
            responseArea.setText("");
            SwingUtilities.invokeLater(() -> {
                tableModel.fireTableDataChanged();
                statusLabel.setText("Cleared - 0 entries");
            });
        }
    }

    public void refresh() {
        SwingUtilities.invokeLater(() -> {
            tableModel.fireTableDataChanged();
            statusLabel.setText(entries.size() + " entries captured");
        });
    }

    // -------------------------------------------------------------------------

    private class LogTableModel extends AbstractTableModel {
        private final String[] columns = {"#", "Source", "Method", "Status", "URL", "Timestamp"};

        @Override public int getRowCount() { return entries.size(); }
        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int col) { return columns[col]; }

        @Override
        public Object getValueAt(int row, int col) {
            if (row >= entries.size()) return "";
            LogEntry e = entries.get(row);
            return switch (col) {
                case 0 -> e.id;
                case 1 -> e.source != null ? e.source : "-";
                case 2 -> e.method;
                case 3 -> e.statusCode;
                case 4 -> e.url;
                case 5 -> e.timestamp;
                default -> "";
            };
        }
    }
}
