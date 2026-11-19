package com.parkease.ui;

import com.parkease.service.LiveDurationUpdater;
import com.parkease.service.LiveEntry;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;

// halaman kendaraan aktif, durasi bertambah tiap detik
public final class ActiveVehiclesPanel extends JPanel {

    // update tiap 1 detik
    private static final long TICK_MILLIS = 1000;
    private static final String[] COLUMNS = {"Nomor Polisi", "Jenis", "Slot", "Waktu Masuk", "Durasi"};
    private static final int PLATE_COLUMN = 0;
    private static final int DURATION_COLUMN = 4;

    private final DefaultTableModel model = PanelSupport.readOnlyModel(COLUMNS);
    private final JTable table = PanelSupport.createTable(model);
    private final JLabel countLabel = new JLabel(" ");
    private final LiveDurationUpdater updater;
    private volatile boolean active;

    // constructor
    public ActiveVehiclesPanel(ParkingService service, Clock clock) {
        if (service == null || clock == null) {
            throw new IllegalArgumentException("ParkingService dan Clock wajib diisi");
        }
        updater = new LiveDurationUpdater(service::getActiveTransactions, this::onTick, TICK_MILLIS, clock);

        setLayout(new BorderLayout(0, 10));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JLabel title = PanelSupport.title("Kendaraan Aktif");
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel hint = new JLabel("Durasi diperbarui otomatis setiap detik.");
        hint.setFont(UITheme.FONT_REGULAR);
        hint.setAlignmentX(LEFT_ALIGNMENT);
        top.add(title);
        top.add(hint);
        add(top, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(Color.WHITE);
        add(scroll, BorderLayout.CENTER);

        countLabel.setFont(UITheme.FONT_REGULAR);
        add(countLabel, BorderLayout.SOUTH);
    }

    // dipanggil saat halaman ditampilkan
    public void activate() {
        active = true;
        updater.start();
    }

    // dipanggil saat pindah halaman atau program ditutup
    public void deactivate() {
        active = false;
        updater.stop();
    }

    public boolean isActive() {
        return active;
    }

    // dipanggil dari thread lain, jadi update tabel lewat invokeLater
    private void onTick(List<LiveEntry> entries) {
        SwingUtilities.invokeLater(() -> {
            if (active) {
                apply(entries);
            }
        });
    }

    // isi tabel dengan data terbaru
    private void apply(List<LiveEntry> unsorted) {
        List<LiveEntry> entries = unsorted.stream()
                .sorted(Comparator.comparing(LiveEntry::getEntryTime)
                        .thenComparing(e -> e.getTransaction().getId()))
                .toList();

        // kalau baris sama, cukup ubah kolom durasi
        if (sameRows(entries)) {
            for (int i = 0; i < entries.size(); i++) {
                model.setValueAt(Formatter.formatDurationHms(entries.get(i).getDuration()), i, DURATION_COLUMN);
            }
        } else {
            rebuild(entries);
        }
        countLabel.setText(entries.isEmpty()
                ? "Tidak ada kendaraan yang sedang parkir."
                : entries.size() + " kendaraan sedang parkir.");
    }

    // cek apakah plat tiap baris masih sama
    private boolean sameRows(List<LiveEntry> entries) {
        if (model.getRowCount() != entries.size()) {
            return false;
        }
        for (int i = 0; i < entries.size(); i++) {
            if (!entries.get(i).getPlate().equals(model.getValueAt(i, PLATE_COLUMN))) {
                return false;
            }
        }
        return true;
    }

    // isi ulang tabel, baris yang dipilih tetap dipilih
    private void rebuild(List<LiveEntry> entries) {
        int selected = table.getSelectedRow();
        Object selectedPlate = selected >= 0 ? model.getValueAt(selected, PLATE_COLUMN) : null;

        model.setRowCount(0);
        for (LiveEntry e : entries) {
            model.addRow(new Object[]{
                    e.getPlate(),
                    e.getType().getLabel(),
                    e.getSlotCode(),
                    Formatter.formatDisplay(e.getEntryTime()),
                    Formatter.formatDurationHms(e.getDuration())
            });
        }

        if (selectedPlate != null) {
            for (int i = 0; i < model.getRowCount(); i++) {
                if (selectedPlate.equals(model.getValueAt(i, PLATE_COLUMN))) {
                    table.setRowSelectionInterval(i, i);
                    break;
                }
            }
        }
    }
}
