package com.parkease.ui;

import com.parkease.model.ParkingSlot;
import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingListener;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;

/**
 * Panel Visualisasi Denah 2D Slot Parkir (Smart Parking Floor Plan).
 * Menghadirkan visualisasi denah parkir realistis:
 * - Lajur Jalan Masuk & Keluar di sisi kiri dengan indikator gerbang palang pintu
 * - Jalur Sirkulasi (Jalur 1, Jalur 2, Jalur 3, Jalur 4) dengan marka jalan putus-putus
 * - Blok petak slot parkir berpasangan (back-to-back bays) dengan marka garis parkir
 * - Siluet fisik kendaraan (Mobil, Motor, Truk) tampak atas saat slot terisi
 * - Responsif, interaktif, dan terintegrasi dengan tema warna ParkEase
 */
public class SlotGridPanel extends JPanel implements ParkingListener {

    private static final int COMPACT_WIDTH = 640;

    private static final BufferedImage CAR_IMAGE = loadVehicleImage("car.png");
    private static final BufferedImage MOTOR_IMAGE = loadVehicleImage("motorcycle.png");
    private static final BufferedImage TRUCK_IMAGE = loadVehicleImage("truck.png");

    private static BufferedImage loadVehicleImage(String filename) {
        try {
            InputStream is = SlotGridPanel.class.getResourceAsStream("/images/vehicles/" + filename);
            if (is != null) {
                try (is) {
                    return ImageIO.read(is);
                }
            }
            Path p = Path.of("src", "main", "resources", "images", "vehicles", filename);
            if (Files.exists(p)) {
                return ImageIO.read(p.toFile());
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static BufferedImage getVehicleImage(VehicleType type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case MOBIL -> CAR_IMAGE;
            case MOTOR -> MOTOR_IMAGE;
            case TRUK -> TRUCK_IMAGE;
        };
    }

    private final ParkingService parkingService;

    // Badges ringkasan di header
    private final JLabel totalBadgeLabel = new JLabel("Total: 30 Slot");
    private final JLabel freeBadgeLabel = new JLabel("Tersedia: 30");
    private final JLabel usedBadgeLabel = new JLabel("Terisi: 0");

    // 6 Baris Petak Slot Parkir (masing-masing 5 slot):
    // Baris A & B: Zona Motor (M-01..M-05 & M-06..M-10)
    // Baris C & D: Zona Mobil 1 (C-01..C-05 & C-06..C-10)
    // Baris E & F: Zona Mobil 2 & Truk (C-11..C-15 & T-01..T-05)
    private final JPanel rowPanelM1 = new JPanel(new GridLayout(1, 5, 4, 0));
    private final JPanel rowPanelM2 = new JPanel(new GridLayout(1, 5, 4, 0));
    private final JPanel rowPanelC1 = new JPanel(new GridLayout(1, 5, 4, 0));
    private final JPanel rowPanelC2 = new JPanel(new GridLayout(1, 5, 4, 0));
    private final JPanel rowPanelC3 = new JPanel(new GridLayout(1, 5, 4, 0));
    private final JPanel rowPanelT1 = new JPanel(new GridLayout(1, 5, 4, 0));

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

    private ResponsiveScrollPanel parkingMapCard;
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

        // 1. Sub-Header Responsif (Judul & Badges)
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

        titleLabel = new JLabel("Monitoring Denah Slot Parkir");
        titleLabel.setFont(UITheme.FONT_HEADER);
        titleLabel.setForeground(UITheme.COLOR_TEXT_MAIN);

        badgesPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        badgesPanel.setOpaque(false);
        badgesPanel.add(UITheme.createPillBadge(totalBadgeLabel, new Color(241, 245, 249), UITheme.COLOR_TEXT_MAIN, UITheme.COLOR_BORDER));
        badgesPanel.add(UITheme.createPillBadge(freeBadgeLabel, UITheme.COLOR_PRIMARY_LIGHT, UITheme.COLOR_TEXT_MAIN, UITheme.COLOR_PRIMARY_BORDER));
        badgesPanel.add(UITheme.createPillBadge(usedBadgeLabel, UITheme.COLOR_PRIMARY_LIGHT, UITheme.COLOR_PRIMARY, UITheme.COLOR_PRIMARY_BORDER));

        headerInner = new JPanel(new BorderLayout(10, 6));
        headerInner.setOpaque(false);
        headerInner.add(titleLabel, BorderLayout.WEST);
        headerInner.add(badgesPanel, BorderLayout.EAST);
        headerCard.add(headerInner, BorderLayout.CENTER);

        add(headerCard, BorderLayout.NORTH);

        // 2. Denah Parkir 2D (Kolom Kiri: Lajur Gerbang + Petak Slot Parkir Realistis)
        parkingMapCard = buildParkingMapCard();

        // 3. Kolom Kanan: Detail Slot Terpilih (Desain Card Bersih)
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
        detailCodeLabel.setForeground(UITheme.COLOR_PRIMARY);

        detailStatusLabel = new JLabel("Kosong");
        detailStatusLabel.setFont(new Font(UITheme.FONT_HEADER.getName(), Font.BOLD, 18));
        detailStatusLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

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

        // Baris 1: Kode Slot & Status
        JPanel row1 = new JPanel(new GridLayout(1, 2, 8, 0));
        row1.setOpaque(false);
        row1.setAlignmentX(Component.LEFT_ALIGNMENT);
        row1.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        row1.add(createMetricCard("Kode Slot", detailCodeLabel));
        row1.add(createMetricCard("Status", detailStatusLabel));
        detailPanel.add(row1);
        detailPanel.add(Box.createVerticalStrut(8));

        // Baris 2: Kategori & Plat Nomor
        JPanel row2 = new JPanel(new GridLayout(1, 2, 8, 0));
        row2.setOpaque(false);
        row2.setAlignmentX(Component.LEFT_ALIGNMENT);
        row2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        row2.add(createMetricCard("Kategori", detailCategoryLabel));
        row2.add(createMetricCard("Plat Nomor", detailPlateLabel));
        detailPanel.add(row2);
        detailPanel.add(Box.createVerticalStrut(8));

        // Baris 3: Waktu Masuk
        JPanel cardEntry = createMetricCard("Waktu Masuk", detailEntryTimeLabel);
        cardEntry.setAlignmentX(Component.LEFT_ALIGNMENT);
        cardEntry.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        detailPanel.add(cardEntry);
        detailPanel.add(Box.createVerticalStrut(8));

        // Baris 4: Durasi Parkir
        JPanel cardDuration = createMetricCard("Durasi Parkir", detailDurationLabel);
        cardDuration.setAlignmentX(Component.LEFT_ALIGNMENT);
        cardDuration.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        detailPanel.add(cardDuration);
        detailPanel.add(Box.createVerticalStrut(10));

        // Baris 5: Legend Denah
        JPanel legendRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        legendRow.setOpaque(false);
        legendRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        legendRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        legendRow.add(createLegendItem(new Color(203, 213, 225), Color.WHITE, "Kosong"));
        legendRow.add(createLegendItem(UITheme.COLOR_PRIMARY, UITheme.COLOR_PRIMARY_LIGHT, "Terisi Kendaraan"));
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
     * Membangun tampilan kartu denah parkir 2D visual lengkap dengan lajur jalan masuk/keluar,
     * garis marka sirkulasi (Jalur 1..4), dan blok baris slot parkir.
     */
    private ResponsiveScrollPanel buildParkingMapCard() {
        ResponsiveScrollPanel card = new ResponsiveScrollPanel();
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(10, 10, 10, 10));
        card.setLayout(new BorderLayout(8, 0));

        // Lajur Jalan Masuk & Keluar di sisi kiri
        JPanel driveway = createDrivewayPanel();
        card.add(driveway, BorderLayout.WEST);

        // Area Blok Parkir & Jalur Sirkulasi
        JPanel mapArea = new JPanel();
        mapArea.setOpaque(false);
        mapArea.setLayout(new BoxLayout(mapArea, BoxLayout.Y_AXIS));

        // JALUR 1 (Lajur Atas)
        mapArea.add(createLaneSeparator("Jalur 1"));
        mapArea.add(Box.createVerticalStrut(3));

        // BLOK 1: ZONA MOTOR (Baris A & B back-to-back)
        mapArea.add(createParkingRow("A", rowPanelM1));
        mapArea.add(Box.createVerticalStrut(3));
        mapArea.add(createParkingRow("B", rowPanelM2));
        mapArea.add(Box.createVerticalStrut(6));

        // JALUR 2 (Lajur Tengah 1)
        mapArea.add(createLaneSeparator("Jalur 2"));
        mapArea.add(Box.createVerticalStrut(3));

        // BLOK 2: ZONA MOBIL 1 (Baris C & D back-to-back)
        mapArea.add(createParkingRow("C", rowPanelC1));
        mapArea.add(Box.createVerticalStrut(3));
        mapArea.add(createParkingRow("D", rowPanelC2));
        mapArea.add(Box.createVerticalStrut(6));

        // JALUR 3 (Lajur Tengah 2)
        mapArea.add(createLaneSeparator("Jalur 3"));
        mapArea.add(Box.createVerticalStrut(3));

        // BLOK 3: ZONA MOBIL 2 & TRUK (Baris E & F back-to-back)
        mapArea.add(createParkingRow("E", rowPanelC3));
        mapArea.add(Box.createVerticalStrut(3));
        mapArea.add(createParkingRow("F", rowPanelT1));
        mapArea.add(Box.createVerticalStrut(6));

        // JALUR 4 (Lajur Bawah Menuju Keluar)
        mapArea.add(createLaneSeparator("Jalur 4"));

        card.add(mapArea, BorderLayout.CENTER);
        return card;
    }

    private static JPanel createParkingRow(String rowLetter, JPanel rowPanel) {
        JPanel container = new JPanel(new BorderLayout(6, 0));
        container.setOpaque(false);

        JLabel letterLabel = new JLabel(rowLetter, SwingConstants.CENTER);
        letterLabel.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 12));
        letterLabel.setForeground(new Color(100, 116, 139)); // Slate 500
        letterLabel.setPreferredSize(new Dimension(20, 0));

