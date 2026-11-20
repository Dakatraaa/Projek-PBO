package com.parkease.ui;

import com.parkease.model.ParkingSlot;
import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingListener;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.*;
import java.util.List;

/**
 * Panel Visualisasi 30 Slot Parkir (Monitoring Slot Parkir) sesuai Desain Google Stitch.
 *
 * Responsif Sempurna:
 * - Menggunakan Scrollable yang melacak lebar viewport sehingga ke-5 kolom slot
 *   (M-01 s/d M-05, dst) SELALU muat dan TIDAK PERNAH terpotong di sisi kanan.
 * - Ukuran Normal (lebar >= 640): Split 2 Kolom (kisi slot 65% + detail 35%) tanpa scrollbar.
 * - Ukuran Sangat Kecil (lebar < 640): Panel detail disembunyikan otomatis, hanya
 *   menampilkan kisi slot dengan warna representatif (hijau/merah) + scroll vertikal.
 */
public class SlotGridPanel extends JPanel implements ParkingListener {

    private static final int COMPACT_WIDTH = 640;

    private final ParkingService parkingService;

    // Badges ringkasan di header
    private final JLabel totalBadgeLabel = new JLabel("Total: 30 Slot");
    private final JLabel freeBadgeLabel = new JLabel("Tersedia: 30");
    private final JLabel usedBadgeLabel = new JLabel("Terisi: 0");

    // Container grid per kategori (selalu 5 kolom rapi)
    private final JPanel motorGridPanel = new JPanel(new GridLayout(2, 5, 6, 6));
    private final JPanel carGridPanel = new JPanel(new GridLayout(3, 5, 6, 6));
    private final JPanel truckGridPanel = new JPanel(new GridLayout(1, 5, 6, 6));

    // Komponen Detail Slot Terpilih (Kolom Kanan)
    private JLabel detailCodeLabel;
    private JLabel detailStatusLabel;
    private JLabel detailCategoryLabel;
    private JLabel detailPlateLabel;
    private JLabel detailEntryTimeLabel;
    private JLabel detailDurationLabel;

    private String selectedSlotCode = null;
    private final Map<String, JButton> slotButtons = new HashMap<>();

    // Komponen Layout Responsif
    private JPanel headerCard;
    private JPanel headerInner;
    private JLabel titleLabel;
    private JPanel badgesPanel;

    private ResponsiveScrollPanel leftGridCard;
    private JPanel detailPanel;
    private JPanel contentContainer;
    private boolean isCompact = false;

    public SlotGridPanel(ParkingService parkingService) {
        this.parkingService = parkingService;
        initComponents();
        this.parkingService.addListener(this);
        refreshSlots();
    }

