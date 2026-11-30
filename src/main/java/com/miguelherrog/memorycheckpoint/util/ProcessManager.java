package com.miguelherrog.memorycheckpoint.util;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ProcessManager {

    public static long launchAndMonitor(String commandLine) {
        List<String> command = parseCommand(commandLine);
        if (command.isEmpty()) {
            System.err.println("[ERROR] El comando del emulador está vacío.");
            return 0;
        }

        // Si la app corre dentro de un Flatpak (ej. IntelliJ Flatpak) y el binario es del sistema anfitrión,
        // delegamos la ejecución al host mediante flatpak-spawn --host.
        if (isRunningInsideFlatpak() && shouldDelegateToHost(command.get(0)) && isExecutableAvailableLocally("flatpak-spawn")) {
            List<String> hostCommand = new ArrayList<>();
            hostCommand.add("flatpak-spawn");
            hostCommand.add("--host");
            hostCommand.addAll(command);
            command = hostCommand;
        }

        long startTime = System.currentTimeMillis();
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        processBuilder.redirectError(ProcessBuilder.Redirect.DISCARD);

        try {
            Process process = processBuilder.start();
            int exitCode = process.waitFor();
            System.out.println("[INFO] El emulador se ha cerrado con código de salida: " + exitCode);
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

        // Si toda la cadena apunta directamente a un ejecutable existente (aunque tenga espacios)
        File directFile = new File(commandLine.trim());
        if (directFile.exists() && directFile.isFile()) {
            tokens.add(commandLine.trim());
            return tokens;
        }

        // Si incluye argumentos (ej: flatpak run ... o emulador "/ruta/con espacios/rom.gba")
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

    private static boolean shouldDelegateToHost(String executable) {
        // Muchos .desktop lanzan la app con "env VAR=valor binario"; env existe en el sandbox pero el binario real está en el host
        if ("env".equals(executable) || executable.endsWith("/env")) {
            return true;
        }
        return !isExecutableAvailableLocally(executable);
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