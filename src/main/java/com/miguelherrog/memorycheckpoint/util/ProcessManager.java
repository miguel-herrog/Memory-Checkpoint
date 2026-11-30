package com.miguelherrog.memorycheckpoint.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ProcessManager {

    private static final int MAX_ERROR_LINES = 15;

    public static long launchAndMonitor(String commandLine) {
        List<String> command = parseCommand(commandLine);
        if (command.isEmpty()) {
            System.err.println("[ERROR] El comando del emulador está vacío.");
            return 0;
        }

        // Si la app corre dentro de un contenedor Flatpak (como IntelliJ Flatpak),
        // delegamos SIEMPRE la ejecución del emulador al sistema anfitrión (incluidos AppImages en /home).
        if (isRunningInsideFlatpak()
                && !"flatpak-spawn".equals(command.get(0))
                && isExecutableAvailableLocally("flatpak-spawn")) {
            List<String> hostCommand = new ArrayList<>();
            hostCommand.add("flatpak-spawn");
            hostCommand.add("--host");
            hostCommand.addAll(command);
            command = hostCommand;
        }

        long startTime = System.currentTimeMillis();
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.redirectOutput(ProcessBuilder.Redirect.DISCARD);

        try {
            Process process = processBuilder.start();

            // Drenamos stderr en un hilo aparte para evitar bloqueos de búfer y mostrar errores si falla
            Deque<String> lastErrorLines = new ArrayDeque<>(MAX_ERROR_LINES);
            Thread errorReader = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (lastErrorLines.size() == MAX_ERROR_LINES) {
                            lastErrorLines.removeFirst();
                        }
                        lastErrorLines.addLast(line);
                    }
                } catch (IOException ignored) {
                    // El flujo se cierra al terminar el proceso
                }
            });
            errorReader.setDaemon(true);
            errorReader.start();

            int exitCode = process.waitFor();
            errorReader.join(1000);

            if (exitCode == 0) {
                System.out.println("[INFO] El emulador se ha cerrado correctamente (código 0).");
            } else {
                System.err.println("[AVISO] El emulador se cerró con código de salida: " + exitCode);
                if (!lastErrorLines.isEmpty()) {
                    System.err.println("--- Detalle de error del proceso ---");
                    for (String errLine : lastErrorLines) {
                        System.err.println("  " + errLine);
                    }
                    System.err.println("------------------------------------");
                }
            }
        } catch (IOException e) {
            System.err.println("[ERROR] No se pudo lanzar el emulador: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("[ERROR] Monitorización interrumpida.");
        }

        long endTime = System.currentTimeMillis();
        return (endTime - startTime) / 1000;
    }

    private static List<String> parseCommand(String commandLine) {
        List<String> tokens = new ArrayList<>();
        if (commandLine == null || commandLine.isBlank()) {
            return tokens;
        }

        File directFile = new File(commandLine.trim());
        if (directFile.exists() && directFile.isFile()) {
            tokens.add(commandLine.trim());
            return tokens;
        }

        Matcher matcher = Pattern.compile("\"([^\"]*)\"|'([^']*)'|(\\S+)").matcher(commandLine);
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                tokens.add(matcher.group(1));
            } else if (matcher.group(2) != null) {
                tokens.add(matcher.group(2));
            } else {
                tokens.add(matcher.group(3));
            }
        }
        return tokens;
    }

    private static boolean isRunningInsideFlatpak() {
        return new File("/.flatpak-info").exists();
    }

    private static boolean isExecutableAvailableLocally(String executable) {
        if (executable.contains(File.separator)) {
            File file = new File(executable);
            return file.exists() && file.canExecute();
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) {
            return false;
        }
        for (String dir : pathEnv.split(File.pathSeparator)) {
            File candidate = new File(dir, executable);
            if (candidate.exists() && candidate.canExecute()) {
                return true;
            }
        }
        return false;
    }
}