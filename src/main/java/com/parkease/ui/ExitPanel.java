package com.parkease.ui;

import com.parkease.model.ParkingException;
import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.Duration;
import java.util.concurrent.ExecutionException;

/**
 * Panel Layanan Kendaraan Keluar (Check-out & Pratinjau Tarif) sesuai Desain Google Stitch.
 * Menyediakan layout 2 Kolom:
 * - Kolom Kiri: Card Pencarian Kendaraan (Field + Tombol Cari) & Card Ringkasan Tarif Parkir.
 * - Kolom Kanan: Card Informasi Kendaraan Ditemukan (Badge Status, Plat, Jenis, Slot, Waktu, Durasi)
 *               & Card Estimasi Biaya Parkir (Total Biaya format besar) serta tombol Konfirmasi Keluar.
 * - Eksekusi background via SwingWorker non-blocking dan proteksi expectedFee (F04).
 */
public class ExitPanel extends JPanel {

    private final ParkingService parkingService;

    // Field pencarian & tombol
    private JTextField plateField;
    private JButton searchButton;

    // Komponen Kolom Kanan (Informasi Kendaraan)
    private JPanel rightContainer;
    private JLabel statusBadgeLabel;
    private JPanel statusBadgePanel;

    private JLabel valPlateLabel;
    private JLabel valTypeLabel;
    private JLabel valSlotLabel;
    private JLabel valEntryTimeLabel;
    private JLabel valExitTimeLabel;
    private JLabel valDurationLabel;

    // Komponen Estimasi Biaya
    private JLabel formulaLabel;
    private JLabel totalFeeBigLabel;

    private JButton resetButton;
    private JButton checkOutButton;
    private JLabel notificationLabel;

    private Long expectedFee = null;
    private String verifiedPlate = null;

    public ExitPanel(ParkingService parkingService) {
        this.parkingService = parkingService;
        initComponents();
    }