        container.add(letterLabel, BorderLayout.WEST);
        rowPanel.setOpaque(false);
        container.add(rowPanel, BorderLayout.CENTER);
        return container;
    }

    private static JPanel createLaneSeparator(String laneName) {
        JPanel p = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                // Teks nama jalur (Jalur 1, Jalur 2, dst)
                g2.setFont(new Font(UITheme.FONT_REGULAR.getName(), Font.BOLD, 11));
                g2.setColor(new Color(37, 99, 235)); // Blue 600
                FontMetrics fm = g2.getFontMetrics();
                int textW = fm.stringWidth(laneName);
                int textY = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(laneName, 4, textY);

                // Garis marka sirkulasi putus-putus
                g2.setColor(new Color(191, 219, 254)); // Blue 200
                float[] dash = {6.0f, 6.0f};
                g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10.0f, dash, 0.0f));
                int lineY = h / 2;
                g2.drawLine(textW + 12, lineY, w - 4, lineY);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(0, 18));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        return p;
    }

    private static JPanel createDrivewayPanel() {
        JPanel p = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                // Latar aspal jalan masuk/keluar
                g2.setColor(new Color(248, 250, 252)); // Slate 50
                g2.fillRoundRect(0, 0, w, h, 6, 6);

                // Garis batas putus-putus di sisi kanan (antara jalan dan slot parkir)
                g2.setColor(new Color(203, 213, 225)); // Slate 300
                float[] vdash = {5.0f, 5.0f};
                g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10.0f, vdash, 0.0f));
                g2.drawLine(w - 2, 6, w - 2, h - 6);

                // Garis tengah jalan
                g2.setColor(new Color(226, 232, 240));
                g2.drawLine(w / 2, 48, w / 2, h - 48);

                // 1. GERBANG MASUK (ATAS)
                // Palang pintu masuk
                g2.setColor(new Color(245, 158, 11)); // Amber 500
                g2.setStroke(new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(10, 14, 42, 24);
                g2.setColor(new Color(30, 41, 59));
                g2.fillOval(8, 18, 7, 7);

                // Teks "Masuk"
                g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 10));
                g2.setColor(new Color(30, 41, 59));
                FontMetrics fm = g2.getFontMetrics();
                int mw = fm.stringWidth("Masuk");
                g2.drawString("Masuk", (w - mw) / 2, 38);

                // Panah alur sirkulasi
                g2.setColor(new Color(148, 163, 184));
                g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 14));
                g2.drawString("↓", (w - 8) / 2, h / 3);
                g2.drawString("↓", (w - 8) / 2, (h * 2) / 3);

                // 2. GERBANG KELUAR (BAWAH)
                int kw = fm.stringWidth("Keluar");
                g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 10));
                g2.setColor(new Color(30, 41, 59));
                g2.drawString("Keluar", (w - kw) / 2, h - 26);

                // Palang pintu keluar
                g2.setColor(new Color(245, 158, 11));
                g2.setStroke(new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(10, h - 18, 42, h - 8);
                g2.setColor(new Color(30, 41, 59));
                g2.fillOval(8, h - 14, 7, 7);

                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(54, 0));
        p.setMinimumSize(new Dimension(54, 0));
        return p;
    }

    private void rebuildLayout(boolean compact) {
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

        contentContainer.removeAll();
        JScrollPane scroll = new JScrollPane(parkingMapCard);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        if (compact) {
            contentContainer.add(scroll, BorderLayout.CENTER);
        } else {
            JPanel split = new JPanel(new GridBagLayout());
            split.setOpaque(false);

            GridBagConstraints gbc = new GridBagConstraints();
            gbc.fill = GridBagConstraints.BOTH;
            gbc.gridy = 0;
            gbc.weighty = 1.0;

            gbc.gridx = 0;
            gbc.weightx = 1.0;
            gbc.insets = new Insets(0, 0, 0, 12);
            split.add(scroll, gbc);

            gbc.gridx = 1;
            gbc.weightx = 0.0;
            gbc.insets = new Insets(0, 0, 0, 0);
            split.add(detailPanel, gbc);

            contentContainer.add(split, BorderLayout.CENTER);
        }

        contentContainer.revalidate();
        contentContainer.repaint();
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

    private JPanel createLegendItem(Color borderColor, Color fillColor, String desc) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        p.setOpaque(false);

        JPanel box = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fillColor);
                g2.fillRoundRect(1, 2, 12, 10, 3, 3);
                g2.setColor(borderColor);
                g2.drawRoundRect(1, 2, 12, 10, 3, 3);
                g2.dispose();
            }
        };
        box.setPreferredSize(new Dimension(16, 14));
        box.setOpaque(false);

        JLabel text = new JLabel(desc);
        text.setFont(UITheme.FONT_REGULAR);
        text.setForeground(UITheme.COLOR_TEXT_MUTED);

        p.add(box);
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

        rowPanelM1.removeAll();
        rowPanelM2.removeAll();
        rowPanelC1.removeAll();
        rowPanelC2.removeAll();
        rowPanelC3.removeAll();
        rowPanelT1.removeAll();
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

            // Pembagian baris slot sesuai tata letak denah (5 slot per baris)
            String code = slot.getCode();
            if (slot.getType() == VehicleType.MOTOR) {
                int num = parseSlotNumber(code);
                if (num <= 5) {
                    rowPanelM1.add(btn);
                } else {
                    rowPanelM2.add(btn);
                }
            } else if (slot.getType() == VehicleType.MOBIL) {
                int num = parseSlotNumber(code);
                if (num <= 5) {
                    rowPanelC1.add(btn);
                } else if (num <= 10) {
                    rowPanelC2.add(btn);
                } else {
                    rowPanelC3.add(btn);
                }
            } else {
                rowPanelT1.add(btn);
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
            Transaction trx = plateToTrx.get(defaultSelected.getPlate() != null ? defaultSelected.getPlate().toUpperCase(Locale.ROOT) : "");
            updateSelectedSlotDetail(defaultSelected, trx);
        }

        revalidate();
        repaint();
    }

    private static int parseSlotNumber(String code) {
        try {
            int dash = code.indexOf('-');
            if (dash >= 0 && dash < code.length() - 1) {
                return Integer.parseInt(code.substring(dash + 1));
            }
        } catch (NumberFormatException ignored) {
        }
        return 1;
    }

    private JButton createSlotCardButton(ParkingSlot slot, Transaction trx) {
        String code = slot.getCode();
        boolean occupied = slot.isOccupied();
        String plateText = occupied && slot.getPlate() != null ? slot.getPlate() : "";

        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                int w = getWidth();
                int h = getHeight();

                boolean isSelectedSlot = code.equalsIgnoreCase(selectedSlotCode);

                // Latar marka petak parkir bersih (seperti denah lantai asli)
                Color slotBg = isSelectedSlot ? UITheme.COLOR_PRIMARY_LIGHT : (occupied ? new Color(248, 250, 252) : Color.WHITE);
                Color slotBorder = isSelectedSlot ? UITheme.COLOR_PRIMARY : new Color(203, 213, 225);

                g2.setColor(slotBg);
                g2.fillRoundRect(0, 0, w, h, 6, 6);

                // Garis marka petak slot parkir
                g2.setColor(slotBorder);
                g2.setStroke(new BasicStroke(isSelectedSlot ? 2.5f : 1.2f));
                g2.drawRoundRect(0, 0, w - 1, h - 1, 6, 6);

                if (occupied) {
                    // 1. Gambar fisik kendaraan tampak atas di dalam petak
                    BufferedImage img = getVehicleImage(slot.getType());
                    if (img != null) {
                        int padTop = 15;
                        int padBottom = 16;
                        int availH = h - padTop - padBottom;
                        int availW = w - 10;

                        if (availH > 10 && availW > 10) {
                            double scale = Math.min((double) availW / img.getWidth(), (double) availH / img.getHeight());
                            int drawW = Math.max(1, (int) (img.getWidth() * scale));
                            int drawH = Math.max(1, (int) (img.getHeight() * scale));
                            int drawX = (w - drawW) / 2;
                            int drawY = padTop + (availH - drawH) / 2;
                            g2.drawImage(img, drawX, drawY, drawW, drawH, null);
                        }
                    }

                    // 2. Kode slot di pojok kiri atas
                    g2.setColor(new Color(71, 85, 105)); // Slate 600
                    g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 10));
                    g2.drawString(code, 5, 13);

                    // 3. Plat nomor kendaraan di bagian depan/bawah petak
                    if (!plateText.isBlank()) {
                        g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 9));
                        FontMetrics pfm = g2.getFontMetrics();
                        int ptW = pfm.stringWidth(plateText);
                        int badgeW = ptW + 8;
                        int badgeH = 13;
                        int badgeX = (w - badgeW) / 2;
                        int badgeY = h - badgeH - 3;

                        g2.setColor(new Color(241, 245, 249, 230));
                        g2.fillRoundRect(badgeX, badgeY, badgeW, badgeH, 4, 4);
                        g2.setColor(new Color(148, 163, 184));
                        g2.setStroke(new BasicStroke(0.8f));
                        g2.drawRoundRect(badgeX, badgeY, badgeW, badgeH, 4, 4);

                        g2.setColor(UITheme.COLOR_TEXT_MAIN);
                        g2.drawString(plateText, badgeX + 4, badgeY + badgeH - 3);
                    }
                } else {
                    // SLOT KOSONG: Petak parkir terbuka bersih
                    g2.setColor(new Color(100, 116, 139));
                    g2.setFont(new Font(UITheme.FONT_BOLD.getName(), Font.BOLD, 11));
                    FontMetrics fm = g2.getFontMetrics();
                    int cw = fm.stringWidth(code);
                    g2.drawString(code, (w - cw) / 2, 16);

                    // Garis panduan marka tengah slot kosong
                    g2.setColor(new Color(226, 232, 240));
                    float[] dash = {4f, 4f};
                    g2.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, dash, 0.0f));
                    g2.drawRoundRect(8, 22, w - 17, h - 30, 4, 4);

                    g2.setColor(new Color(148, 163, 184));
                    g2.setFont(new Font(UITheme.FONT_REGULAR.getName(), Font.BOLD, 10));
                    FontMetrics kfm = g2.getFontMetrics();
                    String emptyText = "Kosong";
                    int ew = kfm.stringWidth(emptyText);
                    int ey = (22 + (h - 30) / 2) + kfm.getAscent() / 2 - 1;
                    g2.drawString(emptyText, (w - ew) / 2, ey);
                }

                g2.dispose();
            }
        };

        btn.setPreferredSize(new Dimension(0, 72));
        btn.setMinimumSize(new Dimension(10, 48));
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
            detailStatusLabel.setText("Terisi");
            detailStatusLabel.setForeground(UITheme.COLOR_PRIMARY);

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
            detailStatusLabel.setForeground(UITheme.COLOR_TEXT_MUTED);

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
