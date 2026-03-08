package com.scburplog;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public class ProAppearanceManager {

    private static final String DEFAULT_LICENSE_NAME = "Security Researcher";

    private String originalTitle = null;
    private List<Image> originalIcons = null;
    private boolean active = false;

    public boolean isActive() {
        return active;
    }

    public void apply(String licenseName) {
        JFrame frame = findBurpFrame();
        if (frame == null) return;

        // Save originals (only on first apply)
        if (originalTitle == null) {
            originalTitle = frame.getTitle();
            originalIcons = frame.getIconImages();
        }

        String name = (licenseName == null || licenseName.isBlank())
            ? DEFAULT_LICENSE_NAME : licenseName.trim();

        String version = extractVersion(originalTitle);
        String versionStr = version.isEmpty() ? "" : " " + version;
        frame.setTitle("Burp Suite Professional" + versionStr + " - licensed to " + name);
        Image icon = loadProIcon();
        if (icon != null) {
            frame.setIconImages(List.of(icon));
        }
        active = true;
    }

    public void reset() {
        JFrame frame = findBurpFrame();
        if (frame == null) return;

        if (originalTitle != null) {
            frame.setTitle(originalTitle);
        }
        if (originalIcons != null && !originalIcons.isEmpty()) {
            frame.setIconImages(originalIcons);
        }
        active = false;
    }

    // -------------------------------------------------------------------------

    private JFrame findBurpFrame() {
        for (Frame f : Frame.getFrames()) {
            if (f instanceof JFrame jf && jf.isVisible()) {
                return jf;
            }
        }
        return null;
    }

    public String buildTitle(String licenseName) {
        JFrame frame = findBurpFrame();
        String title = (frame != null) ? frame.getTitle() : "";
        // If already applied, use saved original to extract version
        String base = (originalTitle != null) ? originalTitle : title;
        String version = extractVersion(base);
        String versionStr = version.isEmpty() ? "" : " " + version;
        String name = (licenseName == null || licenseName.isBlank())
            ? DEFAULT_LICENSE_NAME : licenseName.trim();
        return "Burp Suite Professional" + versionStr + " - licensed to " + name;
    }

    private String extractVersion(String title) {
        if (title == null) return "";
        // Burp title format: "Burp Suite Community Edition v2023.12.1"
        int idx = title.indexOf(" v");
        if (idx >= 0) return title.substring(idx + 1); // "v2023.12.1"
        return "";
    }

    private Image loadProIcon() {
        try (InputStream is = getClass().getResourceAsStream("/logo_pro.png")) {
            if (is == null) return null;
            return ImageIO.read(is);
        } catch (IOException e) {
            return null;
        }
    }
}
