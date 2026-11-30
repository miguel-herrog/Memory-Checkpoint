package com.miguelherrog.memorycheckpoint.ui;

import com.miguelherrog.memorycheckpoint.model.GameProfile;

import javax.swing.*;
import java.awt.*;
import java.io.File;

public class AddProfileDialog extends JDialog {
    private final JTextField txtGameName = new JTextField(28);
    private final JTextField txtEmulatorCmd = new JTextField(28);
    private final JTextField txtSavePath = new JTextField(28);

    private GameProfile createdProfile = null;

    public AddProfileDialog(JFrame parent) {
        super(parent, "Nuevo perfil de juego", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 10, 15));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Fila 0: Nombre del juego
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0;
        formPanel.add(new JLabel("Nombre del juego:"), gbc);

        gbc.gridx = 1; gbc.gridwidth = 2; gbc.weightx = 1.0;
        formPanel.add(txtGameName, gbc);

        // Fila 1: Comando o ejecutable del emulador
        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 1; gbc.weightx = 0;
        formPanel.add(new JLabel("Emulador / Comando:"), gbc);

        gbc.gridx = 1; gbc.weightx = 1.0;
        formPanel.add(txtEmulatorCmd, gbc);

        JButton btnBrowseEmulator = new JButton("Examinar...");
        btnBrowseEmulator.addActionListener(e -> chooseFile(txtEmulatorCmd, "Seleccionar ejecutable del emulador"));
        gbc.gridx = 2; gbc.weightx = 0;
        formPanel.add(btnBrowseEmulator, gbc);

        // Fila 2: Nota de ayuda para comandos universales
        JLabel lblHint = new JLabel("<html><i>Puedes elegir un binario o escribir un comando completo (ej: flatpak run org.libretro.RetroArch)</i></html>");
        lblHint.setForeground(Color.GRAY);
        lblHint.setFont(new Font("SansSerif", Font.PLAIN, 11));
        gbc.gridx = 1; gbc.gridy = 2; gbc.gridwidth = 2; gbc.weightx = 1.0;
        formPanel.add(lblHint, gbc);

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

        // Panel inferior de botones
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        JButton btnCancel = new JButton("Cancelar");
        JButton btnSave = new JButton("Guardar perfil");

        btnCancel.addActionListener(e -> dispose());
        btnSave.addActionListener(e -> onSave());

        buttonPanel.add(btnCancel);
        buttonPanel.add(btnSave);
        add(buttonPanel, BorderLayout.SOUTH);

        pack();
        setMinimumSize(new Dimension(580, getHeight()));
        setLocationRelativeTo(parent);
    }

    private void chooseFile(JTextField targetField, String dialogTitle) {
        JFileChooser chooser = new JFileChooser(new File(System.getProperty("user.home")));
        chooser.setDialogTitle(dialogTitle);
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setAcceptAllFileFilterUsed(true);

        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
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

        createdProfile = new GameProfile(name, emulator, savePath);
        dispose();
    }

    public GameProfile getCreatedProfile() {
        return createdProfile;
    }
}