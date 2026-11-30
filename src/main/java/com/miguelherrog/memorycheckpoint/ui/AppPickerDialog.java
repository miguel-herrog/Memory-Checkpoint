package com.miguelherrog.memorycheckpoint.ui;

import com.miguelherrog.memorycheckpoint.util.InstalledAppScanner;
import com.miguelherrog.memorycheckpoint.util.InstalledAppScanner.InstalledApp;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

public class AppPickerDialog extends JDialog {
    private final List<InstalledApp> allApps;
    private final DefaultListModel<InstalledApp> listModel = new DefaultListModel<>();
    private final JList<InstalledApp> appList = new JList<>(listModel);
    private final JTextField txtSearch = new JTextField();

    private InstalledApp selectedApp = null;

    public AppPickerDialog(Dialog parent) {
        super(parent, "Seleccionar aplicación instalada", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));
        setSize(520, 440);

        this.allApps = InstalledAppScanner.scanInstalledApps();

        // Barra de búsqueda
        JPanel searchPanel = new JPanel(new BorderLayout(6, 0));
        searchPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        searchPanel.add(new JLabel("Buscar:"), BorderLayout.WEST);
        searchPanel.add(txtSearch, BorderLayout.CENTER);
        add(searchPanel, BorderLayout.NORTH);

        // Lista de aplicaciones
        appList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        appList.setFont(new Font("SansSerif", Font.PLAIN, 13));
        appList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && appList.getSelectedValue() != null) {
                    confirmSelection();
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(appList);
        scrollPane.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        add(scrollPane, BorderLayout.CENTER);

        // Panel inferior
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));

        JLabel lblCount = new JLabel(allApps.isEmpty()
                ? "No se detectaron entradas .desktop. Usa 'Examinar archivo...'."
                : allApps.size() + " aplicaciones detectadas");
        lblCount.setForeground(Color.GRAY);
        bottomPanel.add(lblCount, BorderLayout.WEST);

        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton btnCancel = new JButton("Cancelar");
        JButton btnSelect = new JButton("Seleccionar");

        btnCancel.addActionListener(e -> dispose());
        btnSelect.addActionListener(e -> confirmSelection());

        buttonsPanel.add(btnCancel);
        buttonsPanel.add(btnSelect);
        bottomPanel.add(buttonsPanel, BorderLayout.EAST);

        add(bottomPanel, BorderLayout.SOUTH);

        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filterApps(); }
            @Override public void removeUpdate(DocumentEvent e) { filterApps(); }
            @Override public void changedUpdate(DocumentEvent e) { filterApps(); }
        });

        filterApps();
        setLocationRelativeTo(parent);
    }

    private void filterApps() {
        String query = txtSearch.getText().trim().toLowerCase();
        listModel.clear();
        for (InstalledApp app : allApps) {
            if (query.isEmpty()
                    || app.name().toLowerCase().contains(query)
                    || app.execCommand().toLowerCase().contains(query)) {
                listModel.addElement(app);
            }
        }
        if (!listModel.isEmpty()) {
            appList.setSelectedIndex(0);
        }
    }

    private void confirmSelection() {
        InstalledApp chosen = appList.getSelectedValue();
        if (chosen == null) {
            return;
        }
        selectedApp = chosen;
        dispose();
    }

    public InstalledApp getSelectedApp() {
        return selectedApp;
    }
}