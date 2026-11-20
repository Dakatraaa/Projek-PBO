package com.parkease.ui;

import com.parkease.model.ParkingException;
import com.parkease.model.ParkingSlot;
import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingListener;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * Panel Layanan Kendaraan Masuk (Check-in) sesuai Desain Google Stitch.
 * Menyediakan form terpusat dengan:
 * - Sub-header breadcrumb navigasi.
 * - Input nomor polisi modern.
 * - Pilihan jenis kendaraan berupa 3 Segmented Toggle Cards (Motor, Mobil, Truk).
 * - Pilihan slot kosong dan ringkasan ketersediaan secara real-time.
 * - Eksekusi background via SwingWorker non-blocking.
 */
public class EntryPanel extends JPanel implements ParkingListener {

    private final ParkingService parkingService;

    private JTextField plateField;
    private VehicleType selectedType = VehicleType.MOBIL; // Default pilihan Mobil seperti di mockup
    private JComboBox<String> slotComboBox;

    private JButton motorBtn;
    private JButton mobilBtn;
    private JButton trukBtn;

    private JLabel availabilityTitleLabel;
    private JLabel availabilityCountLabel;
    private JLabel allocatedSlotLabel;

    private JButton checkInButton;
    private JButton resetButton;
    private JLabel statusLabel;

    public EntryPanel(ParkingService parkingService) {
        this.parkingService = parkingService;
        initComponents();
        this.parkingService.addListener(this);
        updateAvailabilityPreview();
    }

