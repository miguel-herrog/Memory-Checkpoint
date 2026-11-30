package com.miguelherrog.memorycheckpoint.ui;

import com.miguelherrog.memorycheckpoint.dao.GameProfileDAO;
import com.miguelherrog.memorycheckpoint.dao.SaveSnapshotDAO;
import com.miguelherrog.memorycheckpoint.model.GameProfile;
import com.miguelherrog.memorycheckpoint.model.SaveSnapshot;
import com.miguelherrog.memorycheckpoint.service.RollbackService;
import com.miguelherrog.memorycheckpoint.service.SessionLauncher;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

public class MainWindow extends JFrame {
    private static final String BACKUPS_DIR = "backups";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final GameProfileDAO profileDAO = new GameProfileDAO();
    private final SaveSnapshotDAO snapshotDAO = new SaveSnapshotDAO();
    private final RollbackService rollbackService = new RollbackService();

    private final JComboBox<GameProfile> comboProfiles = new JComboBox<>();
    private final JButton btnLaunch = new JButton("Lanzar sesión");
    private final JButton btnEdit = new JButton("Editar");
    private final JButton btnAdd = new JButton("+ Nuevo perfil");
    private final JButton btnDelete = new JButton("Eliminar");

    private final JLabel lblEmulatorValue = new JLabel("-");
    private final JLabel lblSavePathValue = new JLabel("-");

    private final JTabbedPane tabbedPane = new JTabbedPane();
    private final JTextArea consoleArea = new JTextArea();

    private final DefaultTableModel historyTableModel;
    private final JTable historyTable;
    private final JButton btnRestore = new JButton("Restaurar checkpoint");
    private final JButton btnRefreshHistory = new JButton("Actualizar");

    private List<SaveSnapshot> currentSnapshots = Collections.emptyList();
    private boolean sessionRunning = false;

