package com.parkease.ui;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;
import com.parkease.service.HistoryService;
import com.parkease.service.ParkingService;
import com.parkease.util.Formatter;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;

// halaman riwayat: tabel transaksi dengan filter responsif
public final class HistoryPanel extends JPanel {

    // nama kolom tabel
    private static final String[] COLUMNS = {
            "ID", "Nomor Polisi", "Jenis", "Slot", "Waktu Masuk", "Waktu Keluar", "Biaya", "Status"
    };
    private static final int FEE_COLUMN = 6;

    private static final String ALL = "Semua";

    private final HistoryService history;
    private final DefaultTableModel model = PanelSupport.readOnlyModel(COLUMNS);
    private final JTextField plateField = new JTextField();
    private final JComboBox<String> typeBox = new JComboBox<>(typeItems());
    private final JComboBox<String> statusBox = new JComboBox<>(new String[]{ALL, "Aktif", "Selesai"});
    private final JLabel countLabel = new JLabel(" ");

    // constructor
    public HistoryPanel(ParkingService service, HistoryService history) {
        if (service == null || history == null) {
            throw new IllegalArgumentException("ParkingService dan HistoryService wajib diisi");
        }
        this.history = history;

        setLayout(new BorderLayout(0, 10));
        setBackground(UITheme.COLOR_BG);
        setBorder(UITheme.BORDER_PANEL);

        add(buildTop(), BorderLayout.NORTH);
        add(buildTable(), BorderLayout.CENTER);

        countLabel.setFont(UITheme.FONT_REGULAR);
        add(countLabel, BorderLayout.SOUTH);

        // kalau data berubah, tabel dimuat ulang
        service.addListener(() -> PanelSupport.runOnEdt(this::refresh));
        refresh();
    }

    // bagian atas: judul dan filter terstruktur 2 baris agar tidak bertumpuk saat layar kecil
    private JPanel buildTop() {
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        JLabel title = PanelSupport.title("Riwayat Transaksi");
        title.setAlignmentX(LEFT_ALIGNMENT);
        top.add(title);
        top.add(Box.createVerticalStrut(6));

        JPanel filterCard = UITheme.createCardPanel();
        filterCard.setLayout(new BoxLayout(filterCard, BoxLayout.Y_AXIS));
        filterCard.setAlignmentX(LEFT_ALIGNMENT);

        plateField.setFont(new Font(UITheme.FONT_REGULAR.getName(), Font.BOLD, 13));
        plateField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.COLOR_BORDER_STRONG, 1),
                new EmptyBorder(5, 8, 5, 8)
        ));
        plateField.setToolTipText("Ketik sebagian nomor polisi, mis. AD atau 1234");
        typeBox.setFont(UITheme.FONT_REGULAR);
        statusBox.setFont(UITheme.FONT_REGULAR);

        JButton reset = UITheme.createSecondaryButton("Reset Filter");
        reset.addActionListener(e -> resetFilters());

        plateField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refresh();
            }
        });
        typeBox.addActionListener(e -> refresh());
        statusBox.addActionListener(e -> refresh());

        // Baris 1: Pencarian Nomor Polisi (Label + Input field)
        JPanel row1 = new JPanel(new BorderLayout(8, 0));
        row1.setOpaque(false);
        JLabel plateLabel = label("Nomor polisi:");
        plateLabel.setLabelFor(plateField);
        row1.add(plateLabel, BorderLayout.WEST);
        row1.add(plateField, BorderLayout.CENTER);
        filterCard.add(row1);
        filterCard.add(Box.createVerticalStrut(8));

        // Baris 2: Filter Jenis, Status, dan Tombol Reset (Sejajar dan tidak bertumpuk)
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row2.setOpaque(false);

        JLabel typeLabel = label("Jenis:");
        typeLabel.setLabelFor(typeBox);
        row2.add(typeLabel);
        row2.add(typeBox);

        row2.add(Box.createHorizontalStrut(6));

        JLabel statusLabel = label("Status:");
        statusLabel.setLabelFor(statusBox);
        row2.add(statusLabel);
        row2.add(statusBox);

        row2.add(Box.createHorizontalStrut(6));
        row2.add(reset);

        filterCard.add(row2);
        top.add(filterCard);
        return top;
    }

    // bagian tabel
    private JScrollPane buildTable() {
        JTable table = PanelSupport.createTable(model);

        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        table.getColumnModel().getColumn(FEE_COLUMN).setCellRenderer(right);

        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(110);
        table.getColumnModel().getColumn(4).setPreferredWidth(150);
        table.getColumnModel().getColumn(5).setPreferredWidth(150);

        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(java.awt.Color.WHITE);
        return scroll;
    }

    private static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UITheme.FONT_REGULAR);
        return l;
    }

    // isi pilihan jenis kendaraan
    private static String[] typeItems() {
        VehicleType[] types = VehicleType.values();
        String[] items = new String[types.length + 1];
        items[0] = ALL;
        for (int i = 0; i < types.length; i++) {
            items[i + 1] = types[i].getLabel();
        }
        return items;
    }

    // muat ulang tabel sesuai filter
    public void refresh() {
        VehicleType type = typeBox.getSelectedIndex() <= 0
                ? null : VehicleType.values()[typeBox.getSelectedIndex() - 1];
        TransactionStatus status = switch (statusBox.getSelectedIndex()) {
            case 1 -> TransactionStatus.ACTIVE;
            case 2 -> TransactionStatus.DONE;
            default -> null;
        };

        List<Transaction> rows = history.search(plateField.getText(), type, status);

        model.setRowCount(0);
        for (Transaction t : rows) {
            model.addRow(new Object[]{
                    t.getId(),
                    t.getPlate(),
                    t.getType().getLabel(),
                    t.getSlotCode(),
                    Formatter.formatDisplay(t.getEntryTime()),
                    Formatter.formatDisplay(t.getExitTime()),
                    t.getStatus() == TransactionStatus.DONE ? Formatter.formatRupiah(t.getFee()) : "-",
                    PanelSupport.statusLabel(t.getStatus())
            });
        }
        countLabel.setText(rows.isEmpty()
                ? "Tidak ada transaksi yang cocok."
                : "Menampilkan " + rows.size() + " transaksi.");
    }

    // kosongkan semua filter
    private void resetFilters() {
        plateField.setText("");
        typeBox.setSelectedIndex(0);
        statusBox.setSelectedIndex(0);
        refresh();
        plateField.requestFocusInWindow();
    }
}
