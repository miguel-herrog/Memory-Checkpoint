package com.miguelherrog.memorycheckpoint.ui;

import com.miguelherrog.memorycheckpoint.model.GameProfile;
import com.miguelherrog.memorycheckpoint.util.InstalledAppScanner.InstalledApp;
import javax.swing.*;
import java.awt.*;
import java.io.File;

public class AddProfileDialog extends JDialog {
    private final JTextField txtGameName = new JTextField(30);
    private final JTextField txtEmulatorCmd = new JTextField(30);
    private final JTextField txtSavePath = new JTextField(30);

    private final GameProfile editingProfile;
    private GameProfile resultProfile = null;

    public AddProfileDialog(JFrame parent) {
        this(parent, null);
    }

    public AddProfileDialog(JFrame parent, GameProfile editingProfile) {
        super(parent, editingProfile == null ? "Nuevo perfil de juego" : "Editar perfil de juego", true);
        this.editingProfile = editingProfile;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 10, 15));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Fila 0: Nombre del perfil
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0;
        formPanel.add(new JLabel("Nombre del juego:"), gbc);

        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1.0;
        formPanel.add(txtGameName, gbc);

        // Fila 1: Lanzador seleccionado
        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 1; gbc.weightx = 0;
        formPanel.add(new JLabel("Lanzador / Emulador:"), gbc);

        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1.0;
        formPanel.add(txtEmulatorCmd, gbc);

        // Fila 2: Botones para elegir el lanzador sin escribir comandos
        JPanel launcherButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton btnPickApp = new JButton("Elegir app...");
        JButton btnBrowseBinary = new JButton("Examinar archivo...");
        JButton btnAddRom = new JButton("+ Añadir ROM (opcional)");

        btnPickApp.addActionListener(e -> openAppPicker());
        btnBrowseBinary.addActionListener(e -> chooseFile(txtEmulatorCmd, "Seleccionar ejecutable o AppImage"));
        btnAddRom.addActionListener(e -> appendRomArgument());

        launcherButtons.add(btnPickApp);
        launcherButtons.add(btnBrowseBinary);
        launcherButtons.add(btnAddRom);

        gbc.gridx = 1; gbc.gridy = 2; gbc.gridwidth = 2; gbc.weightx = 1.0;
        formPanel.add(launcherButtons, gbc);

        // Fila 3: Ruta del archivo de guardado
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 1; gbc.weightx = 0;
        formPanel.add(new JLabel("Archivo de guardado:"), gbc);

        gbc.gridx = 1; gbc.weightx = 1.0;
        formPanel.add(txtSavePath, gbc);

        JButton btnBrowseSave = new JButton("Examinar...");
        btnBrowseSave.addActionListener(e -> chooseFile(txtSavePath, "Seleccionar archivo de guardado (.sav, .srm, .mcr, etc.)"));
        gbc.gridx = 2; gbc.weightx = 0;
        formPanel.add(btnBrowseSave, gbc);

        add(formPanel, BorderLayout.CENTER);

        // Si estamos editando, rellenar los campos actuales
        if (editingProfile != null) {
            txtGameName.setText(editingProfile.getGameName());
            txtEmulatorCmd.setText(editingProfile.getEmulatorExecutable());
            txtSavePath.setText(editingProfile.getLocalSavePath());
        }

        // Panel inferior de botones
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        JButton btnCancel = new JButton("Cancelar");
        JButton btnSave = new JButton(editingProfile == null ? "Guardar perfil" : "Guardar cambios");

        btnCancel.addActionListener(e -> dispose());
        btnSave.addActionListener(e -> onSave());

        buttonPanel.add(btnCancel);
        buttonPanel.add(btnSave);
        add(buttonPanel, BorderLayout.SOUTH);

        pack();
        setMinimumSize(new Dimension(640, getHeight()));
        setLocationRelativeTo(parent);
    }

    private void openAppPicker() {
        AppPickerDialog picker = new AppPickerDialog(this);
        picker.setVisible(true);

        InstalledApp chosen = picker.getSelectedApp();
        if (chosen != null) {
            txtEmulatorCmd.setText(chosen.execCommand());
            if (txtGameName.getText().trim().isEmpty()) {
                txtGameName.setText(chosen.name());
            }
        }
    }

    private void appendRomArgument() {
        String currentCmd = txtEmulatorCmd.getText().trim();
        if (currentCmd.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Primero elige el emulador con 'Elegir app...' o 'Examinar archivo...'.",
                    "Falta el emulador",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        JFileChooser chooser = new JFileChooser(new File(System.getProperty("user.home")));
        chooser.setDialogTitle("Seleccionar ROM o archivo de juego");
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            String romPath = chooser.getSelectedFile().getAbsolutePath();
            String baseCmd = currentCmd;

            // Si el ejecutable era una ruta directa con espacios sin comillas, la entrecomillamos antes de añadir la ROM
            File directExe = new File(baseCmd);
            if (directExe.exists() && directExe.isFile() && baseCmd.contains(" ") && !baseCmd.startsWith("\"")) {
                baseCmd = "\"" + baseCmd + "\"";
            }

            txtEmulatorCmd.setText(baseCmd + " \"" + romPath + "\"");
        }
    }

    private void chooseFile(JTextField targetField, String dialogTitle) {
        File startDir = new File(System.getProperty("user.home"));
        String currentText = targetField.getText().trim();
        if (!currentText.isEmpty()) {
            File currentFile = new File(currentText);
            if (currentFile.getParentFile() != null && currentFile.getParentFile().exists()) {
                startDir = currentFile.getParentFile();
            }
        }

        JFileChooser chooser = new JFileChooser(startDir);
        chooser.setDialogTitle(dialogTitle);
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setAcceptAllFileFilterUsed(true);

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            targetField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void onSave() {
        String name = txtGameName.getText().trim();
        String emulator = txtEmulatorCmd.getText().trim();
        String savePath = txtSavePath.getText().trim();

        if (name.isEmpty() || emulator.isEmpty() || savePath.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Todos los campos son obligatorios.",
                    "Campos incompletos",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        File saveFile = new File(savePath);
        if (!saveFile.exists() || !saveFile.isFile()) {
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "El archivo de guardado no existe todavía en esa ruta:\n" + savePath +
                            "\n\n¿Guardar el perfil igualmente?",
                    "Archivo no encontrado",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }
        }

        if (editingProfile != null) {
            resultProfile = new GameProfile(
                    editingProfile.getId(),
                    name,
                    emulator,
                    savePath,
                    editingProfile.getCreatedAt()
            );
        } else {
            resultProfile = new GameProfile(name, emulator, savePath);
        }
        dispose();
    }

    public GameProfile getProfile() {
        return resultProfile;
    }
}