    private void initComponents() {
        setLayout(new BorderLayout(0, 10));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // 1. Sub-Header Breadcrumb
        JPanel subHeader = UITheme.createSubHeader(null, "Kendaraan Masuk", null);
        add(subHeader, BorderLayout.NORTH);

        // 2. Main Content (Form Card Terpusat dan Responsif)
        ResponsiveScrollPanel centerWrapper = new ResponsiveScrollPanel(new GridBagLayout());
        centerWrapper.setOpaque(false);

        JPanel formCard = new JPanel(new BorderLayout(0, 12)) {
            @Override
            public Dimension getMaximumSize() {
                Dimension d = super.getMaximumSize();
                return new Dimension(680, d.height);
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
        };
        formCard.setOpaque(false);
        formCard.setBorder(new EmptyBorder(16, 18, 16, 18));

        // Judul Form
        JPanel cardHeader = new JPanel(new BorderLayout());
        cardHeader.setOpaque(false);
        JLabel cardTitle = new JLabel("Form Kendaraan Masuk");
        cardTitle.setFont(UITheme.FONT_TITLE);
        cardTitle.setForeground(UITheme.COLOR_TEXT_MAIN);

        JSeparator sep = new JSeparator();
        sep.setForeground(UITheme.COLOR_BORDER);

        cardHeader.add(cardTitle, BorderLayout.NORTH);
        cardHeader.add(Box.createVerticalStrut(10), BorderLayout.CENTER);
        cardHeader.add(sep, BorderLayout.SOUTH);
        formCard.add(cardHeader, BorderLayout.NORTH);

        // Isi Form
        JPanel formBody = new JPanel();
        formBody.setLayout(new BoxLayout(formBody, BoxLayout.Y_AXIS));
        formBody.setOpaque(false);

        // A. Input Nomor Polisi
        JLabel plateLabel = new JLabel("<html>Nomor Polisi <font color='#EF4444'>*</font></html>");
        plateLabel.setFont(UITheme.FONT_BOLD);
        plateLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
        formBody.add(plateLabel);
        formBody.add(Box.createVerticalStrut(6));

        plateField = new JTextField();
        plateField.setFont(new Font(plateField.getFont().getName(), Font.BOLD, 15));
        plateField.setPreferredSize(new Dimension(Integer.MAX_VALUE, 42));
        plateField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        plateField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.COLOR_BORDER_STRONG, 1),
                new EmptyBorder(8, 12, 8, 12)
        ));
        plateField.setToolTipText("Contoh: B 4892 KZA atau AD 1234 AB");
        formBody.add(plateField);
        formBody.add(Box.createVerticalStrut(16));

        // B. Pilihan Jenis Kendaraan (3 Segmented Cards)
        JLabel typeLabel = new JLabel("Jenis Kendaraan");
        typeLabel.setFont(UITheme.FONT_BOLD);
        typeLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
        formBody.add(typeLabel);
        formBody.add(Box.createVerticalStrut(6));

        JPanel typeCardsPanel = new JPanel(new GridLayout(1, 3, 10, 0));
        typeCardsPanel.setOpaque(false);
        typeCardsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));

        motorBtn = createSegmentedButton("Motor", VehicleType.MOTOR);
        mobilBtn = createSegmentedButton("Mobil", VehicleType.MOBIL);
        trukBtn = createSegmentedButton("Truk", VehicleType.TRUK);

        typeCardsPanel.add(motorBtn);
        typeCardsPanel.add(mobilBtn);
        typeCardsPanel.add(trukBtn);
        formBody.add(typeCardsPanel);
        formBody.add(Box.createVerticalStrut(16));

        JLabel slotLabel = new JLabel("Pilih Slot Parkir");
        slotLabel.setFont(UITheme.FONT_BOLD);
        slotLabel.setForeground(UITheme.COLOR_TEXT_MAIN);
        formBody.add(slotLabel);
        formBody.add(Box.createVerticalStrut(6));
        slotComboBox = new JComboBox<>();
        slotComboBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        slotComboBox.setFont(UITheme.FONT_REGULAR);
        slotComboBox.addActionListener(e -> updateSelectedSlotLabel());
        formBody.add(slotComboBox);
        formBody.add(Box.createVerticalStrut(16));

        // C. Dua Kartu Info Slot Ketersediaan (Side-by-Side)
        JPanel infoGrid = new JPanel(new GridLayout(1, 2, 14, 0));
        infoGrid.setOpaque(false);
        infoGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));

        // Kartu Kiri: Ketersediaan Slot
        JPanel availCard = createMiniCard();
        availabilityTitleLabel = new JLabel("Ketersediaan Slot Mobil");
        availabilityTitleLabel.setFont(UITheme.FONT_REGULAR);
        availabilityTitleLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

        availabilityCountLabel = new JLabel("15 / 15 Tersedia");
        availabilityCountLabel.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 20));
        availabilityCountLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        availCard.add(availabilityTitleLabel, BorderLayout.NORTH);
        availCard.add(availabilityCountLabel, BorderLayout.CENTER);

        // Kartu Kanan: Slot yang Dialokasikan
        JPanel allocCard = createMiniBlueCard();
        JLabel allocTitle = new JLabel("Slot yang Dipilih");
        allocTitle.setFont(UITheme.FONT_REGULAR);
        allocTitle.setForeground(UITheme.COLOR_TEXT_MUTED);

        allocatedSlotLabel = new JLabel("C-01");
        allocatedSlotLabel.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 22));
        allocatedSlotLabel.setForeground(UITheme.COLOR_PRIMARY_HOVER);

        allocCard.add(allocTitle, BorderLayout.NORTH);
        allocCard.add(allocatedSlotLabel, BorderLayout.CENTER);

        infoGrid.add(availCard);
        infoGrid.add(allocCard);
        formBody.add(infoGrid);
        formBody.add(Box.createVerticalStrut(16));

        // D. Tombol Aksi di Bagian Bawah
        JPanel actionRow = new JPanel(new BorderLayout(10, 0));
        actionRow.setOpaque(false);
        actionRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));

        checkInButton = UITheme.createPrimaryButton("Proses Kendaraan Masuk");
        checkInButton.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 14));

        resetButton = UITheme.createSecondaryButton("Reset");
        resetButton.setPreferredSize(new Dimension(86, 38));

        actionRow.add(checkInButton, BorderLayout.CENTER);
        actionRow.add(resetButton, BorderLayout.EAST);
        formBody.add(actionRow);

        // Status Label
        statusLabel = new JLabel(" ");
        statusLabel.setFont(UITheme.FONT_REGULAR);
        formBody.add(Box.createVerticalStrut(4));
        formBody.add(statusLabel);

        formCard.add(formBody, BorderLayout.CENTER);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        gbc.weighty = 0.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.insets = new Insets(6, 12, 16, 12);
        centerWrapper.add(formCard, gbc);

        JScrollPane scrollPane = new JScrollPane(centerWrapper);
        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        add(scrollPane, BorderLayout.CENTER);

        // Event Handlers
        motorBtn.addActionListener(e -> selectVehicleType(VehicleType.MOTOR));
        mobilBtn.addActionListener(e -> selectVehicleType(VehicleType.MOBIL));
        trukBtn.addActionListener(e -> selectVehicleType(VehicleType.TRUK));

        checkInButton.addActionListener(e -> executeCheckIn());
        resetButton.addActionListener(e -> resetForm());
        plateField.addActionListener(e -> executeCheckIn());

        // Update styling tombol terseleksi
        updateSegmentedButtonStyles();
    }

    private JPanel createMiniCard() {
        JPanel p = new JPanel(new BorderLayout(0, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(248, 250, 252));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(UITheme.COLOR_BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(12, 14, 12, 14));
        return p;
    }

    private JPanel createMiniBlueCard() {
        JPanel p = new JPanel(new BorderLayout(0, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UITheme.COLOR_PRIMARY_LIGHT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(UITheme.COLOR_PRIMARY_BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(12, 14, 12, 14));
        return p;
    }

    private JButton createSegmentedButton(String text, VehicleType type) {
        JButton btn = new JButton(text);
        btn.setFont(UITheme.FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void selectVehicleType(VehicleType type) {
        this.selectedType = type;
        updateSegmentedButtonStyles();
        updateAvailabilityPreview();
    }

    private void updateSegmentedButtonStyles() {
        styleSingleSegment(motorBtn, selectedType == VehicleType.MOTOR);
        styleSingleSegment(mobilBtn, selectedType == VehicleType.MOBIL);
        styleSingleSegment(trukBtn, selectedType == VehicleType.TRUK);
    }

    private void styleSingleSegment(JButton btn, boolean isSelected) {
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);

        if (isSelected) {
            btn.setBackground(UITheme.COLOR_PRIMARY);
            btn.setForeground(Color.WHITE);
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(UITheme.COLOR_PRIMARY_HOVER, 1),
                    new EmptyBorder(8, 12, 8, 12)
            ));
        } else {
            btn.setBackground(new Color(241, 245, 249));
            btn.setForeground(UITheme.COLOR_TEXT_MAIN);
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(UITheme.COLOR_BORDER, 1),
                    new EmptyBorder(8, 12, 8, 12)
            ));
        }

        // Custom paint untuk background
        btn.setUI(new javax.swing.plaf.basic.BasicButtonUI() {
            @Override
            public void paint(Graphics g, JComponent c) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (isSelected) {
                    g2.setColor(UITheme.COLOR_PRIMARY);
                } else {
                    g2.setColor(new Color(241, 245, 249));
                }
                g2.fillRoundRect(0, 0, c.getWidth(), c.getHeight(), 6, 6);
                g2.dispose();
                super.paint(g, c);
            }
        });
    }

    public void updateAvailabilityPreview() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::updateAvailabilityPreview);
            return;
        }

        List<ParkingSlot> slots = parkingService.getAllSlots();
        int totalForType = selectedType.getCapacity();
        int freeForType = 0;
        String previous = (String) slotComboBox.getSelectedItem();
        slotComboBox.removeAllItems();

        for (ParkingSlot s : slots) {
            if (s.getType() == selectedType && !s.isOccupied()) {
                freeForType++;
                slotComboBox.addItem(s.getCode());
            }
        }

        availabilityTitleLabel.setText("Ketersediaan Slot " + selectedType.getLabel());
        availabilityCountLabel.setText(freeForType + " / " + totalForType + " Tersedia");
        for (int i = 0; i < slotComboBox.getItemCount(); i++) {
            if (slotComboBox.getItemAt(i).equals(previous)) {
                slotComboBox.setSelectedIndex(i);
                break;
            }
        }
        updateSelectedSlotLabel();
    }

    private void updateSelectedSlotLabel() {
        String selected = (String) slotComboBox.getSelectedItem();
        allocatedSlotLabel.setText(selected == null ? "- (Penuh)" : selected + " (Lantai 1)");
    }

    private void executeCheckIn() {
        String rawPlate = plateField.getText();
        VehicleType type = selectedType;
        String slotCode = (String) slotComboBox.getSelectedItem();

        if (rawPlate == null || rawPlate.isBlank()) {
            JOptionPane.showMessageDialog(this, "Nomor polisi wajib diisi", "Peringatan", JOptionPane.WARNING_MESSAGE);
            plateField.requestFocusInWindow();
            return;
        }
        if (slotCode == null) {
            JOptionPane.showMessageDialog(this, "Slot parkir wajib dipilih", "Peringatan", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Nonaktifkan tombol selama proses I/O berlangsung (PRD Bagian 8.2)
        setFormEnabled(false);
        statusLabel.setText("Sedang memproses check-in...");
        statusLabel.setForeground(UITheme.COLOR_PRIMARY);

        SwingWorker<Transaction, Void> worker = new SwingWorker<>() {
            @Override
            protected Transaction doInBackground() throws Exception {
                return parkingService.checkIn(rawPlate, type, slotCode);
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
                    updateAvailabilityPreview();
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
        selectVehicleType(VehicleType.MOBIL);
        statusLabel.setText(" ");
        plateField.requestFocusInWindow();
    }

    private void setFormEnabled(boolean enabled) {
        checkInButton.setEnabled(enabled);
        resetButton.setEnabled(enabled);
        plateField.setEnabled(enabled);
        motorBtn.setEnabled(enabled);
        mobilBtn.setEnabled(enabled);
        trukBtn.setEnabled(enabled);
        slotComboBox.setEnabled(enabled);
    }

    @Override
    public void onDataChanged() {
        updateAvailabilityPreview();
    }

    private static class ResponsiveScrollPanel extends JPanel implements Scrollable {
        public ResponsiveScrollPanel(LayoutManager layout) {
            super(layout);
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
    }
}
