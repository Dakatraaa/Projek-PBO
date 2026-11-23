package com.parkease.ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;

/**
 * Standar tema desain visual antarmuka Java Swing ParkEase (Google Stitch Design).
 * Menetapkan token warna modern, tipografi sans-serif sistem, padding konsisten,
 * serta helper factory styling komponen untuk seluruh anggota tim.
 */
public final class UITheme {

    // --- Palet Warna Modern Google Stitch ---
    public static final Color COLOR_BG = Color.decode("#F1F5F9");              // Latar belakang aplikasi (Slate 100)
    public static final Color COLOR_CARD_BG = Color.WHITE;                     // Latar kartu (White)
    public static final Color COLOR_BORDER = Color.decode("#E2E8F0");          // Garis pemisah / border kartu (Slate 200)
    public static final Color COLOR_BORDER_STRONG = Color.decode("#CBD5E1");   // Border input / elemen fokus (Slate 300)

    public static final Color COLOR_NAVY = Color.decode("#1E40AF");            // Sidebar utama (Biru royal elegan, kontras tinggi)
    public static final Color COLOR_PRIMARY = Color.decode("#3B82F6");         // Biru aksi primer (Blue 500)
    public static final Color COLOR_PRIMARY_HOVER = Color.decode("#2563EB");   // Biru hover (Blue 600)
    public static final Color COLOR_PRIMARY_LIGHT = Color.decode("#EFF6FF");   // Latar biru muda aksen (Blue 50)
    public static final Color COLOR_PRIMARY_BORDER = Color.decode("#BFDBFE");  // Border aksen biru (Blue 200)

    public static final Color COLOR_SUCCESS = Color.decode("#10B981");         // Hijau sukses / kosong (Emerald 500)
    public static final Color COLOR_SUCCESS_BG = Color.decode("#DCFCE7");      // Latar hijau lembut (Green 100)
    public static final Color COLOR_SUCCESS_BORDER = Color.decode("#86EFAC");  // Border hijau lembut (Green 300)
    public static final Color COLOR_SUCCESS_TEXT = Color.decode("#15803D");    // Teks hijau tua kontras (Green 700)

    public static final Color COLOR_DANGER = Color.decode("#EF4444");          // Merah bahaya / terisi (Red 500)
    public static final Color COLOR_DANGER_BG = Color.decode("#FEE2E2");       // Latar merah lembut (Red 100)
    public static final Color COLOR_DANGER_BORDER = Color.decode("#FCA5A5");   // Border merah lembut (Red 300)
    public static final Color COLOR_DANGER_TEXT = Color.decode("#B91C1C");     // Teks merah tua kontras (Red 700)

    public static final Color COLOR_TEXT_MAIN = Color.decode("#0F172A");       // Teks judul & label utama (Slate 900)
    public static final Color COLOR_TEXT_MUTED = Color.decode("#64748B");      // Teks sekunder / hint (Slate 500)
    public static final Color COLOR_TEXT_LIGHT = Color.decode("#94A3B8");      // Teks tersier (Slate 400)
    public static final Color COLOR_UNSELECTED = Color.decode("#F8FAFC");      // Latar tombol tidak terpilih (Slate 50)

    // --- Tipografi Sistem Sans-serif (Segoe UI / Inter / Dialog) ---
    private static final String FONT_FAMILY = getSystemSansSerif();

