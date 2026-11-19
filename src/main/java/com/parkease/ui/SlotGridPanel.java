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
import java.util.*;
import java.util.List;

/**
 * Panel Visualisasi 30 Slot Parkir (Monitoring Slot Parkir) sesuai Desain Google Stitch.
 * Menyediakan tampilan Split 2 Kolom:
 * - Kolom Kiri: Kisi 30 slot terkelompok (Motor 2x5, Mobil 3x5, Truk 1x5).
 * - Kolom Kanan: Panel Detail Slot Terpilih real-time dan legenda warna.
 * - Header: Sub-header navigasi dan 3 badges ringkasan slot (Total, Tersedia, Terisi).
 */
public class SlotGridPanel extends JPanel implements ParkingListener {

    private final ParkingService parkingService;

    // Badges ringkasan di header
    private final JLabel totalBadgeLabel = new JLabel("Total: 30 Slot");
    private final JLabel freeBadgeLabel = new JLabel("Tersedia: 30");
    private final JLabel usedBadgeLabel = new JLabel("Terisi: 0");

    // Container grid per kategori
    private final JPanel motorGridPanel = new JPanel(new GridLayout(2, 5, 8, 8));
    private final JPanel carGridPanel = new JPanel(new GridLayout(3, 5, 8, 8));
    private final JPanel truckGridPanel = new JPanel(new GridLayout(1, 5, 8, 8));

    // Komponen Detail Slot Terpilih (Kolom Kanan)
    private JLabel detailCodeLabel;
    private JPanel detailStatusBadgePanel;
    private JLabel detailStatusBadgeLabel;
    private JLabel detailCategoryLabel;
    private JLabel detailPlateLabel;
    private JLabel detailEntryTimeLabel;
    private JLabel detailDurationLabel;

    private String selectedSlotCode = null;
    private final Map<String, JButton> slotButtons = new HashMap<>();

    public SlotGridPanel(ParkingService parkingService) {
        this.parkingService = parkingService;
        initComponents();
        this.parkingService.addListener(this);
        refreshSlots();
    }

