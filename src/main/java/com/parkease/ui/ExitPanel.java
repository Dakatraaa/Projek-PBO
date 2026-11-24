package com.parkease.ui;

import com.parkease.model.ParkingException;
import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.DefaultFeeCalculator;
import com.parkease.service.FeeCalculator;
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

    private static final int COMPACT_WIDTH = 700;

    private final ParkingService parkingService;

    // Field pencarian & tombol
    private JTextField plateField;
    private JButton searchButton;

    // Komponen Informasi Kendaraan Ditemukan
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

    // Label tarif dinamis
    private JLabel motorFirstRateLabel;
    private JLabel motorHourlyRateLabel;
    private JLabel carFirstRateLabel;
    private JLabel carHourlyRateLabel;
    private JLabel truckFirstRateLabel;
    private JLabel truckHourlyRateLabel;
    private JButton gearButton;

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

        // 1. Bangun Semua Kartu Komponen (Desain Ringkas ala Dashboard)
        buildSearchCard();
        buildRateCard();
        buildVehicleInfoCard();
        buildActionRow();
        buildFeeCard();

        // 2. Container Utama Responsif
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
        rateCard.setLayout(new BorderLayout(0, 10));

        JLabel rateTitle = new JLabel("Ringkasan Tarif Parkir");
        rateTitle.setFont(UITheme.FONT_SUBTITLE);
        rateTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        rateCard.add(rateTitle, BorderLayout.NORTH);

        JPanel rateRows = new JPanel(new GridLayout(4, 1, 0, 4));
        rateRows.setOpaque(false);

        motorFirstRateLabel = new JLabel();
        motorHourlyRateLabel = new JLabel();
        carFirstRateLabel = new JLabel();
        carHourlyRateLabel = new JLabel();
        truckFirstRateLabel = new JLabel();
        truckHourlyRateLabel = new JLabel();

        rateRows.add(createRateRow("Jenis Kendaraan", new JLabel("Jam ke-1"), new JLabel("Berikutnya"), true, false));
        rateRows.add(createRateRow("Sepeda Motor", motorFirstRateLabel, motorHourlyRateLabel, false, false));
        rateRows.add(createRateRow("Mobil Penumpang", carFirstRateLabel, carHourlyRateLabel, false, false));
        rateRows.add(createRateRow("Truk", truckFirstRateLabel, truckHourlyRateLabel, false, false));
        rateCard.add(rateRows, BorderLayout.CENTER);

        updateRateLabels();

        // Pojok kiri bawah: Icon gear minimalis tanpa tulisan
        JPanel bottomRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bottomRow.setOpaque(false);
        bottomRow.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));

        gearButton = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (getModel().isPressed()) {
                    g2.setColor(new Color(226, 232, 240));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                } else if (getModel().isRollover()) {
                    g2.setColor(new Color(241, 245, 249));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                    g2.setColor(UITheme.COLOR_BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 6, 6);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        gearButton.setIcon(new GearIcon(17, UITheme.COLOR_TEXT_MUTED));
        gearButton.setRolloverIcon(new GearIcon(17, UITheme.COLOR_PRIMARY));
        gearButton.setPressedIcon(new GearIcon(17, UITheme.COLOR_PRIMARY_HOVER));
        gearButton.setToolTipText("Pengaturan Tarif Parkir (Owner)");
        gearButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        gearButton.setPreferredSize(new Dimension(28, 28));
        gearButton.setContentAreaFilled(false);
        gearButton.setFocusPainted(false);
        gearButton.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        gearButton.addActionListener(e -> showTariffSettingDialog());

        bottomRow.add(gearButton);
        rateCard.add(bottomRow, BorderLayout.SOUTH);
    }

    private void buildVehicleInfoCard() {
        vehicleInfoCard = UITheme.createCardPanel();
        vehicleInfoCard.setLayout(new BorderLayout(0, 10));

        JLabel vhTitle = new JLabel("Informasi Kendaraan yang Ditemukan");
        vhTitle.setFont(UITheme.FONT_SUBTITLE);
        vhTitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        vehicleInfoCard.add(vhTitle, BorderLayout.NORTH);

        JPanel infoGrid = new JPanel(new GridLayout(2, 3, 12, 10));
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

        JPanel feeCenter = new JPanel();
        feeCenter.setLayout(new BoxLayout(feeCenter, BoxLayout.Y_AXIS));
        feeCenter.setOpaque(false);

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

        feeCenter.add(feeMainRow);
        feeCenter.add(Box.createVerticalStrut(10));

        JSeparator sep = new JSeparator();
        sep.setForeground(UITheme.COLOR_BORDER);
        feeCenter.add(sep);
        feeCenter.add(Box.createVerticalStrut(8));
        feeCenter.add(actionRow);

        feeCard.add(feeCenter, BorderLayout.CENTER);
    }

    private void buildActionRow() {
        actionRow = new JPanel();
        actionRow.setLayout(new BoxLayout(actionRow, BoxLayout.Y_AXIS));
        actionRow.setOpaque(false);

        notificationLabel = new JLabel(" ");
        notificationLabel.setFont(UITheme.FONT_REGULAR);
        notificationLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Gunakan BorderLayout agar tombol selalu berdampingan dalam satu baris (tidak pernah wrap/hilang)
        JPanel btnBox = new JPanel(new BorderLayout(8, 0));
        btnBox.setOpaque(false);
        btnBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        resetButton = UITheme.createSecondaryButton("Reset");
        resetButton.setPreferredSize(new Dimension(84, 38));

        checkOutButton = UITheme.createPrimaryButton("Konfirmasi Kendaraan Keluar");
        checkOutButton.setPreferredSize(new Dimension(210, 38));
        checkOutButton.setEnabled(false);

        btnBox.add(resetButton, BorderLayout.WEST);
        btnBox.add(checkOutButton, BorderLayout.CENTER);

        actionRow.add(notificationLabel);
        actionRow.add(Box.createVerticalStrut(6));
        actionRow.add(btnBox);
    }

    /**
     * Rebuild tata letak berdasarkan mode compact vs normal.
     */
    private void rebuildLayout(boolean compact) {
        contentContainer.removeAll();

        ResponsiveScrollPanel scrollContent = new ResponsiveScrollPanel();
        scrollContent.setLayout(new BoxLayout(scrollContent, BoxLayout.Y_AXIS));
        scrollContent.setOpaque(false);
        scrollContent.setBorder(new EmptyBorder(0, 0, 10, 0));

        if (compact) {
            // Mode Compact: Tata letak kartu 1 kolom ke bawah dengan scroll vertikal
            searchCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            vehicleInfoCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            feeCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            rateCard.setAlignmentX(Component.LEFT_ALIGNMENT);

            scrollContent.add(searchCard);
            scrollContent.add(Box.createVerticalStrut(10));
            scrollContent.add(vehicleInfoCard);
            scrollContent.add(Box.createVerticalStrut(10));
            scrollContent.add(feeCard);
            scrollContent.add(Box.createVerticalStrut(10));
            scrollContent.add(rateCard);
            scrollContent.add(Box.createVerticalGlue());
        } else {
            // Mode Normal: 2 Kolom rapi ala Dashboard (kolom kiri stabil 310px, kanan dinamis)
            JPanel split = new JPanel(new BorderLayout(12, 0));
            split.setOpaque(false);
            split.setAlignmentX(Component.LEFT_ALIGNMENT);
            split.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

            JPanel leftCol = new JPanel() {
                @Override
                public Dimension getPreferredSize() {
                    Dimension d = super.getPreferredSize();
                    return new Dimension(320, d.height);
                }
            };
            leftCol.setLayout(new BoxLayout(leftCol, BoxLayout.Y_AXIS));
            leftCol.setOpaque(false);

            searchCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            rateCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            leftCol.add(searchCard);
            leftCol.add(Box.createVerticalStrut(10));
            leftCol.add(rateCard);

            JPanel rightCol = new JPanel();
            rightCol.setLayout(new BoxLayout(rightCol, BoxLayout.Y_AXIS));
            rightCol.setOpaque(false);

            vehicleInfoCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            feeCard.setAlignmentX(Component.LEFT_ALIGNMENT);
            rightCol.add(vehicleInfoCard);
            rightCol.add(Box.createVerticalStrut(10));
            rightCol.add(feeCard);

            split.add(leftCol, BorderLayout.WEST);
            split.add(rightCol, BorderLayout.CENTER);

            scrollContent.add(split);
            scrollContent.add(Box.createVerticalGlue());
        }

        JScrollPane scroll = new JScrollPane(scrollContent);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        contentContainer.add(scroll, BorderLayout.CENTER);
        contentContainer.revalidate();
        contentContainer.repaint();
    }

    private JPanel createRateRow(String col1, JLabel l2, JLabel l3, boolean isHeader, boolean isHighlighted) {
        JPanel r = new JPanel(new BorderLayout());
        r.setOpaque(false);

        JLabel l1 = new JLabel(col1);

        if (isHeader) {
            l1.setFont(UITheme.FONT_BOLD);
            l1.setForeground(UITheme.COLOR_TEXT_MUTED);
            l2.setFont(UITheme.FONT_BOLD);
            l2.setForeground(UITheme.COLOR_TEXT_MUTED);
            l3.setFont(UITheme.FONT_BOLD);
            l3.setForeground(UITheme.COLOR_TEXT_MUTED);
        } else {
            l1.setFont(UITheme.FONT_REGULAR);
            l2.setFont(UITheme.FONT_BOLD);
            l3.setFont(UITheme.FONT_BOLD);
            if (isHighlighted) {
                l1.setForeground(UITheme.COLOR_PRIMARY);
                l2.setForeground(UITheme.COLOR_PRIMARY);
                l3.setForeground(UITheme.COLOR_PRIMARY);
            } else {
                l1.setForeground(UITheme.COLOR_TEXT_MAIN);
                l2.setForeground(UITheme.COLOR_TEXT_MAIN);
                l3.setForeground(UITheme.COLOR_TEXT_MAIN);
            }
        }

        l2.setHorizontalAlignment(SwingConstants.RIGHT);
        l2.setPreferredSize(new Dimension(68, 18));

        l3.setHorizontalAlignment(SwingConstants.RIGHT);
        l3.setPreferredSize(new Dimension(74, 18));

        JPanel rightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightBox.setOpaque(false);
        rightBox.add(l2);
        rightBox.add(l3);

        r.add(l1, BorderLayout.WEST);
        r.add(rightBox, BorderLayout.EAST);
        return r;
    }

    private JPanel createRateRow(String col1, String col2, boolean isHeader, boolean isHighlighted) {
        return createRateRow(col1, new JLabel(col2), new JLabel(""), isHeader, isHighlighted);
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

                    valPlateLabel.setText(preview.getPlate());
                    valTypeLabel.setText(preview.getType().getLabel());
                    valSlotLabel.setText(preview.getSlotCode());

                    valEntryTimeLabel.setText(Formatter.formatDisplay(preview.getEntryTime()));
                    valExitTimeLabel.setText(Formatter.formatDisplay(preview.getExitTime()));

                    Duration dur = preview.getDuration(preview.getExitTime());
                    long hours = Math.max(1L, (dur.getSeconds() + 3599L) / 3600L);
                    valDurationLabel.setText(Formatter.formatDurationDescriptive(dur));

                    VehicleType vt = preview.getType();
                    FeeCalculator calc = parkingService.getFeeCalculator();
                    long firstHour = vt.getFirstHourRate();
                    long hourly = vt.getHourlyRate();
                    if (calc instanceof DefaultFeeCalculator dfc) {
                        firstHour = dfc.getFirstHourRate(vt);
                        hourly = dfc.getHourlyRate(vt);
                    }

                    if (hours <= 1) {
                        formulaLabel.setText(String.format("1 Jam (Tarif awal %s)", Formatter.formatRupiah(firstHour)));
                    } else {
                        formulaLabel.setText(String.format("Dibulatkan %d Jam (%s + %d x %s)",
                                hours, Formatter.formatRupiah(firstHour), (hours - 1), Formatter.formatRupiah(hourly)));
                    }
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

        valPlateLabel.setText("-");
        valTypeLabel.setText("-");
        valSlotLabel.setText("-");
        valEntryTimeLabel.setText("-");
        valExitTimeLabel.setText("-");
        valDurationLabel.setText("-");

        formulaLabel.setText(" ");
        totalFeeBigLabel.setText("IDR Rp 0");
    }

    private void updateRateLabels() {
        FeeCalculator calc = parkingService.getFeeCalculator();
        long motorFirst = VehicleType.MOTOR.getFirstHourRate();
        long motorHourly = VehicleType.MOTOR.getHourlyRate();
        long carFirst = VehicleType.MOBIL.getFirstHourRate();
        long carHourly = VehicleType.MOBIL.getHourlyRate();
        long truckFirst = VehicleType.TRUK.getFirstHourRate();
        long truckHourly = VehicleType.TRUK.getHourlyRate();

        if (calc instanceof DefaultFeeCalculator dfc) {
            motorFirst = dfc.getFirstHourRate(VehicleType.MOTOR);
            motorHourly = dfc.getHourlyRate(VehicleType.MOTOR);
            carFirst = dfc.getFirstHourRate(VehicleType.MOBIL);
            carHourly = dfc.getHourlyRate(VehicleType.MOBIL);
            truckFirst = dfc.getFirstHourRate(VehicleType.TRUK);
            truckHourly = dfc.getHourlyRate(VehicleType.TRUK);
        }

        motorFirstRateLabel.setText(Formatter.formatRupiah(motorFirst));
        motorHourlyRateLabel.setText(Formatter.formatRupiah(motorHourly));
        motorFirstRateLabel.setToolTipText("Jam ke-1: " + Formatter.formatRupiah(motorFirst));
        motorHourlyRateLabel.setToolTipText("Tiap jam berikutnya: " + Formatter.formatRupiah(motorHourly) + "/jam");

        carFirstRateLabel.setText(Formatter.formatRupiah(carFirst));
        carHourlyRateLabel.setText(Formatter.formatRupiah(carHourly));
        carFirstRateLabel.setToolTipText("Jam ke-1: " + Formatter.formatRupiah(carFirst));
        carHourlyRateLabel.setToolTipText("Tiap jam berikutnya: " + Formatter.formatRupiah(carHourly) + "/jam");

        truckFirstRateLabel.setText(Formatter.formatRupiah(truckFirst));
        truckHourlyRateLabel.setText(Formatter.formatRupiah(truckHourly));
        truckFirstRateLabel.setToolTipText("Jam ke-1: " + Formatter.formatRupiah(truckFirst));
        truckHourlyRateLabel.setToolTipText("Tiap jam berikutnya: " + Formatter.formatRupiah(truckHourly) + "/jam");
    }

    private void showTariffSettingDialog() {
        FeeCalculator calc = parkingService.getFeeCalculator();
        if (!(calc instanceof DefaultFeeCalculator dfc)) {
            JOptionPane.showMessageDialog(this,
                    "Kalkulator tarif saat ini tidak mendukung perubahan dinamis.",
                    "Informasi", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Window parentWindow = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(parentWindow, "Pengaturan Tarif Parkir", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setLayout(new BorderLayout(0, 12));
        dialog.getContentPane().setBackground(UITheme.COLOR_BG);

        // Header Panel
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(Color.WHITE);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.COLOR_BORDER),
                BorderFactory.createEmptyBorder(14, 20, 14, 20)
        ));

        JLabel titleLbl = new JLabel("Pengaturan Tarif Parkir", JLabel.LEFT);
        titleLbl.setFont(UITheme.FONT_TITLE);
        titleLbl.setForeground(UITheme.COLOR_NAVY);
        headerPanel.add(titleLbl, BorderLayout.CENTER);
        dialog.add(headerPanel, BorderLayout.NORTH);

        // Form Center Panel
        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setOpaque(false);
        centerPanel.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));

        // Form Fields
        JTextField motorFirstField = createNumberField(dfc.getFirstHourRate(VehicleType.MOTOR));
        JTextField motorHourlyField = createNumberField(dfc.getHourlyRate(VehicleType.MOTOR));

        JTextField mobilFirstField = createNumberField(dfc.getFirstHourRate(VehicleType.MOBIL));
        JTextField mobilHourlyField = createNumberField(dfc.getHourlyRate(VehicleType.MOBIL));

        JTextField trukFirstField = createNumberField(dfc.getFirstHourRate(VehicleType.TRUK));
        JTextField trukHourlyField = createNumberField(dfc.getHourlyRate(VehicleType.TRUK));

        centerPanel.add(createVehicleRateCard("Sepeda Motor", motorFirstField, motorHourlyField));
        centerPanel.add(Box.createVerticalStrut(10));
        centerPanel.add(createVehicleRateCard("Mobil Penumpang", mobilFirstField, mobilHourlyField));
        centerPanel.add(Box.createVerticalStrut(10));
        centerPanel.add(createVehicleRateCard("Truk", trukFirstField, trukHourlyField));

        dialog.add(centerPanel, BorderLayout.CENTER);

        // Bottom Action Panel
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBackground(Color.WHITE);
        bottomPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.COLOR_BORDER),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)
        ));

        JButton resetBtn = UITheme.createSecondaryButton("Reset ke Default");
        resetBtn.setToolTipText("Kembalikan tarif ke standar PRD (Motor: 2k/1k, Mobil: 5k/3k, Truk: 8k/5k)");
        resetBtn.addActionListener(e -> {
            motorFirstField.setText(String.valueOf(VehicleType.MOTOR.getFirstHourRate()));
            motorHourlyField.setText(String.valueOf(VehicleType.MOTOR.getHourlyRate()));
            mobilFirstField.setText(String.valueOf(VehicleType.MOBIL.getFirstHourRate()));
            mobilHourlyField.setText(String.valueOf(VehicleType.MOBIL.getHourlyRate()));
            trukFirstField.setText(String.valueOf(VehicleType.TRUK.getFirstHourRate()));
            trukHourlyField.setText(String.valueOf(VehicleType.TRUK.getHourlyRate()));
        });

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightActions.setOpaque(false);

        JButton cancelBtn = UITheme.createSecondaryButton("Batal");
        cancelBtn.addActionListener(e -> dialog.dispose());

        JButton saveBtn = UITheme.createPrimaryButton("Simpan Perubahan");
        saveBtn.addActionListener(e -> {
            try {
                long mFirst = parsePositiveLong(motorFirstField.getText().trim(), "Tarif Jam Pertama Motor");
                long mHour = parsePositiveLong(motorHourlyField.getText().trim(), "Tarif Jam Berikutnya Motor");
                long cFirst = parsePositiveLong(mobilFirstField.getText().trim(), "Tarif Jam Pertama Mobil");
                long cHour = parsePositiveLong(mobilHourlyField.getText().trim(), "Tarif Jam Berikutnya Mobil");
                long tFirst = parsePositiveLong(trukFirstField.getText().trim(), "Tarif Jam Pertama Truk");
                long tHour = parsePositiveLong(trukHourlyField.getText().trim(), "Tarif Jam Berikutnya Truk");

                dfc.setRate(VehicleType.MOTOR, mFirst, mHour);
                dfc.setRate(VehicleType.MOBIL, cFirst, cHour);
                dfc.setRate(VehicleType.TRUK, tFirst, tHour);

                updateRateLabels();

                // Jika sedang ada kendaraan yang dicari di ExitPanel, perbarui kalkulasinya
                if (verifiedPlate != null && !verifiedPlate.isBlank()) {
                    executePreview();
                }

                dialog.dispose();

                notificationLabel.setText("Tarif parkir berhasil diperbarui!");
                notificationLabel.setForeground(UITheme.COLOR_SUCCESS);

                JOptionPane.showMessageDialog(this,
                        "Tarif parkir berhasil diperbarui dan diterapkan ke seluruh sistem.",
                        "Pengaturan Berhasil", JOptionPane.INFORMATION_MESSAGE);
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Input Tidak Valid", JOptionPane.WARNING_MESSAGE);
            }
        });

        bottomPanel.add(resetBtn, BorderLayout.WEST);
        rightActions.add(cancelBtn);
        rightActions.add(saveBtn);
        bottomPanel.add(rightActions, BorderLayout.EAST);

        dialog.add(bottomPanel, BorderLayout.SOUTH);

        dialog.pack();
        dialog.setLocationRelativeTo(parentWindow);
        dialog.setVisible(true);
    }

    private JTextField createNumberField(long initialValue) {
        JTextField tf = new JTextField(String.valueOf(initialValue));
        tf.setFont(UITheme.FONT_BOLD);
        tf.setPreferredSize(new Dimension(110, 32));
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.COLOR_BORDER_STRONG, 1),
                new EmptyBorder(4, 8, 4, 8)
        ));
        return tf;
    }

    private JPanel createVehicleRateCard(String vehicleName, JTextField firstHourField, JTextField hourlyField) {
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BorderLayout(0, 8));

        JLabel nameLbl = new JLabel(vehicleName);
        nameLbl.setFont(UITheme.FONT_SUBTITLE);
        nameLbl.setForeground(UITheme.COLOR_TEXT_MAIN);
        card.add(nameLbl, BorderLayout.NORTH);

        JPanel inputsGrid = new JPanel(new GridLayout(1, 2, 16, 0));
        inputsGrid.setOpaque(false);

        JPanel fBox = new JPanel(new BorderLayout(0, 4));
        fBox.setOpaque(false);
        JLabel fLbl = new JLabel("Jam Pertama (Rp)");
        fLbl.setFont(UITheme.FONT_TABLE);
        fLbl.setForeground(UITheme.COLOR_TEXT_MUTED);
        fBox.add(fLbl, BorderLayout.NORTH);
        fBox.add(firstHourField, BorderLayout.CENTER);

        JPanel hBox = new JPanel(new BorderLayout(0, 4));
        hBox.setOpaque(false);
        JLabel hLbl = new JLabel("Tiap Jam Berikutnya (Rp)");
        hLbl.setFont(UITheme.FONT_TABLE);
        hLbl.setForeground(UITheme.COLOR_TEXT_MUTED);
        hBox.add(hLbl, BorderLayout.NORTH);
        hBox.add(hourlyField, BorderLayout.CENTER);

        inputsGrid.add(fBox);
        inputsGrid.add(hBox);

        card.add(inputsGrid, BorderLayout.CENTER);
        return card;
    }

    private static long parsePositiveLong(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(fieldName + " wajib diisi.");
        }
        try {
            long val = Long.parseLong(text.replace(".", "").replace(",", "").trim());
            if (val < 0) {
                throw new IllegalArgumentException(fieldName + " tidak boleh bernilai negatif.");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " harus berupa angka yang valid.");
        }
    }

    private static class GearIcon implements Icon {
        private final int size;
        private final Color color;

        public GearIcon(int size, Color color) {
            this.size = size;
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            g2.setColor(color);

            double cx = size / 2.0;
            double cy = size / 2.0;
            double rOut = size / 2.0 - 0.5;
            double rBody = size * 0.36;
            double rHole = size * 0.18;
            int teeth = 8;
            double toothWidthAngle = Math.PI / teeth * 0.55;

            // Gambar gigi gear
            for (int i = 0; i < teeth; i++) {
                double midAngle = i * (2.0 * Math.PI / teeth);
                double a1 = midAngle - toothWidthAngle;
                double a2 = midAngle + toothWidthAngle;
                int[] xPoints = {
                    (int) Math.round(cx + rBody * Math.cos(a1)),
                    (int) Math.round(cx + rOut * Math.cos(a1)),
                    (int) Math.round(cx + rOut * Math.cos(a2)),
                    (int) Math.round(cx + rBody * Math.cos(a2))
                };
                int[] yPoints = {
                    (int) Math.round(cy + rBody * Math.sin(a1)),
                    (int) Math.round(cy + rOut * Math.sin(a1)),
                    (int) Math.round(cy + rOut * Math.sin(a2)),
                    (int) Math.round(cy + rBody * Math.sin(a2))
                };
                g2.fillPolygon(xPoints, yPoints, 4);
            }

            // Badan gear
            g2.fillOval((int) Math.round(cx - rBody), (int) Math.round(cy - rBody), (int) Math.round(rBody * 2), (int) Math.round(rBody * 2));

            // Lubang tengah gear
            Color bg = (c != null && c.getParent() != null && c.getParent().getBackground() != null)
                    ? c.getParent().getBackground() : Color.WHITE;
            g2.setColor(bg);
            g2.fillOval((int) Math.round(cx - rHole), (int) Math.round(cy - rHole), (int) Math.round(rHole * 2), (int) Math.round(rHole * 2));

            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }

    private void setButtonsEnabled(boolean enabled) {
        searchButton.setEnabled(enabled);
        plateField.setEnabled(enabled);
        resetButton.setEnabled(enabled);
        if (gearButton != null) {
            gearButton.setEnabled(enabled);
        }
        if (!enabled) {
            checkOutButton.setEnabled(false);
        }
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
    }
}
