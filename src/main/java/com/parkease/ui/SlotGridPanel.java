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
 * Panel Visualisasi 30 Slot Parkir sesuai PRD Bagian 4 (F02) dan 9.
 * Mengelompokkan slot per jenis kendaraan (Motor, Mobil, Truk),
 * menampilkan status warna (Hijau/Merah) disertai teks aksesibilitas (Kosong/Terisi),
 * tooltip plat & waktu masuk, serta interaksi klik untuk informasi detail slot.
 * Menerapkan pola Observer via ParkingListener untuk pembaruan data otomatis.
 */
public class SlotGridPanel extends JPanel implements ParkingListener {

    private final ParkingService parkingService;

    private final JPanel motorGridPanel = new JPanel(new GridLayout(2, 5, 10, 10));
    private final JPanel carGridPanel = new JPanel(new GridLayout(3, 5, 10, 10));
    private final JPanel truckGridPanel = new JPanel(new GridLayout(1, 5, 10, 10));

    private final JLabel totalSummaryLabel = new JLabel("Total: 30");
    private final JLabel freeSummaryLabel = new JLabel("Kosong: 30");
    private final JLabel usedSummaryLabel = new JLabel("Terisi: 0");

    private final Map<String, JButton> slotButtons = new HashMap<>();

    public SlotGridPanel(ParkingService parkingService) {
        this.parkingService = parkingService;
        initComponents();
        this.parkingService.addListener(this);
        refreshSlots();
    }

    private void initComponents() {
        setLayout(new BorderLayout(0, 16));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // Header Panel & Summary Badges
        JPanel headerPanel = new JPanel(new BorderLayout(8, 8));
        headerPanel.setOpaque(false);

        JPanel titleBox = new JPanel(new GridLayout(2, 1));
        titleBox.setOpaque(false);
        JLabel titleLabel = new JLabel("Visualisasi & Ketersediaan Slot Parkir");
        titleLabel.setFont(UITheme.FONT_TITLE);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        JLabel subtitleLabel = new JLabel("Pantau okupansi 30 slot secara real-time. Klik slot untuk informasi lengkap.");
        subtitleLabel.setFont(UITheme.FONT_REGULAR);
        subtitleLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

        titleBox.add(titleLabel);
        titleBox.add(subtitleLabel);
        headerPanel.add(titleBox, BorderLayout.WEST);

        // Badges Ringkasan Slot
        JPanel summaryPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        summaryPanel.setOpaque(false);

        totalSummaryLabel.setFont(UITheme.FONT_BOLD);
        totalSummaryLabel.setForeground(UITheme.COLOR_NAVY);

        freeSummaryLabel.setFont(UITheme.FONT_BOLD);
        freeSummaryLabel.setForeground(UITheme.COLOR_SUCCESS);

        usedSummaryLabel.setFont(UITheme.FONT_BOLD);
        usedSummaryLabel.setForeground(UITheme.COLOR_DANGER);

        summaryPanel.add(createBadge(totalSummaryLabel, new Color(225, 235, 245)));
        summaryPanel.add(createBadge(freeSummaryLabel, new Color(230, 246, 235)));
        summaryPanel.add(createBadge(usedSummaryLabel, new Color(254, 236, 235)));
        headerPanel.add(summaryPanel, BorderLayout.EAST);

        add(headerPanel, BorderLayout.NORTH);

        // Main Scrollable Content Panel
        JPanel mainContent = new JPanel();
        mainContent.setLayout(new BoxLayout(mainContent, BoxLayout.Y_AXIS));
        mainContent.setOpaque(false);

        // Motor Section (10 slot: M-01 s/d M-10)
        mainContent.add(createSectionCard("Slot Sepeda Motor (10 Slot: M-01 s/d M-10)", motorGridPanel));
        mainContent.add(Box.createVerticalStrut(14));

        // Mobil Section (15 slot: C-01 s/d C-15)
        mainContent.add(createSectionCard("Slot Mobil Penumpang (15 Slot: C-01 s/d C-15)", carGridPanel));
        mainContent.add(Box.createVerticalStrut(14));

        // Truk Section (5 slot: T-01 s/d T-05)
        mainContent.add(createSectionCard("Slot Truk / Kendaraan Besar (5 Slot: T-01 s/d T-05)", truckGridPanel));

        JScrollPane scrollPane = new JScrollPane(mainContent);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        add(scrollPane, BorderLayout.CENTER);
    }

    private JPanel createBadge(JLabel label, Color bgColor) {
        JPanel badge = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        badge.setBackground(bgColor);
        badge.setBorder(BorderFactory.createLineBorder(bgColor.darker(), 1));
        badge.add(label);
        return badge;
    }

