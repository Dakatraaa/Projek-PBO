package com.parkease.ui;

import com.parkease.model.TransactionStatus;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Pembantu internal untuk HistoryPanel dan ActiveVehiclesPanel (milik A3).
 *
 * <p>Gaya visual diambil dari {@link UITheme} dan pemformatan dari
 * {@link com.parkease.util.Formatter} (keduanya milik A2) agar tampilan seragam di seluruh
 * halaman. Kelas ini hanya merangkai komponen; tidak menghitung tarif dan tidak mengubah data.
 */
final class PanelSupport {

    private PanelSupport() {
    }

    static String statusLabel(TransactionStatus status) {
        return status == TransactionStatus.ACTIVE ? "Aktif" : "Selesai";
    }

    static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UITheme.FONT_TITLE);
        label.setForeground(UITheme.COLOR_TEXT_MAIN);
        return label;
    }

    static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    static JTable createTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        UITheme.styleTable(table);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        return table;
    }

    /** Menjalankan langsung bila sudah di EDT, jika tidak dijadwalkan lewat invokeLater. */
    static void runOnEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }
}
