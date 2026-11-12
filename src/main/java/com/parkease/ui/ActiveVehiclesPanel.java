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

/**
 * Halaman Kendaraan Aktif (F05): tabel kendaraan ACTIVE dengan durasi yang bertambah tiap detik.
 *
 * <p>Lifecycle (PRD 8.2): updater HANYA berjalan saat halaman terlihat.
 * {@code MainFrame} wajib memanggil {@link #activate()} ketika kartu ini ditampilkan,
 * {@link #deactivate()} ketika pindah kartu, dan {@link #deactivate()} saat jendela ditutup.
 * Mekanisme ini sengaja tidak bergantung pada addNotify/removeNotify.
 *
 * <p>Threading: callback updater berjalan di thread updater, lalu pembaruan komponen
 * dikirim lewat {@link SwingUtilities#invokeLater}. Tidak ada I/O berkas di sini.
 *
 * <p>Panel tidak menghitung tarif; ia hanya menampilkan durasi dari {@link LiveEntry}.
 * Data baru (check-in/check-out) muncul pada tick berikutnya (paling lama sekitar 1 detik),
 * sehingga tidak diperlukan listener terpisah.
 */
public final class ActiveVehiclesPanel extends JPanel {

    private static final long TICK_MILLIS = 1000;
    private static final String[] COLUMNS = {"Nomor Polisi", "Jenis", "Slot", "Waktu Masuk", "Durasi"};
    private static final int PLATE_COLUMN = 0;
    private static final int DURATION_COLUMN = 4;

    private final DefaultTableModel model = PanelSupport.readOnlyModel(COLUMNS);
    private final JTable table = PanelSupport.createTable(model);
    private final JLabel countLabel = new JLabel(" ");
    private final LiveDurationUpdater updater;
    private volatile boolean active;

    /**
     * @param service sumber transaksi aktif ({@code getActiveTransactions()})
     * @param clock   sumber waktu yang sama dengan service
     */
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

    /** Dipanggil MainFrame saat halaman ditampilkan. Memulai updater (tick pertama segera). */
    public void activate() {
        active = true;
        updater.start();
    }

    /** Dipanggil MainFrame saat pindah halaman atau jendela ditutup. Menghentikan updater. */
    public void deactivate() {
        active = false;
        updater.stop();
    }

    public boolean isActive() {
        return active;
    }

    // ---------------------------------------------------------------- tick

    /** Berjalan di thread updater; pindahkan pembaruan UI ke EDT. */
    private void onTick(List<LiveEntry> entries) {
        SwingUtilities.invokeLater(() -> {
            if (active) { // abaikan tick yang datang sesudah deactivate()
                apply(entries);
            }
        });
    }

    private void apply(List<LiveEntry> unsorted) {
        List<LiveEntry> entries = unsorted.stream()
                .sorted(Comparator.comparing(LiveEntry::getEntryTime)
                        .thenComparing(e -> e.getTransaction().getId()))
                .toList();

        if (sameRows(entries)) {
            // Hanya durasi yang berubah: perbarui sel agar seleksi dan scroll pengguna tetap.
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
