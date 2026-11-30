package com.miguelherrog.memorycheckpoint.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class InstalledAppScanner {

    public record InstalledApp(String name, String execCommand, String source) {
        @Override
        public String toString() {
            return name + "  [" + source + "]";
        }
    }

    public static List<InstalledApp> scanInstalledApps() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (!os.contains("linux")) {
            return List.of();
        }

        String userHome = System.getProperty("user.home");
        Map<Path, String> directories = new LinkedHashMap<>();
        directories.put(Path.of(userHome, ".local/share/applications"), "Usuario");
        directories.put(Path.of(userHome, ".local/share/flatpak/exports/share/applications"), "Flatpak");
        directories.put(Path.of("/var/lib/flatpak/exports/share/applications"), "Flatpak");
        directories.put(Path.of("/run/host/usr/share/applications"), "Sistema");
        directories.put(Path.of("/usr/share/applications"), "Sistema");

        Map<String, InstalledApp> uniqueApps = new LinkedHashMap<>();

        for (Map.Entry<Path, String> entry : directories.entrySet()) {
            Path dir = entry.getKey();
            String source = entry.getValue();

            if (!Files.isDirectory(dir)) {
                continue;
            }

            try (Stream<Path> files = Files.list(dir)) {
                files.filter(p -> p.toString().endsWith(".desktop") && Files.isRegularFile(p))
                        .forEach(file -> {
                            InstalledApp app = parseDesktopFile(file, source);
                            if (app != null) {
                                String key = app.name().toLowerCase() + "|" + app.source();
                                uniqueApps.putIfAbsent(key, app);
                            }
                        });
            } catch (IOException ignored) {
                // Directorio sin permisos de lectura; se omite sin romper el escaneo
            }
        }

        List<InstalledApp> result = new ArrayList<>(uniqueApps.values());
        result.sort(Comparator.comparing(InstalledApp::name, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    private static InstalledApp parseDesktopFile(Path desktopFile, String source) {
        try {
            List<String> lines = Files.readAllLines(desktopFile, StandardCharsets.UTF_8);
            boolean inMainSection = false;
            String type = null;
            String name = null;
            String exec = null;
            boolean hiddenOrNoDisplay = false;

            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                if (line.startsWith("[") && line.endsWith("]")) {
                    if (line.equals("[Desktop Entry]")) {
                        inMainSection = true;
                    } else if (inMainSection) {
                        // Al entrar en [Desktop Action ...] dejamos de leer para no sobrescribir Name/Exec
                        break;
                    }
                    continue;
                }

                if (!inMainSection) {
                    continue;
                }

                if (line.startsWith("Type=")) {
                    type = line.substring(5).trim();
                } else if (line.startsWith("Name=") && name == null) {
                    name = line.substring(5).trim();
                } else if (line.startsWith("Exec=") && exec == null) {
                    exec = line.substring(5).trim();
                } else if (line.equalsIgnoreCase("NoDisplay=true") || line.equalsIgnoreCase("Hidden=true")) {
                    hiddenOrNoDisplay = true;
                }
            }

            if (hiddenOrNoDisplay || !"Application".equals(type) || name == null || exec == null) {
                return null;
            }

            String cleanedExec = cleanExecField(exec);
            if (cleanedExec.isBlank()) {
                return null;
            }

            return new InstalledApp(name, cleanedExec, source);

        } catch (IOException e) {
            return null;
        }
    }

    private static String cleanExecField(String rawExec) {
        return rawExec
                // Elimina envoltorios de reenvío de archivos de Flatpak (ej. @@ %f @@ o @@u %U @@)
                .replaceAll("@@u?\\s*%[fFuU]\\s*@@", "")
                // Elimina códigos de campo de la especificación Freedesktop (%f, %F, %u, %U, %i, %c, %k, etc.)
                .replaceAll("%[fFuUdDnNickvm]", "")
                .replace("%%", "%")
                .replaceAll("\\s+", " ")
                .trim();
    }
}