package com.parkease.ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;

/**
 * Standar tema desain visual antarmuka Java Swing bersama (PRD Bagian 9 dan 9.1).
 * Menetapkan token warna, tipografi sans-serif sistem, padding konsisten,
 * serta helper factory styling komponen untuk seluruh anggota tim (A1, A2, A3).
 */
public final class UITheme {

    // --- Palet Warna Standar (PRD Bagian 9) ---
    public static final Color COLOR_NAVY = Color.decode("#163552");       // Sidebar
    public static final Color COLOR_PRIMARY = Color.decode("#295B8D");    // Tombol Aksi
    public static final Color COLOR_PRIMARY_HOVER = Color.decode("#1F466E");
    public static final Color COLOR_SUCCESS = Color.decode("#2EA043");    // Slot Kosong / Sukses
    public static final Color COLOR_DANGER = Color.decode("#DA3633");     // Slot Terisi / Error
    public static final Color COLOR_BG = Color.decode("#F2F6FA");         // Latar Belakang Panel
    public static final Color COLOR_CARD_BG = Color.WHITE;                // Latar Kartu
    public static final Color COLOR_BORDER = Color.decode("#D0D7DE");     // Garis Pemisah / Border
    public static final Color COLOR_TEXT_MAIN = Color.decode("#1F2328");   // Teks Utama
    public static final Color COLOR_TEXT_MUTED = Color.decode("#57606A");  // Teks Sekunder

    // --- Tipografi Sistem Sans-serif (Segoe UI / Dialog) (PRD Bagian 9) ---
    private static final String FONT_FAMILY = getSystemSansSerif();

    public static final Font FONT_TITLE = new Font(FONT_FAMILY, Font.BOLD, 20);
    public static final Font FONT_SUBTITLE = new Font(FONT_FAMILY, Font.BOLD, 15);
    public static final Font FONT_REGULAR = new Font(FONT_FAMILY, Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font(FONT_FAMILY, Font.BOLD, 13);
    public static final Font FONT_TABLE = new Font(FONT_FAMILY, Font.PLAIN, 12);
    public static final Font FONT_BADGE = new Font(FONT_FAMILY, Font.BOLD, 11);

    // --- Layout & Dimensi ---
    public static final int SIDEBAR_WIDTH = 200;
    public static final int PANEL_PADDING = 18;
    public static final Border BORDER_PANEL = new EmptyBorder(PANEL_PADDING, PANEL_PADDING, PANEL_PADDING, PANEL_PADDING);

    private UITheme() {
        // Utility class: mencegah instansiasi
    }

    private static String getSystemSansSerif() {
        String[] preferredFonts = {"Segoe UI", "Inter", "Arial", "Dialog"};
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        String[] available = ge.getAvailableFontFamilyNames();
        for (String pref : preferredFonts) {
            for (String avail : available) {
                if (avail.equalsIgnoreCase(pref)) {
                    return avail;
                }
            }
        }
        return "Dialog";
    }

    /**
     * Membuat panel bergaya kartu (card) dengan latar putih dan border halus.
     */
    public static JPanel createCardPanel() {
        JPanel card = new JPanel();
        card.setBackground(COLOR_CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COLOR_BORDER, 1),
                new EmptyBorder(16, 16, 16, 16)
        ));
        return card;
    }

    /**
     * Membuat tombol aksi primer (warna solid biru #295B8D atau warna background kustom dengan teks putih jelas).
     * Menggunakan custom rendering agar warna tombol tetap muncul solid pada Windows Look and Feel.
     */
    public static JButton createPrimaryButton(String text) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (!isEnabled()) {
                    g2.setColor(new Color(235, 238, 242));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 4, 4);
                    g2.setColor(COLOR_BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 4, 4);
                    setForeground(COLOR_TEXT_MUTED);
                } else {
                    Color bg = getBackground();
                    if (bg == null) {
                        bg = COLOR_PRIMARY;
                    }
                    if (getModel().isPressed()) {
                        g2.setColor(bg.darker());
                    } else if (getModel().isRollover()) {
                        g2.setColor(new Color(
                                Math.min(255, bg.getRed() + 25),
                                Math.min(255, bg.getGreen() + 25),
                                Math.min(255, bg.getBlue() + 25)
                        ));
                    } else {
                        g2.setColor(bg);
                    }
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 4, 4);
                    setForeground(Color.WHITE);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(FONT_BOLD);
        btn.setBackground(COLOR_PRIMARY);
        btn.setForeground(Color.WHITE);
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    /**
     * Membuat tombol sekunder (warna latar putih dengan garis abu-abu).
     */
    public static JButton createSecondaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BOLD);
        btn.setBackground(Color.WHITE);
        btn.setForeground(COLOR_TEXT_MAIN);
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COLOR_BORDER, 1),
                new EmptyBorder(8, 16, 8, 16)
        ));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    /**
     * Menerapkan styling standar ParkEase pada JTable (PRD Bagian 9).
     */
    public static void styleTable(JTable table) {
        table.setFont(FONT_TABLE);
        table.setRowHeight(28);
        table.setGridColor(COLOR_BORDER);
        table.setShowGrid(true);
        table.setSelectionBackground(new Color(230, 240, 255));
        table.setSelectionForeground(COLOR_TEXT_MAIN);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(new Color(240, 243, 246));
        header.setForeground(COLOR_TEXT_MAIN);
        header.setReorderingAllowed(false);

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(centerRenderer);
        }
    }
}

