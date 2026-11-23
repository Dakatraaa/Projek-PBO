package com.parkease.ui;

import com.parkease.service.ParkingService;
import com.parkease.service.StatisticsService;
import com.parkease.service.HistoryService;

import java.time.Clock;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Kerangka navigasi enam halaman; konstruksi dan navigasi wajib pada EDT. */
public final class MainFrame extends JFrame {
    private static final String ACTIVE_PAGE = "Kendaraan Aktif";
    private final CardLayout layout = new CardLayout();
    private final JPanel pages = new JPanel(layout);
    private final JLabel heading = new JLabel();
    private final Map<String, JToggleButton> navigation = new LinkedHashMap<>();
    private String currentPage;
    private Runnable activateActivePage = () -> {};
    private Runnable deactivateActivePage = () -> {};
    private boolean activePageRunning;

    /** Membuat shell tanpa I/O; panel fungsional dipasang pada tahap integrasi. */
    public MainFrame() {
        super("ParkEase - Manajemen Parkir");
        requireEdt();
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(1000, 650);
        setMinimumSize(new Dimension(800, 500));
        setLocationRelativeTo(null);

        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(UITheme.COLOR_NAVY);
        sidebar.setBorder(UITheme.BORDER_PANEL);
        sidebar.setPreferredSize(new Dimension(UITheme.SIDEBAR_WIDTH, 650));
        JLabel brand = new JLabel("PARKEASE");
        brand.setFont(UITheme.FONT_TITLE);
        brand.setForeground(Color.WHITE);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(brand);
        sidebar.add(Box.createVerticalStrut(28));

        ButtonGroup group = new ButtonGroup();
        String[] names = {"Dashboard", "Kendaraan Masuk", "Slot Parkir",
                "Kendaraan Keluar", "Kendaraan Aktif", "Riwayat"};
        for (String name : names) {
            JToggleButton button = new JToggleButton(name);
            button.setFont(UITheme.FONT_REGULAR);
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            button.setAlignmentX(Component.LEFT_ALIGNMENT);
            button.setBackground(UITheme.COLOR_NAVY);
            button.setForeground(Color.WHITE);
            button.setOpaque(true);
            button.setFocusPainted(false);
            button.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.addActionListener(event -> showPage(name));
            group.add(button);
            navigation.put(name, button);
            sidebar.add(button);
            sidebar.add(Box.createVerticalStrut(6));
            pages.add(createPlaceholder(name), name);
        }

        heading.setFont(UITheme.FONT_TITLE);
        heading.setForeground(UITheme.COLOR_TEXT_MAIN);
        heading.setBorder(UITheme.BORDER_PANEL);
        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(UITheme.COLOR_BG);
        content.add(heading, BorderLayout.NORTH);
        content.add(pages, BorderLayout.CENTER);
        add(sidebar, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        showPage("Dashboard");
    }

    /** Memasang halaman A1/A2 yang telah siap memakai layanan parkir yang sama. */
    public MainFrame(ParkingService parking, StatisticsService statistics) {
        this();
        Objects.requireNonNull(parking, "ParkingService tidak boleh null");
        Objects.requireNonNull(statistics, "StatisticsService tidak boleh null");
        setPage("Dashboard", new DashboardPanel(parking, statistics));
        setPage("Kendaraan Masuk", new EntryPanel(parking));
        setPage("Slot Parkir", new SlotGridPanel(parking));
        setPage("Kendaraan Keluar", new ExitPanel(parking));
    }

    /** Memasang seluruh halaman, termasuk riwayat dan durasi aktif dari modul A3. */
    public MainFrame(ParkingService parking, StatisticsService statistics,
                     HistoryService history, Clock clock) {
        this(parking, statistics);
        Objects.requireNonNull(history, "HistoryService tidak boleh null");
        Objects.requireNonNull(clock, "Clock tidak boleh null");
        ActiveVehiclesPanel active = new ActiveVehiclesPanel(parking, clock);
        setActiveVehiclesPage(active, active::activate, active::deactivate);
        setPage("Riwayat", new HistoryPanel(parking, history));
    }

    /** Memasang panel pada salah satu halaman yang telah disepakati. Tidak melakukan I/O. */
    public void setPage(String name, JPanel panel) {
        requireEdt();
        requirePage(name);
        Objects.requireNonNull(panel, "Panel tidak boleh null");
        // CardLayout mengganti kartu dengan nama sama; hapus komponen lama juga.
        for (Component component : pages.getComponents()) {
            if (name.equals(component.getName())) {
                pages.remove(component);
                break;
            }
        }
        panel.setName(name);
        pages.add(panel, name);
        if (name.equals(currentPage)) {
            layout.show(pages, name);
        }
        pages.revalidate();
        pages.repaint();
    }

    /** Memasang halaman Kendaraan Aktif beserta lifecycle updater milik panel tersebut. */
    public void setActiveVehiclesPage(JPanel panel, Runnable activate, Runnable deactivate) {
        requireEdt();
        Objects.requireNonNull(panel, "Panel tidak boleh null");
        Objects.requireNonNull(activate, "Callback activate tidak boleh null");
        Objects.requireNonNull(deactivate, "Callback deactivate tidak boleh null");
        boolean visible = ACTIVE_PAGE.equals(currentPage);
        if (visible) {
            stopActivePage();
        }
        setPage(ACTIVE_PAGE, panel);
        activateActivePage = activate;
        deactivateActivePage = deactivate;
        if (visible) {
            startActivePage();
        }
    }

    /** Menampilkan halaman melalui CardLayout pada EDT. */
    public void showPage(String name) {
        requireEdt();
        requirePage(name);
        if (ACTIVE_PAGE.equals(currentPage) && !ACTIVE_PAGE.equals(name)) {
            stopActivePage();
        }
        currentPage = name;
        heading.setText(name);
        navigation.get(name).setSelected(true);
        navigation.forEach((page, button) -> {
            boolean selected = page.equals(name);
            button.setBackground(selected ? UITheme.COLOR_CARD_BG : UITheme.COLOR_NAVY);
            button.setForeground(selected ? UITheme.COLOR_NAVY : Color.WHITE);
            button.setFont(selected ? UITheme.FONT_BOLD : UITheme.FONT_REGULAR);
        });
        layout.show(pages, name);
        if (ACTIVE_PAGE.equals(name)) {
            startActivePage();
        }
    }

    /** Menghentikan pembaruan halaman aktif saat jendela ditutup. */
    @Override
    public void dispose() {
        try {
            stopActivePage();
        } finally {
            super.dispose();
        }
    }

    private void startActivePage() {
        if (!activePageRunning) {
            activePageRunning = true;
            activateActivePage.run();
        }
    }

    private void stopActivePage() {
        if (activePageRunning) {
            activePageRunning = false;
            deactivateActivePage.run();
        }
    }

    private JPanel createPlaceholder(String name) {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setName(name);
        panel.setBackground(UITheme.COLOR_BG);
        panel.setBorder(UITheme.BORDER_PANEL);
        JLabel message = new JLabel("Halaman " + name + " sedang disiapkan.", SwingConstants.CENTER);
        message.setFont(UITheme.FONT_REGULAR);
        message.setForeground(UITheme.COLOR_TEXT_MUTED);
        panel.add(message, BorderLayout.CENTER);
        return panel;
    }

    private void requirePage(String name) {
        if (!navigation.containsKey(name)) {
            throw new IllegalArgumentException("Halaman tidak dikenal: " + name);
        }
    }

    private static void requireEdt() {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Antarmuka harus diakses pada EDT");
        }
    }

    /** Pratinjau shell Hari 1; belum menjalankan layanan atau mengakses data transaksi. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
    }
}
