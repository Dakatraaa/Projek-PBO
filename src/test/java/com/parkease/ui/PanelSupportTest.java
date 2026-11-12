package com.parkease.ui;

import com.parkease.model.TransactionStatus;
import org.junit.jupiter.api.Test;

import javax.swing.table.DefaultTableModel;

import static org.junit.jupiter.api.Assertions.*;

/** Menguji pembantu murni (tidak membuat jendela, aman di mesin tanpa layar). */
class PanelSupportTest {

    @Test
    void statusLabelsAreIndonesian() {
        assertEquals("Aktif", PanelSupport.statusLabel(TransactionStatus.ACTIVE));
        assertEquals("Selesai", PanelSupport.statusLabel(TransactionStatus.DONE));
    }

    @Test
    void readOnlyModelRejectsEditing() {
        DefaultTableModel m = PanelSupport.readOnlyModel("A", "B");
        m.addRow(new Object[]{"x", "y"});
        assertEquals(2, m.getColumnCount());
        assertFalse(m.isCellEditable(0, 0));
        assertFalse(m.isCellEditable(0, 1));
    }

    @Test
    void runOnEdtFromBackgroundThreadRunsLater() throws Exception {
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        PanelSupport.runOnEdt(latch::countDown);
        assertTrue(latch.await(3, java.util.concurrent.TimeUnit.SECONDS));
    }
}