    private void initComponents() {
        setLayout(new BorderLayout(0, 14));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // 1. Sub-Header Navigasi & Status Gerbang (Sesuai Gambar 2 Stitch)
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

        JPanel leftHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftHeader.setOpaque(false);
        JLabel iconLabel = new JLabel("⬅");
        iconLabel.setFont(new Font(UITheme.FONT_HEADER.getName(), Font.BOLD, 16));
        iconLabel.setForeground(UITheme.COLOR_PRIMARY);

        JLabel titleLabel = new JLabel("Kendaraan Keluar");
        titleLabel.setFont(UITheme.FONT_HEADER);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        JLabel subtitleLabel = new JLabel("•  Loket Pembayaran & Validasi Keluar");
        subtitleLabel.setFont(UITheme.FONT_REGULAR);
        subtitleLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

        leftHeader.add(iconLabel);
        leftHeader.add(titleLabel);
        leftHeader.add(subtitleLabel);
        headerCard.add(leftHeader, BorderLayout.WEST);

        // Indikator Gerbang Siap di Kanan
        JLabel gateLabel = new JLabel("● Gerbang Keluar: Siap");
        gateLabel.setFont(UITheme.FONT_BOLD);
        gateLabel.setForeground(UITheme.COLOR_SUCCESS_TEXT);
        JPanel gateBadge = UITheme.createPillBadge(gateLabel, UITheme.COLOR_SUCCESS_BG, UITheme.COLOR_SUCCESS_TEXT, UITheme.COLOR_SUCCESS_BORDER);
        headerCard.add(gateBadge, BorderLayout.EAST);

        add(headerCard, BorderLayout.NORTH);

        // 2. Main Content Split: Kiri (Pencarian & Tarif) & Kanan (Hasil & Bayar)
        JPanel splitPanel = new JPanel(new BorderLayout(14, 0));
        splitPanel.setOpaque(false);

        // --- KOLOM KIRI (380px) ---
        JPanel leftColumn = new JPanel();
        leftColumn.setLayout(new BoxLayout(leftColumn, BoxLayout.Y_AXIS));
        leftColumn.setOpaque(false);
        leftColumn.setPreferredSize(new Dimension(380, 0));

        // Card Kiri 1: Pencarian Kendaraan
        JPanel searchCard = UITheme.createCardPanel();
        searchCard.setLayout(new BoxLayout(searchCard, BoxLayout.Y_AXIS));

        JLabel searchTitle = new JLabel("🔍  Pencarian Kendaraan");
        searchTitle.setFont(UITheme.FONT_SUBTITLE);
        searchTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        searchCard.add(searchTitle);
        searchCard.add(Box.createVerticalStrut(12));

        JLabel lblPlate = new JLabel("Nomor Polisi");
        lblPlate.setFont(UITheme.FONT_BOLD);
        lblPlate.setForeground(UITheme.COLOR_TEXT_MAIN);
        searchCard.add(lblPlate);
        searchCard.add(Box.createVerticalStrut(6));

        // Field + Tombol Cari Inlined
        JPanel searchInputRow = new JPanel(new BorderLayout(8, 0));
        searchInputRow.setOpaque(false);
        searchInputRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        plateField = new JTextField();
        plateField.setFont(new Font(plateField.getFont().getName(), Font.BOLD, 15));
        plateField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.COLOR_BORDER_STRONG, 1),
                new EmptyBorder(6, 10, 6, 10)
        ));
        plateField.setToolTipText("Masukkan plat nomor (misal: AD 1234 KL)");

        searchButton = UITheme.createPrimaryButton("🔍 Cari");
        searchButton.setPreferredSize(new Dimension(86, 40));

        searchInputRow.add(plateField, BorderLayout.CENTER);
        searchInputRow.add(searchButton, BorderLayout.EAST);
        searchCard.add(searchInputRow);
        searchCard.add(Box.createVerticalStrut(8));

        JLabel searchHint = new JLabel("<html><font color='#64748B'>Masukkan nomor polisi kendaraan yang akan keluar untuk menghitung durasi dan biaya parkir.</font></html>");
        searchHint.setFont(UITheme.FONT_TABLE);
        searchCard.add(searchHint);

        leftColumn.add(searchCard);
        leftColumn.add(Box.createVerticalStrut(14));

        // Card Kiri 2: Ringkasan Tarif Parkir
        JPanel rateCard = UITheme.createCardPanel();
        rateCard.setLayout(new BorderLayout(0, 10));

        JLabel rateTitle = new JLabel("ⓘ  Ringkasan Tarif Parkir");
        rateTitle.setFont(UITheme.FONT_SUBTITLE);
        rateTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        rateCard.add(rateTitle, BorderLayout.NORTH);

        JPanel rateRows = new JPanel(new GridLayout(4, 1, 0, 6));
        rateRows.setOpaque(false);

        // Header Tabel Tarif
        JPanel thRow = createRateRow("Jenis Kendaraan", "Tarif / Jam", true, false);
        JPanel r1 = createRateRow("Sepeda Motor", "Rp 2.000", false, false);
        JPanel r2 = createRateRow("Mobil Penumpang", "Rp 5.000", false, false);
        JPanel r3 = createRateRow("● Truk / Bus", "Rp 8.000", false, true);

        rateRows.add(thRow);
        rateRows.add(r1);
        rateRows.add(r2);
        rateRows.add(r3);
        rateCard.add(rateRows, BorderLayout.CENTER);

        leftColumn.add(rateCard);
        splitPanel.add(leftColumn, BorderLayout.WEST);

        // --- KOLOM KANAN (Area Hasil & Konfirmasi) ---
        rightContainer = new JPanel();
        rightContainer.setLayout(new BoxLayout(rightContainer, BoxLayout.Y_AXIS));
        rightContainer.setOpaque(false);

        // Card Kanan 1: Informasi Kendaraan yang Ditemukan
        JPanel vehicleInfoCard = UITheme.createCardPanel();
        vehicleInfoCard.setLayout(new BorderLayout(0, 14));

        JPanel vhHeader = new JPanel(new BorderLayout());
        vhHeader.setOpaque(false);
        JLabel vhTitle = new JLabel("✓  Informasi Kendaraan yang Ditemukan");
        vhTitle.setFont(UITheme.FONT_SUBTITLE);
        vhTitle.setForeground(UITheme.COLOR_TEXT_MAIN);

        statusBadgeLabel = new JLabel("STATUS: BELUM CARI");
        statusBadgePanel = UITheme.createPillBadge(statusBadgeLabel, new Color(241, 245, 249), UITheme.COLOR_TEXT_MUTED, UITheme.COLOR_BORDER);

        vhHeader.add(vhTitle, BorderLayout.WEST);
        vhHeader.add(statusBadgePanel, BorderLayout.EAST);
        vehicleInfoCard.add(vhHeader, BorderLayout.NORTH);

        // Grid 3 Kolom Informasi
        JPanel infoGrid = new JPanel(new GridLayout(2, 3, 14, 12));
        infoGrid.setOpaque(false);

        valPlateLabel = new JLabel("-");
        valPlateLabel.setFont(new Font(UITheme.FONT_TITLE.getName(), Font.BOLD, 17));
        valPlateLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        valTypeLabel = new JLabel("-");
        valTypeLabel.setFont(UITheme.FONT_BOLD);
        valTypeLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        valSlotLabel = new JLabel("-");
        valSlotLabel.setFont(UITheme.FONT_BOLD);
        valSlotLabel.setForeground(UITheme.COLOR_PRIMARY_HOVER);

        valEntryTimeLabel = new JLabel("-");
        valEntryTimeLabel.setFont(UITheme.FONT_REGULAR);
        valEntryTimeLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        valExitTimeLabel = new JLabel("-");
        valExitTimeLabel.setFont(UITheme.FONT_REGULAR);
        valExitTimeLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        valDurationLabel = new JLabel("-");
        valDurationLabel.setFont(UITheme.FONT_BOLD);
        valDurationLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        infoGrid.add(createLabeledCell("Nomor Polisi", valPlateLabel));
        infoGrid.add(createLabeledCell("Jenis Kendaraan", valTypeLabel));
        infoGrid.add(createLabeledCell("Slot Parkir", valSlotLabel));

        infoGrid.add(createLabeledCell("Waktu Masuk", valEntryTimeLabel));
        infoGrid.add(createLabeledCell("Waktu Keluar", valExitTimeLabel));
        infoGrid.add(createLabeledCell("Durasi Parkir", valDurationLabel));

        vehicleInfoCard.add(infoGrid, BorderLayout.CENTER);
        rightContainer.add(vehicleInfoCard);
        rightContainer.add(Box.createVerticalStrut(14));

        // Card Kanan 2: Estimasi Biaya Parkir
        JPanel feeCard = UITheme.createCardPanel();
        feeCard.setLayout(new BorderLayout(0, 10));

        JPanel feeTopRow = new JPanel(new BorderLayout());
        feeTopRow.setOpaque(false);
        JLabel feeTitle = new JLabel("ESTIMASI BIAYA PARKIR");
        feeTitle.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 11));
        feeTitle.setForeground(UITheme.COLOR_TEXT_MUTED);

        formulaLabel = new JLabel(" ");
        formulaLabel.setFont(UITheme.FONT_REGULAR);
        formulaLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

        feeTopRow.add(feeTitle, BorderLayout.WEST);
        feeTopRow.add(formulaLabel, BorderLayout.EAST);
        feeCard.add(feeTopRow, BorderLayout.NORTH);

        JPanel feeMainRow = new JPanel(new BorderLayout(10, 0));
        feeMainRow.setOpaque(false);

        JPanel feeLeftText = new JPanel();
        feeLeftText.setLayout(new BoxLayout(feeLeftText, BoxLayout.Y_AXIS));
        feeLeftText.setOpaque(false);

        JLabel lblTotal = new JLabel("TOTAL BIAYA");
        lblTotal.setFont(UITheme.FONT_BOLD);
        lblTotal.setForeground(UITheme.COLOR_TEXT_MAIN);

        JLabel lblSubTotal = new JLabel("Bayar di loket sebelum gerbang terbuka");
        lblSubTotal.setFont(UITheme.FONT_TABLE);
        lblSubTotal.setForeground(UITheme.COLOR_TEXT_MUTED);

        feeLeftText.add(lblTotal);
        feeLeftText.add(lblSubTotal);
        feeMainRow.add(feeLeftText, BorderLayout.WEST);

        totalFeeBigLabel = new JLabel("IDR Rp 0");
        totalFeeBigLabel.setFont(new Font(UITheme.FONT_HEADER.getName(), Font.BOLD, 26));
        totalFeeBigLabel.setForeground(UITheme.COLOR_PRIMARY);
        feeMainRow.add(totalFeeBigLabel, BorderLayout.EAST);

        feeCard.add(feeMainRow, BorderLayout.CENTER);
        rightContainer.add(feeCard);
        rightContainer.add(Box.createVerticalStrut(14));

        // Tombol Aksi Bawah
        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actionRow.setOpaque(false);

        notificationLabel = new JLabel(" ");
        notificationLabel.setFont(UITheme.FONT_REGULAR);

        resetButton = UITheme.createSecondaryButton("🔄 Reset");
        resetButton.setPreferredSize(new Dimension(100, 42));

        checkOutButton = UITheme.createPrimaryButton("🧾  Konfirmasi Kendaraan Keluar");
        checkOutButton.setPreferredSize(new Dimension(260, 42));
        checkOutButton.setEnabled(false);

        actionRow.add(notificationLabel);
        actionRow.add(resetButton);
        actionRow.add(checkOutButton);
        rightContainer.add(actionRow);

        splitPanel.add(rightContainer, BorderLayout.CENTER);
        add(splitPanel, BorderLayout.CENTER);

        // Event Listeners
        searchButton.addActionListener(e -> executePreview());
        plateField.addActionListener(e -> executePreview());
        checkOutButton.addActionListener(e -> executeCheckOut());
        resetButton.addActionListener(e -> resetForm());
    }

    private JPanel createRateRow(String col1, String col2, boolean isHeader, boolean isHighlighted) {
        JPanel r = new JPanel(new BorderLayout());
        r.setOpaque(false);

        JLabel l1 = new JLabel(col1);
        JLabel l2 = new JLabel(col2);

        if (isHeader) {
            l1.setFont(UITheme.FONT_BOLD);
            l1.setForeground(UITheme.COLOR_TEXT_MUTED);
            l2.setFont(UITheme.FONT_BOLD);
            l2.setForeground(UITheme.COLOR_TEXT_MUTED);
        } else {
            l1.setFont(UITheme.FONT_REGULAR);
            l2.setFont(UITheme.FONT_BOLD);
            if (isHighlighted) {
                l1.setForeground(UITheme.COLOR_PRIMARY);
                l2.setForeground(UITheme.COLOR_PRIMARY);
            } else {
                l1.setForeground(UITheme.COLOR_TEXT_MAIN);
                l2.setForeground(UITheme.COLOR_TEXT_MAIN);
            }
        }

        r.add(l1, BorderLayout.WEST);
        r.add(l2, BorderLayout.EAST);
        return r;
    }

    private JPanel createLabeledCell(String labelText, JLabel valueLabel) {
        JPanel cell = new JPanel();
        cell.setLayout(new BoxLayout(cell, BoxLayout.Y_AXIS));
        cell.setOpaque(false);

        JLabel lbl = new JLabel(labelText);
        lbl.setFont(UITheme.FONT_TABLE);
        lbl.setForeground(UITheme.COLOR_TEXT_MUTED);

        cell.add(lbl);
        cell.add(Box.createVerticalStrut(2));
        cell.add(valueLabel);
        return cell;
    }

    private void executePreview() {
        String rawPlate = plateField.getText();
        if (rawPlate == null || rawPlate.isBlank()) {
            JOptionPane.showMessageDialog(this, "Nomor polisi wajib diisi", "Peringatan", JOptionPane.WARNING_MESSAGE);
            plateField.requestFocusInWindow();
            return;
        }

        setButtonsEnabled(false);
        notificationLabel.setText("Mencari data kendaraan...");
        notificationLabel.setForeground(UITheme.COLOR_PRIMARY);

        SwingWorker<Transaction, Void> worker = new SwingWorker<>() {
            @Override
            protected Transaction doInBackground() throws Exception {
                return parkingService.previewCheckOut(rawPlate);
            }

            @Override
            protected void done() {
                setButtonsEnabled(true);
                try {
                    Transaction preview = get();
                    expectedFee = preview.getFee();
                    verifiedPlate = preview.getPlate();

                    // Update UI Rincian
                    statusBadgeLabel.setText("STATUS: TERDAFTAR");
                    statusBadgeLabel.setForeground(UITheme.COLOR_SUCCESS_TEXT);
                    statusBadgePanel.setBackground(UITheme.COLOR_SUCCESS_BG);

                    valPlateLabel.setText(preview.getPlate());
                    String icon = switch (preview.getType()) {
                        case MOTOR -> "🏍  Motor";
                        case MOBIL -> "🚗  Mobil";
                        case TRUK -> "🚚  Truk";
                    };
                    valTypeLabel.setText(icon);
                    valSlotLabel.setText("📍 " + preview.getSlotCode());

                    valEntryTimeLabel.setText(Formatter.formatDisplay(preview.getEntryTime()));
                    valExitTimeLabel.setText(Formatter.formatDisplay(preview.getExitTime()));

                    Duration dur = preview.getDuration(preview.getExitTime());
                    long hours = Math.max(1L, (dur.getSeconds() + 3599L) / 3600L);
                    valDurationLabel.setText(String.format("%s (Dibulatkan %d Jam)", Formatter.formatDurationDescriptive(dur), hours));

                    // Update Estimasi Biaya
                    VehicleType vt = preview.getType();
                    formulaLabel.setText(String.format("%s x %d Jam", Formatter.formatRupiah(vt.getHourlyRate()), hours));
                    totalFeeBigLabel.setText("IDR " + Formatter.formatRupiah(preview.getFee()));

                    checkOutButton.setEnabled(true);
                    notificationLabel.setText("Data ditemukan. Silakan konfirmasi pembayaran.");
                    notificationLabel.setForeground(UITheme.COLOR_SUCCESS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    String errorMsg = (cause instanceof ParkingException) ? cause.getMessage() : "Kesalahan: " + cause.getMessage();
                    clearPreviewData();
                    notificationLabel.setText(errorMsg);
                    notificationLabel.setForeground(UITheme.COLOR_DANGER);
                    JOptionPane.showMessageDialog(ExitPanel.this, errorMsg, "Pencarian Gagal", JOptionPane.WARNING_MESSAGE);
                }
            }
        };

        worker.execute();
    }

    private void executeCheckOut() {
        if (verifiedPlate == null || expectedFee == null) {
            JOptionPane.showMessageDialog(this, "Silakan lakukan pencarian tarif terlebih dahulu.", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setButtonsEnabled(false);
        notificationLabel.setText("Memproses pembayaran & pelepasan slot...");
        notificationLabel.setForeground(UITheme.COLOR_PRIMARY);

        SwingWorker<Transaction, Void> worker = new SwingWorker<>() {
            @Override
            protected Transaction doInBackground() throws Exception {
                return parkingService.checkOut(verifiedPlate, expectedFee);
            }

            @Override
            protected void done() {
                setButtonsEnabled(true);
                try {
                    Transaction completed = get();
                    String message = String.format(
                            "Pembayaran Berhasil! Kendaraan Telah Keluar.\n\n" +
                            "ID Transaksi : %s\n" +
                            "Nomor Polisi : %s\n" +
                            "Slot Dilepas : %s\n" +
                            "Total Bayar  : %s\n" +
                            "Waktu Keluar : %s",
                            completed.getId(),
                            completed.getPlate(),
                            completed.getSlotCode(),
                            Formatter.formatRupiah(completed.getFee()),
                            Formatter.formatDisplay(completed.getExitTime())
                    );

                    JOptionPane.showMessageDialog(ExitPanel.this, message, "Check-out Selesai", JOptionPane.INFORMATION_MESSAGE);
                    resetForm();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    String errorMsg = (cause instanceof ParkingException) ? cause.getMessage() : "Kesalahan: " + cause.getMessage();
                    notificationLabel.setText(errorMsg);
                    notificationLabel.setForeground(UITheme.COLOR_DANGER);
                    JOptionPane.showMessageDialog(ExitPanel.this, errorMsg, "Gagal Check-out", JOptionPane.WARNING_MESSAGE);
                    checkOutButton.setEnabled(false);
                }
            }
        };

        worker.execute();
    }

    private void resetForm() {
        plateField.setText("");
        clearPreviewData();
        notificationLabel.setText(" ");
        plateField.requestFocusInWindow();
    }

    private void clearPreviewData() {
        expectedFee = null;
        verifiedPlate = null;
        checkOutButton.setEnabled(false);

        statusBadgeLabel.setText("STATUS: BELUM CARI");
        statusBadgeLabel.setForeground(UITheme.COLOR_TEXT_MUTED);
        statusBadgePanel.setBackground(new Color(241, 245, 249));

        valPlateLabel.setText("-");
        valTypeLabel.setText("-");
        valSlotLabel.setText("-");
        valEntryTimeLabel.setText("-");
        valExitTimeLabel.setText("-");
        valDurationLabel.setText("-");

        formulaLabel.setText(" ");
        totalFeeBigLabel.setText("IDR Rp 0");
    }

    private void setButtonsEnabled(boolean enabled) {
        searchButton.setEnabled(enabled);
        plateField.setEnabled(enabled);
        resetButton.setEnabled(enabled);
        if (!enabled) {
            checkOutButton.setEnabled(false);
        }
    }
}
