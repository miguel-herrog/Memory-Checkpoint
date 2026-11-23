package com.miguelherrog.memorycheckpoint.ui;

import com.miguelherrog.memorycheckpoint.service.SessionLauncher;

import javax.swing.*;
import java.awt.*;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public class MainWindow extends JFrame {
    private JTextArea consoleArea;
    private JButton btnLaunch;

    public MainWindow() {
        setTitle("Memory Checkpoint - Session Manager");
        setSize(650, 450);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Panel superior con el botón
        JPanel topPanel = new JPanel();
        btnLaunch = new JButton("Lanzar The Legend of Zelda");
        btnLaunch.setFont(new Font("Arial", Font.BOLD, 14));
        topPanel.add(btnLaunch);
        add(topPanel, BorderLayout.NORTH);

        // Área de consola
        consoleArea = new JTextArea();
        consoleArea.setEditable(false);
        consoleArea.setBackground(new Color(30, 30, 30));
        consoleArea.setForeground(new Color(0, 255, 0));
        consoleArea.setFont(new Font("Monospaced", Font.PLAIN, 13));

        JScrollPane scrollPane = new JScrollPane(consoleArea);
        add(scrollPane, BorderLayout.CENTER);

        redirectSystemStreams();

        btnLaunch.addActionListener(e -> launchGame());
    }

    private void launchGame() {
        btnLaunch.setEnabled(false); // Bloquear el botón mientras se juega
        consoleArea.setText(""); // Limpiar consola
        System.out.println("=== INICIANDO MEMORY CHECKPOINT ===");

        // IMPORTANTE: Lanzamos el juego en un Hilo (Thread) separado.
        // Si lo ejecutamos en el hilo principal, la ventana de Java se quedaría congelada.
        new Thread(() -> {
            SessionLauncher launcher = new SessionLauncher();
            launcher.launchGameSession(1, "ls", "test/save.srm", "backups/");

            SwingUtilities.invokeLater(() -> {
                btnLaunch.setEnabled(true);
                System.out.println("\n=== CICLO FINALIZADO CON ÉXITO ===");
            });
        }).start();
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