    public static final Font FONT_HEADER = new Font(FONT_FAMILY, Font.BOLD, 17);
    public static final Font FONT_TITLE = new Font(FONT_FAMILY, Font.BOLD, 16);
    public static final Font FONT_SUBTITLE = new Font(FONT_FAMILY, Font.BOLD, 14);
    public static final Font FONT_REGULAR = new Font(FONT_FAMILY, Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font(FONT_FAMILY, Font.BOLD, 13);
    public static final Font FONT_TABLE = new Font(FONT_FAMILY, Font.PLAIN, 12);
    public static final Font FONT_BADGE = new Font(FONT_FAMILY, Font.BOLD, 11);
    public static final Font FONT_LARGE_NUMBER = new Font(FONT_FAMILY, Font.BOLD, 24);

    // --- Layout & Dimensi ---
    public static final int SIDEBAR_WIDTH = 200;
    public static final int PANEL_PADDING = 16;
    public static final Border BORDER_PANEL = new EmptyBorder(PANEL_PADDING, PANEL_PADDING, PANEL_PADDING, PANEL_PADDING);

    private UITheme() {
        // Mencegah instansiasi
    }

    private static String getSystemSansSerif() {
        String[] preferredFonts = { "Segoe UI", "Inter", "Arial", "Dialog" };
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
     * Membuat panel bergaya kartu (card) dengan latar putih dan border halus melengkung.
     */
    public static JPanel createCardPanel() {
        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(COLOR_CARD_BG);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(COLOR_BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        card.setBackground(COLOR_CARD_BG);
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(16, 18, 16, 18));
        return card;
    }

    /**
     * Membuat sub-header / baris breadcrumb di bagian atas setiap panel.
     */
    public static JPanel createSubHeader(String iconText, String title, String subtitle) {
        JPanel bar = new JPanel(new BorderLayout(10, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(COLOR_CARD_BG);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(COLOR_BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(10, 16, 10, 16));

        JPanel leftBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftBox.setOpaque(false);

        if (iconText != null && !iconText.isBlank()) {
            JLabel iconLabel = new JLabel(iconText);
            iconLabel.setFont(new Font(FONT_FAMILY, Font.BOLD, 15));
            iconLabel.setForeground(COLOR_PRIMARY);
            leftBox.add(iconLabel);
        }

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(FONT_HEADER);
        titleLabel.setForeground(COLOR_TEXT_MAIN);
        leftBox.add(titleLabel);

        if (subtitle != null && !subtitle.isBlank()) {
            JLabel subLabel = new JLabel("•  " + subtitle);
            subLabel.setFont(FONT_REGULAR);
            subLabel.setForeground(COLOR_TEXT_MUTED);
            leftBox.add(subLabel);
        }

        bar.add(leftBox, BorderLayout.WEST);
        return bar;
    }

    /**
     * Membuat tombol aksi primer solid (default biru Google Stitch #3B82F6).
     */
    public static JButton createPrimaryButton(String text) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                if (!isEnabled()) {
                    g2.setColor(new Color(226, 232, 240));
                    g2.fillRoundRect(0, 0, w, h, 8, 8);
                    g2.setColor(COLOR_BORDER);
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
                    g2.setColor(COLOR_TEXT_LIGHT);
                } else {
                    Color bg = getBackground();
                    if (bg == null || bg.equals(Color.WHITE)) {
                        bg = COLOR_PRIMARY;
                    }
                    if (getModel().isPressed()) {
                        g2.setColor(bg.darker());
                    } else if (getModel().isRollover()) {
                        g2.setColor(COLOR_PRIMARY_HOVER);
                    } else {
                        g2.setColor(bg);
                    }
                    g2.fillRoundRect(0, 0, w, h, 8, 8);
                    g2.setColor(Color.WHITE);
                }

                // Render teks langsung dengan posisi presisi agar tidak rusak di Look & Feel OS
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                String t = getText();
                if (t != null && !t.isEmpty()) {
                    int tx = (w - fm.stringWidth(t)) / 2;
                    int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(t, tx, ty);
                }
                g2.dispose();
            }
        };
        btn.setFont(FONT_BOLD);
        btn.setBackground(COLOR_PRIMARY);
        btn.setForeground(Color.WHITE);
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(new EmptyBorder(10, 20, 10, 20));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    /**
     * Membuat tombol sekunder (warna latar putih dengan garis abu-abu).
     */
    public static JButton createSecondaryButton(String text) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                if (!isEnabled()) {
                    g2.setColor(new Color(241, 245, 249));
                    g2.fillRoundRect(0, 0, w, h, 8, 8);
                    g2.setColor(COLOR_BORDER);
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
                    g2.setColor(COLOR_TEXT_LIGHT);
                } else if (getModel().isPressed()) {
                    g2.setColor(new Color(241, 245, 249));
                    g2.fillRoundRect(0, 0, w, h, 8, 8);
                    g2.setColor(COLOR_BORDER);
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
                    g2.setColor(COLOR_TEXT_MAIN);
                } else if (getModel().isRollover()) {
                    g2.setColor(new Color(248, 250, 252));
                    g2.fillRoundRect(0, 0, w, h, 8, 8);
                    g2.setColor(COLOR_BORDER);
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
                    g2.setColor(COLOR_TEXT_MAIN);
                } else {
                    g2.setColor(Color.WHITE);
                    g2.fillRoundRect(0, 0, w, h, 8, 8);
                    g2.setColor(COLOR_BORDER);
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
                    g2.setColor(COLOR_TEXT_MAIN);
                }

                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                String t = getText();
                if (t != null && !t.isEmpty()) {
                    int tx = (w - fm.stringWidth(t)) / 2;
                    int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(t, tx, ty);
                }
                g2.dispose();
            }
        };
        btn.setFont(FONT_BOLD);
        btn.setBackground(Color.WHITE);
        btn.setForeground(COLOR_TEXT_MAIN);
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(new EmptyBorder(10, 20, 10, 20));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    /**
     * Membuat badge kecil bergaya pill (status, total, ketersediaan).
     */
    public static JPanel createPillBadge(JLabel label, Color bgColor, Color textColor, Color borderColor) {
        label.setFont(FONT_BADGE);
        label.setForeground(textColor);

        JPanel pill = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bgColor);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                if (borderColor != null) {
                    g2.setColor(borderColor);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        pill.setOpaque(false);
        pill.add(label);
        return pill;
    }

    /**
     * Menerapkan styling standar ParkEase pada JTable.
     */
    public static void styleTable(JTable table) {
        table.setFont(FONT_TABLE);
        table.setRowHeight(32);
        table.setGridColor(COLOR_BORDER);
        table.setShowGrid(true);
        table.setSelectionBackground(new Color(239, 246, 255));
        table.setSelectionForeground(COLOR_TEXT_MAIN);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(new Color(248, 250, 252));
        header.setForeground(COLOR_TEXT_MAIN);
        header.setReorderingAllowed(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, COLOR_BORDER));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(centerRenderer);
        }
    }
}
