package com.parkease.ui;

import com.parkease.model.ParkingException;
import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.time.Duration;
import java.util.concurrent.ExecutionException;

/**
 * Panel Layanan Kendaraan Keluar (Check-out & Pratinjau Tarif) sesuai Desain Google Stitch.
 *
 * Responsif Sempurna:
 * - Ukuran Normal (lebar >= 640): Layout 2 Kolom proporsional tanpa scrollbar.
 *   Field pencarian dan tombol tidak pernah gepeng atau terpotong.
 * - Ukuran Sangat Kecil (lebar < 640): Hanya menampilkan Pencarian Kendaraan,
 *   Estimasi Biaya, dan Tombol Konfirmasi, dengan scroll vertikal otomatis.
 */
public class ExitPanel extends JPanel {

    private static final int COMPACT_WIDTH = 640;

    private final ParkingService parkingService;

    // Field pencarian & tombol
    private JTextField plateField;
    private JButton searchButton;

    // Komponen Informasi Kendaraan Ditemukan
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

    // Komponen Kartu untuk Tata Letak Responsif
    private JPanel searchCard;
    private JPanel rateCard;
    private JPanel vehicleInfoCard;
    private JPanel feeCard;
    private JPanel actionRow;
    private JPanel contentContainer;
    private boolean isCompact = false;

    public ExitPanel(ParkingService parkingService) {
        this.parkingService = parkingService;
        initComponents();
    }

    private void initComponents() {
        setLayout(new BorderLayout(0, 10));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // 1. Sub-Header Navigasi & Status Gerbang Responsif
        JPanel headerCard = new JPanel(new BorderLayout(8, 2)) {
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

        JPanel leftHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftHeader.setOpaque(false);

        JLabel titleLabel = new JLabel("Kendaraan Keluar");
        titleLabel.setFont(UITheme.FONT_HEADER);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        JLabel subtitleLabel = new JLabel("• Loket Pembayaran & Validasi Keluar");
        subtitleLabel.setFont(UITheme.FONT_REGULAR);
        subtitleLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

        leftHeader.add(titleLabel);
        leftHeader.add(subtitleLabel);
        headerCard.add(leftHeader, BorderLayout.WEST);

        JLabel gateLabel = new JLabel("Gerbang: Siap");
        gateLabel.setFont(UITheme.FONT_BOLD);
        gateLabel.setForeground(UITheme.COLOR_SUCCESS_TEXT);
        JPanel gateBadge = UITheme.createPillBadge(gateLabel, UITheme.COLOR_SUCCESS_BG, UITheme.COLOR_SUCCESS_TEXT, UITheme.COLOR_SUCCESS_BORDER);
        headerCard.add(gateBadge, BorderLayout.EAST);

        add(headerCard, BorderLayout.NORTH);

        // 2. Bangun Semua Kartu Komponen dengan Layout Solid
        buildSearchCard();
        buildRateCard();
        buildVehicleInfoCard();
        buildFeeCard();
        buildActionRow();

        // 3. Container Utama Responsif
        contentContainer = new JPanel(new BorderLayout());
        contentContainer.setOpaque(false);
        add(contentContainer, BorderLayout.CENTER);

        // Layout Awal Normal
        rebuildLayout(false);

        // Event Listeners
        searchButton.addActionListener(e -> executePreview());
        plateField.addActionListener(e -> executePreview());
        checkOutButton.addActionListener(e -> executeCheckOut());
        resetButton.addActionListener(e -> resetForm());

        // Listener resize untuk adaptasi mode compact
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

    private void buildSearchCard() {
        searchCard = UITheme.createCardPanel();
        searchCard.setLayout(new BorderLayout(0, 8));

        JLabel searchTitle = new JLabel("Pencarian Kendaraan");
        searchTitle.setFont(UITheme.FONT_SUBTITLE);
        searchTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        searchCard.add(searchTitle, BorderLayout.NORTH);

        JPanel centerBox = new JPanel(new BorderLayout(0, 4));
        centerBox.setOpaque(false);

        JLabel lblPlate = new JLabel("Nomor Polisi");
        lblPlate.setFont(UITheme.FONT_BOLD);
        lblPlate.setForeground(UITheme.COLOR_TEXT_MAIN);
        centerBox.add(lblPlate, BorderLayout.NORTH);

        JPanel searchInputRow = new JPanel(new BorderLayout(8, 0));
        searchInputRow.setOpaque(false);

        plateField = new JTextField();
        plateField.setFont(new Font(plateField.getFont().getName(), Font.BOLD, 14));
        plateField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.COLOR_BORDER_STRONG, 1),
                new EmptyBorder(6, 10, 6, 10)
        ));
        plateField.setToolTipText("Masukkan nomor polisi (misal: AD 1234 KL)");