    private void initComponents() {
        setLayout(new BorderLayout(0, 14));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // 1. Sub-Header Navigasi & Badges (Sesuai Gambar 3 Stitch)
        JPanel headerCard = new JPanel(new BorderLayout(10, 0)) {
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
        headerCard.setBorder(new EmptyBorder(8, 14, 8, 14));

        // Judul Sub-header
        JPanel leftHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftHeader.setOpaque(false);
        JLabel iconLabel = new JLabel("⊞");
        iconLabel.setFont(new Font(UITheme.FONT_HEADER.getName(), Font.BOLD, 18));
        iconLabel.setForeground(UITheme.COLOR_PRIMARY);

        JLabel titleLabel = new JLabel("Monitoring Slot Parkir");
        titleLabel.setFont(UITheme.FONT_HEADER);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        leftHeader.add(iconLabel);
        leftHeader.add(titleLabel);
        headerCard.add(leftHeader, BorderLayout.WEST);

        // Badges Ringkasan
        JPanel badgesPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        badgesPanel.setOpaque(false);

        badgesPanel.add(UITheme.createPillBadge(totalBadgeLabel, new Color(241, 245, 249), UITheme.COLOR_TEXT_MAIN, UITheme.COLOR_BORDER));
        badgesPanel.add(UITheme.createPillBadge(freeBadgeLabel, UITheme.COLOR_SUCCESS_BG, UITheme.COLOR_SUCCESS_TEXT, UITheme.COLOR_SUCCESS_BORDER));
        badgesPanel.add(UITheme.createPillBadge(usedBadgeLabel, UITheme.COLOR_DANGER_BG, UITheme.COLOR_DANGER_TEXT, UITheme.COLOR_DANGER_BORDER));

        headerCard.add(badgesPanel, BorderLayout.EAST);
        add(headerCard, BorderLayout.NORTH);

        // 2. Main Content Split: Kiri (Kisi Slot) & Kanan (Detail Terpilih)
        JPanel splitPanel = new JPanel(new BorderLayout(14, 0));
        splitPanel.setOpaque(false);

        // --- Kolom Kiri: Area Kisi Slot (Scrollable) ---
        JPanel gridContainer = new JPanel();
        gridContainer.setLayout(new BoxLayout(gridContainer, BoxLayout.Y_AXIS));
        gridContainer.setOpaque(false);

        gridContainer.add(createCategorySection("🏍  Kategori Motor (10 Slot: M-01 s/d M-10)", motorGridPanel));
        gridContainer.add(Box.createVerticalStrut(12));
        gridContainer.add(createCategorySection("🚗  Kategori Mobil (15 Slot: C-01 s/d C-15)", carGridPanel));
        gridContainer.add(Box.createVerticalStrut(12));
        gridContainer.add(createCategorySection("🚚  Kategori Truk / Bus (5 Slot: T-01 s/d T-05)", truckGridPanel));

        JScrollPane scrollPane = new JScrollPane(gridContainer);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        splitPanel.add(scrollPane, BorderLayout.CENTER);

        // --- Kolom Kanan: Detail Slot Terpilih ---
        JPanel rightDetailWrapper = new JPanel(new BorderLayout());
        rightDetailWrapper.setOpaque(false);
        rightDetailWrapper.setPreferredSize(new Dimension(300, 0));

        JPanel detailCard = UITheme.createCardPanel();
        detailCard.setLayout(new BorderLayout(0, 12));

        // Judul Detail
        JLabel detailTitle = new JLabel("ⓘ  Detail Slot Terpilih");
        detailTitle.setFont(UITheme.FONT_SUBTITLE);
        detailTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        detailCard.add(detailTitle, BorderLayout.NORTH);

        // Body Detail
        JPanel detailBody = new JPanel();
        detailBody.setLayout(new BoxLayout(detailBody, BoxLayout.Y_AXIS));
        detailBody.setOpaque(false);

        // Kode Slot
        JLabel lblKodeSlot = new JLabel("Kode Slot");
        lblKodeSlot.setFont(UITheme.FONT_REGULAR);
        lblKodeSlot.setForeground(UITheme.COLOR_TEXT_MUTED);
        detailBody.add(lblKodeSlot);

        detailCodeLabel = new JLabel("-");
        detailCodeLabel.setFont(new Font(UITheme.FONT_HEADER.getName(), Font.BOLD, 26));
        detailCodeLabel.setForeground(UITheme.COLOR_PRIMARY_HOVER);
        detailBody.add(detailCodeLabel);
        detailBody.add(Box.createVerticalStrut(10));

        // Status Saat Ini
        JLabel lblStatus = new JLabel("Status Saat Ini");
        lblStatus.setFont(UITheme.FONT_REGULAR);
        lblStatus.setForeground(UITheme.COLOR_TEXT_MUTED);
        detailBody.add(lblStatus);
        detailBody.add(Box.createVerticalStrut(4));

        detailStatusBadgeLabel = new JLabel("Kosong");
        detailStatusBadgePanel = UITheme.createPillBadge(detailStatusBadgeLabel, UITheme.COLOR_SUCCESS_BG, UITheme.COLOR_SUCCESS_TEXT, UITheme.COLOR_SUCCESS_BORDER);
        JPanel badgeWrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        badgeWrapper.setOpaque(false);
        badgeWrapper.add(detailStatusBadgePanel);
        detailBody.add(badgeWrapper);
        detailBody.add(Box.createVerticalStrut(12));

        // Kategori Kendaraan
        detailBody.add(createDetailRowHeader("Kategori Kendaraan"));
        detailCategoryLabel = createDetailRowValue("-");
        detailBody.add(detailCategoryLabel);
        detailBody.add(Box.createVerticalStrut(10));

        // Nomor Polisi
        detailBody.add(createDetailRowHeader("Nomor Polisi (Plat)"));
        detailPlateLabel = createDetailRowValue("-");
        detailPlateLabel.setFont(UITheme.FONT_BOLD);
        detailBody.add(detailPlateLabel);
        detailBody.add(Box.createVerticalStrut(10));

        // Waktu Masuk
        detailBody.add(createDetailRowHeader("Waktu Masuk"));
        detailEntryTimeLabel = createDetailRowValue("-");
        detailBody.add(detailEntryTimeLabel);
        detailBody.add(Box.createVerticalStrut(10));

        // Durasi Berjalan
        detailBody.add(createDetailRowHeader("Durasi Parkir"));
        detailDurationLabel = createDetailRowValue("-");
        detailBody.add(detailDurationLabel);
        detailBody.add(Box.createVerticalStrut(14));

        // Separator & Legenda Warna
        JSeparator sep = new JSeparator();
        sep.setForeground(UITheme.COLOR_BORDER);
        detailBody.add(sep);
        detailBody.add(Box.createVerticalStrut(10));

        JLabel legendHeader = new JLabel("Keterangan Warna:");
        legendHeader.setFont(UITheme.FONT_BOLD);
        legendHeader.setForeground(UITheme.COLOR_TEXT_MUTED);
        detailBody.add(legendHeader);
        detailBody.add(Box.createVerticalStrut(6));

        detailBody.add(createLegendItem(UITheme.COLOR_SUCCESS, "Hijau: Slot Kosong (Tersedia)"));
        detailBody.add(Box.createVerticalStrut(4));
        detailBody.add(createLegendItem(UITheme.COLOR_DANGER, "Merah: Slot Terisi (Aktif)"));

        detailCard.add(detailBody, BorderLayout.CENTER);
        rightDetailWrapper.add(detailCard, BorderLayout.CENTER);

        splitPanel.add(rightDetailWrapper, BorderLayout.EAST);
        add(splitPanel, BorderLayout.CENTER);
    }

    private JPanel createCategorySection(String title, JPanel grid) {
        JPanel section = UITheme.createCardPanel();
        section.setLayout(new BorderLayout(0, 10));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(UITheme.FONT_SUBTITLE);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        section.add(titleLabel, BorderLayout.NORTH);

        grid.setOpaque(false);
        section.add(grid, BorderLayout.CENTER);
        return section;
    }

    private JLabel createDetailRowHeader(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UITheme.FONT_REGULAR);
        l.setForeground(UITheme.COLOR_TEXT_MUTED);
        return l;
    }

