package com.miguelherrog.memorycheckpoint;

import com.miguelherrog.memorycheckpoint.ui.MainWindow;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        // Ejecutar la creación de la ventana en el Event Dispatch Thread de Swing
        SwingUtilities.invokeLater(() -> {
            MainWindow window = new MainWindow();
            window.setVisible(true);
        });
    }
}