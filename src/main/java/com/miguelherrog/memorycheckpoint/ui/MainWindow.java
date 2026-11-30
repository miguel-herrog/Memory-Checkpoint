package com.miguelherrog.memorycheckpoint.ui;

import com.miguelherrog.memorycheckpoint.dao.GameProfileDAO;
import com.miguelherrog.memorycheckpoint.model.GameProfile;
import com.miguelherrog.memorycheckpoint.service.SessionLauncher;

import javax.swing.*;
import java.awt.*;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class MainWindow extends JFrame {
    private static final String BACKUPS_DIR = "backups";

    private final GameProfileDAO profileDAO = new GameProfileDAO();

    private final JComboBox<GameProfile> comboProfiles = new JComboBox<>();
    private final JButton btnLaunch = new JButton("Lanzar sesión");
    private final JButton btnAdd = new JButton("+ Nuevo perfil");
    private final JButton btnDelete = new JButton("Eliminar");

    private final JLabel lblEmulatorValue = new JLabel("-");
    private final JLabel lblSavePathValue = new JLabel("-");
    private final JTextArea consoleArea = new JTextArea();

    public MainWindow() {
        setTitle("Memory Checkpoint - Session Manager");
        setSize(760, 500);
        setMinimumSize(new Dimension(640, 420));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        // Panel superior: controles + resumen del perfil seleccionado
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 5, 10));

        // Fila 1: Selector y botones de acción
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

        btnDelete.addActionListener(e -> deleteSelectedProfile());
        controlsPanel.add(btnDelete);

        // Fila 2: Detalles del perfil activo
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

        // Panel central: consola de registro
        consoleArea.setEditable(false);
        consoleArea.setBackground(new Color(30, 30, 30));
        consoleArea.setForeground(new Color(0, 230, 118));
        consoleArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        consoleArea.setMargin(new Insets(8, 8, 8, 8));

        JScrollPane scrollPane = new JScrollPane(consoleArea);
        scrollPane.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        add(scrollPane, BorderLayout.CENTER);

        // Redirigir flujos antes de consultar la BD para ver posibles errores en la propia app
        redirectSystemStreams();

        // Cargar perfiles desde MariaDB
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

        btnLaunch.setEnabled(hasSelection);
        btnDelete.setEnabled(hasSelection);

        if (hasSelection) {
            lblEmulatorValue.setText(selected.getEmulatorExecutable());
            lblSavePathValue.setText(selected.getLocalSavePath());
        } else {
            lblEmulatorValue.setText("Sin perfiles configurados. Pulsa '+ Nuevo perfil'.");
            lblSavePathValue.setText("-");
        }
    }

    private void setControlsEnabled(boolean enabled) {
        comboProfiles.setEnabled(enabled);
        btnAdd.setEnabled(enabled);
        if (enabled) {
            updateSelectedProfileInfo();
        } else {
            btnLaunch.setEnabled(false);
            btnDelete.setEnabled(false);
        }
    }

    private void launchSelectedGame() {
        GameProfile selected = (GameProfile) comboProfiles.getSelectedItem();
        if (selected == null) {
            return;
        }

        setControlsEnabled(false);
        consoleArea.setText("");
        System.out.println("=== INICIANDO SESIÓN: " + selected.getGameName() + " ===");

        // Ejecución en hilo secundario para no bloquear el Event Dispatch Thread (EDT) de Swing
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

    private void openAddProfileDialog() {
        AddProfileDialog dialog = new AddProfileDialog(this);
        dialog.setVisible(true);

        GameProfile newProfile = dialog.getCreatedProfile();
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