    private JPanel createSectionCard(String title, JPanel gridPanel) {
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BorderLayout(0, 10));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(UITheme.FONT_SUBTITLE);
        titleLabel.setForeground(UITheme.COLOR_PRIMARY);
        card.add(titleLabel, BorderLayout.NORTH);

        gridPanel.setOpaque(false);
        card.add(gridPanel, BorderLayout.CENTER);
        return card;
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

        for (ParkingSlot slot : slots) {
            if (slot.isOccupied()) {
                used++;
            }
            JButton slotBtn = createSlotButton(slot, plateToTrx.get(slot.getPlate() != null ? slot.getPlate().toUpperCase(Locale.ROOT) : ""));
            slotButtons.put(slot.getCode(), slotBtn);

            if (slot.getType() == VehicleType.MOTOR) {
                motorGridPanel.add(slotBtn);
            } else if (slot.getType() == VehicleType.MOBIL) {
                carGridPanel.add(slotBtn);
            } else {
                truckGridPanel.add(slotBtn);
            }
        }

        int free = total - used;
        totalSummaryLabel.setText("Total: " + total);
        freeSummaryLabel.setText("Kosong: " + free);
        usedSummaryLabel.setText("Terisi: " + used);

        revalidate();
        repaint();
    }

    private JButton createSlotButton(ParkingSlot slot, Transaction trx) {
        boolean occupied = slot.isOccupied();
        String statusText = occupied ? "Terisi" : "Kosong";
        String plateText = occupied ? slot.getPlate() : "-";

        String btnHtml = String.format(
                "<html><center><b><font size='+1'>%s</font></b><br>" +
                "<font color='%s'><b>%s</b></font><br>" +
                "<font size='-1'>%s</font></center></html>",
                slot.getCode(),
                occupied ? "#DA3633" : "#2EA043",
                statusText,
                occupied ? plateText : "&nbsp;"
        );

        JButton btn = new JButton(btnHtml);
        btn.setFont(UITheme.FONT_REGULAR);
        btn.setFocusPainted(false);
        btn.setPreferredSize(new Dimension(100, 65));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        if (occupied) {
            btn.setBackground(new Color(254, 240, 240));
            btn.setBorder(BorderFactory.createLineBorder(UITheme.COLOR_DANGER, 2));
            String entryTimeStr = (trx != null) ? Formatter.formatDisplay(trx.getEntryTime()) : "Tidak diketahui";
            btn.setToolTipText(String.format("Slot: %s | Jenis: %s | Plat: %s | Masuk: %s",
                    slot.getCode(), slot.getType().getLabel(), slot.getPlate(), entryTimeStr));
        } else {
            btn.setBackground(new Color(242, 252, 244));
            btn.setBorder(BorderFactory.createLineBorder(UITheme.COLOR_SUCCESS, 1));
            btn.setToolTipText(String.format("Slot: %s | Jenis: %s | Status: Kosong (Siap Ditempati)",
                    slot.getCode(), slot.getType().getLabel()));
        }

        btn.addActionListener(e -> showSlotDetails(slot, trx));
        return btn;
    }

    private void showSlotDetails(ParkingSlot slot, Transaction trx) {
        StringBuilder info = new StringBuilder();
        info.append("=== INFORMASI DETAIL SLOT PARKIR ===\n\n");
        info.append("Kode Slot    : ").append(slot.getCode()).append("\n");
        info.append("Khusus Jenis : ").append(slot.getType().getLabel()).append("\n");
        info.append("Status       : ").append(slot.isOccupied() ? "TERISI" : "KOSONG").append("\n");

        if (slot.isOccupied()) {
            info.append("Nomor Polisi : ").append(slot.getPlate()).append("\n");
            if (trx != null) {
                info.append("ID Transaksi : ").append(trx.getId()).append("\n");
                info.append("Waktu Masuk  : ").append(Formatter.formatDisplay(trx.getEntryTime())).append("\n");
                info.append("Durasi Jalan : ").append(Formatter.formatDurationDescriptive(trx.getDuration(java.time.LocalDateTime.now()))).append("\n");
            }
        } else {
            info.append("Keterangan   : Slot tersedia untuk alokasi kendaraan berikutnya.\n");
        }

        JOptionPane.showMessageDialog(this, info.toString(), "Detail Slot " + slot.getCode(), JOptionPane.INFORMATION_MESSAGE);
    }

    @Override
    public void onDataChanged() {
        refreshSlots();
    }
}