    private void initComponents() {
        setLayout(new BorderLayout(0, 10));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // 1. Sub-Header Responsif (Judul & Badges tidak bertumpuk)
        headerCard = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UITheme.COLOR_CARD_BG);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(UITheme.COLOR_BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        headerCard.setOpaque(false);
        headerCard.setBorder(new EmptyBorder(8, 12, 8, 12));

        titleLabel = new JLabel("Monitoring Slot Parkir");
        titleLabel.setFont(UITheme.FONT_HEADER);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        badgesPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        badgesPanel.setOpaque(false);
        badgesPanel.add(UITheme.createPillBadge(totalBadgeLabel, new Color(241, 245, 249), UITheme.COLOR_TEXT_MAIN, UITheme.COLOR_BORDER));
        badgesPanel.add(UITheme.createPillBadge(freeBadgeLabel, UITheme.COLOR_SUCCESS_BG, UITheme.COLOR_SUCCESS_TEXT, UITheme.COLOR_SUCCESS_BORDER));
        badgesPanel.add(UITheme.createPillBadge(usedBadgeLabel, UITheme.COLOR_DANGER_BG, UITheme.COLOR_DANGER_TEXT, UITheme.COLOR_DANGER_BORDER));

        headerInner = new JPanel(new BorderLayout(10, 6));
        headerInner.setOpaque(false);
        headerInner.add(titleLabel, BorderLayout.WEST);
        headerInner.add(badgesPanel, BorderLayout.EAST);
        headerCard.add(headerInner, BorderLayout.CENTER);

        add(headerCard, BorderLayout.NORTH);

        // 2. Kolom Kiri: Kartu Grid Semua Slot (Mengikuti lebar viewport agar tidak terpotong)
        leftGridCard = new ResponsiveScrollPanel();
        leftGridCard.setOpaque(false);
        leftGridCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        leftGridCard.setLayout(new BoxLayout(leftGridCard, BoxLayout.Y_AXIS));

        leftGridCard.add(createCategorySection("Motor (10 Slot: M-01 - M-10)", motorGridPanel));
        leftGridCard.add(Box.createVerticalStrut(8));
        leftGridCard.add(createCategorySection("Mobil (15 Slot: C-01 - C-15)", carGridPanel));
        leftGridCard.add(Box.createVerticalStrut(8));
        leftGridCard.add(createCategorySection("Truk / Bus (5 Slot: T-01 - T-05)", truckGridPanel));

        // 3. Kolom Kanan: Detail Slot Terpilih (Desain Card Bersih ala Dashboard)
        detailPanel = new JPanel();
        detailPanel.setOpaque(false);
        detailPanel.setLayout(new BoxLayout(detailPanel, BoxLayout.Y_AXIS));
        detailPanel.setPreferredSize(new Dimension(260, 0));
        detailPanel.setMinimumSize(new Dimension(240, 0));

        JLabel detailTitle = new JLabel("Detail Slot Terpilih");
        detailTitle.setFont(UITheme.FONT_SUBTITLE);
        detailTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        detailTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        detailPanel.add(detailTitle);
        detailPanel.add(Box.createVerticalStrut(8));

        detailCodeLabel = new JLabel("-");
        detailCodeLabel.setFont(new Font(UITheme.FONT_HEADER.getName(), Font.BOLD, 20));
        detailCodeLabel.setForeground(UITheme.COLOR_PRIMARY_HOVER);

        detailStatusLabel = new JLabel("Kosong");
        detailStatusLabel.setFont(new Font(UITheme.FONT_HEADER.getName(), Font.BOLD, 18));
        detailStatusLabel.setForeground(UITheme.COLOR_SUCCESS);

        detailCategoryLabel = new JLabel("-");
        detailCategoryLabel.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 14));
        detailCategoryLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        detailPlateLabel = new JLabel("-");
        detailPlateLabel.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 14));
        detailPlateLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        detailEntryTimeLabel = new JLabel("-");
        detailEntryTimeLabel.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 12));
        detailEntryTimeLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        detailDurationLabel = new JLabel("-");
        detailDurationLabel.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 12));
        detailDurationLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        // Baris 1: Kode Slot & Status (2 kartu berdampingan seperti dashboard)
        JPanel row1 = new JPanel(new GridLayout(1, 2, 8, 0));
        row1.setOpaque(false);
        row1.setAlignmentX(Component.LEFT_ALIGNMENT);
        row1.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        row1.add(createMetricCard("Kode Slot", detailCodeLabel));
        row1.add(createMetricCard("Status", detailStatusLabel));
        detailPanel.add(row1);
        detailPanel.add(Box.createVerticalStrut(8));

        // Baris 2: Kategori & Plat Nomor (2 kartu berdampingan)
        JPanel row2 = new JPanel(new GridLayout(1, 2, 8, 0));
        row2.setOpaque(false);
        row2.setAlignmentX(Component.LEFT_ALIGNMENT);
        row2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        row2.add(createMetricCard("Kategori", detailCategoryLabel));
        row2.add(createMetricCard("Plat Nomor", detailPlateLabel));
        detailPanel.add(row2);
        detailPanel.add(Box.createVerticalStrut(8));

        // Baris 3: Waktu Masuk (1 kartu lebar penuh)
        JPanel cardEntry = createMetricCard("Waktu Masuk", detailEntryTimeLabel);
        cardEntry.setAlignmentX(Component.LEFT_ALIGNMENT);
        cardEntry.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        detailPanel.add(cardEntry);
        detailPanel.add(Box.createVerticalStrut(8));

        // Baris 4: Durasi Parkir (1 kartu lebar penuh)
        JPanel cardDuration = createMetricCard("Durasi Parkir", detailDurationLabel);
        cardDuration.setAlignmentX(Component.LEFT_ALIGNMENT);
        cardDuration.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        detailPanel.add(cardDuration);
        detailPanel.add(Box.createVerticalStrut(10));

        // Baris 5: Legend (Kosong / Isi)
        JPanel legendRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        legendRow.setOpaque(false);
        legendRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        legendRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        legendRow.add(createLegendItem(UITheme.COLOR_SUCCESS, "Kosong"));
        legendRow.add(createLegendItem(UITheme.COLOR_DANGER, "Isi"));
        detailPanel.add(legendRow);
        detailPanel.add(Box.createVerticalGlue());

        // 4. Container Konten Utama
        contentContainer = new JPanel(new BorderLayout());
        contentContainer.setOpaque(false);
        add(contentContainer, BorderLayout.CENTER);

        // Layout Awal: Normal
        rebuildLayout(false);

        // Listener resize untuk adaptasi dinamis
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int w = getWidth();
                if (w > 0) {
                    boolean compact = (w < COMPACT_WIDTH);
                    if (compact != isCompact) {
                        isCompact = compact;
                        rebuildLayout(isCompact);
                    }
                }
            }
        });
    }

    /**
     * Rebuild tata letak berdasarkan mode compact vs normal.
     */
    private void rebuildLayout(boolean compact) {
        // Penataan Header agar judul & badge tidak bertumpuk
        headerInner.removeAll();
        if (compact) {
            headerInner.setLayout(new BoxLayout(headerInner, BoxLayout.Y_AXIS));
            titleLabel.setAlignmentX(LEFT_ALIGNMENT);
            badgesPanel.setAlignmentX(LEFT_ALIGNMENT);
            ((FlowLayout) badgesPanel.getLayout()).setAlignment(FlowLayout.LEFT);
            headerInner.add(titleLabel);
            headerInner.add(Box.createVerticalStrut(4));
            headerInner.add(badgesPanel);
        } else {
            headerInner.setLayout(new BorderLayout(10, 0));
            ((FlowLayout) badgesPanel.getLayout()).setAlignment(FlowLayout.RIGHT);
            headerInner.add(titleLabel, BorderLayout.WEST);
            headerInner.add(badgesPanel, BorderLayout.EAST);
        }
        headerCard.revalidate();
        headerCard.repaint();

        // Penataan Area Utama
        contentContainer.removeAll();
        if (compact) {
            // Sesuai permintaan: Hanya panel daftar slot dengan warna + bisa scroll bawah
            JScrollPane scroll = new JScrollPane(leftGridCard);
            scroll.setBorder(null);
            scroll.setOpaque(false);
            scroll.getViewport().setOpaque(false);
            scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
            scroll.getVerticalScrollBar().setUnitIncrement(16);
            contentContainer.add(scroll, BorderLayout.CENTER);
        } else {
            // Normal: 2 Kolom (kiri grid responsif, kanan detail compact ala dashboard)
            JPanel split = new JPanel(new GridBagLayout());
            split.setOpaque(false);

            GridBagConstraints gbc = new GridBagConstraints();
            gbc.fill = GridBagConstraints.BOTH;
            gbc.gridy = 0;
            gbc.weighty = 1.0;

            gbc.gridx = 0;
            gbc.weightx = 1.0;
            gbc.insets = new Insets(0, 0, 0, 12);
            split.add(leftGridCard, gbc);

            gbc.gridx = 1;
            gbc.weightx = 0.0;
            gbc.insets = new Insets(0, 0, 0, 0);
            split.add(detailPanel, gbc);

            contentContainer.add(split, BorderLayout.CENTER);
        }

        contentContainer.revalidate();
        contentContainer.repaint();
    }

    private JPanel createCategorySection(String title, JPanel grid) {
        JPanel section = new JPanel(new BorderLayout(0, 4));
        section.setOpaque(false);

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(UITheme.FONT_BOLD);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        section.add(titleLabel, BorderLayout.NORTH);
        grid.setOpaque(false);
        section.add(grid, BorderLayout.CENTER);
        return section;
    }

    private JPanel createMetricCard(String title, JLabel value) {
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BorderLayout(0, 4));
        card.setBorder(new EmptyBorder(8, 12, 8, 12));

        JLabel heading = new JLabel(title);
        heading.setFont(UITheme.FONT_REGULAR);
        heading.setForeground(UITheme.COLOR_TEXT_MUTED);

        card.add(heading, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private JPanel createLegendItem(Color dotColor, String desc) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        p.setOpaque(false);

        JPanel dot = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(dotColor);
                g2.fillOval(1, 2, 8, 8);
                g2.dispose();
            }
        };
        dot.setPreferredSize(new Dimension(10, 12));
        dot.setOpaque(false);

        JLabel text = new JLabel(desc);
        text.setFont(UITheme.FONT_REGULAR);
        text.setForeground(UITheme.COLOR_TEXT_MUTED);

        p.add(dot);
        p.add(text);
        return p;
    }

    public void refreshSlots() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refreshSlots);
            return;
        }

        List<ParkingSlot> slots = parkingService.getAllSlots();
        List<Transaction> activeTrx = parkingService.getActiveTransactions();
        Map<String, Transaction> plateToTrx = new HashMap<>();
        for (Transaction t : activeTrx) {
            plateToTrx.put(t.getPlate().toUpperCase(Locale.ROOT), t);
        }

        int total = slots.size();
        int used = 0;

        motorGridPanel.removeAll();
        carGridPanel.removeAll();
        truckGridPanel.removeAll();
        slotButtons.clear();

        ParkingSlot defaultSelected = null;

        for (ParkingSlot slot : slots) {
            if (slot.isOccupied()) {
                used++;
                if (defaultSelected == null) {
                    defaultSelected = slot;
                }
            }
            if (selectedSlotCode != null && slot.getCode().equalsIgnoreCase(selectedSlotCode)) {
                defaultSelected = slot;
            }

            Transaction trx = plateToTrx.get(slot.getPlate() != null ? slot.getPlate().toUpperCase(Locale.ROOT) : "");
            JButton btn = createSlotCardButton(slot, trx);
            slotButtons.put(slot.getCode(), btn);

            if (slot.getType() == VehicleType.MOTOR) {
                motorGridPanel.add(btn);
            } else if (slot.getType() == VehicleType.MOBIL) {
                carGridPanel.add(btn);
            } else {
                truckGridPanel.add(btn);
            }
        }

        if (defaultSelected == null && !slots.isEmpty()) {
            defaultSelected = slots.get(0);
        }

        int free = total - used;
        totalBadgeLabel.setText("Total: " + total + " Slot");
        freeBadgeLabel.setText("Tersedia: " + free);
        usedBadgeLabel.setText("Terisi: " + used);

        if (defaultSelected != null) {
            updateSelectedSlotDetail(defaultSelected, plateToTrx.get(defaultSelected.getPlate() != null ? defaultSelected.getPlate().toUpperCase(Locale.ROOT) : ""));
        }

        revalidate();
        repaint();
    }

    private JButton createSlotCardButton(ParkingSlot slot, Transaction trx) {
        boolean occupied = slot.isOccupied();
        String code = slot.getCode();
        String statusText = occupied ? "ISI" : "KOSONG";
        String plateText = occupied ? slot.getPlate() : "";

        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                // Warna kartu: hijau (kosong) atau merah (terisi)
                Color bg = occupied ? UITheme.COLOR_DANGER_BG : UITheme.COLOR_SUCCESS_BG;
                Color border = occupied ? UITheme.COLOR_DANGER_BORDER : UITheme.COLOR_SUCCESS_BORDER;
                Color textCol = occupied ? UITheme.COLOR_DANGER_TEXT : UITheme.COLOR_SUCCESS_TEXT;

                boolean isSelectedSlot = code.equalsIgnoreCase(selectedSlotCode);
                if (isSelectedSlot) {
                    border = UITheme.COLOR_PRIMARY;
                }

                g2.setColor(bg);
                g2.fillRoundRect(0, 0, w, h, 6, 6);
                g2.setColor(border);
                g2.setStroke(new BasicStroke(isSelectedSlot ? 2.0f : 1.0f));
                g2.drawRoundRect(0, 0, w - 1, h - 1, 6, 6);

                // Mode Ringkas (Compact): Hanya kode slot terpusat + warna (bersih & tidak terpotong)
                if (isCompact || h < 34 || w < 60) {
                    g2.setColor(UITheme.COLOR_TEXT_MAIN);
                    g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, Math.max(10, Math.min(13, h / 2))));
                    FontMetrics fm = g2.getFontMetrics();
                    int cw = fm.stringWidth(code);
                    int cy = (h - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(code, (w - cw) / 2, cy);
                } else if (h >= 38) {
                    // Mode Normal Vertikal
                    g2.setColor(UITheme.COLOR_TEXT_MAIN);
                    g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, Math.max(10, Math.min(12, h / 3))));
                    g2.drawString(code, 6, 14);

                    g2.setColor(textCol);
                    g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, Math.max(8, Math.min(10, h / 4))));
                    FontMetrics fm = g2.getFontMetrics();
                    int stW = fm.stringWidth(statusText);
                    g2.drawString(statusText, (w - stW) / 2, h / 2 + (occupied ? 0 : 3));

                    if (occupied && !plateText.isBlank()) {
                        g2.setColor(UITheme.COLOR_TEXT_MAIN);
                        g2.setFont(new Font(UITheme.FONT_REGULAR.getName(), Font.BOLD, 9));
                        FontMetrics pfm = g2.getFontMetrics();
                        int ptW = pfm.stringWidth(plateText);
                        g2.drawString(plateText, (w - ptW) / 2, h - 4);
                    }
                } else {
                    // Mode Sedang Horizontal
                    g2.setColor(UITheme.COLOR_TEXT_MAIN);
                    g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 10));
                    g2.drawString(code, 5, h / 2 + 4);

                    g2.setColor(textCol);
                    g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 9));
                    FontMetrics fm = g2.getFontMetrics();
                    String sub = (occupied && !plateText.isBlank()) ? plateText : statusText;
                    int stW = fm.stringWidth(sub);
                    g2.drawString(sub, w - stW - 5, h / 2 + 4);
                }

                g2.dispose();
            }
        };

        // KUNCI: lebar preferred 0 agar GridLayout membagi 5 kolom sama rata sesuai lebar layar
        btn.setPreferredSize(new Dimension(0, 38));
        btn.setMinimumSize(new Dimension(10, 24));
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(null);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        String entryTimeStr = (trx != null) ? Formatter.formatDisplay(trx.getEntryTime()) : "Tidak diketahui";
        btn.setToolTipText(occupied
                ? String.format("Slot: %s | Terisi: %s | Masuk: %s", code, plateText, entryTimeStr)
                : String.format("Slot: %s | Status: Kosong (Tersedia)", code));

        btn.addActionListener(e -> {
            selectedSlotCode = slot.getCode();
            updateSelectedSlotDetail(slot, trx);
            repaint();
        });

        return btn;
    }

    private void updateSelectedSlotDetail(ParkingSlot slot, Transaction trx) {
        this.selectedSlotCode = slot.getCode();
        detailCodeLabel.setText(slot.getCode());
        detailCategoryLabel.setText(slot.getType().getLabel());

        boolean occupied = slot.isOccupied();
        if (occupied) {
            detailStatusLabel.setText("Isi");
            detailStatusLabel.setForeground(UITheme.COLOR_DANGER);

            detailPlateLabel.setText(slot.getPlate() != null && !slot.getPlate().isBlank() ? slot.getPlate() : "-");
            detailPlateLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
            if (trx != null) {
                detailEntryTimeLabel.setText(Formatter.formatDisplay(trx.getEntryTime()));
                detailDurationLabel.setText(Formatter.formatDurationDescriptive(trx.getDuration(java.time.LocalDateTime.now())));
            } else {
                detailEntryTimeLabel.setText("Sedang Aktif");
                detailDurationLabel.setText("-");
            }
            detailEntryTimeLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
            detailDurationLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
        } else {
            detailStatusLabel.setText("Kosong");
            detailStatusLabel.setForeground(UITheme.COLOR_SUCCESS);

            detailPlateLabel.setText("-");
            detailPlateLabel.setForeground(UITheme.COLOR_TEXT_MUTED);
            detailEntryTimeLabel.setText("-");
            detailEntryTimeLabel.setForeground(UITheme.COLOR_TEXT_MUTED);
            detailDurationLabel.setText("-");
            detailDurationLabel.setForeground(UITheme.COLOR_TEXT_MUTED);
        }
    }

    @Override
    public void onDataChanged() {
        refreshSlots();
    }

    private static class ResponsiveScrollPanel extends JPanel implements Scrollable {
        public ResponsiveScrollPanel() {
            super();
        }
        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }
        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }
        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }
        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 64;
        }
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(UITheme.COLOR_CARD_BG);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.setColor(UITheme.COLOR_BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
