package com.parkease.ui;

import com.parkease.model.ParkingSlot;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingService;
import com.parkease.service.StatisticsService;
import com.parkease.util.Formatter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Ringkasan kapasitas, pendapatan, dan transaksi parkir (Dashboard).
 *
 * Responsif:
 * - Ukuran Lebar (>= 700px): Tata letak 1 baris (4 kartu ringkasan) dan 1 baris (3 kartu detail).
 * - Ukuran Sedang (440px - 700px): Kartu otomatis berpindah ke bawah (2x2 untuk ringkasan).
 * - Ukuran Sempit (< 440px): Seluruh kartu tersusun vertikal (1 kolom) dan dapat di-scroll atas-bawah
 *   tanpa scrollbar horizontal.
 */
public final class DashboardPanel extends JPanel {
    private final ParkingService parking;
    private final StatisticsService statistics;

    private final JLabel totalValue = valueLabel("dashboard.total");
    private final JLabel freeValue = valueLabel("dashboard.free");
    private final JLabel usedValue = valueLabel("dashboard.used");
    private final JLabel revenueValue = valueLabel("dashboard.revenue");
    private final JLabel completedValue = valueLabel("dashboard.completed");
    private final JLabel averageValue = valueLabel("dashboard.average");
    private final Map<VehicleType, JLabel> typeValues = new EnumMap<>(VehicleType.class);

    // Kartu-kartu Dashboard
    private JPanel cardTotal;
    private JPanel cardFree;
    private JPanel cardUsed;
    private JPanel cardRevenue;
    private JPanel cardCompleted;
    private JPanel cardAverage;
    private JPanel cardType;

    // Container responsif
    private ResponsiveScrollPanel content;
    private JPanel cardsContainer;
    private JPanel summaryPanel;
    private JPanel detailsPanel;

    private int currentLayoutMode = -1; // 0 = Wide, 1 = Medium, 2 = Narrow

