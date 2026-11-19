package com.parkease.ui;

import com.parkease.model.TransactionStatus;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

// fungsi bantu untuk panel riwayat dan kendaraan aktif
final class PanelSupport {

    private PanelSupport() {
    }

    // ubah status jadi teks bahasa Indonesia
    static String statusLabel(TransactionStatus status) {
        return status == TransactionStatus.ACTIVE ? "Aktif" : "Selesai";
    }

    // label judul halaman
    static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UITheme.FONT_TITLE);
        label.setForeground(UITheme.COLOR_TEXT_MAIN);
        return label;
    }

    // model tabel yang tidak bisa diedit
    static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    // buat tabel dengan gaya dari UITheme
    static JTable createTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        UITheme.styleTable(table);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        return table;
    }

    // jalankan di thread Swing (EDT)
    static void runOnEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }
}