    public MainWindow() {
        setTitle("Memory Checkpoint - Session Manager");
        setSize(820, 540);
        setMinimumSize(new Dimension(680, 450));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        // 1. Panel superior: controles + resumen del perfil seleccionado
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));

        JPanel controlsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        controlsPanel.add(new JLabel("Juego:"));

        comboProfiles.setPreferredSize(new Dimension(240, 28));
        comboProfiles.addActionListener(e -> updateSelectedProfileInfo());
        controlsPanel.add(comboProfiles);

        btnLaunch.setFont(new Font("SansSerif", Font.BOLD, 13));
        btnLaunch.addActionListener(e -> launchSelectedGame());
        controlsPanel.add(btnLaunch);

        btnAdd.addActionListener(e -> openAddProfileDialog());
        controlsPanel.add(btnAdd);

        btnEdit.addActionListener(e -> openEditProfileDialog());
        controlsPanel.add(btnEdit);

        btnDelete.addActionListener(e -> deleteSelectedProfile());
        controlsPanel.add(btnDelete);

        JPanel infoPanel = new JPanel(new GridLayout(2, 1, 2, 2));
        infoPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("Configuración del perfil"),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));

        JPanel rowEmulator = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        rowEmulator.add(new JLabel("Comando:"));
        rowEmulator.add(lblEmulatorValue);

        JPanel rowSave = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        rowSave.add(new JLabel("Partida:"));
        rowSave.add(lblSavePathValue);

        infoPanel.add(rowEmulator);
        infoPanel.add(rowSave);

        headerPanel.add(controlsPanel);
        headerPanel.add(Box.createVerticalStrut(6));
        headerPanel.add(infoPanel);
        add(headerPanel, BorderLayout.NORTH);

        // 2. Pestaña de consola
        consoleArea.setEditable(false);
        consoleArea.setBackground(new Color(30, 30, 30));
        consoleArea.setForeground(new Color(0, 230, 118));
        consoleArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        consoleArea.setMargin(new Insets(8, 8, 8, 8));
        JScrollPane consoleScroll = new JScrollPane(consoleArea);

        // 3. Pestaña de historial y rollback
        String[] columns = {"ID", "Fecha", "Tamaño", "SHA-256 (resumen)", "Archivo de backup"};
        historyTableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        historyTable = new JTable(historyTableModel);
        historyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        historyTable.setRowHeight(24);
        historyTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        historyTable.getColumnModel().getColumn(1).setPreferredWidth(150);
        historyTable.getColumnModel().getColumn(2).setPreferredWidth(85);
        historyTable.getColumnModel().getColumn(3).setPreferredWidth(145);
        historyTable.getColumnModel().getColumn(4).setPreferredWidth(320);

        historyTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateRestoreButtonState();
            }
        });

        JPanel historyPanel = new JPanel(new BorderLayout(6, 6));
        historyPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        historyPanel.add(new JScrollPane(historyTable), BorderLayout.CENTER);

        JPanel historyActionsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        btnRefreshHistory.addActionListener(e -> loadHistoryForSelectedProfile());
        btnRestore.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnRestore.setEnabled(false);
        btnRestore.addActionListener(e -> restoreSelectedSnapshot());

        historyActionsPanel.add(btnRefreshHistory);
        historyActionsPanel.add(btnRestore);
        historyPanel.add(historyActionsPanel, BorderLayout.SOUTH);

        // Montar pestañas
        tabbedPane.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        tabbedPane.addTab("Consola de sesión", consoleScroll);
        tabbedPane.addTab("Historial de checkpoints", historyPanel);
        add(tabbedPane, BorderLayout.CENTER);

        redirectSystemStreams();
        loadProfiles(null);
    }

    private void loadProfiles(Integer selectProfileId) {
        List<GameProfile> profiles = profileDAO.getAllProfiles();
        DefaultComboBoxModel<GameProfile> model = new DefaultComboBoxModel<>();

        GameProfile toSelect = null;
        for (GameProfile profile : profiles) {
            model.addElement(profile);
            if (selectProfileId != null && profile.getId() == selectProfileId) {
                toSelect = profile;
            }
        }

        comboProfiles.setModel(model);
        if (toSelect != null) {
            comboProfiles.setSelectedItem(toSelect);
        } else if (model.getSize() > 0) {
            comboProfiles.setSelectedIndex(0);
        }

        updateSelectedProfileInfo();
    }

    private void updateSelectedProfileInfo() {
        GameProfile selected = (GameProfile) comboProfiles.getSelectedItem();
        boolean hasSelection = (selected != null);

        btnLaunch.setEnabled(hasSelection && !sessionRunning);
        btnEdit.setEnabled(hasSelection && !sessionRunning);
        btnDelete.setEnabled(hasSelection && !sessionRunning);
        btnRefreshHistory.setEnabled(hasSelection && !sessionRunning);

        if (hasSelection) {
            lblEmulatorValue.setText(selected.getEmulatorExecutable());
            lblSavePathValue.setText(selected.getLocalSavePath());
            loadHistoryForSelectedProfile();
        } else {
            lblEmulatorValue.setText("Sin perfiles configurados. Pulsa '+ Nuevo perfil'.");
            lblSavePathValue.setText("-");
            currentSnapshots = Collections.emptyList();
            historyTableModel.setRowCount(0);
            updateRestoreButtonState();
        }
    }

    private void loadHistoryForSelectedProfile() {
        GameProfile selected = (GameProfile) comboProfiles.getSelectedItem();
        historyTableModel.setRowCount(0);

        if (selected == null) {
            currentSnapshots = Collections.emptyList();
            updateRestoreButtonState();
            return;
        }

        currentSnapshots = snapshotDAO.getSnapshotsByGameId(selected.getId());
        for (SaveSnapshot s : currentSnapshots) {
            String formattedDate = (s.getCreatedAt() != null) ? s.getCreatedAt().format(DATE_FORMATTER) : "-";
            String shortHash = (s.getSha256Hash() != null && s.getSha256Hash().length() > 16)
                    ? s.getSha256Hash().substring(0, 16) + "..."
                    : s.getSha256Hash();

            historyTableModel.addRow(new Object[]{
                    s.getId(),
                    formattedDate,
                    formatFileSize(s.getFileSizeBytes()),
                    shortHash,
                    s.getBackupFilePath()
            });
        }
        updateRestoreButtonState();
    }

    private void updateRestoreButtonState() {
        boolean rowSelected = historyTable.getSelectedRow() >= 0;
        btnRestore.setEnabled(!sessionRunning && rowSelected);
    }

    private void setControlsEnabled(boolean enabled) {
        sessionRunning = !enabled;
        comboProfiles.setEnabled(enabled);
        btnAdd.setEnabled(enabled);
        btnRefreshHistory.setEnabled(enabled && comboProfiles.getSelectedItem() != null);

        if (enabled) {
            updateSelectedProfileInfo();
        } else {
            btnLaunch.setEnabled(false);
            btnEdit.setEnabled(false);
            btnDelete.setEnabled(false);
            btnRestore.setEnabled(false);
        }
    }

    private void launchSelectedGame() {
        GameProfile selected = (GameProfile) comboProfiles.getSelectedItem();
        if (selected == null) {
            return;
        }

        setControlsEnabled(false);
        tabbedPane.setSelectedIndex(0);
        consoleArea.setText("");
        System.out.println("=== INICIANDO SESIÓN: " + selected.getGameName() + " ===");

        new Thread(() -> {
            try {
                SessionLauncher launcher = new SessionLauncher();
                launcher.launchGameSession(selected, BACKUPS_DIR);
            } finally {
                SwingUtilities.invokeLater(() -> {
                    setControlsEnabled(true);
                    System.out.println("\n=== CICLO FINALIZADO ===");
                });
            }
        }).start();
    }

    private void restoreSelectedSnapshot() {
        GameProfile selectedProfile = (GameProfile) comboProfiles.getSelectedItem();
        int selectedRow = historyTable.getSelectedRow();
        if (selectedProfile == null || selectedRow < 0 || selectedRow >= currentSnapshots.size()) {
            return;
        }

        SaveSnapshot snapshot = currentSnapshots.get(selectedRow);
        String dateText = (snapshot.getCreatedAt() != null) ? snapshot.getCreatedAt().format(DATE_FORMATTER) : "desconocida";

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "¿Restaurar el checkpoint #" + snapshot.getId() + " (" + dateText + ")?\n\n" +
                        "Se verificará el hash SHA-256 antes de sobrescribir:\n" + selectedProfile.getLocalSavePath() +
                        "\n\n(Se guardará una copia preventiva automática si la partida actual es diferente).",
                "Confirmar rollback",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        setControlsEnabled(false);
        tabbedPane.setSelectedIndex(0);
        System.out.println("\n=== INICIANDO ROLLBACK: " + selectedProfile.getGameName() + " ===");

        new Thread(() -> {
            boolean success = false;
            try {
                success = rollbackService.restoreSnapshot(selectedProfile, snapshot, BACKUPS_DIR);
            } finally {
                boolean finalSuccess = success;
                SwingUtilities.invokeLater(() -> {
                    setControlsEnabled(true);
                    if (finalSuccess) {
                        JOptionPane.showMessageDialog(
                                this,
                                "Checkpoint #" + snapshot.getId() + " restaurado y verificado correctamente.",
                                "Rollback completado",
                                JOptionPane.INFORMATION_MESSAGE
                        );
                    } else {
                        JOptionPane.showMessageDialog(
                                this,
                                "No se pudo completar el rollback. Revisa la consola para ver el detalle.",
                                "Error en rollback",
                                JOptionPane.ERROR_MESSAGE
                        );
                    }
                });
            }
        }).start();
    }

    private void openAddProfileDialog() {
        AddProfileDialog dialog = new AddProfileDialog(this);
        dialog.setVisible(true);

        GameProfile newProfile = dialog.getProfile();
        if (newProfile != null) {
            if (profileDAO.insertProfile(newProfile)) {
                System.out.println("[INFO] Perfil creado: " + newProfile.getGameName() + " (ID " + newProfile.getId() + ")");
                loadProfiles(newProfile.getId());
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "No se pudo guardar el perfil en MariaDB. Revisa la consola.",
                        "Error de base de datos",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    private void openEditProfileDialog() {
        GameProfile selected = (GameProfile) comboProfiles.getSelectedItem();
        if (selected == null) {
            return;
        }

        AddProfileDialog dialog = new AddProfileDialog(this, selected);
        dialog.setVisible(true);

        GameProfile updatedProfile = dialog.getProfile();
        if (updatedProfile != null) {
            if (profileDAO.updateProfile(updatedProfile)) {
                System.out.println("[INFO] Perfil actualizado: " + updatedProfile.getGameName() + " (ID " + updatedProfile.getId() + ")");
                loadProfiles(updatedProfile.getId());
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "No se pudo actualizar el perfil en MariaDB. Revisa la consola.",
                        "Error de base de datos",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    private void deleteSelectedProfile() {
        GameProfile selected = (GameProfile) comboProfiles.getSelectedItem();
        if (selected == null) {
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "¿Seguro que quieres eliminar el perfil \"" + selected.getGameName() + "\"?\n" +
                        "También se eliminarán sus sesiones y snapshots registrados en la base de datos.",
                "Confirmar eliminación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirm == JOptionPane.YES_OPTION) {
            if (profileDAO.deleteProfile(selected.getId())) {
                System.out.println("[INFO] Perfil eliminado: " + selected.getGameName());
                loadProfiles(null);
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "No se pudo eliminar el perfil de la base de datos.",
                        "Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format("%.1f KB", kb);
        }
        return String.format("%.2f MB", kb / 1024.0);
    }

    private void redirectSystemStreams() {
        OutputStream out = new OutputStream() {
            @Override
            public void write(int b) {
                write(new byte[]{(byte) b}, 0, 1);
            }

            @Override
            public void write(byte[] b, int off, int len) {
                String text = new String(b, off, len, StandardCharsets.UTF_8);
                SwingUtilities.invokeLater(() -> {
                    consoleArea.append(text);
                    consoleArea.setCaretPosition(consoleArea.getDocument().getLength());
                });
            }
        };
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        System.setOut(ps);
        System.setErr(ps);
    }
}