    private JLabel createDetailRowValue(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UITheme.FONT_REGULAR);
        l.setForeground(UITheme.COLOR_TEXT_MAIN);
        return l;
    }

    private JPanel createLegendItem(Color dotColor, String desc) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setOpaque(false);

        JLabel dot = new JLabel("●");
        dot.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        dot.setForeground(dotColor);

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
                    defaultSelected = slot; // Default prioritas slot yang terisi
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
        String statusText = occupied ? "TERISI" : "KOSONG";
        String plateText = occupied ? slot.getPlate() : "";

        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                // Latar Belakang Kartu Slot
                Color bg = occupied ? UITheme.COLOR_DANGER_BG : UITheme.COLOR_SUCCESS_BG;
                Color border = occupied ? UITheme.COLOR_DANGER_BORDER : UITheme.COLOR_SUCCESS_BORDER;
                Color textCol = occupied ? UITheme.COLOR_DANGER_TEXT : UITheme.COLOR_SUCCESS_TEXT;

                // Sorotan jika slot sedang dipilih
                boolean isSelectedSlot = code.equalsIgnoreCase(selectedSlotCode);
                if (isSelectedSlot) {
                    border = UITheme.COLOR_PRIMARY;
                }

                g2.setColor(bg);
                g2.fillRoundRect(0, 0, w, h, 6, 6);
                g2.setColor(border);
                g2.setStroke(new BasicStroke(isSelectedSlot ? 2.0f : 1.0f));
                g2.drawRoundRect(0, 0, w - 1, h - 1, 6, 6);

                // Teks Kode Slot (Kiri Atas)
                g2.setColor(UITheme.COLOR_TEXT_MAIN);
                g2.setFont(UITheme.FONT_BOLD);
                g2.drawString(code, 8, 16);

                // Teks Status (Tengah)
                g2.setColor(textCol);
                g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 11));
                FontMetrics fm = g2.getFontMetrics();
                int stW = fm.stringWidth(statusText);
                g2.drawString(statusText, (w - stW) / 2, h / 2 + (occupied ? -2 : 4));

                // Plat Nomor jika terisi (Bawah)
                if (occupied && !plateText.isBlank()) {
                    g2.setColor(UITheme.COLOR_TEXT_MAIN);
                    g2.setFont(new Font(UITheme.FONT_REGULAR.getName(), Font.BOLD, 10));
                    FontMetrics pfm = g2.getFontMetrics();
                    int ptW = pfm.stringWidth(plateText);
                    g2.drawString(plateText, (w - ptW) / 2, h - 8);
                }

                g2.dispose();
            }
        };

        btn.setPreferredSize(new Dimension(86, occupied ? 56 : 50));
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setBorder(null);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        String entryTimeStr = (trx != null) ? Formatter.formatDisplay(trx.getEntryTime()) : "Tidak diketahui";
        btn.setToolTipText(occupied
                ? String.format("Slot: %s | Plat: %s | Masuk: %s", code, plateText, entryTimeStr)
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
            detailStatusBadgeLabel.setText("Terisi");
            detailStatusBadgeLabel.setForeground(UITheme.COLOR_DANGER_TEXT);
            detailStatusBadgePanel.setBackground(UITheme.COLOR_DANGER_BG);

            detailPlateLabel.setText(slot.getPlate());
            if (trx != null) {
                detailEntryTimeLabel.setText(Formatter.formatDisplay(trx.getEntryTime()));
                detailDurationLabel.setText(Formatter.formatDurationDescriptive(trx.getDuration(java.time.LocalDateTime.now())));
            } else {
                detailEntryTimeLabel.setText("Sedang Aktif");
                detailDurationLabel.setText("-");
            }
        } else {
            detailStatusBadgeLabel.setText("Tersedia");
            detailStatusBadgeLabel.setForeground(UITheme.COLOR_SUCCESS_TEXT);
            detailStatusBadgePanel.setBackground(UITheme.COLOR_SUCCESS_BG);

            detailPlateLabel.setText("-");
            detailEntryTimeLabel.setText("-");
            detailDurationLabel.setText("-");
        }

        detailStatusBadgePanel.revalidate();
        detailStatusBadgePanel.repaint();
    }

    @Override
    public void onDataChanged() {
        refreshSlots();
    }
}
