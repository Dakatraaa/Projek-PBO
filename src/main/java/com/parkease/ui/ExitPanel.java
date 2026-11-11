package com.parkease.ui;

import com.parkease.model.ParkingException;
import com.parkease.model.Transaction;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.ExecutionException;

/**
 * Panel Layanan Kendaraan Keluar (Check-out & Pratinjau Biaya) sesuai PRD Bagian 1.1, 4 (F03, F04), 8.1, 8.2, dan 9.
 * Mengimplementasikan alur:
 * 1. Pencarian plat aktif & pratinjau tarif (previewCheckOut).
 * 2. Konfirmasi check-out dengan parameter expectedFee.
 * 3. Penolakan atomik jika tarif berubah antara saat preview dan checkout (F04).
 * 4. Pemrosesan background aman via SwingWorker dan penonaktifan tombol selama proses.
 */
public class ExitPanel extends JPanel {

    private final ParkingService parkingService;

    private JTextField plateField;
    private JButton previewButton;
    private JButton checkOutButton;
    private JButton resetButton;

    private JPanel previewCard;
    private JLabel trxIdLabel;
    private JLabel plateLabel;
    private JLabel typeLabel;
    private JLabel slotLabel;
    private JLabel entryTimeLabel;
    private JLabel exitTimeLabel;
    private JLabel durationLabel;
    private JLabel totalFeeLabel;
    private JLabel statusLabel;

    private Long expectedFee = null;
    private String verifiedPlate = null;

    public ExitPanel(ParkingService parkingService) {
        this.parkingService = parkingService;
        initComponents();
    }

    private void initComponents() {
        setLayout(new BorderLayout(0, 16));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // Header Panel
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setOpaque(false);
        JLabel titleLabel = new JLabel("Kendaraan Keluar (Check-out)");
        titleLabel.setFont(UITheme.FONT_TITLE);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        JLabel subtitleLabel = new JLabel("Pencarian kendaraan aktif, pratinjau tarif durasi nyata, dan penyelesaian pembayaran");
        subtitleLabel.setFont(UITheme.FONT_REGULAR);
        subtitleLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

        headerPanel.add(titleLabel, BorderLayout.NORTH);
        headerPanel.add(subtitleLabel, BorderLayout.SOUTH);
        add(headerPanel, BorderLayout.NORTH);

        // Main Content Panel (Search Card & Preview Receipt Card)
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setOpaque(false);

        // Card 1: Input Pencarian Plat
        JPanel searchCard = UITheme.createCardPanel();
        searchCard.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel searchTitle = new JLabel("Cari Plat Nomor Kendaraan Aktif:");
        searchTitle.setFont(UITheme.FONT_BOLD);
        searchTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 3;
        searchCard.add(searchTitle, gbc);

        plateField = new JTextField(20);
        plateField.setFont(new Font(plateField.getFont().getName(), Font.BOLD, 15));
        plateField.setToolTipText("Masukkan nomor polisi (misal: B 777 XYZ atau AD 1234 AB)");
        gbc.gridy = 1;
        gbc.gridwidth = 2;
        searchCard.add(plateField, gbc);

        previewButton = UITheme.createPrimaryButton("Pratinjau Tarif");
        gbc.gridx = 2;
        gbc.gridwidth = 1;
        searchCard.add(previewButton, gbc);

        contentPanel.add(searchCard);
        contentPanel.add(Box.createVerticalStrut(14));

        // Card 2: Hasil Pratinjau Tarif
        previewCard = UITheme.createCardPanel();
        previewCard.setLayout(new BorderLayout(10, 10));

        JLabel previewTitle = new JLabel("Rincian Estimasi Biaya Parkir (Preview)");
        previewTitle.setFont(UITheme.FONT_SUBTITLE);
        previewTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        previewCard.add(previewTitle, BorderLayout.NORTH);

        JPanel detailsGrid = new JPanel(new GridLayout(4, 4, 10, 8));
        detailsGrid.setOpaque(false);

        trxIdLabel = createValueLabel("-");
        plateLabel = createValueLabel("-");
        typeLabel = createValueLabel("-");
        slotLabel = createValueLabel("-");
        entryTimeLabel = createValueLabel("-");
        exitTimeLabel = createValueLabel("-");
        durationLabel = createValueLabel("-");
        totalFeeLabel = createValueLabel("Rp0");
        totalFeeLabel.setFont(new Font(UITheme.FONT_TITLE.getName(), Font.BOLD, 18));
        totalFeeLabel.setForeground(UITheme.COLOR_DANGER);

        detailsGrid.add(createHeaderLabel("ID Transaksi:"));
        detailsGrid.add(trxIdLabel);
        detailsGrid.add(createHeaderLabel("Nomor Polisi:"));
        detailsGrid.add(plateLabel);

        detailsGrid.add(createHeaderLabel("Jenis Kendaraan:"));
        detailsGrid.add(typeLabel);
        detailsGrid.add(createHeaderLabel("Slot Ditempati:"));
        detailsGrid.add(slotLabel);

        detailsGrid.add(createHeaderLabel("Waktu Masuk:"));
        detailsGrid.add(entryTimeLabel);
        detailsGrid.add(createHeaderLabel("Waktu Keluar:"));
        detailsGrid.add(exitTimeLabel);

        detailsGrid.add(createHeaderLabel("Durasi Dihitung:"));
        detailsGrid.add(durationLabel);
        detailsGrid.add(createHeaderLabel("Total Tarif:"));
        detailsGrid.add(totalFeeLabel);

        previewCard.add(detailsGrid, BorderLayout.CENTER);

        // Action Panel Bawah Card
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        actionPanel.setOpaque(false);

        statusLabel = new JLabel("Silakan masukkan nomor polisi lalu klik 'Pratinjau Tarif'.");
        statusLabel.setFont(UITheme.FONT_REGULAR);
        statusLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

        checkOutButton = UITheme.createPrimaryButton("Konfirmasi & Bayar (Check-out)");
        checkOutButton.setBackground(UITheme.COLOR_SUCCESS);
        checkOutButton.setEnabled(false); // Hanya aktif sesudah preview

        resetButton = UITheme.createSecondaryButton("Batal / Reset");

        actionPanel.add(statusLabel);
        actionPanel.add(checkOutButton);
        actionPanel.add(resetButton);

        previewCard.add(actionPanel, BorderLayout.SOUTH);
        contentPanel.add(previewCard);

        add(contentPanel, BorderLayout.CENTER);

        // Listeners
        previewButton.addActionListener(e -> executePreview());
        plateField.addActionListener(e -> executePreview());
        checkOutButton.addActionListener(e -> executeCheckOut());
        resetButton.addActionListener(e -> resetForm());
    }

