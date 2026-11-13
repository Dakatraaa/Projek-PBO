package com.parkease.ui;

import com.parkease.model.ParkingSlot;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingService;
import com.parkease.service.StatisticsService;
import com.parkease.util.Formatter;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Ringkasan kapasitas, pendapatan, dan transaksi parkir yang diperbarui lewat listener. */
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

    /** Membuat dashboard di EDT dan mendaftarkan refresh setelah transaksi berhasil. */
    public DashboardPanel(ParkingService parking, StatisticsService statistics) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Dashboard harus dibuat pada EDT");
        }
        this.parking = Objects.requireNonNull(parking, "ParkingService tidak boleh null");
        this.statistics = Objects.requireNonNull(statistics, "StatisticsService tidak boleh null");
        buildLayout();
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

    private void buildLayout() {
        setLayout(new BorderLayout());
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        JPanel content = new JPanel();
        content.setBackground(UITheme.COLOR_BG);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        JLabel subtitle = new JLabel("Ringkasan parkir saat ini");
        subtitle.setFont(UITheme.FONT_SUBTITLE);
        subtitle.setForeground(UITheme.COLOR_TEXT_MAIN);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(subtitle);
        content.add(Box.createVerticalStrut(16));

        JPanel summary = new JPanel(new GridLayout(1, 4, 12, 0));
        summary.setOpaque(false);
        summary.setAlignmentX(Component.LEFT_ALIGNMENT);
        summary.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        summary.add(card("Total Slot", totalValue, UITheme.COLOR_PRIMARY));
        summary.add(card("Kosong", freeValue, UITheme.COLOR_SUCCESS));
        summary.add(card("Terisi", usedValue, UITheme.COLOR_DANGER));
        summary.add(card("Pendapatan", revenueValue, UITheme.COLOR_PRIMARY));
        content.add(summary);
        content.add(Box.createVerticalStrut(16));

        JPanel details = new JPanel(new GridLayout(1, 3, 12, 0));
        details.setOpaque(false);
        details.setAlignmentX(Component.LEFT_ALIGNMENT);
        details.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        details.add(card("Transaksi Selesai", completedValue, UITheme.COLOR_TEXT_MAIN));
        details.add(card("Rata-rata Durasi", averageValue, UITheme.COLOR_TEXT_MAIN));
        details.add(typeCard());
        content.add(details);
        content.add(Box.createVerticalGlue());

        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(UITheme.COLOR_BG);
        add(scroll, BorderLayout.CENTER);
    }

    private JPanel card(String title, JLabel value, Color accent) {
        JPanel card = UITheme.createCardPanel();
        card.setLayout(new BorderLayout(0, 8));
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
}
