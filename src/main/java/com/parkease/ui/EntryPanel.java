package com.parkease.ui;

import com.parkease.model.ParkingException;
import com.parkease.model.ParkingSlot;
import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.ExecutionException;

/**
 * Panel Layanan Kendaraan Masuk (Check-in) sesuai PRD Bagian 4 (F01), 7, 8.2, dan 9.
 * Menggunakan SwingWorker untuk pemrosesan background non-blocking,
 * validasi melalui dialog pesan, dan penonaktifan tombol selama proses.
 */
public class EntryPanel extends JPanel {

    private final ParkingService parkingService;

    private JTextField plateField;
    private JComboBox<VehicleType> typeComboBox;
    private JComboBox<String> slotComboBox;
    private JButton checkInButton;
    private JButton resetButton;
    private JLabel statusLabel;

    public EntryPanel(ParkingService parkingService) {
        this.parkingService = parkingService;
        initComponents();
    }

    private void initComponents() {
        setLayout(new BorderLayout());
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // Header Panel
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setOpaque(false);
        JLabel titleLabel = new JLabel("Kendaraan Masuk (Check-in)");
        titleLabel.setFont(UITheme.FONT_TITLE);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        JLabel subtitleLabel = new JLabel("Pencatatan kendaraan baru dan pemilihan slot parkir");
        subtitleLabel.setFont(UITheme.FONT_REGULAR);
        subtitleLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

        headerPanel.add(titleLabel, BorderLayout.NORTH);
        headerPanel.add(subtitleLabel, BorderLayout.SOUTH);
        add(headerPanel, BorderLayout.NORTH);

        // Content Panel (Form Card + Info Card)
        JPanel contentPanel = new JPanel(new GridBagLayout());
        contentPanel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(16, 0, 16, 0);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;

        // Card Form Check-in
        JPanel formCard = UITheme.createCardPanel();
        formCard.setLayout(new GridBagLayout());
        GridBagConstraints fgbc = new GridBagConstraints();
        fgbc.insets = new Insets(8, 8, 8, 8);
        fgbc.fill = GridBagConstraints.HORIZONTAL;

        // Label & Field Nomor Polisi
        JLabel plateLabel = new JLabel("Nomor Polisi (Plat Kendaraan):");
        plateLabel.setFont(UITheme.FONT_BOLD);
        plateLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
        fgbc.gridx = 0;
        fgbc.gridy = 0;
        fgbc.gridwidth = 2;
        formCard.add(plateLabel, fgbc);

        plateField = new JTextField(20);
        plateField.setFont(new Font(plateField.getFont().getName(), Font.BOLD, 15));
        plateField.setToolTipText("Contoh: AD 1234 AB atau B 777 XYZ");
        fgbc.gridy = 1;
        formCard.add(plateField, fgbc);

        // Label & Pilihan Jenis Kendaraan
        JLabel typeLabel = new JLabel("Jenis Kendaraan:");
        typeLabel.setFont(UITheme.FONT_BOLD);
        typeLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
        fgbc.gridy = 2;
        formCard.add(typeLabel, fgbc);

        typeComboBox = new JComboBox<>(VehicleType.values());
        typeComboBox.setFont(UITheme.FONT_REGULAR);
        typeComboBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof VehicleType vt) {
                    setText(String.format("%s (Kapasitas: %d slot, Tarif Awal: %s)",
                            vt.getLabel(), vt.getCapacity(), Formatter.formatRupiah(vt.getFirstHourRate())));
                }
                return this;
            }
        });
        fgbc.gridy = 3;
        formCard.add(typeComboBox, fgbc);

        JLabel slotLabel = new JLabel("Pilih Slot Parkir:");
        slotLabel.setFont(UITheme.FONT_BOLD);
        slotLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
        fgbc.gridy = 4;
        formCard.add(slotLabel, fgbc);

        slotComboBox = new JComboBox<>();
        slotComboBox.setFont(UITheme.FONT_REGULAR);
        fgbc.gridy = 5;
        formCard.add(slotComboBox, fgbc);

        // Tombol Aksi Check-in & Reset
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        buttonPanel.setOpaque(false);

        checkInButton = UITheme.createPrimaryButton("Proses Check-in");
        resetButton = UITheme.createSecondaryButton("Reset Form");

        buttonPanel.add(checkInButton);
        buttonPanel.add(resetButton);

        fgbc.gridy = 6;
        fgbc.insets = new Insets(16, 8, 8, 8);
        formCard.add(buttonPanel, fgbc);

        // Status Label
        statusLabel = new JLabel(" ");
        statusLabel.setFont(UITheme.FONT_REGULAR);
        fgbc.gridy = 7;
        fgbc.insets = new Insets(4, 8, 8, 8);
        formCard.add(statusLabel, fgbc);

        gbc.gridy = 0;
        contentPanel.add(formCard, gbc);

        // Panduan Singkat Card
        JPanel infoCard = UITheme.createCardPanel();
        infoCard.setLayout(new BorderLayout(8, 8));
        JLabel infoTitle = new JLabel("Informasi Pemilihan Slot");
        infoTitle.setFont(UITheme.FONT_SUBTITLE);
        infoTitle.setForeground(UITheme.COLOR_PRIMARY);

        JTextArea infoText = new JTextArea(
                "• Pilih slot kosong sesuai jenis kendaraan sebelum check-in.\n" +
                "• Kode Slot: Motor (M-01 s/d M-10), Mobil (C-01 s/d C-15), Truk (T-01 s/d T-05).\n" +
                "• Plat nomor dengan transaksi aktif ganda atau slot yang telah penuh akan ditolak otomatis."
        );
        infoText.setFont(UITheme.FONT_REGULAR);
        infoText.setForeground(UITheme.COLOR_TEXT_MUTED);
        infoText.setEditable(false);
        infoText.setOpaque(false);

        infoCard.add(infoTitle, BorderLayout.NORTH);
        infoCard.add(infoText, BorderLayout.CENTER);

        gbc.gridy = 1;
        contentPanel.add(infoCard, gbc);

        add(contentPanel, BorderLayout.CENTER);

        // Event Listeners
        checkInButton.addActionListener(e -> executeCheckIn());
        resetButton.addActionListener(e -> resetForm());
        plateField.addActionListener(e -> executeCheckIn());
        typeComboBox.addActionListener(e -> refreshSlots());
        parkingService.addListener(() -> SwingUtilities.invokeLater(this::refreshSlots));
        refreshSlots();
    }

    private void refreshSlots() {
        String previous = (String) slotComboBox.getSelectedItem();
        VehicleType type = (VehicleType) typeComboBox.getSelectedItem();
        slotComboBox.removeAllItems();
        for (ParkingSlot slot : parkingService.getAllSlots()) {
            if (slot.getType() == type && !slot.isOccupied()) {
                slotComboBox.addItem(slot.getCode());
            }
        }
        for (int i = 0; i < slotComboBox.getItemCount(); i++) {
            if (slotComboBox.getItemAt(i).equals(previous)) {
                slotComboBox.setSelectedIndex(i);
                break;
            }
        }
    }

    private void executeCheckIn() {
        String rawPlate = plateField.getText();
        VehicleType selectedType = (VehicleType) typeComboBox.getSelectedItem();
        String selectedSlot = (String) slotComboBox.getSelectedItem();

        if (selectedType == null) {
            JOptionPane.showMessageDialog(this, "Silakan pilih jenis kendaraan.", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (selectedSlot == null) {
            JOptionPane.showMessageDialog(this, "Slot parkir wajib dipilih", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Nonaktifkan tombol selama proses I/O berlangsung (PRD Bagian 8.2)
        setFormEnabled(false);
        statusLabel.setText("Sedang memproses check-in...");
        statusLabel.setForeground(UITheme.COLOR_PRIMARY);

        // Gunakan SwingWorker agar thread EDT tidak freeze saat menyimpan file (PRD Bagian 8.2)
        SwingWorker<Transaction, Void> worker = new SwingWorker<>() {
            @Override
            protected Transaction doInBackground() throws Exception {
                return parkingService.checkIn(rawPlate, selectedType, selectedSlot);
            }

            @Override
            protected void done() {
                setFormEnabled(true);
                try {
                    Transaction trx = get();
                    statusLabel.setText("Check-in berhasil! Slot: " + trx.getSlotCode());
                    statusLabel.setForeground(UITheme.COLOR_SUCCESS);

                    String message = String.format(
                            "Kendaraan Berhasil Check-in!\n\n" +
                            "ID Transaksi : %s\n" +
                            "Nomor Polisi : %s\n" +
                            "Jenis        : %s\n" +
                            "Slot Parkir  : %s\n" +
                            "Waktu Masuk  : %s",
                            trx.getId(),
                            trx.getPlate(),
                            trx.getType().getLabel(),
                            trx.getSlotCode(),
                            Formatter.formatDisplay(trx.getEntryTime())
                    );

                    JOptionPane.showMessageDialog(EntryPanel.this, message, "Check-in Berhasil", JOptionPane.INFORMATION_MESSAGE);
                    resetForm();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    statusLabel.setText("Proses dibatalkan.");
                    statusLabel.setForeground(UITheme.COLOR_DANGER);
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    String errorMsg = (cause instanceof ParkingException) ? cause.getMessage() : "Terjadi kesalahan: " + cause.getMessage();
                    statusLabel.setText(errorMsg);
                    statusLabel.setForeground(UITheme.COLOR_DANGER);
                    JOptionPane.showMessageDialog(EntryPanel.this, errorMsg, "Gagal Check-in", JOptionPane.WARNING_MESSAGE);
                    plateField.requestFocusInWindow();
                }
            }
        };

        worker.execute();
    }

    private void resetForm() {
        plateField.setText("");
        if (typeComboBox.getItemCount() > 0) {
            typeComboBox.setSelectedIndex(0);
        }
        statusLabel.setText(" ");
        plateField.requestFocusInWindow();
    }

    private void setFormEnabled(boolean enabled) {
        checkInButton.setEnabled(enabled);
        resetButton.setEnabled(enabled);
        plateField.setEnabled(enabled);
        typeComboBox.setEnabled(enabled);
        slotComboBox.setEnabled(enabled);
    }
}