    private JLabel createHeaderLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(UITheme.FONT_BOLD);
        lbl.setForeground(UITheme.COLOR_TEXT_MAIN);
        return lbl;
    }

    private JLabel createValueLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(UITheme.FONT_REGULAR);
        lbl.setForeground(UITheme.COLOR_TEXT_MUTED);
        return lbl;
    }

    private void executePreview() {
        String rawPlate = plateField.getText();
        if (rawPlate == null || rawPlate.isBlank()) {
            JOptionPane.showMessageDialog(this, "Nomor polisi wajib diisi", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setButtonsEnabled(false);
        statusLabel.setText("Mengambil data pratinjau tarif...");
        statusLabel.setForeground(UITheme.COLOR_PRIMARY);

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

                    trxIdLabel.setText(preview.getId());
                    plateLabel.setText(preview.getPlate());
                    typeLabel.setText(preview.getType().getLabel());
                    slotLabel.setText(preview.getSlotCode());
                    entryTimeLabel.setText(Formatter.formatDisplay(preview.getEntryTime()));
                    exitTimeLabel.setText(Formatter.formatDisplay(preview.getExitTime()));
                    durationLabel.setText(Formatter.formatDurationDescriptive(preview.getDuration(preview.getExitTime())));
                    totalFeeLabel.setText(Formatter.formatRupiah(preview.getFee()));

                    checkOutButton.setEnabled(true);
                    statusLabel.setText("Pratinjau siap. Silakan klik 'Konfirmasi & Bayar' untuk menyelesaikan.");
                    statusLabel.setForeground(UITheme.COLOR_SUCCESS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    String errorMsg = (cause instanceof ParkingException) ? cause.getMessage() : "Kesalahan: " + cause.getMessage();
                    clearPreviewData();
                    statusLabel.setText(errorMsg);
                    statusLabel.setForeground(UITheme.COLOR_DANGER);
                    JOptionPane.showMessageDialog(ExitPanel.this, errorMsg, "Pencarian Gagal", JOptionPane.WARNING_MESSAGE);
                }
            }
        };

        worker.execute();
    }

    private void executeCheckOut() {
        if (verifiedPlate == null || expectedFee == null) {
            JOptionPane.showMessageDialog(this, "Silakan lakukan pratinjau tarif terlebih dahulu.", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setButtonsEnabled(false);
        statusLabel.setText("Memproses pembayaran & pelepasan slot...");
        statusLabel.setForeground(UITheme.COLOR_PRIMARY);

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
                    statusLabel.setText(errorMsg);
                    statusLabel.setForeground(UITheme.COLOR_DANGER);

                    // Kasus F04: Biaya berubah saat konfirmasi checkout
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
        statusLabel.setText("Silakan masukkan nomor polisi lalu klik 'Pratinjau Tarif'.");
        statusLabel.setForeground(UITheme.COLOR_TEXT_MUTED);
        plateField.requestFocusInWindow();
    }

    private void clearPreviewData() {
        expectedFee = null;
        verifiedPlate = null;
        checkOutButton.setEnabled(false);
        trxIdLabel.setText("-");
        plateLabel.setText("-");
        typeLabel.setText("-");
        slotLabel.setText("-");
        entryTimeLabel.setText("-");
        exitTimeLabel.setText("-");
        durationLabel.setText("-");
        totalFeeLabel.setText("Rp0");
    }

    private void setButtonsEnabled(boolean enabled) {
        previewButton.setEnabled(enabled);
        plateField.setEnabled(enabled);
        resetButton.setEnabled(enabled);
        if (!enabled) {
            checkOutButton.setEnabled(false);
        }
    }
}