        searchButton = UITheme.createPrimaryButton("Cari");
        searchButton.setPreferredSize(new Dimension(84, 38));

        searchInputRow.add(plateField, BorderLayout.CENTER);
        searchInputRow.add(searchButton, BorderLayout.EAST);
        centerBox.add(searchInputRow, BorderLayout.CENTER);

        searchCard.add(centerBox, BorderLayout.CENTER);

        JLabel searchHint = new JLabel("<html><font color='#64748B'>Masukkan nomor polisi untuk menghitung tarif dan durasi parkir.</font></html>");
        searchHint.setFont(UITheme.FONT_TABLE);
        searchCard.add(searchHint, BorderLayout.SOUTH);
    }

    private void buildRateCard() {
        rateCard = UITheme.createCardPanel();
        rateCard.setLayout(new BorderLayout(0, 8));

        JLabel rateTitle = new JLabel("Ringkasan Tarif Parkir");
        rateTitle.setFont(UITheme.FONT_SUBTITLE);
        rateTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        rateCard.add(rateTitle, BorderLayout.NORTH);

        JPanel rateRows = new JPanel(new GridLayout(4, 1, 0, 4));
        rateRows.setOpaque(false);

        rateRows.add(createRateRow("Jenis Kendaraan", "Tarif / Jam", true, false));
        rateRows.add(createRateRow("Sepeda Motor", "Rp 2.000", false, false));
        rateRows.add(createRateRow("Mobil Penumpang", "Rp 5.000", false, false));
        rateRows.add(createRateRow("Truk / Bus", "Rp 8.000", false, true));
        rateCard.add(rateRows, BorderLayout.CENTER);
    }

    private void buildVehicleInfoCard() {
        vehicleInfoCard = UITheme.createCardPanel();
        vehicleInfoCard.setLayout(new BorderLayout(0, 10));

        JPanel vhHeader = new JPanel(new BorderLayout());
        vhHeader.setOpaque(false);
        JLabel vhTitle = new JLabel("Informasi Kendaraan yang Ditemukan");
        vhTitle.setFont(UITheme.FONT_SUBTITLE);
        vhTitle.setForeground(UITheme.COLOR_TEXT_MAIN);

        statusBadgeLabel = new JLabel("STATUS: BELUM CARI");
        statusBadgePanel = UITheme.createPillBadge(statusBadgeLabel, new Color(241, 245, 249), UITheme.COLOR_TEXT_MUTED, UITheme.COLOR_BORDER);

        vhHeader.add(vhTitle, BorderLayout.WEST);
        vhHeader.add(statusBadgePanel, BorderLayout.EAST);
        vehicleInfoCard.add(vhHeader, BorderLayout.NORTH);

        JPanel infoGrid = new JPanel(new GridLayout(2, 3, 10, 8));
        infoGrid.setOpaque(false);

        valPlateLabel = new JLabel("-");
        valPlateLabel.setFont(new Font(UITheme.FONT_TITLE.getName(), Font.BOLD, 16));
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
    }

    private void buildFeeCard() {
        feeCard = UITheme.createCardPanel();
        feeCard.setLayout(new BorderLayout(0, 8));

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
        totalFeeBigLabel.setFont(new Font(UITheme.FONT_HEADER.getName(), Font.BOLD, 22));
        totalFeeBigLabel.setForeground(UITheme.COLOR_PRIMARY);
        feeMainRow.add(totalFeeBigLabel, BorderLayout.EAST);

        feeCard.add(feeMainRow, BorderLayout.CENTER);
    }

    private void buildActionRow() {
        actionRow = new JPanel(new BorderLayout(8, 0));
        actionRow.setOpaque(false);
        actionRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));

        notificationLabel = new JLabel(" ");
        notificationLabel.setFont(UITheme.FONT_REGULAR);

        JPanel btnBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnBox.setOpaque(false);

        resetButton = UITheme.createSecondaryButton("Reset");
        resetButton.setPreferredSize(new Dimension(90, 38));

        checkOutButton = UITheme.createPrimaryButton("Konfirmasi Kendaraan Keluar");
        checkOutButton.setPreferredSize(new Dimension(240, 38));
        checkOutButton.setEnabled(false);

        btnBox.add(resetButton);
        btnBox.add(checkOutButton);

        actionRow.add(notificationLabel, BorderLayout.WEST);
        actionRow.add(btnBox, BorderLayout.EAST);
    }

    /**
     * Rebuild tata letak berdasarkan mode compact vs normal.
     */
    private void rebuildLayout(boolean compact) {
        contentContainer.removeAll();

        if (compact) {
            // Sesuai permintaan: Hanya tampilkan Pencarian, Estimasi Biaya, dan Konfirmasi
            ResponsiveScrollPanel compactBox = new ResponsiveScrollPanel(new BoxLayout(contentContainer, BoxLayout.Y_AXIS));
            compactBox.setLayout(new BoxLayout(compactBox, BoxLayout.Y_AXIS));
            compactBox.setOpaque(false);
            compactBox.setBorder(new EmptyBorder(0, 0, 10, 0));

            searchCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            feeCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            actionRow.setAlignmentX(Component.LEFT_ALIGNMENT);

            compactBox.add(searchCard);
            compactBox.add(Box.createVerticalStrut(10));
            compactBox.add(feeCard);
            compactBox.add(Box.createVerticalStrut(10));
            compactBox.add(actionRow);

            JScrollPane scroll = new JScrollPane(compactBox);
            scroll.setBorder(null);
            scroll.setOpaque(false);
            scroll.getViewport().setOpaque(false);
            scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
            scroll.getVerticalScrollBar().setUnitIncrement(16);

            contentContainer.add(scroll, BorderLayout.CENTER);
        } else {
            // Normal: 2 Kolom proporsional (42% kiri, 58% kanan) tanpa scrollbar
            JPanel split = new JPanel(new GridBagLayout());
            split.setOpaque(false);

            JPanel leftCol = new JPanel(new BorderLayout(0, 10));
            leftCol.setOpaque(false);
            leftCol.add(searchCard, BorderLayout.NORTH);
            leftCol.add(rateCard, BorderLayout.CENTER);

            JPanel rightCol = new JPanel(new BorderLayout(0, 10));
            rightCol.setOpaque(false);
            rightCol.add(vehicleInfoCard, BorderLayout.NORTH);

            JPanel rightBottom = new JPanel(new BorderLayout(0, 10));
            rightBottom.setOpaque(false);
            rightBottom.add(feeCard, BorderLayout.CENTER);
            rightBottom.add(actionRow, BorderLayout.SOUTH);
            rightCol.add(rightBottom, BorderLayout.CENTER);

            GridBagConstraints gbc = new GridBagConstraints();
            gbc.fill = GridBagConstraints.BOTH;
            gbc.gridy = 0;
            gbc.weighty = 1.0;

            gbc.gridx = 0;
            gbc.weightx = 0.42;
            gbc.insets = new Insets(0, 0, 0, 10);
            split.add(leftCol, gbc);

            gbc.gridx = 1;
            gbc.weightx = 0.58;
            gbc.insets = new Insets(0, 0, 0, 0);
            split.add(rightCol, gbc);

            contentContainer.add(split, BorderLayout.CENTER);
        }

        contentContainer.revalidate();
        contentContainer.repaint();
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
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        valueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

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

                    statusBadgeLabel.setText("STATUS: TERDAFTAR");
                    statusBadgeLabel.setForeground(UITheme.COLOR_SUCCESS_TEXT);
                    statusBadgePanel.setBackground(UITheme.COLOR_SUCCESS_BG);

                    valPlateLabel.setText(preview.getPlate());
                    valTypeLabel.setText(preview.getType().getLabel());
                    valSlotLabel.setText(preview.getSlotCode());

                    valEntryTimeLabel.setText(Formatter.formatDisplay(preview.getEntryTime()));
                    valExitTimeLabel.setText(Formatter.formatDisplay(preview.getExitTime()));

                    Duration dur = preview.getDuration(preview.getExitTime());
                    long hours = Math.max(1L, (dur.getSeconds() + 3599L) / 3600L);
                    valDurationLabel.setText(String.format("%s (Dibulatkan %d Jam)", Formatter.formatDurationDescriptive(dur), hours));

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