    /** Membuat dashboard di EDT dan mendaftarkan refresh setelah transaksi berhasil. */
    public DashboardPanel(ParkingService parking, StatisticsService statistics) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Dashboard harus dibuat pada EDT");
        }
        this.parking = Objects.requireNonNull(parking, "ParkingService tidak boleh null");
        this.statistics = Objects.requireNonNull(statistics, "StatisticsService tidak boleh null");

        initComponents();
        refresh();
        this.parking.addListener(this::refresh);
    }

    /** Membaca ulang statistik dan memperbarui komponen pada EDT. */
    public void refresh() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refresh);
            return;
        }
        List<ParkingSlot> slots = parking.getAllSlots();
        int occupied = 0;
        for (ParkingSlot slot : slots) {
            if (slot.isOccupied()) {
                occupied++;
            }
        }
        totalValue.setText(Integer.toString(slots.size()));
        freeValue.setText(Integer.toString(slots.size() - occupied));
        usedValue.setText(Integer.toString(occupied));
        revenueValue.setText(Formatter.formatRupiah(statistics.totalRevenue()));
        completedValue.setText(Integer.toString(statistics.completedCount()));
        averageValue.setText(statistics.averageDurationMinutes() + " menit");
        Map<VehicleType, Integer> counts = statistics.countByType();
        for (VehicleType type : VehicleType.values()) {
            typeValues.get(type).setText(Integer.toString(counts.get(type)));
        }
    }

    private void initComponents() {
        setLayout(new BorderLayout());
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        // Buat semua kartu
        cardTotal = card("Total Slot", totalValue, UITheme.COLOR_PRIMARY);
        cardFree = card("Kosong", freeValue, UITheme.COLOR_SUCCESS);
        cardUsed = card("Terisi", usedValue, UITheme.COLOR_DANGER);
        cardRevenue = card("Pendapatan", revenueValue, UITheme.COLOR_PRIMARY);
        cardCompleted = card("Transaksi Selesai", completedValue, UITheme.COLOR_TEXT_MAIN);
        cardAverage = card("Rata-rata Durasi", averageValue, UITheme.COLOR_TEXT_MAIN);
        cardType = typeCard();

        content = new ResponsiveScrollPanel();
        content.setBackground(UITheme.COLOR_BG);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(0, 0, 16, 0));

        JLabel subtitle = new JLabel("Ringkasan parkir saat ini");
        subtitle.setFont(UITheme.FONT_SUBTITLE);
        subtitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(subtitle);
        content.add(Box.createVerticalStrut(16));

        cardsContainer = new JPanel();
        cardsContainer.setOpaque(false);
        cardsContainer.setLayout(new BoxLayout(cardsContainer, BoxLayout.Y_AXIS));
        cardsContainer.setAlignmentX(Component.LEFT_ALIGNMENT);

        summaryPanel = new JPanel();
        summaryPanel.setOpaque(false);
        summaryPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        detailsPanel = new JPanel();
        detailsPanel.setOpaque(false);
        detailsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Pasang layout awal (Wide)
        rebuildCardsLayout(0);
        content.add(cardsContainer);
        content.add(Box.createVerticalGlue());

        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(UITheme.COLOR_BG);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        add(scroll, BorderLayout.CENTER);

        // Listener adaptasi layout saat jendela diperkecil atau diperbesar
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int w = getWidth();
                if (w > 0) {
                    int mode;
                    if (w >= 700) {
                        mode = 0; // Wide
                    } else if (w >= 440) {
                        mode = 1; // Medium (kartu pindah ke bawah)
                    } else {
                        mode = 2; // Narrow (1 kolom penuh)
                    }
                    if (mode != currentLayoutMode) {
                        currentLayoutMode = mode;
                        rebuildCardsLayout(mode);
                    }
                }
            }
        });
    }

    /**
     * Membangun ulang tata letak kartu secara dinamis sesuai lebar jendela.
     * Mode 0: Lebar (1 baris 4 kartu ringkasan, 1 baris 3 kartu detail).
     * Mode 1: Sedang (2x2 kartu ringkasan, kartu detail di bawahnya).
     * Mode 2: Sempit (1 kolom kartu berderet ke bawah, scroll vertikal).
     */
    private void rebuildCardsLayout(int mode) {
        cardsContainer.removeAll();
        summaryPanel.removeAll();
        detailsPanel.removeAll();

        if (mode == 0) {
            // Mode Lebar: 1 baris 4 kartu ringkasan, 1 baris 3 kartu detail
            summaryPanel.setLayout(new GridLayout(1, 4, 12, 0));
            summaryPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
            summaryPanel.add(cardTotal);
            summaryPanel.add(cardFree);
            summaryPanel.add(cardUsed);
            summaryPanel.add(cardRevenue);

            detailsPanel.setLayout(new GridLayout(1, 3, 12, 0));
            detailsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
            detailsPanel.add(cardCompleted);
            detailsPanel.add(cardAverage);
            detailsPanel.add(cardType);

            cardsContainer.add(summaryPanel);
            cardsContainer.add(Box.createVerticalStrut(16));
            cardsContainer.add(detailsPanel);
        } else if (mode == 1) {
            // Mode Sedang: Kartu ringkasan pindah ke bawah jadi 2x2, detail rapi di bawahnya
            summaryPanel.setLayout(new GridLayout(2, 2, 10, 10));
            summaryPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220));
            summaryPanel.add(cardTotal);
            summaryPanel.add(cardFree);
            summaryPanel.add(cardUsed);
            summaryPanel.add(cardRevenue);

            detailsPanel.setLayout(new BorderLayout(0, 10));
            detailsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));

            JPanel detailRow1 = new JPanel(new GridLayout(1, 2, 10, 0));
            detailRow1.setOpaque(false);
            detailRow1.add(cardCompleted);
            detailRow1.add(cardAverage);

            detailsPanel.add(detailRow1, BorderLayout.NORTH);
            detailsPanel.add(cardType, BorderLayout.CENTER);

            cardsContainer.add(summaryPanel);
            cardsContainer.add(Box.createVerticalStrut(12));
            cardsContainer.add(detailsPanel);
        } else {
            // Mode Sempit: Seluruh kartu berderet ke bawah (1 kolom vertikal)
            summaryPanel.setLayout(new GridLayout(0, 1, 0, 8));
            summaryPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 500));
            summaryPanel.add(cardTotal);
            summaryPanel.add(cardFree);
            summaryPanel.add(cardUsed);
            summaryPanel.add(cardRevenue);

            detailsPanel.setLayout(new GridLayout(0, 1, 0, 8));
            detailsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 400));
            detailsPanel.add(cardCompleted);
            detailsPanel.add(cardAverage);
            detailsPanel.add(cardType);

            cardsContainer.add(summaryPanel);
            cardsContainer.add(Box.createVerticalStrut(8));
            cardsContainer.add(detailsPanel);
        }

        cardsContainer.revalidate();
        cardsContainer.repaint();
    }

    private JPanel card(String title, JLabel value, Color accent) {
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(new EmptyBorder(12, 14, 12, 14));
        JLabel heading = new JLabel(title);
        heading.setFont(UITheme.FONT_REGULAR);
        heading.setForeground(UITheme.COLOR_TEXT_MUTED);
        value.setForeground(accent);
        card.add(heading, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private JPanel typeCard() {
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new GridLayout(4, 2, 4, 4));
        card.setBorder(new EmptyBorder(12, 14, 12, 14));
        JLabel heading = new JLabel("Transaksi per Jenis");
        heading.setFont(UITheme.FONT_REGULAR);
        heading.setForeground(UITheme.COLOR_TEXT_MUTED);
        card.add(heading);
        card.add(new JLabel(""));
        for (VehicleType type : VehicleType.values()) {
            JLabel label = new JLabel(type.getLabel());
            label.setFont(UITheme.FONT_REGULAR);
            card.add(label);
            JLabel value = valueLabel("dashboard.type." + type.name().toLowerCase());
            value.setFont(UITheme.FONT_BOLD);
            typeValues.put(type, value);
            card.add(value);
        }
        return card;
    }

    private static JLabel valueLabel(String name) {
        JLabel label = new JLabel("0");
        label.setName(name);
        label.setFont(UITheme.FONT_TITLE);
        return label;
    }

    private static class ResponsiveScrollPanel extends JPanel implements Scrollable {
        public ResponsiveScrollPanel() {
            super();
        }
        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true; // KUNCI: lebar selalu pas dengan layar, tidak pernah memotong ke samping!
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
